package com.shiv.studiomix

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.media.*
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.view.KeyEvent

enum class DsdOption(val label: String, val pcmCarrierHz: Int, val family: String, val tierRank: Int) {
    AUTO("Auto", 0, "AUTO", 0), OFF("Disable", 0, "OFF", 0),
    DSD64("DSD64", 176400, "44.1x", 1), DSD64_48("DSD64x48", 192000, "48x", 1),
    DSD128("DSD128", 352800, "44.1x", 2), DSD128_48("DSD128x48", 384000, "48x", 2),
    DSD256("DSD256", 705600, "44.1x", 3), DSD256_48("DSD256x48", 768000, "48x", 3),
    DSD512("DSD512", 1411200, "44.1x", 4), DSD512_48("DSD512x48", 1536000, "48x", 4),
    DSD1024("DSD1024", 2822400, "44.1x", 5), DSD1024_48("DSD1024x48", 3072000, "48x", 5)
}

data class DacCapabilities(
    val isUsbDacConnected: Boolean, val hasUsbPermission: Boolean, val deviceName: String,
    val supportedRatesHz: Set<Int>, val supportedBitModes: Set<String>, val maxSupportedDsdTier: Int, val maxAutoDsd: DsdOption
)

object DacHardware {
    val ALL_RATES = listOf(0 to "Follow Track", 44100 to "44.1", 48000 to "48", 88200 to "88.2", 96000 to "96", 176400 to "176.4", 192000 to "192", 352800 to "352.8", 384000 to "384", 705600 to "705.6", 768000 to "768")
    val ALL_BITS = listOf("Auto", "16 bit", "24 bit", "32 bit", "Float32")
    val TARGET_DSD_TIERS = listOf(DsdOption.DSD64, DsdOption.DSD128, DsdOption.DSD256, DsdOption.DSD512, DsdOption.DSD1024)

    fun requestUsbPermission(context: Context) {
        val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val dev = um.deviceList.values.firstOrNull { d -> (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO } } ?: return
        if (!um.hasPermission(dev)) {
            val pi = PendingIntent.getBroadcast(context, 0, Intent("com.shiv.studiomix.USB_PERMISSION").setPackage(context.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            um.requestPermission(dev, pi)
        }
    }

    fun detectAtmosFormat(path: String): String {
        return try {
            val ex = MediaExtractor()
            ex.setDataSource(path)
            var label = "PCM / Lossless"
            for (i in 0 until ex.trackCount) {
                val fmt = ex.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    label = when {
                        mime.contains("eac3-joc", true) -> "DOLBY ATMOS (E-AC-3 JOC)"
                        mime.contains("eac3", true) -> "DOLBY DIGITAL+ (E-AC-3)"
                        mime.contains("ac3", true) -> "DOLBY DIGITAL (AC-3)"
                        mime.contains("true-hd", true) -> "DOLBY TRUEHD ATMOS"
                        mime.contains("dts", true) -> "DTS SURROUND"
                        else -> mime.removePrefix("audio/").uppercase()
                    }
                    break
                }
            }
            ex.release()
            label
        } catch (_: Exception) { "PCM / Lossless" }
    }

    fun inspect(context: Context): DacCapabilities {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val usbAudioDev = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
        val usbHostDac = um?.deviceList?.values?.firstOrNull { d -> (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO } }
        val allUnlockedRates = ALL_RATES.map { it.first }.toSet()
        val allUnlockedBits = ALL_BITS.toSet()
        if (usbAudioDev != null || usbHostDac != null) {
            val rawName = usbHostDac?.productName?.takeIf { it.isNotBlank() } ?: usbAudioDev?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Hi-Res DAC"
            val perm = usbHostDac?.let { um?.hasPermission(it) ?: false } ?: true
            val rawRates = usbAudioDev?.sampleRates?.toSet() ?: emptySet()
            val maxHwHz = rawRates.maxOrNull() ?: 96000
            val isKzM2 = rawName.contains("KZ", true) || rawName.contains("M2", true) || maxHwHz <= 192000
            val maxTier = when { isKzM2 -> 1; maxHwHz >= 705600 -> 3; maxHwHz >= 352800 -> 2; maxHwHz >= 176400 -> 1; else -> 0 }
            val autoDsd = when (maxTier) { 3 -> DsdOption.DSD256; 2 -> DsdOption.DSD128; 1 -> DsdOption.DSD64; else -> DsdOption.OFF }
            return DacCapabilities(true, perm, rawName, allUnlockedRates, allUnlockedBits, maxTier, autoDsd)
        }
        val bt = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }
        val wired = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES }
        val name = when { bt != null -> "Bluetooth (${bt.productName ?: "Audio"})"; wired != null -> "Wired IEM / 3.5mm"; else -> "Android Internal Speakers (All kHz & Bits Unlocked)" }
        return DacCapabilities(false, false, name, allUnlockedRates, allUnlockedBits, 0, DsdOption.OFF)
    }

    fun applyRouting(context: Context, caps: DacCapabilities, bitPerfect: Boolean, targetRateHz: Int, bitFmt: String, dsdMode: String, targetDsd: DsdOption, allow48xDsd: Boolean, baseRateSync: Boolean, trackSampleRate: Int): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val usbDev = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
        val activeDsd = if (!caps.isUsbDacConnected) DsdOption.OFF else when (dsdMode) { "Disable" -> DsdOption.OFF; "Auto" -> caps.maxAutoDsd; else -> targetDsd }
        val is48Base = trackSampleRate % 48000 == 0
        val effDsd = if (activeDsd != DsdOption.OFF && allow48xDsd && is48Base) DsdOption.values().firstOrNull { it.tierRank == activeDsd.tierRank && it.family == "48x" } ?: activeDsd else activeDsd
        val desiredHz = when {
            effDsd != DsdOption.OFF && effDsd.pcmCarrierHz > 0 -> effDsd.pcmCarrierHz
            targetRateHz > 0 -> targetRateHz
            else -> trackSampleRate.coerceAtLeast(44100)
        }
        val shortBit = when (bitFmt) { "16 bit" -> "16"; "24 bit" -> "24"; "Float32" -> "32F"; else -> "32" }
        val khz = if (desiredHz % 1000 == 0) "${desiredHz / 1000}kHz" else "${desiredHz / 1000.0}kHz"
        if (usbDev != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && bitPerfect) {
            try {
                val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
                val enc = when (bitFmt) { "16 bit" -> AudioFormat.ENCODING_PCM_16BIT; "Float32" -> AudioFormat.ENCODING_PCM_FLOAT; else -> AudioFormat.ENCODING_PCM_32BIT }
                val mixer = AudioMixerAttributes.Builder(AudioFormat.Builder().setEncoding(enc).setSampleRate(desiredHz).build()).setMixerBehavior(AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT).build()
                am.setPreferredMixerAttributes(attr, usbDev, mixer)
            } catch (_: Exception) {}
        }
        return if (effDsd != DsdOption.OFF) "${effDsd.label} ($khz)" else "${shortBit}-bit / $khz"
    }
}
class StudioMediaSession(context: Context, private val onPlayPause: () -> Unit, private val onNext: () -> Unit, private val onPrev: () -> Unit, private val onSeekTo: (Long) -> Unit) {
    val session: MediaSession = MediaSession(context, "ShivsStudioMixSession").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = onPlayPause(); override fun onPause() = onPlayPause()
            override fun onSkipToNext() = onNext(); override fun onSkipToPrevious() = onPrev()
            override fun onSeekTo(pos: Long) = this@StudioMediaSession.onSeekTo(pos)
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                val ke = if (Build.VERSION.SDK_INT >= 33) mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) else @Suppress("DEPRECATION") mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                if (ke != null && ke.action == KeyEvent.ACTION_DOWN) {
                    when (ke.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> { onPlayPause(); return true }
                        KeyEvent.KEYCODE_MEDIA_NEXT -> { onNext(); return true }
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { onPrev(); return true }
                    }
                }
                return super.onMediaButtonEvent(mediaButtonIntent)
            }
        }); isActive = true
    }
    private val notifMgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
    private val chId = "shiv_studio_playback_v5"
    private val ctxRef = context

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = android.app.NotificationChannel(chId, "Shiv's Studio Playback", android.app.NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            }
            notifMgr.createNotificationChannel(ch)
        }
    }

    fun showMediaNotification(song: SongItem?, isPlaying: Boolean) {
        if (song == null) return
        try {
            val openPi = PendingIntent.getActivity(ctxRef, 1, Intent(ctxRef, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            fun keyPi(code: Int, req: Int): PendingIntent {
                val i = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(ctxRef.packageName).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code))
                return PendingIntent.getBroadcast(ctxRef, req, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            val meta = android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, song.title)
                .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "${song.artist} • ${song.format}")
                .build()
            session.setMetadata(meta)
            val style = android.app.Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2)
            val nb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) android.app.Notification.Builder(ctxRef, chId) else @Suppress("DEPRECATION") android.app.Notification.Builder(ctxRef)
            val notif = nb
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(song.title)
                .setContentText("${song.artist} • ${song.sampleRate / 1000.0} kHz • ${song.bitDepth}")
                .setContentIntent(openPi)
                .setOngoing(isPlaying)
                .setStyle(style)
                .addAction(android.app.Notification.Action.Builder(android.R.drawable.ic_media_previous, "Prev", keyPi(KeyEvent.KEYCODE_MEDIA_PREVIOUS, 11)).build())
                .addAction(android.app.Notification.Action.Builder(if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (isPlaying) "Pause" else "Play", keyPi(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 12)).build())
                .addAction(android.app.Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", keyPi(KeyEvent.KEYCODE_MEDIA_NEXT, 13)).build())
                .build()
            notifMgr.notify(505, notif)
        } catch (_: Exception) {}
    }

    fun updatePlaybackState(isPlaying: Boolean, positionMs: Long) {
        val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO
        session.setPlaybackState(PlaybackState.Builder().setActions(actions).setState(state, positionMs, if (isPlaying) 1.0f else 0.0f).build())
    }
    fun release() { try { notifMgr.cancel(505); session.isActive = false; session.release() } catch (_: Exception) {} }
}
