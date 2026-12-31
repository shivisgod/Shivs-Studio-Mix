package com.shiv.studiomix
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.*
import kotlin.random.Random
class Live360SpatialAudioProcessor : BaseAudioProcessor() {
    @Volatile var orbitHz: Float = 0.0f
    @Volatile var pipeline64Mode: String = "Auto"
    @Volatile var dsdRemasterMode: String = "Auto"
    @Volatile var activeDsdTier: Int = 0
    @Volatile var detectedExisting8dScore: Float = 0.0f
    @Volatile var detectedNativeOrbitHz: Float = 0.085f
    @Volatile var playbackSpeed: Float = 1.0f
    @Volatile var stemVocalsGain: Float = 1.0f
    @Volatile var stemDrumsGain: Float = 1.0f
    @Volatile var stemBassGain: Float = 1.0f
    @Volatile var stemMelodyGain: Float = 1.0f
    @Volatile var compEnabled: Boolean = false
    @Volatile var compThresholdDb: Float = -14.0f
    @Volatile var compRatio: Float = 3.0f
    @Volatile var compAttackMs: Float = 10.0f
    @Volatile var compReleaseMs: Float = 120.0f
    @Volatile var compMakeupGain: Float = 1.0f
    @Volatile var stereoBalance: Float = 0.0f
    @Volatile var masterVolScale: Float = 1.0f
    @Volatile var revMix: Float = 0.0f
    @Volatile var revSize: Float = 0.5f
    @Volatile var revDamp: Float = 0.4f
    @Volatile var revPreDelay: Float = 0.15f
    @Volatile var revPreDelayMix: Float = 0.5f
    @Volatile var revFilter: Float = 0.7f
    @Volatile var revFade: Float = 0.5f
    private var phaseRad = 0.0
    private val maxDelay = 8192
    private val comb1L = DoubleArray(1687); private val comb1R = DoubleArray(1741)
    private val comb2L = DoubleArray(2053); private val comb2R = DoubleArray(2111)
    private val preBufL = DoubleArray(maxDelay); private val preBufR = DoubleArray(maxDelay)
    private var c1Idx = 0; private var c2Idx = 0; private var preIdx = 0
    private var dampL = 0.0; private var dampR = 0.0; private var filtL = 0.0; private var filtR = 0.0
    private var lpSubL1 = 0.0; private var lpSubL2 = 0.0; private var lpSubR1 = 0.0; private var lpSubR2 = 0.0
    private var lpVocL = 0.0; private var hpVocL = 0.0
    private var aaL1 = 0.0; private var aaL2 = 0.0; private var aaR1 = 0.0; private var aaR2 = 0.0
    private var fastEnv = 0.0; private var slowEnv = 0.0; private var compEnv = 0.0
    private var fadeRamp = 0.0
    private var midAcc = 0.0; private var sideAcc = 0.0; private var zCross = 0; private var prevDiff = 0.0; private var scanCnt = 0
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
    }
    override fun onFlush() {
        comb1L.fill(0.0); comb1R.fill(0.0); comb2L.fill(0.0); comb2R.fill(0.0)
        preBufL.fill(0.0); preBufR.fill(0.0)
        dampL = 0.0; dampR = 0.0; filtL = 0.0; filtR = 0.0
        lpSubL1 = 0.0; lpSubL2 = 0.0; lpSubR1 = 0.0; lpSubR2 = 0.0
        lpVocL = 0.0; hpVocL = 0.0; aaL1 = 0.0; aaL2 = 0.0; aaR1 = 0.0; aaR2 = 0.0
        fastEnv = 0.0; slowEnv = 0.0; compEnv = 0.0; fadeRamp = 0.0
    }
    override fun onReset() { onFlush() }
    override fun queueInput(inputBuffer: ByteBuffer) {
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(44100).toDouble()
        val rem = inputBuffer.remaining()
        if (rem <= 0) return
        val outBuf = replaceOutputBuffer(rem)
        val use64 = pipeline64Mode == "Enable" || (pipeline64Mode == "Auto" && sr >= 48000.0)
        val activeOrbit = orbitHz > 0.002f
        val stepRad = (2.0 * PI * orbitHz.toDouble()) / sr
        val preSamples = (revPreDelay * (sr * 0.08)).toInt().coerceIn(1, maxDelay - 2)
        val fb = (0.45 + revSize * 0.44 + revFade * 0.08).coerceIn(0.1, 0.94)
        val spd = playbackSpeed.toDouble().coerceIn(0.5, 2.0)
        val nyquistCut = (sr * 0.43 * min(1.0, 1.0 / spd)).coerceIn(14500.0, 20500.0)
        val aaAlpha = (1.0 - exp(-2.0 * PI * nyquistCut / sr)).coerceIn(0.15, 0.96)
        val subAlpha = 1.0 - exp(-2.0 * PI * 140.0 / sr)
        val vocHpAlpha = 1.0 - exp(-2.0 * PI * 220.0 / sr)
        val vocLpAlpha = 1.0 - exp(-2.0 * PI * 4600.0 / sr)
        val attAlpha = 1.0 - exp(-1.0 / (sr * (compAttackMs.coerceIn(1f, 200f) / 1000.0)))
        val relAlpha = 1.0 - exp(-1.0 / (sr * (compReleaseMs.coerceIn(10f, 1000f) / 1000.0)))
        val stemsActive = abs(stemVocalsGain - 1f) > 0.02f || abs(stemDrumsGain - 1f) > 0.02f || abs(stemBassGain - 1f) > 0.02f || abs(stemMelodyGain - 1f) > 0.02f
        while (inputBuffer.remaining() >= 4) {
            var sL = inputBuffer.short.toDouble() / 32768.0
            var sR = inputBuffer.short.toDouble() / 32768.0
            aaL1 += aaAlpha * (sL - aaL1); aaL2 += aaAlpha * (aaL1 - aaL2); sL = aaL2
            aaR1 += aaAlpha * (sR - aaR1); aaR2 += aaAlpha * (aaR1 - aaR2); sR = aaR2
            if (stemsActive) {
                lpSubL1 += subAlpha * (sL - lpSubL1); lpSubL2 += subAlpha * (lpSubL1 - lpSubL2)
                lpSubR1 += subAlpha * (sR - lpSubR1); lpSubR2 += subAlpha * (lpSubR1 - lpSubR2)
                val bassL = lpSubL2; val bassR = lpSubR2
                val hiL = sL - bassL; val hiR = sR - bassR
                val midH = (hiL + hiR) * 0.5; val sideH = (hiL - hiR) * 0.5
                hpVocL += vocHpAlpha * (midH - hpVocL)
                lpVocL += vocLpAlpha * ((midH - hpVocL) - lpVocL)
                val coh = 1.0 - (abs(sideH) / (abs(midH) + abs(sideH) + 1e-6)).coerceIn(0.0, 0.85)
                val voc = lpVocL * coh
                val inst = abs(hiL) + abs(hiR)
                fastEnv += 0.035 * (inst - fastEnv); slowEnv += 0.0012 * (inst - slowEnv)
                val drumMask = ((fastEnv - slowEnv * 1.15) / (fastEnv + 1e-5)).coerceIn(0.0, 1.0)
                val drumL = (hiL - voc) * drumMask; val drumR = (hiR - voc) * drumMask
                sL = bassL * stemBassGain + voc * stemVocalsGain + drumL * stemDrumsGain + (hiL - voc - drumL) * stemMelodyGain
                sR = bassR * stemBassGain + voc * stemVocalsGain + drumR * stemDrumsGain + (hiR - voc - drumR) * stemMelodyGain
            }
            preBufL[preIdx] = sL; preBufR[preIdx] = sR
            val rPre = (preIdx - preSamples + maxDelay) % maxDelay
            preIdx = (preIdx + 1) % maxDelay
            val mid = (sL + sR) * 0.5; val side = (sL - sR) * 0.5
            val diff = abs(sL) - abs(sR)
            midAcc += mid * mid; sideAcc += side * side
            if ((prevDiff <= 0.0 && diff > 0.0) || (prevDiff >= 0.0 && diff < 0.0)) zCross++
            prevDiff = diff; scanCnt++
            if (scanCnt >= sr.toInt()) {
                detectedExisting8dScore = (sideAcc / (midAcc + 1e-9)).toFloat().coerceIn(0f, 1f)
                if (detectedExisting8dScore > 0.25f) detectedNativeOrbitHz = (zCross / 2.0f).coerceIn(0.02f, 1.0f)
                midAcc = 0.0; sideAcc = 0.0; zCross = 0; scanCnt = 0
            }
            if (activeOrbit) {
                phaseRad = (phaseRad + stepRad) % (2.0 * PI)
                val pan = cos(phaseRad); val z = sin(phaseRad)
                val normSide = if (detectedExisting8dScore > 0.35f) side * 0.85 else side
                val presence = 1.0 + z * 0.20
                sL = (mid + normSide) * (0.78 - 0.34 * pan) * presence
                sR = (mid - normSide) * (0.78 + 0.34 * pan) * presence
            }
            if (revMix > 0.005f) {
                val inL = sL * (1.0 - revPreDelayMix * 0.5) + preBufL[rPre] * revPreDelayMix
                val inR = sR * (1.0 - revPreDelayMix * 0.5) + preBufR[rPre] * revPreDelayMix
                val y1L = comb1L[c1Idx]; val y1R = comb1R[c1Idx]
                dampL += (1.0 - revDamp * 0.75) * (y1L - dampL); dampR += (1.0 - revDamp * 0.75) * (y1R - dampR)
                comb1L[c1Idx] = inL + dampL * fb; comb1R[c1Idx] = inR + dampR * fb
                c1Idx = (c1Idx + 1) % comb1L.size
                val y2L = comb2L[c2Idx]; val y2R = comb2R[c2Idx]
                comb2L[c2Idx] = inL + y2L * (fb * 0.92); comb2R[c2Idx] = inR + y2R * (fb * 0.92)
                c2Idx = (c2Idx + 1) % comb2L.size
                val fAlpha = (0.15 + revFilter * 0.85).coerceIn(0.1, 1.0)
                filtL += fAlpha * (((y1L + y2L) * 0.5) - filtL); filtR += fAlpha * (((y1R + y2R) * 0.5) - filtR)
                sL = sL * (1.0 - revMix * 0.35) + filtL * revMix
                sR = sR * (1.0 - revMix * 0.35) + filtR * revMix
            }
            if (compEnabled) {
                val peak = max(abs(sL), abs(sR))
                compEnv += (if (peak > compEnv) attAlpha else relAlpha) * (peak - compEnv)
                val envDb = 20.0 * log10(compEnv + 1e-7)
                if (envDb > compThresholdDb) {
                    val gainDb = -(envDb - compThresholdDb) * (1.0 - 1.0 / compRatio.coerceAtLeast(1.0f))
                    val g = 10.0.pow(gainDb / 20.0)
                    sL *= g; sR *= g
                }
                sL *= compMakeupGain; sR *= compMakeupGain
            }
            if (SpatialBackgroundState.musicBgEnabled && SpatialBackgroundState.immersionIntensity > 0.02f) {
                val w11 = SpatialBackgroundState.immersionIntensity.toDouble() * 0.26
                val rRear = (preIdx - (sr * 0.017).toInt() + maxDelay) % maxDelay
                val rTop = (preIdx - (sr * 0.009).toInt() + maxDelay) % maxDelay
                val sideSurround = (sL - sR) * 0.5
                sL += (preBufR[rRear] * 0.65 + preBufL[rTop] * 0.55 + sideSurround * 0.45) * w11
                sR += (preBufL[rRear] * 0.65 + preBufR[rTop] * 0.55 - sideSurround * 0.45) * w11
            }
            if (fadeRamp < 1.0) fadeRamp = (fadeRamp + 0.004).coerceAtMost(1.0)
            val balL = (1.0 - stereoBalance.coerceAtLeast(0f)) * masterVolScale * fadeRamp
            val balR = (1.0 + stereoBalance.coerceAtMost(0f)) * masterVolScale * fadeRamp
            sL = tanh(sL * balL * 0.96) / 0.96
            sR = tanh(sR * balR * 0.96) / 0.96
            val dL = if (use64) (Random.nextDouble() - Random.nextDouble()) / 32768.0 else 0.0
            val dR = if (use64) (Random.nextDouble() - Random.nextDouble()) / 32768.0 else 0.0
            outBuf.putShort(((sL + dL) * 32767.0).toInt().coerceIn(-32767, 32767).toShort())
            outBuf.putShort(((sR + dR) * 32767.0).toInt().coerceIn(-32767, 32767).toShort())
        }
        outBuf.flip()
    }
}
