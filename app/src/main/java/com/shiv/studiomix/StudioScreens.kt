package com.shiv.studiomix

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ConverterScreen(
    songs: List<SongItem>,
    activeMathEngine: DspMathEngine = DspMathEngine.HYBRID_MASTER,
    onRefresh: suspend () -> Unit,
    onPlaySong: (SongItem) -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedCmd by remember { mutableStateOf(StudioCommand.MAKE_8D) }
    var selectedCh by remember { mutableStateOf(ChannelLayout.CH_2_0) }
    var selectedOutFmt by remember { mutableStateOf(OutputFormat.FLAC) }
    var rotationHz by remember { mutableFloatStateOf(0.085f) }
    var explicitRateHz by remember { mutableIntStateOf(0) }
    var bitDepthMode by remember { mutableStateOf("Auto") }
    var virtual16Speakers by remember { mutableStateOf(true) }
    var deleteOriginals by remember { mutableStateOf(false) }
    var isConverting by remember { mutableStateOf(false) }
    var filterConvertedOnly by remember { mutableStateOf(false) }
    var statusText by remember(activeMathEngine) { mutableStateOf("Ready • ${activeMathEngine.label}") }
    var statusIsError by remember { mutableStateOf(false) }

    val displayedSongs = remember(songs, filterConvertedOnly) {
        if (filterConvertedOnly) songs.filter { it.isConverted } else songs
    }
    val isTvMode = selectedCmd == StudioCommand.MAKE_TV || selectedOutFmt == OutputFormat.MP4_TV

    Column(Modifier.fillMaxSize().padding(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF151A24)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    var cmdMenu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1.4f)) {
                        OutlinedButton(onClick = { cmdMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(selectedCmd.label, fontSize = 11.sp, maxLines = 1)
                        }
                        DropdownMenu(expanded = cmdMenu, onDismissRequest = { cmdMenu = false }) {
                            StudioCommand.values().forEach { c ->
                                DropdownMenuItem(text = { Text(c.label) }, onClick = { selectedCmd = c; cmdMenu = false })
                            }
                        }
                    }
                    var fmtMenu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { fmtMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Out: ${selectedOutFmt.ext.uppercase()}", fontSize = 11.sp)
                        }
                        DropdownMenu(expanded = fmtMenu, onDismissRequest = { fmtMenu = false }) {
                            OutputFormat.values().forEach { f ->
                                DropdownMenuItem(text = { Text(f.label) }, onClick = { selectedOutFmt = f; fmtMenu = false })
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                var chMenu by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { chMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Channels: ${selectedCh.label}", fontSize = 12.sp)
                }
                DropdownMenu(expanded = chMenu, onDismissRequest = { chMenu = false }) {
                    ChannelLayout.values().forEach { ch ->
                        DropdownMenuItem(text = { Text(ch.label) }, onClick = { selectedCh = ch; chMenu = false })
                    }
                }
                val rateChoices = listOf(0 to "Native Master Hz (Exact Termux Math)", 44100 to "44.1 kHz", 48000 to "48 kHz", 88200 to "88.2 kHz", 96000 to "96 kHz", 176400 to "176.4 kHz", 192000 to "192 kHz", 352800 to "352.8 kHz", 384000 to "384 kHz", 705600 to "705.6 kHz", 768000 to "768 kHz")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    var srMenu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(1.5f)) {
                        OutlinedButton(onClick = { srMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(rateChoices.first { it.first == explicitRateHz }.second, fontSize = 11.sp, maxLines = 1)
                        }
                        DropdownMenu(expanded = srMenu, onDismissRequest = { srMenu = false }) {
                            rateChoices.forEach { (hz, lbl) -> DropdownMenuItem(text = { Text(lbl) }, onClick = { explicitRateHz = hz; srMenu = false }) }
                        }
                    }
                    var bitMenu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(0.9f)) {
                        OutlinedButton(onClick = { bitMenu = true }, modifier = Modifier.fillMaxWidth()) { Text("Bit: $bitDepthMode", fontSize = 11.sp) }
                        DropdownMenu(expanded = bitMenu, onDismissRequest = { bitMenu = false }) {
                            listOf("Auto", "16", "24", "32", "Float32").forEach { b -> DropdownMenuItem(text = { Text("$b-bit") }, onClick = { bitDepthMode = b; bitMenu = false }) }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isTvMode) "16-Virtual-Speakers (Off in 5.1 TV MP4)" else "16-Virtual-Speaker 360° Array (8D/Stereo)", fontSize = 11.sp, color = if (isTvMode) Color.Gray else Color(0xFF00E5FF))
                    Switch(checked = virtual16Speakers && !isTvMode, enabled = !isTvMode, onCheckedChange = { virtual16Speakers = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(if (rotationHz < 0.01f) "360° Orbit: Static Stage (0.000 Hz)" else "360° Speed: ${String.format("%.3f", rotationHz)} Hz", fontSize = 12.sp)
                    TextButton(onClick = { rotationHz = 0.085f }, contentPadding = PaddingValues(0.dp)) { Text("Normal (0.085 Hz)", color = Color(0xFF00E5FF), fontSize = 11.sp) }
                }
                Slider(value = rotationHz, onValueChange = { rotationHz = it }, valueRange = 0.00f..1.00f)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = deleteOriginals, onCheckedChange = { deleteOriginals = it }); Text("Clean old copies", fontSize = 11.sp) }
                    FilterChip(selected = filterConvertedOnly, onClick = { filterConvertedOnly = !filterConvertedOnly }, label = { Text("Shiv's Folder Only", fontSize = 11.sp) })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { selectedIds = if (selectedIds.size == displayedSongs.size) emptySet() else displayedSongs.map { it.id }.toSet() }) {
                Text(if (selectedIds.size == displayedSongs.size && displayedSongs.isNotEmpty()) "Deselect All" else "Select All (${displayedSongs.size})", fontSize = 12.sp)
            }
            IconButton(onClick = { scope.launch { onRefresh() } }) { Icon(Icons.Default.Refresh, null, tint = Color(0xFF00E5FF)) }
            Button(enabled = !isConverting && selectedIds.isNotEmpty(), onClick = {
                isConverting = true
                scope.launch(Dispatchers.IO) {
                    val queue = displayedSongs.filter { it.id in selectedIds }
                    var done = 0; var lastErr = ""
                    for (s in queue) {
                        withContext(Dispatchers.Main) { statusIsError = false; statusText = "Mastering (${done + 1}/${queue.size}): ${s.title}" }
                        val res = AudioEngine.convertSong(s, selectedCmd, selectedCh, selectedOutFmt, rotationHz, explicitRateHz, bitDepthMode, virtual16Speakers && !isTvMode, deleteOriginals, activeMathEngine)
                        if (res.ok) done++ else lastErr = res.detail
                    }
                    onRefresh()
                    withContext(Dispatchers.Main) {
                        selectedIds = emptySet(); isConverting = false
                        statusIsError = done < queue.size
                        statusText = if (done == queue.size) "Done $done/${queue.size} -> /Shiv's Conversion/" else "Done $done/${queue.size} • Error: $lastErr"
                    }
                }
            }) { Text(if (isConverting) "Working..." else "Proceed (${selectedIds.size})", fontSize = 12.sp) }
        }
        Text(statusText, color = if (statusIsError) Color(0xFFFF5252) else Color(0xFF00E5FF), fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(displayedSongs) { song ->
                val isSel = song.id in selectedIds
                Card(colors = CardDefaults.cardColors(containerColor = if (isSel) Color(0xFF222B3D) else Color(0xFF151A24)), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { selectedIds = if (isSel) selectedIds - song.id else selectedIds + song.id }) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isSel, onCheckedChange = null)
                        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            Text(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, fontSize = 13.sp, color = Color.White)
                            Text("${song.format} • ${song.sampleRate} Hz • ${song.bitDepth} • ${song.channels} Ch • ${song.sizeMb}", fontSize = 10.sp, color = Color.Gray)
                        }
                        IconButton(onClick = { onPlaySong(song) }) { Icon(Icons.Default.PlayArrow, "Play", tint = Color(0xFF00E5FF)) }
                    }
                }
            }
        }
    }
}
