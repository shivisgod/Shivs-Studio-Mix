package com.shiv.studiomix

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL

enum class GameVirtualizerMode(val label: String) {
    AUTO("Auto (Detect Game Spatial)"), ON("Force On (11.0ch Up-Mix)"), OFF("Off")
}

enum class Music11ChProfile(val label: String, val reverbPreset: Short, val bassBoostPermille: Short) {
    CINEMA_714("7.1.4 Cinema", PresetReverb.PRESET_MEDIUMHALL, 380),
    CONCERT_110("11.0ch Dome", PresetReverb.PRESET_LARGEHALL, 450),
    IEM_STAGE("IEM Binaural", PresetReverb.PRESET_SMALLROOM, 220),
    STUDIO_REF("Studio 11.0", PresetReverb.PRESET_PLATE, 150)
}

object SpatialBackgroundState {
    @Volatile var musicBgEnabled: Boolean = false
    @Volatile var immersionIntensity: Float = 0.92f
    @Volatile var musicProfile: Music11ChProfile = Music11ChProfile.CONCERT_110
    @Volatile var gameMode: GameVirtualizerMode = GameVirtualizerMode.AUTO
    @Volatile var activeStatus: String = "Standby (11.0ch Engine Ready)"
    @Volatile var orbit360Hz: Float = 0f
    @Volatile var dsdAllow48: Boolean = false
    @Volatile var compOnPersist: Boolean = false
    @Volatile var revOnPersist: Boolean = false
    @Volatile var stemVocals: Float = 1.0f
    @Volatile var stemDrums: Float = 1.0f
    @Volatile var stemBass: Float = 1.0f
    @Volatile var stemMelody: Float = 1.0f

    var volumeSteps: Int = 30
    const val CURRENT_VERSION = "6.0"
    const val REPO_API = "https://github.com"

    val NATIVE_SPATIAL_GAMES = setOf(
        "com.pubg.imobile", "com.tencent.ig", "com.activision.callofduty.shooter",
        "com.miHoYo.GenshinImpact", "com.dts.freefireth", "com.dts.freefiremax",
        "com.gameloft.android.ANMP.GloftA9HM", "com.ea.gp.fifamobile"
    )

    data class UpdateInfo(val hasUpdate: Boolean, val latestVersion: String, val apkDownloadUrl: String, val releaseNotes: String)

    suspend fun checkGitHubUpdate(): UpdateInfo = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(REPO_API).openConnection() as java.net.HttpURLConnection).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ShivsStudioMix-Android")
                connectTimeout = 6000; readTimeout = 6000
            }
            val obj = JSONObject(conn.inputStream.bufferedReader().readText())
            val tag = obj.optString("tag_name", CURRENT_VERSION).removePrefix("v").trim()
            val notes = obj.optString("body", "Performance & DSP spatial enhancements.")
            var apkUrl = ""
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk", true)) { apkUrl = a.optString("browser_download_url"); break }
                }
            }
            val isNewer = tag.isNotBlank() && tag != CURRENT_VERSION && apkUrl.isNotBlank()
            UpdateInfo(isNewer, tag, apkUrl, notes)
        } catch (_: Exception) {
            UpdateInfo(false, CURRENT_VERSION, "", "Running latest offline build v$CURRENT_VERSION")
        }
    }

    suspend fun downloadAndInstallApk(context: Context, apkUrl: String, onProgress: (Int) -> Unit): String = withContext(Dispatchers.IO) {
        try {
            val outFile = File(context.getExternalFilesDir(null), "ShivsStudioMix_Update.apk")
            if (outFile.exists()) outFile.delete()
            val conn = (URL(apkUrl).openConnection() as java.net.HttpURLConnection).apply {
                setRequestProperty("User-Agent", "ShivsStudioMix-Android")
                instanceFollowRedirects = true
            }
            val total = conn.contentLength.coerceAtLeast(1)
            conn.inputStream.use { inp ->
                outFile.outputStream().use { out ->
                    val buf = ByteArray(8192); var read: Int; var downloaded = 0L
                    while (inp.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read); downloaded += read
                        onProgress(((downloaded * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            withContext(Dispatchers.Main) {
                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val install = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(install)
            }
            "Installing update..."
        } catch (e: Exception) {
            "Download failed: ${e.message ?: "Check connection"}"
        }
    }
}

class SpatialBackgroundService : Service() {
    private var globalVirt: Virtualizer? = null
    private var globalRev: PresetReverb? = null
    private var globalBass: BassBoost? = null
    private var globalDyn: DynamicsProcessing? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int { if (intent?.action == "ACTION_SELF_HEAL") AutoCoderSelfHeal.runDeepAudit(); return START_STICKY }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
                NotificationChannel("shiv_11ch_bg", "11.0ch Spatial Background Engine", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif = (if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "shiv_11ch_bg") else @Suppress("DEPRECATION") Notification.Builder(this))
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle("Shiv's 11.0ch Spatial Virtualizer Active")
            .setContentText("7.1.4 / 11.0ch Background DSP active for Music & Games").build()
        startForeground(707, notif)
        try { globalVirt = Virtualizer(0, 0).apply { enabled = true } } catch (_: Exception) {}
        try { globalRev = PresetReverb(0, 0).apply { enabled = true } } catch (_: Exception) {}
        try { globalBass = BassBoost(0, 0).apply { enabled = true } } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 28) {
            try {
                val cfg = DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, true, 5, false, 0, false, 0, true).build()
                globalDyn = DynamicsProcessing(0, 0, cfg).apply {
                    enabled = true
                    setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 3.5f, 55f, 2.8f, -15f, 2.5f))
                }
            } catch (_: Exception) {}
        }
        scope.launch {
            while (isActive) {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                val topPkg = am.runningAppProcesses?.firstOrNull { it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND }?.processName ?: ""
                val isGame = topPkg in SpatialBackgroundState.NATIVE_SPATIAL_GAMES
                val run = when {
                    SpatialBackgroundState.gameMode == GameVirtualizerMode.ON -> true
                    SpatialBackgroundState.gameMode == GameVirtualizerMode.AUTO && isGame -> true
                    SpatialBackgroundState.musicBgEnabled -> true
                    else -> false
                }
                val prof = SpatialBackgroundState.musicProfile
                val pct = (SpatialBackgroundState.immersionIntensity * 100).toInt()
                SpatialBackgroundState.activeStatus = when {
                    isGame && SpatialBackgroundState.gameMode == GameVirtualizerMode.AUTO -> "11.0ch Game Spatial ($pct%) • $topPkg"
                    SpatialBackgroundState.gameMode == GameVirtualizerMode.ON -> "11.0ch Force-Active ($pct%) • All Games"
                    SpatialBackgroundState.musicBgEnabled -> "11.0ch Music ON [${prof.label} • $pct%]"
                    else -> "Standby (Monitoring Music & Games)"
                }
                try {
                    globalVirt?.let { v ->
                        v.enabled = run
                        if (run && v.strengthSupported) v.setStrength((SpatialBackgroundState.immersionIntensity.coerceIn(0f, 1f) * 1000f).toInt().toShort())
                    }
                } catch (_: Exception) {}
                try {
                    globalRev?.let { r ->
                        r.enabled = run && SpatialBackgroundState.immersionIntensity > 0.15f
                        if (r.enabled) r.preset = prof.reverbPreset
                    }
                } catch (_: Exception) {}
                try {
                    globalBass?.let { b ->
                        b.enabled = run && SpatialBackgroundState.immersionIntensity > 0.10f
                        if (b.enabled && b.strengthSupported) b.setStrength((prof.bassBoostPermille * SpatialBackgroundState.immersionIntensity).toInt().coerceIn(0, 1000).toShort())
                    }
                } catch (_: Exception) {}
                if (Build.VERSION.SDK_INT >= 28) {
                    try {
                        globalDyn?.let { dp ->
                            dp.enabled = run
                            if (run) {
                                val airGain = 3.2f * SpatialBackgroundState.immersionIntensity
                                val subGain = 2.8f * SpatialBackgroundState.immersionIntensity
                                dp.setPreEqBandAllChannelsTo(0, DynamicsProcessing.EqBand(true, 45f, subGain))
                                dp.setPreEqBandAllChannelsTo(1, DynamicsProcessing.EqBand(true, 220f, -0.8f))
                                dp.setPreEqBandAllChannelsTo(2, DynamicsProcessing.EqBand(true, 1800f, 1.4f))
                                dp.setPreEqBandAllChannelsTo(3, DynamicsProcessing.EqBand(true, 6500f, airGain))
                                dp.setPreEqBandAllChannelsTo(4, DynamicsProcessing.EqBand(true, 15500f, airGain * 1.15f))
                            }
                        }
                    } catch (_: Exception) {}
                }
                val rep = AutoCoderSelfHeal.runDeepAudit()
                val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                val hi = Intent(this@SpatialBackgroundService, SpatialBackgroundService::class.java).setAction("ACTION_SELF_HEAL")
                val pi = android.app.PendingIntent.getService(this@SpatialBackgroundService, 708, hi, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
                val nb = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this@SpatialBackgroundService, "shiv_11ch_bg") else @Suppress("DEPRECATION") Notification.Builder(this@SpatialBackgroundService)
                val nf = nb.setSmallIcon(android.R.drawable.ic_lock_silent_mode_off).setContentTitle("Shiv's Studio Mix v6.0 • Self-Heal Active").setContentText("${SpatialBackgroundState.activeStatus} | ${rep.summary.take(56)}").addAction(Notification.Action.Builder(null, "Self-Heal & Audit", pi).build()).setOnlyAlertOnce(true).build()
                nm.notify(707, nf)
                delay(1500L)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        try { globalVirt?.release() } catch (_: Exception) {}
        try { globalRev?.release() } catch (_: Exception) {}
        try { globalBass?.release() } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= 28) { try { globalDyn?.release() } catch (_: Exception) {} }
        super.onDestroy()
    }
}
