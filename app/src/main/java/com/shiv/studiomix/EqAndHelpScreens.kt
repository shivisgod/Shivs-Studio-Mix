package com.shiv.studiomix
import androidx.compose.ui.focus.focusRequester

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PrecisionNumericDialog(title: String, currentDisp: String, minVal: Float, maxVal: Float, unit: String, onDismiss: () -> Unit, onApply: (Float) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val focusReq = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    var tfv by androidx.compose.runtime.remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(currentDisp, androidx.compose.ui.text.TextRange(0, currentDisp.length))) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        try { focusReq.requestFocus() } catch (_: Exception) {}
    }
    val commit = {
        val v = tfv.text.trim().toFloatOrNull()
        if (v != null) onApply(if (unit == "%" && v > 1.0f) (v / 100f).coerceIn(0f, 1f) else v.coerceIn(minVal, maxVal))
        onDismiss()
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text("Precision Entry: $title ($unit)", color = androidx.compose.ui.graphics.Color(0xFF00E5FF), fontSize = androidx.compose.ui.unit.TextUnit(14f, androidx.compose.ui.unit.TextUnitType.Sp)) },
        text = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.OutlinedTextField(
                    value = tfv,
                    onValueChange = { tfv = it },
                    singleLine = true,
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth().focusRequester(focusReq),
                    label = { androidx.compose.material3.Text("Range: $minVal to $maxVal $unit") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { commit() })
                )
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    if (minVal < 0f) androidx.compose.material3.TextButton(onClick = { val t = tfv.text.trim(); val nxt = if (t.startsWith("-")) t.drop(1) else "-$t"; tfv = androidx.compose.ui.text.input.TextFieldValue(nxt, androidx.compose.ui.text.TextRange(nxt.length)) }) { androidx.compose.material3.Text("+ / -", color = androidx.compose.ui.graphics.Color(0xFFFFEA00)) }
                    androidx.compose.material3.TextButton(onClick = { onApply(0f); onDismiss() }) { androidx.compose.material3.Text("Zero / Reset", color = androidx.compose.ui.graphics.Color(0xFFFF5252)) }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = commit) { androidx.compose.material3.Text("Apply", color = androidx.compose.ui.graphics.Color(0xFF00E676)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { androidx.compose.material3.Text("Cancel") } }
    )
}
@Composable
fun StudioRotaryKnob(label: String, valueText: String, fraction: Float, accent: Color, sizeDp: Int = 76, onFractionChange: (Float) -> Unit) {
    val clamped = fraction.coerceIn(0f, 1f)
    var showKeyDialog by remember { mutableStateOf(false) }
    if (showKeyDialog) {
        val isHz = label.contains("Orbit", true)
        PrecisionNumericDialog(label, if (isHz) String.format("%.3f", clamped) else "${(clamped * 100).toInt()}", 0f, if (isHz) 1.0f else 100f, if (isHz) "Hz" else "%", { showKeyDialog = false }) { onFractionChange(it.coerceIn(0f, 1f)) }
    }
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2025)), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).pointerInput(label) { detectTapGestures(onLongPress = { showKeyDialog = true }) }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(valueText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
            }
            Slider(value = clamped, onValueChange = { onFractionChange(it.coerceIn(0f, 1f)) }, valueRange = 0f..1f, modifier = Modifier.fillMaxWidth().height(28.dp))
        }
    }
}

@Composable
fun EqualizerScreen(
    dsp: StudioDspController, spatialPcm: Live360SpatialAudioProcessor, eqEnabled: Boolean, onEqEnabledChange: (Boolean) -> Unit,
    activePresetName: String, onPresetNameChange: (String) -> Unit, bands10: List<Float>,
    onBandsChange: (List<Float>) -> Unit, subBass: Float, onSubBassChange: (Float) -> Unit,
    vocalClarity: Float, onVocalClarityChange: (Float) -> Unit, instrumentSep: Float,
    onInstrumentSepChange: (Float) -> Unit, trebleAir: Float, onTrebleAirChange: (Float) -> Unit,
    virtualSep: Float, onVirtualSepChange: (Float) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) } // 0 = EQ & 11.0ch, 1 = Rotary Compressor, 2 = Rotary Reverb
    var bgMusic11Ch by remember { mutableStateOf(SpatialBackgroundState.musicBgEnabled) }
    var musicProf11Ch by remember { mutableStateOf(SpatialBackgroundState.musicProfile) }
    var gameMode11Ch by remember { mutableStateOf(SpatialBackgroundState.gameMode) }

    // Rotary Compressor Knobs (Poweramp Style)
    var compOn by remember { mutableStateOf(SpatialBackgroundState.compOnPersist) }
    var attackFrac by remember { mutableFloatStateOf(0.02f) }
    var releaseFrac by remember { mutableFloatStateOf(0.03f) }
    var ratioFrac by remember { mutableFloatStateOf(0.41f) }
    var freqFrac by remember { mutableFloatStateOf(1.00f) }
    var threshFrac by remember { mutableFloatStateOf(0.17f) }
    var gainFrac by remember { mutableFloatStateOf(1.00f) }
    var balFrac by remember { mutableFloatStateOf(0.50f) }

    // Rotary Reverb Knobs (Poweramp Style)
    var revOn by remember { mutableStateOf(SpatialBackgroundState.revOnPersist) }
    var dampFrac by remember { mutableFloatStateOf(0.0f) }
    var filterFrac by remember { mutableFloatStateOf(0.0f) }
    var fadeFrac by remember { mutableFloatStateOf(0.0f) }
    var preDelayFrac by remember { mutableFloatStateOf(0.0f) }
    var preMixFrac by remember { mutableFloatStateOf(0.0f) }
    var sizeFrac by remember { mutableFloatStateOf(0.0f) }
    var mixFrac by remember { mutableFloatStateOf(0.0f) }

    val attackMs = 0.5f + attackFrac * 99.5f
    val releaseMs = 10f + releaseFrac * 490f
    val ratioVal = 1.0f + ratioFrac * 19.0f
    val freqHz = 20f + freqFrac * 19980f
    val threshDb = -60f + threshFrac * 60f
    val gainDb = gainFrac * 35f
    val balVal = (balFrac - 0.5f) * 2f

    LaunchedEffect(eqEnabled, bands10, subBass, vocalClarity, instrumentSep, trebleAir, virtualSep, compOn, attackFrac, releaseFrac, ratioFrac, freqFrac, threshFrac, gainFrac, balFrac, revOn, dampFrac, filterFrac, fadeFrac, preDelayFrac, preMixFrac, sizeFrac, mixFrac) {
        spatialPcm.stereoBalance = if (compOn) balVal else 0f
        spatialPcm.revMix = if (revOn) mixFrac else 0f
        spatialPcm.revSize = sizeFrac; spatialPcm.revDamp = dampFrac
        spatialPcm.revPreDelay = preDelayFrac; spatialPcm.revPreDelayMix = preMixFrac
        spatialPcm.revFilter = filterFrac; spatialPcm.revFade = fadeFrac
        dsp.applyState(eqEnabled, bands10, subBass, vocalClarity, instrumentSep, trebleAir, virtualSep, compOn, attackMs, releaseMs, ratioVal, freqHz, threshDb, gainDb, if (revOn) mixFrac else 0f)
    }

    fun syncBgService() {
        SpatialBackgroundState.musicBgEnabled = bgMusic11Ch; SpatialBackgroundState.gameMode = gameMode11Ch
        val i = Intent(context, SpatialBackgroundService::class.java)
        if (bgMusic11Ch || gameMode11Ch != GameVirtualizerMode.OFF) { if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i) }
        else context.stopService(i)
    }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Studio DSP & Rotary Rack", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF00E5FF))
            Switch(checked = eqEnabled, onCheckedChange = onEqEnabledChange)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text("10-Band EQ & 11.0ch", fontSize = 10.sp) })
            FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text("Compressor Knobs", fontSize = 10.sp) })
            FilterChip(selected = subTab == 2, onClick = { subTab = 2 }, label = { Text("Reverb Knobs", fontSize = 10.sp) })
        }

        if (subTab == 0) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioEqPresets.ALL.forEach { preset ->
                    FilterChip(selected = activePresetName == preset.name, onClick = {
                        onPresetNameChange(preset.name); onBandsChange(preset.bandsDb); onSubBassChange(preset.subBass)
                        onVocalClarityChange(preset.vocalClarity); onInstrumentSepChange(preset.instrumentSep)
                        onTrebleAirChange(preset.trebleAir); onVirtualSepChange(preset.virtualSeparator)
                    }, label = { Text(preset.name, fontSize = 11.sp) })
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B29)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("11.0-Channel Background Virtualizer (Games & Music)", fontWeight = FontWeight.Bold, color = Color(0xFF00E676), fontSize = 13.sp)
                    Text(SpatialBackgroundState.activeStatus, fontSize = 10.sp, color = Color(0xFF00E5FF))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Background Music Virtualizer (11.0ch)", fontSize = 11.sp); Switch(checked = bgMusic11Ch, onCheckedChange = { bgMusic11Ch = it; syncBgService() })
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GameVirtualizerMode.values().forEach { m -> FilterChip(selected = gameMode11Ch == m, onClick = { gameMode11Ch = m; syncBgService() }, label = { Text(m.label, fontSize = 10.sp) }) }
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151A24)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                        var orbitFrac by remember { mutableFloatStateOf(SpatialBackgroundState.orbit360Hz) }
                        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center) { Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D24)), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                var vStem by remember { mutableFloatStateOf(SpatialBackgroundState.stemVocals / 2f) }
                                var dStem by remember { mutableFloatStateOf(SpatialBackgroundState.stemDrums / 2f) }
                                var bStem by remember { mutableFloatStateOf(SpatialBackgroundState.stemBass / 2f) }
                                var mStem by remember { mutableFloatStateOf(SpatialBackgroundState.stemMelody / 2f) }
                                var syncMsg by remember { mutableStateOf("") }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("v6.0 Studio AI: 4-Stem Separator", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                                    OutlinedButton(onClick = {
                                        val dir = java.io.File("/storage/emulated/0/Download/ShivsStudioMix_PC"); dir.mkdirs()
                                        val jf = java.io.File(dir, "shiv_studio_sync_v6.json")
                                        val payload = "{\"version\":\"6.0\",\"orbit360Hz\":${SpatialBackgroundState.orbit360Hz},\"vocals\":${SpatialBackgroundState.stemVocals},\"drums\":${SpatialBackgroundState.stemDrums},\"bass\":${SpatialBackgroundState.stemBass},\"melody\":${SpatialBackgroundState.stemMelody},\"compOn\":${SpatialBackgroundState.compOnPersist},\"revOn\":${SpatialBackgroundState.revOnPersist}}"
                                        jf.writeText(payload)
                                        syncMsg = "Synced Android <-> PC Profile!"
                                    }) { Text("PC Sync", fontSize = 10.sp) }
                                }
                                if (syncMsg.isNotEmpty()) Text(syncMsg, fontSize = 10.sp, color = Color(0xFF00E676))
                                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    FilterChip(selected = false, onClick = { vStem=0.85f; dStem=0.25f; bStem=0.30f; mStem=0.25f; SpatialBackgroundState.stemVocals=1.7f; SpatialBackgroundState.stemDrums=0.5f; SpatialBackgroundState.stemBass=0.6f; SpatialBackgroundState.stemMelody=0.5f; spatialPcm.stemVocalsGain=1.7f; spatialPcm.stemDrumsGain=0.5f; spatialPcm.stemBassGain=0.6f; spatialPcm.stemMelodyGain=0.5f }, label = { Text("Vocal Solo", fontSize = 9.sp) })
                                    FilterChip(selected = false, onClick = { vStem=0.05f; dStem=0.60f; bStem=0.60f; mStem=0.65f; SpatialBackgroundState.stemVocals=0.1f; SpatialBackgroundState.stemDrums=1.2f; SpatialBackgroundState.stemBass=1.2f; SpatialBackgroundState.stemMelody=1.3f; spatialPcm.stemVocalsGain=0.1f; spatialPcm.stemDrumsGain=1.2f; spatialPcm.stemBassGain=1.2f; spatialPcm.stemMelodyGain=1.3f }, label = { Text("Karaoke / Inst", fontSize = 9.sp) })
                                    FilterChip(selected = false, onClick = { vStem=0.5f; dStem=0.5f; bStem=0.5f; mStem=0.5f; SpatialBackgroundState.stemVocals=1f; SpatialBackgroundState.stemDrums=1f; SpatialBackgroundState.stemBass=1f; SpatialBackgroundState.stemMelody=1f; spatialPcm.stemVocalsGain=1f; spatialPcm.stemDrumsGain=1f; spatialPcm.stemBassGain=1f; spatialPcm.stemMelodyGain=1f }, label = { Text("Reset Stems", fontSize = 9.sp) })
                                }
                                StudioRotaryKnob("AI Vocals Stem", "${(vStem*200).toInt()}%", vStem, Color(0xFF00E5FF)) { vStem = it; SpatialBackgroundState.stemVocals = it * 2f; spatialPcm.stemVocalsGain = it * 2f }
                                StudioRotaryKnob("AI Drums Stem", "${(dStem*200).toInt()}%", dStem, Color(0xFFFFEA00)) { dStem = it; SpatialBackgroundState.stemDrums = it * 2f; spatialPcm.stemDrumsGain = it * 2f }
                                StudioRotaryKnob("AI Bass Stem", "${(bStem*200).toInt()}%", bStem, Color(0xFFFF5252)) { bStem = it; SpatialBackgroundState.stemBass = it * 2f; spatialPcm.stemBassGain = it * 2f }
                                StudioRotaryKnob("AI Melody Stem", "${(mStem*200).toInt()}%", mStem, Color(0xFF00E676)) { mStem = it; SpatialBackgroundState.stemMelody = it * 2f; spatialPcm.stemMelodyGain = it * 2f }
                            }
                        }
                        StudioRotaryKnob("360° Orbit", if (orbitFrac < 0.005f) "OFF" else String.format("%.3fHz", orbitFrac), orbitFrac, Color(0xFF7C4DFF)) { orbitFrac = it; SpatialBackgroundState.orbit360Hz = it } }
                Text("Sub-Bass: ${(subBass * 100).toInt()}% • Stage Sep: ${(virtualSep * 100).toInt()}%", fontSize = 11.sp, color = Color(0xFF00E5FF))
                var editSub by remember { mutableStateOf(false) }; if (editSub) PrecisionNumericDialog("Sub-Bass", "${(subBass * 100).toInt()}", 0f, 100f, "%", { editSub = false }) { onSubBassChange(it) }; Box(Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { editSub = true }) }) { Slider(value = subBass, onValueChange = { onSubBassChange(it) }, valueRange = 0f..1f) }
                var editSep by remember { mutableStateOf(false) }; if (editSep) PrecisionNumericDialog("Stage Separation", "${(virtualSep * 100).toInt()}", 0f, 100f, "%", { editSep = false }) { onVirtualSepChange(it) }; Box(Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { editSep = true }) }) { Slider(value = virtualSep, onValueChange = { onVirtualSepChange(it) }, valueRange = 0f..1f) }
                StudioEqPresets.FREQ_LABELS.forEachIndexed { idx, freq ->
                    val db = bands10.getOrElse(idx) { 0f }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var editBand by remember { mutableStateOf(false) }; if (editBand) PrecisionNumericDialog("EQ $freq", String.format("%.1f", db), -12f, 12f, "dB", { editBand = false }) { v -> onPresetNameChange("Custom"); onBandsChange(bands10.mapIndexed { i, old -> if (i == idx) v else old }) }; Text(freq, modifier = Modifier.width(46.dp).pointerInput(freq) { detectTapGestures(onLongPress = { editBand = true }) }, fontSize = 11.sp, color = Color.White)
                        Box(Modifier.weight(1f).pointerInput(freq) { detectTapGestures(onLongPress = { editBand = true }) }) { Slider(value = db, onValueChange = { v -> onPresetNameChange("Custom"); onBandsChange(bands10.mapIndexed { i, old -> if (i == idx) v else old }) }, valueRange = -12f..12f, modifier = Modifier.fillMaxWidth()) }
                        Text(String.format("%+.1f", db), modifier = Modifier.width(42.dp), fontSize = 11.sp, color = Color(0xFF00E5FF))
                    }
                }
            }
        }
        } else if (subTab == 1) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1117)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf(Triple("Gentle Glue", floatArrayOf(0.08f,0.12f,0.22f,0.95f,0.45f,0.62f), true), Triple("Vocal Punch", floatArrayOf(0.03f,0.06f,0.38f,0.85f,0.35f,0.70f), true), Triple("Bass Tightener", floatArrayOf(0.05f,0.08f,0.48f,0.25f,0.32f,0.68f), true), Triple("Studio Limiter", floatArrayOf(0.01f,0.04f,0.85f,1.0f,0.22f,0.75f), true), Triple("Analog Master", floatArrayOf(0.12f,0.18f,0.30f,0.92f,0.40f,0.65f), true)).forEach { (nm, v, on) -> FilterChip(selected = false, onClick = { compOn = on; SpatialBackgroundState.compOnPersist = on; spatialPcm.compEnabled = on; attackFrac = v[0]; releaseFrac = v[1]; ratioFrac = v[2]; freqFrac = v[3]; threshFrac = v[4]; gainFrac = v[5] }, label = { Text(nm, fontSize = 10.sp) }) } }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StudioRotaryKnob("Attack", String.format("%.1fms", attackMs), attackFrac, Color(0xFF00E5FF)) { attackFrac = it }
                        StudioRotaryKnob("Release", String.format("%.1fms", releaseMs), releaseFrac, Color(0xFF00E5FF)) { releaseFrac = it }
                        StudioRotaryKnob("Ratio", String.format("%.1f", ratioVal), ratioFrac, Color(0xFFFF9100)) { ratioFrac = it }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StudioRotaryKnob("Frequency", if (freqHz >= 1000f) String.format("%.1fK", freqHz / 1000f) else "${freqHz.toInt()}Hz", freqFrac, Color(0xFFFF3D00)) { freqFrac = it }
                        StudioRotaryKnob("Threshold", String.format("%.1fdB", threshDb), threshFrac, Color(0xFF00E676)) { threshFrac = it }
                        StudioRotaryKnob("Gain", String.format("%.1fdB", gainDb), gainFrac, Color(0xFFFFEA00)) { gainFrac = it }
                    }
                    FilterChip(selected = compOn, onClick = { compOn = !compOn; SpatialBackgroundState.compOnPersist = compOn; spatialPcm.compEnabled = compOn }, label = { Text(if (compOn) "Compressor: ON" else "Compressor: OFF", fontWeight = FontWeight.Bold) })
                    StudioRotaryKnob("Balance", String.format("%.2f", balVal), balFrac, Color(0xFF00E5FF), 86) { balFrac = it }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(onClick = { attackFrac = 0.02f; releaseFrac = 0.03f; ratioFrac = 0.41f; freqFrac = 1.0f; threshFrac = 0.17f; gainFrac = 1.0f; balFrac = 0.5f }) { Text("Reset", fontSize = 11.sp) }
                    }
                }
            }
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1117)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StudioRotaryKnob("Damp", String.format("%.2f", dampFrac), dampFrac, Color(0xFF00E5FF)) { dampFrac = it }
                        StudioRotaryKnob("Filter", String.format("%.2f", filterFrac), filterFrac, Color(0xFF7C4DFF)) { filterFrac = it }
                        StudioRotaryKnob("Fade", String.format("%.2f", fadeFrac), fadeFrac, Color(0xFF00E676)) { fadeFrac = it }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        StudioRotaryKnob("Pre-Delay", String.format("%.2f", preDelayFrac), preDelayFrac, Color(0xFFFF9100)) { preDelayFrac = it }
                        StudioRotaryKnob("Pre-Delay Mix", String.format("%.2f", preMixFrac), preMixFrac, Color(0xFFFFEA00)) { preMixFrac = it }
                        StudioRotaryKnob("Size", String.format("%.2f", sizeFrac), sizeFrac, Color(0xFF00E5FF)) { sizeFrac = it }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        FilterChip(selected = revOn, onClick = { revOn = !revOn; SpatialBackgroundState.revOnPersist = revOn }, label = { Text(if (revOn) "Reverb: ON" else "Reverb: OFF") })
                            var showRevPresets by remember { mutableStateOf(false) }
                            OutlinedButton(onClick = { showRevPresets = true }) { Text("Presets (8)", fontSize = 11.sp) }
                            if (showRevPresets) AlertDialog(onDismissRequest = { showRevPresets = false }, title = { Text("Reverb Studio Presets", color = Color(0xFF00E5FF), fontSize = 14.sp) }, text = { Column { listOf("Auditorium" to floatArrayOf(0.45f,0.68f,0.62f,0.30f,0.28f,0.75f,0.40f), "Echo" to floatArrayOf(0.25f,0.82f,0.55f,0.65f,0.45f,0.58f,0.48f), "Great Hall" to floatArrayOf(0.38f,0.74f,0.72f,0.35f,0.32f,0.85f,0.44f), "Light Reverb" to floatArrayOf(0.55f,0.80f,0.35f,0.12f,0.14f,0.35f,0.22f), "Scene" to floatArrayOf(0.42f,0.70f,0.58f,0.24f,0.24f,0.64f,0.36f), "Small Room" to floatArrayOf(0.62f,0.78f,0.30f,0.08f,0.12f,0.25f,0.26f), "Stadium" to floatArrayOf(0.32f,0.65f,0.85f,0.52f,0.40f,0.96f,0.52f), "Studio" to floatArrayOf(0.50f,0.85f,0.42f,0.15f,0.18f,0.45f,0.30f)).forEach { (nm, v) -> TextButton(onClick = { revOn = true; SpatialBackgroundState.revOnPersist = true; dampFrac = v[0]; filterFrac = v[1]; fadeFrac = v[2]; preDelayFrac = v[3]; preMixFrac = v[4]; sizeFrac = v[5]; mixFrac = v[6]; showRevPresets = false }) { Text(nm, color = Color.White, fontSize = 12.sp) } } } }, confirmButton = { TextButton(onClick = { showRevPresets = false }) { Text("Close") } })
                        OutlinedButton(onClick = { dampFrac = 0f; filterFrac = 0f; fadeFrac = 0f; preDelayFrac = 0f; preMixFrac = 0f; sizeFrac = 0f; mixFrac = 0f }) { Text("Reset", fontSize = 11.sp) }
                    }
                    StudioRotaryKnob("Mix", String.format("%.2f", mixFrac), mixFrac, Color(0xFF7C4DFF), 114) { mixFrac = it }
                }
            }
        }
    }
}

@Composable
fun HelpScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf(SpatialBackgroundState.UpdateInfo(false, SpatialBackgroundState.CURRENT_VERSION, "", "")) }
    var downloadPct by remember { mutableIntStateOf(-1) }
    var statusBanner by remember { mutableStateOf("Installed Version: v${SpatialBackgroundState.CURRENT_VERSION} (Latest)") }

    LaunchedEffect(Unit) {
        val res = SpatialBackgroundState.checkGitHubUpdate()
        updateInfo = res
        if (res.hasUpdate) statusBanner = "New Release v${res.latestVersion} Available!"
    }

    val sections = listOf(
        "Developer & Edition Info" to
            "• Architect & Lead Developer: Mr. Shiv Kumar Verma\n• Made For: All Music Lovers, Audiophiles & Mobile/PC Gamers\n• App Version: Shiv's Studio Mix v${SpatialBackgroundState.CURRENT_VERSION}\n• PC / Computer Edition: Available in your GitHub Repository",
        "Developer Log (Changelog)" to
            "• v6.0 (Final Master): Real-Time 4-Stem AI Vocal/Drums/Bass/Melody Separator, Android <-> PC Sync, Full Horizontal Studio Sliders with Haptic Keyboard Entry, Zero-Distortion Anti-Aliased Vinyl/Nightmare & USB DAC Flush Engine, Mid Slowed/Fast, Mornye FLAC/ID3 Lyrics Reader, & Persistent Compressor/Reverb.\n• v5.5: 11.0ch Background Game & Music Virtualizer with Immersion Intensity Slider, Direct In-App OTA APK Downloader/Installer, Poweramp-Style Rotary Compressor & 7-Knob Schroeder Reverb, Real-Time Internal Track 360° Waveform Modulation, 64-Bit IEEE-754 TPDF Pipeline, Sigma-Delta DSD Remastering, Long-Press Volume Track Skip, Custom Volume Steps (7–105), & Official Dolby Atmos Sender/Receiver.\n• v5.0: Dual/Hybrid FFmpeg + Dolby HRTF 3D Engine, Hardware-Locked USB DAC DSD64 (KZ M2), Adaptive Album Art, Lyrics & Live FFT Spectrum.\n• v1.0–v4.0: 64-bit SoXR Mastering Engine, 16-Virtual-Speaker 360° Array, 1.0–7.2 Channel Matrix, & 10-Band Studio EQ.",
        "v6.0 Final Master Architecture" to
            "• v6.0 Studio AI: Real-Time 4-Stem AI Vocal & Instrument Separator (Vocals / Drums / Bass / Melody) on Android & PC.\n• v6.5 Cloud Sync: Instant Cross-Device EQ, Rotary Rack & Playlist Sync between Android & PC Edition.",
        "3 Spatial DSP Mastering Engines (Settings ⚙)" to
            "• 1. Exact Termux FFmpeg Engine: Verbatim make8d / maketv 64-bit SoXR graph with Meier crossfeed (bs2b) and Linkwitz-Riley sub-bass crossover.\n• 2. Dolby Atmos / HRTF 3D Matrix: Mid/Side phase elevation + Haas 9ms precedence + cmoy HRTF + 6-tap hall reflections.\n• 3. Hybrid Engine: Merges Termux Meier HRTF + Dolby Mid/Side Matrix + Golden-Ratio 8-tap prime reflections + 38Hz Sub & 18.5kHz Air contour.",
        "Hardware Controls, Pass-Through & 11.0ch Virtualizer" to
            "• Long-press Volume Up = Next Track | Long-press Volume Down = Previous Track | Custom Volume Steps: 7 to 105.\n• Official Dolby Atmos Sender & Receiver supports direct E-AC-3 JOC / AC-3 / TrueHD / FLAC bitstream sharing and untouched USB DAC pass-through.\n• 11.0ch Background Virtualizer auto-detects spatial games (BGMI, CODM, Genshin) or enhances any game & music app."
    )
    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        Text("Shiv's Studio Mix v${SpatialBackgroundState.CURRENT_VERSION} — Official Hub", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color(0xFF00E5FF))
        Spacer(Modifier.height(6.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B29)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(statusBanner, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (updateInfo.hasUpdate) Color(0xFF00E676) else Color(0xFF00E5FF))
                if (updateInfo.hasUpdate) {
                    if (updateInfo.releaseNotes.isNotBlank()) {
                        Text(updateInfo.releaseNotes, fontSize = 11.sp, color = Color(0xFFB0BEC5), modifier = Modifier.padding(top = 4.dp))
                    }
                    if (downloadPct in 0..100) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { downloadPct / 100f }, modifier = Modifier.fillMaxWidth())
                        Text("Downloading v${updateInfo.latestVersion}: $downloadPct%", fontSize = 10.sp, color = Color(0xFF00E676))
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        scope.launch {
                            downloadPct = 0
                            statusBanner = SpatialBackgroundState.downloadAndInstallApk(context, updateInfo.apkDownloadUrl) { pct -> downloadPct = pct }
                        }
                    }) { Text("Download & Install v${updateInfo.latestVersion}", fontSize = 11.sp) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        var auditState by remember { mutableStateOf(AutoCoderSelfHeal.runDeepAudit()) }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1D26)), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) { Column(Modifier.padding(12.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Offline Self-Healing Auto-Coder", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF00E676)); OutlinedButton(onClick = { auditState = AutoCoderSelfHeal.runDeepAudit() }) { Text("Deep Audit", fontSize = 10.sp) } }; Text(auditState.summary, fontSize = 11.sp, color = Color(0xFFE0E0E0)) } }
        sections.forEach { (title, body) ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151A24)), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF), fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(body, fontSize = 12.sp, color = Color(0xFFE0E0E0), lineHeight = 17.sp)
                }
            }
        }
    }
}
