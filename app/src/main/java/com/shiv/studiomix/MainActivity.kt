package com.shiv.studiomix

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    companion object { var pauseOnDacRemove: Boolean = true }
    var hardwareButtonHandler: ((Int) -> Boolean)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFA8C7FA), secondary = Color(0xFF7C4DFF), background = Color(0xFF121419), surface = Color(0xFF151A24))) {
                ShivsStudioMixApp { handler -> hardwareButtonHandler = handler }
            }
        }
    }

    private var volUpLongHandled = false
    private var volDownLongHandled = false

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            val rep = event?.repeatCount ?: 0
            if (rep == 0) volUpLongHandled = false
            if (rep >= 5 && !volUpLongHandled) {
                volUpLongHandled = true
                hardwareButtonHandler?.invoke(KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            return true
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val rep = event?.repeatCount ?: 0
            if (rep == 0) volDownLongHandled = false
            if (rep >= 5 && !volDownLongHandled) {
                volDownLongHandled = true
                hardwareButtonHandler?.invoke(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            return true
        }
        if (hardwareButtonHandler?.invoke(keyCode) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val am = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            if (!volUpLongHandled) {
                val maxV = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                val curV = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                val step = kotlin.math.ceil(maxV.toFloat() / SpatialBackgroundState.volumeSteps.coerceIn(7, 105)).toInt().coerceAtLeast(1)
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (curV + step).coerceAtMost(maxV), android.media.AudioManager.FLAG_SHOW_UI)
            }
            volUpLongHandled = false
            return true
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (!volDownLongHandled) {
                val maxV = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                val curV = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                val step = kotlin.math.ceil(maxV.toFloat() / SpatialBackgroundState.volumeSteps.coerceIn(7, 105)).toInt().coerceAtLeast(1)
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (curV - step).coerceAtLeast(0), android.media.AudioManager.FLAG_SHOW_UI)
            }
            volDownLongHandled = false
            return true
        }
        return super.onKeyUp(keyCode, event)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShivsStudioMixApp(registerHwKey: ((Int) -> Boolean) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var allSongs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var activeQueue by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var activeListName by remember { mutableStateOf("All Library") }
    var activeSong by remember { mutableStateOf<SongItem?>(null) }
    var playlists by remember { mutableStateOf(PlaylistStore.load(context)) }
    var repeatScope by remember { mutableStateOf(RepeatScope.ALL_CATEGORIES) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var bitPerfectEnabled by remember { mutableStateOf(false) }
    var activeMathEngine by remember { mutableStateOf(DspMathEngine.HYBRID_MASTER) }
    var showMainSettings by remember { mutableStateOf(false) }
    var dsdOption by remember { mutableStateOf(DsdOption.AUTO) }
    var hasAllFilesAccess by remember { mutableStateOf(Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()) }

    var eqEnabled by remember { mutableStateOf(true) }
    var eqPresetName by remember { mutableStateOf("Auto Normal (Flat)") }
    var eqBands10 by remember { mutableStateOf(StudioEqPresets.ALL[0].bandsDb) }
    var subBass by remember { mutableFloatStateOf(0f) }
    var vocalClarity by remember { mutableFloatStateOf(0f) }
    var instrumentSep by remember { mutableFloatStateOf(0f) }
    var trebleAir by remember { mutableFloatStateOf(0f) }
    var virtualSep by remember { mutableFloatStateOf(0f) }

    val spatialPcm = remember { Live360SpatialAudioProcessor() }
    val player = remember {
        val renderersFactory = object : androidx.media3.exoplayer.DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                c: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): androidx.media3.exoplayer.audio.AudioSink {
                return androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(c)
                    .setAudioProcessors(arrayOf(spatialPcm))
                    .build()
            }
        }
        ExoPlayer.Builder(context, renderersFactory).build()
    }
    val dsp = remember { StudioDspController() }

    fun playQueueAt(queue: List<SongItem>, startIndex: Int, listName: String, switchTab: Boolean = true) {
        if (queue.isEmpty()) return
        val idx = startIndex.coerceIn(0, queue.lastIndex)
        activeQueue = queue; activeListName = listName; activeSong = queue[idx]
        val items = queue.map { MediaItem.Builder().setUri(Uri.fromFile(File(it.path))).setMediaId(it.path).build() }
        player.setMediaItems(items, idx, 0L)
        player.shuffleModeEnabled = shuffleEnabled
        player.repeatMode = when (repeatScope) {
            RepeatScope.SINGLE_SONG -> Player.REPEAT_MODE_ONE
            RepeatScope.CURRENT_LIST, RepeatScope.ALL_CATEGORIES -> Player.REPEAT_MODE_ALL
            RepeatScope.OFF -> Player.REPEAT_MODE_OFF
        }
        player.prepare(); player.play()
        dsp.attach(player.audioSessionId)
        if (switchTab) selectedTab = 1
    }

    fun stepTrack(delta: Int) {
        val q = activeQueue.ifEmpty { allSongs }
        if (q.isEmpty()) return
        if (delta > 0 && player.hasNextMediaItem()) { player.seekToNextMediaItem(); return }
        if (delta < 0 && player.hasPreviousMediaItem()) { player.seekToPreviousMediaItem(); return }
        val cur = q.indexOfFirst { it.id == activeSong?.id }
        val next = if (cur == -1) 0 else (cur + delta + q.size) % q.size
        playQueueAt(q, next, activeListName, false)
    }

    val mediaSession = remember {
        StudioMediaSession(
            context,
            onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
            onNext = { stepTrack(1) },
            onPrev = { stepTrack(-1) },
            onSeekTo = { player.seekTo(it) }
        )
    }

    var clickCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(clickCount) {
        if (clickCount > 0) {
            delay(360L)
            when (clickCount) {
                1 -> if (player.isPlaying) player.pause() else player.play()
                2 -> stepTrack(1)
                else -> stepTrack(-1)
            }
            clickCount = 0
        }
    }

    SideEffect {
        registerHwKey { code ->
            when (code) {
                KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { clickCount++; true }
                KeyEvent.KEYCODE_MEDIA_NEXT -> { stepTrack(1); true }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { stepTrack(-1); true }
                else -> false
            }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val path = mediaItem?.mediaId ?: return
                activeQueue.firstOrNull { it.path == path }?.let { activeSong = it; mediaSession.showMediaNotification(it, player.isPlaying) }
                dsp.attach(player.audioSessionId)
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) dsp.attach(player.audioSessionId)
                if (state == Player.STATE_ENDED && repeatScope == RepeatScope.ALL_CATEGORIES && allSongs.isNotEmpty()) {
                    playQueueAt(allSongs, 0, "All Library", false)
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                mediaSession.updatePlaybackState(isPlaying, player.currentPosition); mediaSession.showMediaNotification(activeSong, isPlaying)
            }
        }
        val hwRx = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: android.content.Context?, intent: Intent?) {
                when (intent?.action) {
                    android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY,
                    android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                        if (MainActivity.pauseOnDacRemove && player.isPlaying) player.pause()
                    }
                    Intent.ACTION_MEDIA_BUTTON -> {
                        val ke = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                        if (ke != null && ke.action == KeyEvent.ACTION_DOWN) {
                            when (ke.keyCode) {
                                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> if (player.isPlaying) player.pause() else player.play()
                                KeyEvent.KEYCODE_MEDIA_NEXT -> stepTrack(1)
                                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> stepTrack(-1)
                            }
                        }
                    }
                }
            }
        }
        val flt = android.content.IntentFilter().apply {
            addAction(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(Intent.ACTION_MEDIA_BUTTON)
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(hwRx, flt, android.content.Context.RECEIVER_NOT_EXPORTED) else context.registerReceiver(hwRx, flt)
        player.addListener(listener)
        onDispose { try { context.unregisterReceiver(hwRx) } catch (_: Exception) {}; player.removeListener(listener); mediaSession.release(); dsp.release(); player.release() }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) hasAllFilesAccess = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager() }
        lifecycleOwner.lifecycle.addObserver(obs); onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(hasAllFilesAccess) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permLauncher.launch(arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        else permLauncher.launch(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE))
        allSongs = withContext(Dispatchers.IO) { AudioEngine.scanAllMusic() }
        if (activeQueue.isEmpty()) activeQueue = allSongs
        if (activeSong == null && allSongs.isNotEmpty()) activeSong = allSongs.first()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shiv's Studio Mix v6.0", fontWeight = FontWeight.Bold, color = Color(0xFFA8C7FA)) },
                actions = {
                    IconButton(onClick = { showMainSettings = true }) { Icon(Icons.Default.Settings, "Main Settings", tint = Color(0xFFA8C7FA)) }
                    if (!hasAllFilesAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        TextButton(onClick = { try { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))) } catch (_: Exception) {} }) { Text("Grant Storage", color = Color(0xFFFFAB00), fontSize = 11.sp) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF191C23))
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF191C23)) {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Transform, null) }, label = { Text("Studio") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Headphones, null) }, label = { Text("Player & DAC") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.GraphicEq, null) }, label = { Text("EQ") })
                NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.Info, null) }, label = { Text("Help") })
            }
        }
    ) { pad ->
        Surface(Modifier.padding(pad), color = Color(0xFF121419)) {
            when (selectedTab) {
                0 -> ConverterScreen(allSongs, activeMathEngine, { allSongs = withContext(Dispatchers.IO) { AudioEngine.scanAllMusic() } }) { s ->
                    val idx = allSongs.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
                    playQueueAt(allSongs, idx, "All Library", true)
                }
                1 -> DacPlayerScreen(
                    player, spatialPcm, activeSong, allSongs, activeQueue, activeListName, playlists, repeatScope, shuffleEnabled, bitPerfectEnabled, dsdOption,
                    if (eqEnabled) eqPresetName else "Bypassed",
                    onPlayQueue = { q, idx, name -> playQueueAt(q, idx, name, false) },
                    onPrevSong = { stepTrack(-1) },
                    onNextSong = { stepTrack(1) },
                    onCycleRepeat = {
                        repeatScope = RepeatScope.values()[(repeatScope.ordinal + 1) % RepeatScope.values().size]
                        player.repeatMode = when (repeatScope) { RepeatScope.SINGLE_SONG -> Player.REPEAT_MODE_ONE; RepeatScope.OFF -> Player.REPEAT_MODE_OFF; else -> Player.REPEAT_MODE_ALL }
                    },
                    onToggleShuffle = { shuffleEnabled = !shuffleEnabled; player.shuffleModeEnabled = shuffleEnabled },
                    onBitPerfectChange = { bitPerfectEnabled = it },
                    onDsdOptionChange = { dsdOption = it },
                    onSavePlaylists = { playlists = it; PlaylistStore.save(context, it) }
                )
                2 -> EqualizerScreen(dsp, spatialPcm, eqEnabled, { eqEnabled = it }, eqPresetName, { eqPresetName = it }, eqBands10, { eqBands10 = it }, subBass, { subBass = it }, vocalClarity, { vocalClarity = it }, instrumentSep, { instrumentSep = it }, trebleAir, { trebleAir = it }, virtualSep, { virtualSep = it })
                3 -> HelpScreen()
            }
            if (showMainSettings) {
                AlertDialog(
                    onDismissRequest = { showMainSettings = false },
                    title = { Text("Main Studio Settings", color = Color(0xFFA8C7FA), fontWeight = FontWeight.Bold) },
                    text = {
                        androidx.compose.foundation.layout.Column {
                            Text("Surround & Spatial DSP Engine (Only Configurable Here)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                            DspMathEngine.values().forEach { eng ->
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier.fillMaxWidth().clickable { activeMathEngine = eng }.padding(vertical = 6.dp),
                                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = activeMathEngine == eng, onClick = { activeMathEngine = eng })
                                    androidx.compose.foundation.layout.Column(Modifier.padding(start = 6.dp)) {
                                        Text(eng.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFA8C7FA))
                                        Text(eng.desc, fontSize = 10.sp, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showMainSettings = false }) { Text("Save & Close") } }
                )
            }
        }
    }
}
