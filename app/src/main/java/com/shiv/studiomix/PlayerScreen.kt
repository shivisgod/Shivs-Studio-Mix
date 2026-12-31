package com.shiv.studiomix

import android.content.Intent
import android.media.audiofx.Visualizer
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class RepeatScope(val label: String) {
    OFF("Repeat: Off"), ALL_CATEGORIES("Repeat: All Library"), CURRENT_LIST("Repeat: This Playlist"), SINGLE_SONG("Repeat: Single Song")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DacPlayerScreen(
    player: ExoPlayer, spatialPcm: Live360SpatialAudioProcessor, activeSong: SongItem?, allSongs: List<SongItem>, activeQueue: List<SongItem>, activeListName: String,
    playlists: List<UserPlaylist>, repeatScope: RepeatScope, shuffleEnabled: Boolean, bitPerfectEnabled: Boolean,
    dsdOption: DsdOption, eqSummary: String, onPlayQueue: (List<SongItem>, Int, String) -> Unit,
    onPrevSong: () -> Unit, onNextSong: () -> Unit, onCycleRepeat: () -> Unit, onToggleShuffle: () -> Unit,
    onBitPerfectChange: (Boolean) -> Unit, onDsdOptionChange: (DsdOption) -> Unit, onSavePlaylists: (List<UserPlaylist>) -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurMs by remember { mutableLongStateOf(1L) }
    var selectedRateHz by remember { mutableIntStateOf(0) }
    var selectedBitFormat by remember { mutableStateOf("Auto") }
    var dsdMode by remember { mutableStateOf("Auto") }
    var dsdAllow48 by remember { mutableStateOf(SpatialBackgroundState.dsdAllow48) }
    var targetDsd by remember { mutableStateOf(DsdOption.DSD64) }
    var allow48xDsd by remember { mutableStateOf(true) }
    var baseRateSync by remember { mutableStateOf(true) }
    var pipeline64 by remember { mutableStateOf("Auto") }
    var passthroughMode by remember { mutableStateOf("Auto") }
    var routeTarget by remember { mutableStateOf("Auto") }
    var pauseOnDacUnplug by remember { mutableStateOf(MainActivity.pauseOnDacRemove) }
    var songSpeed by remember { mutableFloatStateOf(1.00f) }
    var surround360Hz by remember { mutableFloatStateOf(0.000f) }
    var linkPitchToSpeed by remember { mutableStateOf(false) }
    var nightmareMode by remember { mutableStateOf(false) }
    var volumeSteps by remember { mutableIntStateOf(SpatialBackgroundState.volumeSteps) }
    var fftBars by remember { mutableStateOf(List(28) { 0.12f }) }
    var orbitPhaseDeg by remember { mutableFloatStateOf(0f) }
    var badgeSpec by remember { mutableStateOf("24-bit / 48kHz (PCM)") }
    var dacCaps by remember { mutableStateOf(DacHardware.inspect(context)) }
    var searchQuery by remember { mutableStateOf("") }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showDacSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var visualizerMode by remember { mutableStateOf(false) }
    val coverBitmap = remember(activeSong?.path) { activeSong?.path?.let { AudioEngine.extractAlbumArt(it) } }
    val lyricsText = remember(activeSong?.path) { activeSong?.path?.let { AudioEngine.extractLyrics(it) } ?: "No song selected." }
    val atmosBadge = remember(activeSong?.path) { activeSong?.path?.let { DacHardware.detectAtmosFormat(it) } ?: "PCM" }

    LaunchedEffect(activeSong?.path) {
        val t = activeSong?.title ?: ""
        surround360Hz = if (t.contains("_8D_", true) || t.contains("360", true) || t.contains("Atmos", true)) 0.085f else 0.000f
        surround360Hz = if (t.contains("_8D_", true) || t.contains("360", true) || t.contains("Atmos", true) || t.contains("Hybrid3D", true)) 0.085f else 0.000f
        songSpeed = when { t.contains("SUPER SLOWED", true) -> 0.80f; t.contains("SLOWED", true) -> 0.88f; t.contains("NIGHTCORE", true) || t.contains("SPED UP", true) -> 1.18f; else -> 1.00f }
    }
    LaunchedEffect(songSpeed, linkPitchToSpeed, nightmareMode, player) {
        val pitch = when { nightmareMode -> (songSpeed * 0.76f).coerceIn(0.45f, 1.8f); linkPitchToSpeed -> songSpeed; else -> 1.0f }
        spatialPcm.playbackSpeed = songSpeed; spatialPcm.stemVocalsGain = SpatialBackgroundState.stemVocals; spatialPcm.stemDrumsGain = SpatialBackgroundState.stemDrums; spatialPcm.stemBassGain = SpatialBackgroundState.stemBass; spatialPcm.stemMelodyGain = SpatialBackgroundState.stemMelody; player.playbackParameters = PlaybackParameters(songSpeed, pitch)
    }
    LaunchedEffect(pipeline64, dsdMode, dacCaps) {
        spatialPcm.pipeline64Mode = pipeline64; spatialPcm.dsdRemasterMode = dsdMode
        spatialPcm.activeDsdTier = if (dacCaps.isUsbDacConnected) dacCaps.maxSupportedDsdTier else 0
    }
    DisposableEffect(player.audioSessionId, visualizerMode) {
        var viz: Visualizer? = null
        if (visualizerMode && player.audioSessionId > 0) {
            try {
                viz = Visualizer(player.audioSessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1]
                    setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, wf: ByteArray?, sr: Int) {}
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, sr: Int) {
                            if (fft != null && fft.size >= 60) {
                                fftBars = List(28) { i -> val idx = (i * 2 + 2).coerceAtMost(fft.size - 2); (0.10f + (hypot(fft[idx].toDouble(), fft[idx + 1].toDouble()).toFloat() / 95f)).coerceIn(0.10f, 1.0f) }
                            }
                        }
                    }, Visualizer.getMaxCaptureRate() / 2, false, true)
                    enabled = true
                }
            } catch (_: Exception) {}
        }
        onDispose { try { viz?.enabled = false; viz?.release() } catch (_: Exception) {} }
    }
    LaunchedEffect(player, songSpeed, surround360Hz) {
        while (true) {
            isPlaying = player.isPlaying; currentPosMs = player.currentPosition.coerceAtLeast(0L); totalDurMs = player.duration.coerceAtLeast(1L)
            if (player.isPlaying && surround360Hz > 0.001f) {
                orbitPhaseDeg = (orbitPhaseDeg + (360f * surround360Hz * 0.03f * songSpeed)) % 360f
                val rad = Math.toRadians(orbitPhaseDeg.toDouble())
                player.volume = (0.84f + 0.16f * cos(rad).toFloat()).coerceIn(0.45f, 1.0f)
            } else player.volume = 1.0f
            delay(30L)
        }
    }
    LaunchedEffect(bitPerfectEnabled, selectedRateHz, selectedBitFormat, dsdMode, targetDsd, allow48xDsd, baseRateSync, activeSong) {
        dacCaps = DacHardware.inspect(context)
        if (selectedRateHz !in dacCaps.supportedRatesHz) selectedRateHz = 0
        if (selectedBitFormat !in dacCaps.supportedBitModes) selectedBitFormat = "Auto"
        if (!dacCaps.isUsbDacConnected) { dsdMode = "Disable"; targetDsd = DsdOption.OFF }
        else if (targetDsd.tierRank > dacCaps.maxSupportedDsdTier) targetDsd = DsdOption.values().firstOrNull { it.tierRank == dacCaps.maxSupportedDsdTier && it.family == "44.1x" } ?: DsdOption.DSD64
        badgeSpec = DacHardware.applyRouting(context, dacCaps, bitPerfectEnabled, selectedRateHz, selectedBitFormat, dsdMode, targetDsd, allow48xDsd, baseRateSync, activeSong?.sampleRate ?: 44100)
        onDsdOptionChange(if (!dacCaps.isUsbDacConnected || dsdMode == "Disable") DsdOption.OFF else if (dsdMode == "Auto") dacCaps.maxAutoDsd else targetDsd)
    }
    fun fmtTime(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0L); return String.format("%d:%02d", s / 60, s % 60) }
    val currentIdx = (activeQueue.indexOfFirst { it.id == activeSong?.id } + 1).coerceAtLeast(1)
    val filteredQueue = remember(activeQueue, searchQuery) { if (searchQuery.isBlank()) activeQueue else activeQueue.filter { it.title.contains(searchQuery, true) || it.artist.contains(searchQuery, true) } }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, placeholder = { Text("Search songs...", fontSize = 11.sp) }, leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp))
            FilledTonalButton(onClick = { showPlaylistSheet = true }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 10.dp)) { Icon(Icons.Default.QueueMusic, null, modifier = Modifier.size(18.dp), tint = Color(0xFF00E5FF)); Spacer(Modifier.width(4.dp)); Text("Playlists", fontSize = 11.sp) }
            FilledTonalButton(onClick = { dacCaps = DacHardware.inspect(context); showDacSheet = true }, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 10.dp)) { Icon(Icons.Default.Tune, null, modifier = Modifier.size(18.dp), tint = Color(0xFF00E676)); Spacer(Modifier.width(4.dp)); Text("Customize", fontSize = 11.sp) }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(225.dp).clip(RoundedCornerShape(20.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1A2336), Color(0xFF0E131D)))), contentAlignment = Alignment.Center) {
            if (!visualizerMode) {
                if (coverBitmap != null) {
                    Image(coverBitmap.asImageBitmap(), "Ambient", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().alpha(0.22f))
                    Image(coverBitmap.asImageBitmap(), "Adaptive Cover", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(14.dp)))
                } else Icon(Icons.Default.Album, null, tint = Color(0xFF00E5FF).copy(alpha = 0.5f), modifier = Modifier.size(88.dp))
            } else {
                Canvas(Modifier.fillMaxSize().padding(14.dp)) {
                    val bars = fftBars.size; val barW = size.width / (bars * 1.45f); val t = Math.toRadians(orbitPhaseDeg.toDouble())
                    for (i in 0 until bars) {
                        val energy = maxOf(fftBars[i], if (isPlaying) (0.18f + 0.55f * abs(sin(t * (1.2 + (i % 5) * 0.35) + i * 0.42)).toFloat()) else 0.12f)
                        val h = size.height * energy * 0.78f; val x = i * (barW * 1.45f) + barW * 0.25f
                        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF00E5FF), Color(0xFF7C4DFF))), Offset(x, (size.height - h) / 2f), Size(barW, h), CornerRadius(6f, 6f))
                    }
                    val c = Offset(size.width / 2f, size.height / 2f); val r = size.minDimension / 2.6f
                    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.35f), r, c, style = Stroke(3f))
                    drawCircle(Color(0xFF00E676), 10f, Offset(c.x + (r * cos(t)).toFloat(), c.y + (r * sin(t)).toFloat()))
                }
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = { visualizerMode = !visualizerMode }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Icon(if (visualizerMode) Icons.Default.Image else Icons.Default.Equalizer, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(if (visualizerMode) "Cover Art" else "Visuals", fontSize = 10.sp) }
                FilledTonalButton(onClick = { showLyricsSheet = true }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), modifier = Modifier.height(30.dp)) { Icon(Icons.Default.Lyrics, null, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text("Lyrics", fontSize = 10.sp) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(activeSong?.title ?: "No Song Selected", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, color = Color.White)
        Text(if (activeSong != null) "${activeSong.artist} • $atmosBadge • ${activeSong.sampleRate / 1000.0} kHz" else "Tap any song below", fontSize = 11.sp, color = Color(0xFFB0BEC5))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121B29)), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Column(Modifier.padding(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${dacCaps.deviceName} [$routeTarget]", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E676))
                    if (dacCaps.isUsbDacConnected && !dacCaps.hasUsbPermission) TextButton(onClick = { DacHardware.requestUsbPermission(context); dacCaps = DacHardware.inspect(context) }, contentPadding = PaddingValues(0.dp)) { Text("Grant USB Permission", fontSize = 10.sp, color = Color(0xFFFFAB00)) }
                    else Text("$currentIdx / ${activeQueue.size.coerceAtLeast(1)} • $activeListName", fontSize = 10.sp, color = Color(0xFF00E5FF))
                }
                Text("Signal: $badgeSpec • Pass-Through: $passthroughMode • EQ: $eqSummary", fontSize = 10.sp, color = Color(0xFFB0BEC5), maxLines = 1)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Hz:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF))
                    DacHardware.ALL_RATES.filter { it.first in dacCaps.supportedRatesHz }.forEach { (hz, lbl) -> FilterChip(selected = selectedRateHz == hz, onClick = { selectedRateHz = hz }, label = { Text(if (hz == 0) "Auto" else "${lbl}k", fontSize = 9.sp) }, modifier = Modifier.height(26.dp)) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Bit:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E676))
                    DacHardware.ALL_BITS.filter { it in dacCaps.supportedBitModes }.forEach { fmt -> FilterChip(selected = selectedBitFormat == fmt, onClick = { selectedBitFormat = fmt }, label = { Text(fmt, fontSize = 9.sp) }, modifier = Modifier.height(26.dp)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Speed: ${String.format("%.2fx", songSpeed)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                FilterChip(selected = linkPitchToSpeed, onClick = { linkPitchToSpeed = !linkPitchToSpeed; if (linkPitchToSpeed) nightmareMode = false }, label = { Text("Vinyl Pitch", fontSize = 9.sp) }, modifier = Modifier.height(24.dp))
                FilterChip(selected = nightmareMode, onClick = { nightmareMode = !nightmareMode; if (nightmareMode) linkPitchToSpeed = false }, label = { Text("Nightmare", fontSize = 9.sp) }, modifier = Modifier.height(24.dp))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(0.76f to "Super Slowed", 0.86f to "Slowed", 0.93f to "Mid Slowed", 1.00f to "Normal 1.0x", 1.09f to "Mid Fast", 1.18f to "Fast", 1.32f to "Super Fast").forEach { (sp, lbl) -> FilterChip(selected = abs(songSpeed - sp) < 0.02f, onClick = { songSpeed = sp }, label = { Text(lbl, fontSize = 9.sp) }, modifier = Modifier.height(26.dp)) }
        }
        Slider(value = songSpeed, onValueChange = { songSpeed = it }, valueRange = 0.50f..2.00f, modifier = Modifier.fillMaxWidth().height(26.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleShuffle) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (shuffleEnabled) Color(0xFF00E5FF) else Color.Gray) }
            IconButton(onClick = onPrevSong, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF1A2232))) { Icon(Icons.Default.FastRewind, "Prev", tint = Color.White) }
            IconButton(onClick = { if (player.isPlaying) { player.pause(); isPlaying = false } else { player.play(); isPlaying = true } }, modifier = Modifier.size(62.dp).clip(CircleShape).background(Color(0xFF00E5FF))) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play", tint = Color.Black, modifier = Modifier.size(34.dp)) }
            IconButton(onClick = onNextSong, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF1A2232))) { Icon(Icons.Default.FastForward, "Next", tint = Color.White) }
            IconButton(onClick = onCycleRepeat) { Icon(if (repeatScope == RepeatScope.SINGLE_SONG) Icons.Default.RepeatOne else Icons.Default.Repeat, "Repeat", tint = if (repeatScope != RepeatScope.OFF) Color(0xFF00E5FF) else Color.Gray) }
        }
        Slider(value = currentPosMs.toFloat(), onValueChange = { player.seekTo(it.toLong()); currentPosMs = it.toLong() }, valueRange = 0f..totalDurMs.toFloat(), modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(fmtTime(currentPosMs), fontSize = 11.sp, color = Color.Gray); Text(repeatScope.label, fontSize = 10.sp, color = Color(0xFF00E5FF), modifier = Modifier.clickable { onCycleRepeat() }); Text(fmtTime(totalDurMs), fontSize = 11.sp, color = Color.Gray) }
        Spacer(Modifier.height(8.dp))
        Text("Songs — $activeListName (${filteredQueue.size})", fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF), fontSize = 13.sp)
        filteredQueue.forEach { song ->
            val isCur = song.id == activeSong?.id
            Card(colors = CardDefaults.cardColors(containerColor = if (isCur) Color(0xFF1E2B3E) else Color(0xFF151A24)), modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable { onPlayQueue(activeQueue, activeQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0), activeListName) }) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (isCur) Icons.Default.GraphicEq else Icons.Default.MusicNote, null, tint = if (isCur) Color(0xFF00E5FF) else Color.Gray, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) { Text(song.title, fontSize = 12.sp, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal, color = if (isCur) Color(0xFF00E5FF) else Color.White, maxLines = 1); Text("${song.format} • ${song.sampleRate} Hz • ${song.bitDepth}", fontSize = 10.sp, color = Color.Gray) }
                }
            }
        }
    }

        if (showLyricsSheet) {
            val rx = remember { Regex("^\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?\\](.*)$") }
            val timed = remember(lyricsText) {
                lyricsText.lines().mapNotNull { ln ->
                    val m = rx.find(ln.trim()) ?: return@mapNotNull null
                    val mm = m.groupValues[1].toLongOrNull() ?: 0L
                    val ss = m.groupValues[2].toLongOrNull() ?: 0L
                    val ms = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                    (mm * 60000L + ss * 1000L + ms) to m.groupValues[4].trim()
                }
            }
            var pos by remember { mutableLongStateOf(player.currentPosition) }
            LaunchedEffect(showLyricsSheet) { while (showLyricsSheet) { pos = player.currentPosition; kotlinx.coroutines.delay(180L) } }
            val cur = remember(pos, timed) { timed.indexOfLast { it.first <= pos + 250L } }
            val sc = rememberScrollState()
            LaunchedEffect(cur) { if (cur > 1) sc.animateScrollTo((cur * 48).coerceAtLeast(0)) }
            AlertDialog(
                containerColor = Color(0xFF1A1D24),
                onDismissRequest = { showLyricsSheet = false },
                title = { Text("Lyrics • ${activeSong?.title ?: ""}", color = Color(0xFFA8C7FA), fontSize = 15.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(sc), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (timed.isNotEmpty()) {
                            timed.forEachIndexed { idx, (ts, txt) ->
                                val hit = idx == cur
                                Text(txt.ifEmpty { "♪" }, fontSize = if (hit) 17.sp else 13.sp, fontWeight = if (hit) FontWeight.ExtraBold else FontWeight.Medium, color = if (hit) Color.White else Color(0xFF7A808D), textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 23.sp, modifier = Modifier.fillMaxWidth().clickable { player.seekTo(ts) }.padding(vertical = 5.dp))
                            }
                        } else {
                            Text(lyricsText, fontSize = 14.sp, color = Color(0xFFE3E7EF), textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 22.sp)
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showLyricsSheet = false }) { Text("Close", color = Color(0xFFA8C7FA)) } }
            )
        }
    if (showPlaylistSheet) {
        var newPlName by remember { mutableStateOf("") }; var selectedPlId by remember { mutableStateOf(playlists.firstOrNull()?.id ?: "") }; var pickMode by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { showPlaylistSheet = false }, title = { Text("Playlists & Song Order", color = Color(0xFF00E5FF), fontSize = 15.sp) }, text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = newPlName, onValueChange = { newPlName = it }, placeholder = { Text("New playlist...", fontSize = 11.sp) }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = { if (newPlName.isNotBlank()) { val c = UserPlaylist("pl_${System.currentTimeMillis()}", newPlName.trim(), emptyList()); onSavePlaylists(playlists + c); selectedPlId = c.id; newPlName = "" } }) { Text("Add", fontSize = 11.sp) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    FilterChip(selected = selectedPlId == "", onClick = { selectedPlId = ""; onPlayQueue(allSongs, 0, "All Library"); showPlaylistSheet = false }, label = { Text("All Songs (${allSongs.size})", fontSize = 11.sp) })
                    playlists.forEach { pl -> FilterChip(selected = selectedPlId == pl.id, onClick = { selectedPlId = pl.id }, label = { Text("${pl.name} (${pl.songPaths.size})", fontSize = 11.sp) }) }
                }
                val activePl = playlists.firstOrNull { it.id == selectedPlId }
                if (activePl != null) {
                    val plSongs = activePl.songPaths.mapNotNull { p -> allSongs.firstOrNull { it.path == p } }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Button(enabled = plSongs.isNotEmpty(), onClick = { onPlayQueue(plSongs, 0, activePl.name); showPlaylistSheet = false }) { Text("Play Order", fontSize = 11.sp) }
                        OutlinedButton(onClick = { pickMode = !pickMode }) { Text(if (pickMode) "Back to Order" else "+ Select Songs", fontSize = 11.sp) }
                        TextButton(onClick = { onSavePlaylists(playlists.filterNot { it.id == activePl.id }); selectedPlId = "" }) { Text("Del", color = Color(0xFFFF5252), fontSize = 11.sp) }
                    }
                    if (pickMode) allSongs.forEach { s -> val inPl = s.path in activePl.songPaths; Row(Modifier.fillMaxWidth().clickable { val upd = if (inPl) activePl.songPaths - s.path else activePl.songPaths + s.path; onSavePlaylists(playlists.map { if (it.id == activePl.id) it.copy(songPaths = upd) else it }) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = inPl, onCheckedChange = null); Text(s.title, fontSize = 11.sp, maxLines = 1) } }
                    else plSongs.forEachIndexed { idx, s -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${idx + 1}. ${s.title}", modifier = Modifier.weight(1f), fontSize = 11.sp, maxLines = 1); IconButton(enabled = idx > 0, onClick = { val m = activePl.songPaths.toMutableList(); val t = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = t; onSavePlaylists(playlists.map { if (it.id == activePl.id) it.copy(songPaths = m) else it }) }) { Icon(Icons.Default.KeyboardArrowUp, "Up") }; IconButton(enabled = idx < plSongs.lastIndex, onClick = { val m = activePl.songPaths.toMutableList(); val t = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = t; onSavePlaylists(playlists.map { if (it.id == activePl.id) it.copy(songPaths = m) else it }) }) { Icon(Icons.Default.KeyboardArrowDown, "Down") } } }
                }
            }
        }, confirmButton = { TextButton(onClick = { showPlaylistSheet = false }) { Text("Close") } })
    }

    if (showDacSheet) {
        AlertDialog(onDismissRequest = { showDacSheet = false }, title = { Text("Customize Output & Dolby Pass-Through", color = Color(0xFF00E5FF), fontSize = 14.sp) }, text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (dacCaps.isUsbDacConnected) Button(onClick = { DacHardware.requestUsbPermission(context); dacCaps = DacHardware.inspect(context) }, modifier = Modifier.fillMaxWidth()) { Text(if (dacCaps.hasUsbPermission) "USB DAC Permission: GRANTED ✓" else "Request USB DAC Permission", fontSize = 11.sp) }
                Text("Dolby Atmos / Bitstream Pass-Through", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("Off", "Auto", "USB / HDMI Raw").forEach { m -> FilterChip(selected = passthroughMode == m, onClick = { passthroughMode = m }, label = { Text(m, fontSize = 10.sp) }) } }
                Text("Output Route & Wireless TV / Soundbar", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Auto", "Android", "USB Port", "Bluetooth (3D Binaural)", "Wi-Fi Cast (TV / Soundbar)").forEach { r -> FilterChip(selected = routeTarget == r, onClick = { routeTarget = r; if (r == "Bluetooth (3D Binaural)") try { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } catch (_: Exception) {}; if (r == "Wi-Fi Cast (TV / Soundbar)") try { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) } catch (_: Exception) {} }, label = { Text(r, fontSize = 10.sp) }) }
                }
                Text("Allowed Sample Rates & DSD", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                    DacHardware.ALL_RATES.forEach { (hz, lbl) -> FilterChip(selected = selectedRateHz == hz, enabled = hz in dacCaps.supportedRatesHz, onClick = { selectedRateHz = hz }, label = { Text(lbl, fontSize = 10.sp) }) }
                        DsdOption.values().filter { it.tierRank > 0 && (dsdAllow48 || it.family == "44.1x") }.forEach { opt -> val isSel = targetDsd == opt && dsdMode == "Enable"; FilterChip(selected = isSel, enabled = dacCaps.isUsbDacConnected && opt.tierRank <= dacCaps.maxSupportedDsdTier, onClick = { if (isSel) { dsdMode = "Disable"; targetDsd = DsdOption.OFF } else { dsdMode = "Enable"; targetDsd = opt } }, label = { Text(opt.label, fontSize = 10.sp) }) }
                }
                    Text("DSD Remastering", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("Auto", "Enable", "Disable").forEach { m -> FilterChip(selected = dsdMode == m, onClick = { dsdMode = m; if (m == "Disable") targetDsd = DsdOption.OFF }, label = { Text(m, fontSize = 10.sp) }) } }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Allow 48 kHz-based DSD (x48)", fontSize = 11.sp); Switch(checked = dsdAllow48, onCheckedChange = { dsdAllow48 = it; SpatialBackgroundState.dsdAllow48 = it; if (!it && targetDsd.family == "48x") { targetDsd = DsdOption.values().firstOrNull { d -> d.tierRank == targetDsd.tierRank && d.family == "44.1x" } ?: DsdOption.OFF } }) }
                Text("Sample Format", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00E5FF))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { DacHardware.ALL_BITS.forEach { fmt -> FilterChip(selected = selectedBitFormat == fmt, enabled = fmt in dacCaps.supportedBitModes, onClick = { selectedBitFormat = fmt }, label = { Text(fmt, fontSize = 10.sp) }) } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Bit-Perfect Mode (Shared w/ YouTube)", fontSize = 11.sp); Switch(checked = bitPerfectEnabled, onCheckedChange = { on -> if (on) DacHardware.requestUsbPermission(context); onBitPerfectChange(on) }) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("64-Bit IEEE-754 TPDF Audio Pipeline", fontSize = 11.sp); Switch(checked = pipeline64 != "Disable", onCheckedChange = { pipeline64 = if (it) "Enable" else "Disable" }) }
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Base-Rate Synchronous Scaling", fontSize = 11.sp); Switch(checked = baseRateSync, onCheckedChange = { baseRateSync = it }) }
Text("Custom Volume Steps (7 to 105): $volumeSteps steps", fontSize = 11.sp, color = Color(0xFF00E5FF))
Slider(value = volumeSteps.toFloat(), onValueChange = { volumeSteps = it.toInt(); SpatialBackgroundState.volumeSteps = volumeSteps }, valueRange = 7f..105f)
Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Pause Audio on DAC / Headset Unplug", fontSize = 11.sp); Switch(checked = pauseOnDacUnplug, onCheckedChange = { pauseOnDacUnplug = it; MainActivity.pauseOnDacRemove = it }) }
            }
        }, confirmButton = { TextButton(onClick = { showDacSheet = false }) { Text("Done") } })
    }
}
