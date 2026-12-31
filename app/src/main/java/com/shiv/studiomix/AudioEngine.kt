package com.shiv.studiomix

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Environment
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SongItem(
    val id: Long,
    val title: String,
    val artist: String,
    val path: String,
    val format: String,
    val sampleRate: Int,
    val bitDepth: String,
    val channels: Int,
    val sizeMb: String,
    val isConverted: Boolean
)

data class ConvertResult(
    val ok: Boolean,
    val outputPath: String,
    val detail: String
)

data class UserPlaylist(
    val id: String,
    val name: String,
    val songPaths: List<String>
)

enum class DspMathEngine(val label: String, val desc: String) {
    TERMUX_FFMPEG("Exact Termux FFmpeg Engine", "Original verbatim make8d / maketv 64-bit SoXR filter graph"),
    DOLBY_ATMOS_3D("Dolby Atmos / HRTF 3D Matrix", "Phase-coherent multi-band HRTF + cinematic height & surround matrix"),
    HYBRID_MASTER("Hybrid Engine (FFmpeg + Dolby HRTF)", "Merges Termux 64-bit SoXR + Golden-Ratio 12-tap prime HRTF 3D array")
}

enum class StudioCommand(val label: String) {
    MAKE_8D("make8d (360° + 16 Virtual Speakers)"),
    MAKE_TV("maketv (JBL 5.1 Dolby TV .mp4)"),
    CHANNEL_PRO("Pro Channel Matrix (1.0 -> 7.2)")
}

enum class ChannelLayout(val label: String, val panFilter: String, val chCount: Int) {
    CH_1_0("1.0 Mono", "pan=mono|c0=0.5*FL+0.5*FR", 1),
    CH_2_0("2.0 Stereo", "pan=stereo|FL=FL|FR=FR", 2),
    CH_2_1("2.1 Stereo + Sub", "pan=2.1|FL=0.9*FL|FR=0.9*FR|LFE=0.5*FL+0.5*FR,lowpass=f=120:c=LFE", 3),
    CH_2_2("2.2 Stereo + Dual Sub", "pan=3.1|FL=0.9*FL|FR=0.9*FR|FC=0.5*FL+0.5*FR|LFE=0.5*FL+0.5*FR,lowpass=f=120:c=LFE", 4),
    CH_3_0("3.0 LCR", "pan=3.0|FL=0.85*FL|FR=0.85*FR|FC=0.45*FL+0.45*FR", 3),
    CH_3_1("3.1 LCR + Sub", "pan=3.1|FL=0.85*FL|FR=0.85*FR|FC=0.45*FL+0.45*FR|LFE=0.5*FL+0.5*FR,lowpass=f=120:c=LFE", 4),
    CH_4_0("4.0 Quadraphonic", "pan=quad|FL=0.85*FL|FR=0.85*FR|BL=0.80*FL|BR=0.80*FR", 4),
    CH_4_1("4.1 Quad + Sub", "pan=4.1|FL=0.85*FL|FR=0.85*FR|BL=0.80*FL|BR=0.80*FR|LFE=0.5*FL+0.5*FR,lowpass=f=120:c=LFE", 5),
    CH_5_0("5.0 Surround", "pan=5.0|FL=0.85*FL|FR=0.85*FR|FC=0.35*FL+0.35*FR|BL=0.80*FL|BR=0.80*FR", 5),
    CH_5_1("5.1 Surround", "pan=5.1|FL=0.85*FL|FR=0.85*FR|FC=0.30*FL+0.30*FR|LFE=0.50*FL+0.50*FR|BL=0.80*FL|BR=0.80*FR,lowpass=f=120:c=LFE", 6),
    CH_5_2("5.2 Dual-Sub Surround", "pan=5.1|FL=0.85*FL|FR=0.85*FR|FC=0.30*FL+0.30*FR|LFE=0.65*FL+0.65*FR|BL=0.80*FL|BR=0.80*FR,lowpass=f=120:c=LFE", 6),
    CH_6_0("6.0 Hexagonal", "pan=6.0|FL=0.85*FL|FR=0.85*FR|FC=0.35*FL+0.35*FR|BC=0.5*FL+0.5*FR|SL=0.75*FL|SR=0.75*FR", 6),
    CH_6_1("6.1 Surround", "pan=6.1|FL=0.85*FL|FR=0.85*FR|FC=0.35*FL+0.35*FR|LFE=0.50*FL+0.50*FR|BC=0.5*FL+0.5*FR|SL=0.75*FL|SR=0.75*FR,lowpass=f=120:c=LFE", 7),
    CH_6_2("6.2 Dual-Sub Surround", "pan=6.1|FL=0.85*FL|FR=0.85*FR|FC=0.35*FL+0.35*FR|LFE=0.65*FL+0.65*FR|BC=0.5*FL+0.5*FR|SL=0.75*FL|SR=0.75*FR,lowpass=f=120:c=LFE", 7),
    CH_7_0("7.0 Surround", "pan=7.0|FL=0.85*FL|FR=0.85*FR|FC=0.35*FL+0.35*FR|BL=0.80*FL|BR=0.80*FR|SL=0.75*FL|SR=0.75*FR", 7),
    CH_7_1("7.1 Surround", "pan=7.1|FL=0.85*FL|FR=0.85*FR|FC=0.30*FL+0.30*FR|LFE=0.50*FL+0.50*FR|BL=0.80*FL|BR=0.80*FR|SL=0.75*FL|SR=0.75*FR,lowpass=f=120:c=LFE", 8),
    CH_7_2("7.2 Dual-Sub Studio", "pan=7.1|FL=0.85*FL|FR=0.85*FR|FC=0.30*FL+0.30*FR|LFE=0.65*FL+0.65*FR|BL=0.80*FL|BR=0.80*FR|SL=0.75*FL|SR=0.75*FR,lowpass=f=120:c=LFE", 8)
}

enum class OutputFormat(val ext: String, val codecArgs: String, val label: String) {
    FLAC("flac", "-c:a flac -compression_level 8", "FLAC (Lossless)"),
    WAV("wav", "-c:a pcm_s24le", "WAV (Uncompressed PCM)"),
    ALAC("m4a", "-c:a alac", "ALAC (Apple Lossless .m4a)"),
    MP3("mp3", "-c:a libmp3lame -b:a 320k", "MP3 (320 kbps)"),
    AAC("m4a", "-c:a aac -b:a 320k", "AAC (320 kbps)"),
    OGG("ogg", "-c:a libvorbis -q:a 9", "OGG Vorbis (Q9)"),
    OPUS("opus", "-c:a libopus -b:a 256k", "OPUS (256 kbps)"),
    EAC3("eac3", "-c:a eac3 -b:a 768k", "EAC3 (Dolby Digital Plus)"),
    AC3("ac3", "-c:a ac3 -b:a 640k", "AC3 (Dolby Digital)"),
    MP4_TV("mp4", "-c:a eac3 -b:a 768k", "MP4 Video (TV / Soundbar)")
}

object PlaylistStore {
    private const val PREF = "shiv_studio_playlists_v5"
    private const val KEY = "playlists_json"

    fun load(context: Context): List<UserPlaylist> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val out = mutableListOf<UserPlaylist>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val pathsArr = obj.optJSONArray("paths") ?: JSONArray()
                val paths = mutableListOf<String>()
                for (j in 0 until pathsArr.length()) paths.add(pathsArr.getString(j))
                out.add(UserPlaylist(obj.getString("id"), obj.getString("name"), paths))
            }
        } catch (_: Exception) {}
        return out
    }

    fun save(context: Context, playlists: List<UserPlaylist>) {
        val arr = JSONArray()
        playlists.forEach { pl ->
            val obj = JSONObject()
            obj.put("id", pl.id)
            obj.put("name", pl.name)
            val pArr = JSONArray()
            pl.songPaths.forEach { pArr.put(it) }
            obj.put("paths", pArr)
            arr.put(obj)
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

object AudioEngine {
    val SUPPORTED_EXTS = setOf(
        "FLAC", "WAV", "MP3", "ALAC", "M4A", "AAC", "OGG", "OPUS",
        "WMA", "AIFF", "AIF", "DSF", "DFF", "EAC3", "AC3", "DTS", "WV", "APE", "AMR", "MP4"
    )

    fun extractLyrics(path: String): String {
        fun cleanLrc(raw: String): String = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
        fun parseFile(target: File): String? {
            if (!target.exists() || !target.isFile || target.length() < 16L) return null
            File(target.parentFile, "${target.nameWithoutExtension}.lrc").takeIf { it.exists() }?.let { lrc ->
                val c = cleanLrc(lrc.readText(Charsets.UTF_8)); if (c.length > 6) return c
            }
            try {
                java.io.RandomAccessFile(target, "r").use { raf ->
                    val fileLen = raf.length()
                    val sig = ByteArray(4)
                    if (raf.read(sig) == 4 && sig[0] == 0x66.toByte() && sig[1] == 0x4C.toByte() && sig[2] == 0x61.toByte() && sig[3] == 0x43.toByte()) {
                        var lastBlock = false
                        while (!lastBlock && raf.filePointer + 4L <= fileLen) {
                            val b0 = raf.read(); if (b0 < 0) break
                            lastBlock = (b0 and 0x80) != 0
                            val bType = b0 and 0x7F
                            val bLen = (((raf.read() and 0xFF) shl 16) or ((raf.read() and 0xFF) shl 8) or (raf.read() and 0xFF)).toLong()
                            if (bLen < 0L || raf.filePointer + bLen > fileLen) break
                            if (bType == 4 && bLen in 8L..8388608L) {
                                val vData = ByteArray(bLen.toInt()); raf.readFully(vData)
                                val latin = String(vData, Charsets.ISO_8859_1)
                                for (tag in listOf("UNSYNCEDLYRICS=", "LYRICS=", "SYNCEDLYRICS=")) {
                                    val idx = latin.indexOf(tag, ignoreCase = true)
                                    if (idx >= 4) {
                                        val p0 = idx - 4
                                        val vLen = ((vData[p0].toInt() and 0xFF).toLong()) or (((vData[p0 + 1].toInt() and 0xFF).toLong()) shl 8) or (((vData[p0 + 2].toInt() and 0xFF).toLong()) shl 16) or (((vData[p0 + 3].toInt() and 0xFF).toLong()) shl 24)
                                        if (vLen in (tag.length + 4).toLong()..bLen && p0 + 4 + vLen.toInt() <= vData.size) {
                                            val lyr = cleanLrc(String(vData, p0 + 4 + tag.length, vLen.toInt() - tag.length, Charsets.UTF_8))
                                            if (lyr.length > 6) return lyr
                                        }
                                    }
                                }
                            } else {
                                raf.seek(raf.filePointer + bLen)
                            }
                        }
                    }
                    raf.seek(0L)
                    val scanCap = minOf(fileLen, 8388608L).toInt()
                    val head = ByteArray(scanCap); raf.readFully(head)
                    val latinHead = String(head, Charsets.ISO_8859_1)
                    val uIdx = latinHead.indexOf("USLT")
                    if (uIdx >= 0 && uIdx + 14 < head.size) {
                        val rawSize = ((head[uIdx + 4].toInt() and 0xFF) shl 24) or ((head[uIdx + 5].toInt() and 0xFF) shl 16) or ((head[uIdx + 6].toInt() and 0xFF) shl 8) or (head[uIdx + 7].toInt() and 0xFF)
                        val syncSize = ((head[uIdx + 4].toInt() and 0x7F) shl 21) or ((head[uIdx + 5].toInt() and 0x7F) shl 14) or ((head[uIdx + 6].toInt() and 0x7F) shl 7) or (head[uIdx + 7].toInt() and 0x7F)
                        val fSize = if (rawSize in 12..(head.size - uIdx - 10)) rawSize else syncSize
                        if (fSize in 12..(head.size - uIdx - 10)) {
                            val enc = head[uIdx + 10].toInt() and 0xFF
                            val cs = if (enc == 1 || enc == 2) Charsets.UTF_16 else Charsets.UTF_8
                            val body = cleanLrc(String(head, uIdx + 14, fSize - 4, cs).substringAfter(0.toChar()))
                            if (body.length > 6) return body
                        }
                    }
                    val lyrAtom = latinHead.indexOf("©lyr")
                    if (lyrAtom >= 4 && lyrAtom + 16 < head.size) {
                        val aLen = ((head[lyrAtom - 4].toInt() and 0xFF) shl 24) or ((head[lyrAtom - 3].toInt() and 0xFF) shl 16) or ((head[lyrAtom - 2].toInt() and 0xFF) shl 8) or (head[lyrAtom - 1].toInt() and 0xFF)
                        if (aLen in 20..(head.size - lyrAtom + 4)) {
                            val txt = cleanLrc(String(head, lyrAtom + 16, aLen - 20, Charsets.UTF_8))
                            if (txt.length > 6) return txt
                        }
                    }
                }
            } catch (_: Exception) {}
            return null
        }
        val f = File(path)
        parseFile(f)?.let { return it }
        val cleanBase = f.nameWithoutExtension.replace(Regex("(_8D.*|_16VSpk.*|_Hybrid3D.*|_Atmos3D.*|_Master.*)"), "")
        listOf(File(f.parentFile, "${cleanBase}.flac"), File(f.parentFile, "${cleanBase}.mp3"), File(f.parentFile, "${cleanBase}.m4a"), File(f.parentFile, "${cleanBase}.wav"), File(f.parentFile, "${cleanBase}.lrc")).forEach { parseFile(it)?.let { res -> return res } }
        listOf(File("/storage/emulated/0/Music"), File("/storage/emulated/0/Download"), File("/storage/emulated/0/Mornye")).filter { it.exists() }.forEach { root ->
            root.walkTopDown().maxDepth(5).firstOrNull { it.isFile && it.absolutePath != f.absolutePath && (it.nameWithoutExtension.equals(cleanBase, ignoreCase = true) || it.nameWithoutExtension.startsWith(cleanBase.take(28), ignoreCase = true)) }?.let { orig -> parseFile(orig)?.let { res -> return res } }
        }
        return "No embedded lyrics or .lrc file found for ${cleanBase}."
    }

    fun extractAlbumArt(path: String): Bitmap? {
        return try {
            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(path)
            val bytes = mmr.embeddedPicture
            mmr.release()
            if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
        } catch (_: Exception) { null }
    }

    fun scanAllMusic(): List<SongItem> {
        val results = mutableListOf<SongItem>()
        val root = Environment.getExternalStorageDirectory()
        var idCounter = 1L
        fun walk(dir: File) {
            val files = dir.listFiles() ?: return
            for (f in files) {
                if (f.name.startsWith(".")) continue
                if (f.isDirectory) {
                    if (f.name.equals("Android", true)) continue
                    walk(f)
                } else {
                    val ext = f.extension.uppercase()
                    if (ext in SUPPORTED_EXTS && f.length() > 30_000L) {
                        var sr = 44100
                        var ch = 2
                        var bits = "16-bit"
                        var artist = "Shiv's Studio Library"
                        try {
                            val ex = MediaExtractor()
                            ex.setDataSource(f.absolutePath)
                            if (ex.trackCount > 0) {
                                val fmt = ex.getTrackFormat(0)
                                if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            ex.release()
                            val mmr = MediaMetadataRetriever()
                            mmr.setDataSource(f.absolutePath)
                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { if (it.isNotBlank()) artist = it }
                            mmr.release()
                        } catch (_: Exception) {
                            if (ext == "DSF" || ext == "DFF") { sr = 2822400; bits = "1-bit DSD" }
                        }
                        if (f.name.contains("_8D_") || f.name.contains("_JBL_5.1") || sr >= 88200) bits = "24/32-bit"
                        val sizeMb = String.format("%.1f MB", f.length() / (1024.0 * 1024.0))
                        val isConv = f.absolutePath.contains("Shiv's Conversion")
                        results.add(SongItem(idCounter++, f.nameWithoutExtension, artist, f.absolutePath, ext, sr, bits, ch, sizeMb, isConv))
                    }
                }
            }
        }
        walk(root)
        return results.sortedBy { it.title.lowercase() }
    }

    fun getOutputDirectory(): File {
        val dir = File(Environment.getExternalStorageDirectory(), "Shiv's Conversion")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun convertSong(
        song: SongItem, command: StudioCommand, channelLayout: ChannelLayout, outputFormat: OutputFormat,
        rotationHz: Float, explicitRateHz: Int, bitDepthMode: String, virtual16Speakers: Boolean,
        deleteOriginal: Boolean, mathEngine: DspMathEngine = DspMathEngine.HYBRID_MASTER
    ): ConvertResult {
        val outDir = getOutputDirectory()
        val baseName = File(song.path).nameWithoutExtension
        val fmtTag = when (bitDepthMode) {
            "16" -> ",aformat=sample_fmts=s16"
            "24", "32" -> if (outputFormat in listOf(OutputFormat.FLAC, OutputFormat.WAV, OutputFormat.ALAC)) ",aformat=sample_fmts=s32" else ""
            "Float32" -> if (outputFormat == OutputFormat.WAV) ",aformat=sample_fmts=flt" else ",aformat=sample_fmts=s32"
            else -> if (outputFormat in listOf(OutputFormat.FLAC, OutputFormat.WAV)) ",aformat=sample_fmts=s32" else ""
        }
        val ratePrefix = if (explicitRateHz > 0) "${explicitRateHz}:" else ""
        val soxrChain = "aresample=${ratePrefix}resampler=soxr:precision=28${fmtTag}"

        val spatialCore = when (mathEngine) {
            DspMathEngine.TERMUX_FFMPEG -> {
                val taps = if (virtual16Speakers) "7|11|15|19|24|29|35|42:0.16|0.14|0.12|0.10|0.09|0.07|0.06|0.04" else "14|26|42:0.18|0.12|0.06"
                val width = if (virtual16Speakers) "1.72" else "1.65"
                "aresample=48000:resampler=soxr:precision=28,aformat=sample_fmts=s16:channel_layouts=stereo,bs2b=profile=jmeier,aformat=sample_fmts=fltp:channel_layouts=stereo,extrastereo=m=${width},aecho=0.95:0.90:${taps},"
            }
            DspMathEngine.DOLBY_ATMOS_3D -> {
                val sideLev = if (virtual16Speakers) "1.52" else "1.38"
                "stereotools=mlev=1.15:slev=${sideLev}:phase=14,adelay=0|9,aresample=48000:resampler=soxr:precision=28,aformat=sample_fmts=s16:channel_layouts=stereo,bs2b=profile=cmoy,aformat=sample_fmts=fltp:channel_layouts=stereo,aecho=0.96:0.92:9|17|27|39|52|66:0.20|0.16|0.12|0.09|0.06|0.03,"
            }
            DspMathEngine.HYBRID_MASTER -> {
                "stereotools=mlev=1.12:slev=1.44:phase=10,adelay=0|7,aresample=48000:resampler=soxr:precision=28,aformat=sample_fmts=s16:channel_layouts=stereo,bs2b=profile=jmeier,aformat=sample_fmts=fltp:channel_layouts=stereo,extrastereo=m=1.78,aecho=0.97:0.93:7|11|17|23|29|37|43|53:0.18|0.15|0.13|0.11|0.09|0.07|0.05|0.03,equalizer=f=38:t=q:w=1.2:g=2.5,equalizer=f=18500:t=q:w=1.5:g=2.8,"
            }
        }
        val safeHz = String.format(java.util.Locale.US, "%.3f", rotationHz.coerceAtLeast(0.01f))
        val useOrbit = rotationHz >= 0.01f
        val outFile: File
        val args: Array<String>

        if (command == StudioCommand.MAKE_TV || outputFormat == OutputFormat.MP4_TV) {
            val tvSuffix = when (mathEngine) {
                DspMathEngine.HYBRID_MASTER -> "_Hybrid_5.1_Dolby.mp4"
                DspMathEngine.DOLBY_ATMOS_3D -> "_Atmos_5.1_Dolby.mp4"
                DspMathEngine.TERMUX_FFMPEG -> "_JBL_5.1_Dolby.mp4"
            }
            outFile = File(outDir, "${baseName}${tvSuffix}")
            if (outFile.exists()) outFile.delete()
            val tempCover = File(outDir, ".tmp_cover_${System.currentTimeMillis()}.jpg")
            FFmpegKit.executeWithArguments(arrayOf("-y", "-i", song.path, "-an", "-vcodec", "copy", tempCover.absolutePath))
            if (!tempCover.exists() || tempCover.length() == 0L) {
                FFmpegKit.executeWithArguments(arrayOf("-y", "-f", "lavfi", "-i", "color=c=black:s=1280x720:d=1", "-frames:v", "1", tempCover.absolutePath))
            }
            val tvOrbit = if (useOrbit) "apulsator=mode=sine:hz=${safeHz}:amount=0.58:width=1.0:offset_l=0.0:offset_r=0.5," else ""
            val tvExtra = when (mathEngine) {
                DspMathEngine.HYBRID_MASTER -> "stereotools=mlev=1.12:slev=1.42:phase=10,extrastereo=m=1.40,"
                DspMathEngine.DOLBY_ATMOS_3D -> "stereotools=mlev=1.15:slev=1.48:phase=14,adelay=0|8,"
                DspMathEngine.TERMUX_FFMPEG -> ""
            }
            val fc = "[0:v]scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2,format=yuv420p[v];" +
                "[1:a:0]aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,lowpass=f=20000,asplit=2[b0][s0];" +
                "[b0]lowpass=f=120,lowpass=f=120[bass];" +
                "[s0]highpass=f=120,highpass=f=120,${tvOrbit}${tvExtra}volume=1.12[stage];" +
                "[bass][stage]amix=inputs=2:weights=1 1:normalize=0,alimiter=level_in=1.05:limit=0.98:attack=2:release=30," +
                "stereotools=mlev=1.08:slev=1.48:phase=8,extrastereo=m=1.45," +
                "aecho=0.98:0.94:7|13|19:0.14|0.10|0.07," +
                "pan=5.1|FL=0.92*FL-0.16*FR|FR=0.92*FR-0.16*FL|FC=0.42*FL+0.42*FR|LFE=0.52*FL+0.52*FR|BL=0.88*FL-0.28*FR|BR=0.88*FR-0.28*FL," +
                "lowpass=f=120:c=LFE,aresample=48000:resampler=soxr:precision=28[a]"
            args = arrayOf("-y", "-loop", "1", "-framerate", "1", "-i", tempCover.absolutePath, "-err_detect", "ignore_err", "-i", song.path,
                "-filter_complex", fc, "-map", "[v]", "-map", "[a]", "-c:v", "libx264", "-tune", "stillimage",
                "-preset", "ultrafast", "-crf", "23", "-map_metadata", "0", "-c:a", "eac3", "-b:a", "768k", "-shortest", "-movflags", "+faststart", outFile.absolutePath)
        } else {
            val engTag = when (mathEngine) {
                DspMathEngine.HYBRID_MASTER -> "_Hybrid3D"
                DspMathEngine.DOLBY_ATMOS_3D -> "_Atmos3D"
                DspMathEngine.TERMUX_FFMPEG -> ""
            }
            val tag = if (command == StudioCommand.MAKE_8D) (if (virtual16Speakers) "8D_16VSpk${engTag}_Master" else "8D${engTag}_Master")
                else "${channelLayout.name.removePrefix("CH_")}${if (virtual16Speakers) "_16VSpk" else ""}${engTag}"
            outFile = File(outDir, "${baseName}_${tag}.${outputFormat.ext}")
            if (outFile.exists()) outFile.delete()
            val orbit8d = if (useOrbit) "apulsator=mode=sine:hz=${safeHz}:amount=0.72:width=1.0:offset_l=0.0:offset_r=0.5," else ""
            val splitHz = when (mathEngine) { DspMathEngine.HYBRID_MASTER -> 105; DspMathEngine.DOLBY_ATMOS_3D -> 95; DspMathEngine.TERMUX_FFMPEG -> 110 }
            val af = if (command == StudioCommand.MAKE_8D) {
                "aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,asplit=2[b0][s0];" +
                    "[b0]lowpass=f=${splitHz},lowpass=f=${splitHz}[bass];" +
                    "[s0]highpass=f=${splitHz},highpass=f=${splitHz},${orbit8d}${spatialCore}volume=1.14[stage];" +
                    "[bass][stage]amix=inputs=2:weights=1 1:normalize=0,alimiter=level_in=1.02:limit=0.96:attack=5:release=60,$soxrChain"
            } else {
                val chV = if (virtual16Speakers || mathEngine != DspMathEngine.TERMUX_FFMPEG) {
                    "asplit=2[b0][s0];[b0]lowpass=f=${splitHz},lowpass=f=${splitHz}[bass];[s0]highpass=f=${splitHz},highpass=f=${splitHz},${spatialCore}volume=1.12[stage];[bass][stage]amix=inputs=2:weights=1 1:normalize=0,"
                } else ""
                "aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,${chV}alimiter=level_in=1.0:limit=0.97:attack=3:release=40,${channelLayout.panFilter},$soxrChain"
            }
            val codecList = outputFormat.codecArgs.split(" ")
            args = (listOf("-y", "-err_detect", "ignore_err", "-i", song.path, "-map", "0:a:0", "-map_metadata", "0", "-vn", "-af", af) + codecList + listOf(outFile.absolutePath)).toTypedArray()
        }

        var session = FFmpegKit.executeWithArguments(args)
        if (!(ReturnCode.isSuccess(session.returnCode) && outFile.exists() && outFile.length() > 1024L) && command != StudioCommand.MAKE_TV && outputFormat != OutputFormat.MP4_TV) {
            if (outFile.exists()) outFile.delete()
            val t2Af = "aresample=async=1:first_pts=0,aformat=sample_fmts=fltp:channel_layouts=stereo,stereotools=mlev=1.12:slev=1.42:phase=10,extrastereo=m=1.65,alimiter=limit=0.97,${channelLayout.panFilter},$soxrChain"
            session = FFmpegKit.executeWithArguments((listOf("-y", "-err_detect", "ignore_err", "-i", song.path, "-map", "0:a:0", "-map_metadata", "0", "-vn", "-af", t2Af) + outputFormat.codecArgs.split(" ") + listOf(outFile.absolutePath)).toTypedArray())
        }
        if (!(ReturnCode.isSuccess(session.returnCode) && outFile.exists() && outFile.length() > 1024L) && command != StudioCommand.MAKE_TV && outputFormat != OutputFormat.MP4_TV) {
            if (outFile.exists()) outFile.delete()
            val t3Af = "aresample=48000:async=1:min_comp=0.001:max_soft_comp=100000000,aformat=sample_fmts=fltp:channel_layouts=stereo,${channelLayout.panFilter},alimiter=limit=0.97"
            session = FFmpegKit.executeWithArguments((listOf("-y", "-fflags", "+discardcorrupt+genpts", "-err_detect", "ignore_err", "-i", song.path, "-map", "0:a:0", "-map_metadata", "0", "-vn", "-af", t3Af) + outputFormat.codecArgs.split(" ") + listOf(outFile.absolutePath)).toTypedArray())
        }
        outDir.listFiles { f -> f.name.startsWith(".tmp_cover_") }?.forEach { it.delete() }
        val ok = ReturnCode.isSuccess(session.returnCode) && outFile.exists() && outFile.length() > 1024L
        if (!ok) {
            if (outFile.exists()) outFile.delete()
            val err = (session.output ?: "").lines().lastOrNull { it.contains("Error", true) || it.contains("Invalid", true) } ?: "FFmpeg exit ${session.returnCode}"
            return ConvertResult(false, "", err.take(90))
        }
        if (deleteOriginal && !song.isConverted && song.path != outFile.absolutePath) try { File(song.path).delete() } catch (_: Exception) {}
        return ConvertResult(true, outFile.absolutePath, "Saved: ${outFile.name}")
    }
}
