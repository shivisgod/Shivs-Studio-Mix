package com.shiv.studiomix

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlin.math.abs

data class EqPreset(val name: String, val bandsDb: List<Float>, val subBass: Float, val vocalClarity: Float, val instrumentSep: Float, val trebleAir: Float, val virtualSeparator: Float)

object StudioEqPresets {
    val FREQ_LABELS = listOf("31Hz", "62Hz", "125Hz", "250Hz", "500Hz", "1kHz", "2kHz", "4kHz", "8kHz", "16kHz")
    val FREQ_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val ALL = listOf(
        EqPreset("Auto Normal (Flat)", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0f, 0f, 0f, 0f, 0f),
        EqPreset("God-Level Studio", listOf(4.5f, 3.5f, 1.5f, -0.5f, 0.5f, 1.5f, 2.5f, 3.5f, 4.5f, 5.0f), 0.45f, 2.0f, 2.5f, 2.5f, 0.55f),
        EqPreset("IEM Harman Reference", listOf(3.0f, 2.5f, 1.0f, -1.0f, 0.0f, 1.0f, 2.5f, 3.0f, 2.0f, 1.5f), 0.30f, 1.5f, 2.0f, 1.0f, 0.35f),
        EqPreset("Deep Sub-Bass", listOf(6.0f, 5.0f, 3.0f, 0.5f, -0.5f, 0.0f, 1.0f, 1.5f, 2.0f, 2.5f), 0.75f, 0.5f, 1.0f, 1.0f, 0.40f),
        EqPreset("Crystal Vocals", listOf(-1.0f, -0.5f, 0.0f, 1.0f, 2.5f, 4.0f, 4.5f, 3.0f, 1.5f, 1.0f), 0.15f, 4.0f, 2.5f, 1.0f, 0.30f),
        EqPreset("3D Concert Stage", listOf(3.5f, 2.5f, 1.0f, 0.0f, 0.5f, 1.0f, 2.0f, 3.5f, 4.5f, 5.0f), 0.40f, 1.5f, 3.5f, 3.0f, 0.85f)
    )
}

class StudioDspController {
    private var eq: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null
    private var dynamics: DynamicsProcessing? = null
    private var attachedSessionId: Int = -1

    fun attach(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        release(); attachedSessionId = audioSessionId
        try { eq = Equalizer(0, audioSessionId).apply { enabled = true } } catch (_: Exception) {}
        try { bassBoost = BassBoost(0, audioSessionId).apply { enabled = true } } catch (_: Exception) {}
        try { virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true } } catch (_: Exception) {}
        try { reverb = PresetReverb(0, audioSessionId).apply { enabled = false } } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                val cfg = DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, false, 0, false, 0, false, 0, true).build()
                dynamics = DynamicsProcessing(0, audioSessionId, cfg).apply { enabled = false }
            } catch (_: Exception) {}
        }
    }

    fun applyState(
        enabled: Boolean, bands10Db: List<Float>, subBass: Float, vocalClarity: Float,
        instrumentSep: Float, trebleAir: Float, virtualSeparator: Float,
        compOn: Boolean = false, attackMs: Float = 2.5f, releaseMs: Float = 17.0f, ratio: Float = 8.7f,
        freqHz: Float = 20000f, threshDb: Float = -50.0f, gainDb: Float = 35.0f, reverbMix: Float = 0f
    ) {
        try {
            eq?.let { hw ->
                hw.enabled = enabled
                if (enabled) {
                    val minMb = hw.bandLevelRange[0].toInt(); val maxMb = hw.bandLevelRange[1].toInt()
                    for (b in 0 until hw.numberOfBands.toInt()) {
                        val hz = hw.getCenterFreq(b.toShort()) / 1000
                        val idx = StudioEqPresets.FREQ_HZ.indices.minByOrNull { abs(StudioEqPresets.FREQ_HZ[it] - hz) } ?: 0
                        var db = bands10Db.getOrElse(idx) { 0f }
                        if (hz in 800..4000) db += vocalClarity * 0.65f
                        if (hz in 250..1000 || hz in 3000..8000) db += instrumentSep * 0.50f
                        if (hz >= 6000) db += trebleAir * 0.70f
                        hw.setBandLevel(b.toShort(), (db * 100f).toInt().coerceIn(minMb, maxMb).toShort())
                    }
                }
            }
        } catch (_: Exception) {}
        try { bassBoost?.let { it.enabled = enabled && subBass > 0.01f; if (it.strengthSupported && enabled) it.setStrength((subBass.coerceIn(0f, 1f) * 1000f).toInt().toShort()) } } catch (_: Exception) {}
        try { virtualizer?.let { it.enabled = enabled && virtualSeparator > 0.01f; if (it.strengthSupported && enabled) it.setStrength((virtualSeparator.coerceIn(0f, 1f) * 1000f).toInt().toShort()) } } catch (_: Exception) {}
        try { reverb?.let { it.enabled = enabled && reverbMix > 0.05f; if (it.enabled) it.preset = if (reverbMix > 0.6f) PresetReverb.PRESET_LARGEHALL else PresetReverb.PRESET_SMALLROOM } } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                dynamics?.let { dp ->
                    dp.enabled = enabled && compOn
                    if (dp.enabled) {
                        val lim = DynamicsProcessing.Limiter(true, true, 0, attackMs, releaseMs, ratio, threshDb, (gainDb * 0.25f).coerceIn(0f, 12f))
                        dp.setLimiterAllChannelsTo(lim)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    fun release() {
        try { eq?.release() } catch (_: Exception) {}; try { bassBoost?.release() } catch (_: Exception) {}
        try { virtualizer?.release() } catch (_: Exception) {}; try { reverb?.release() } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 28) { try { dynamics?.release() } catch (_: Exception) {} }
        eq = null; bassBoost = null; virtualizer = null; reverb = null; dynamics = null; attachedSessionId = -1
    }
}
