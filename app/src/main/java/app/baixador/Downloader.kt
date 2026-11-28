package app.baixador

import android.content.Context
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.Locale

enum class Mode(val label: String) { VIDEO("Vídeo"), AUDIO("Áudio"), GIF("GIF") }

enum class AudioFormat(val label: String, val ext: String) { M4A("M4A", "m4a"), MP3("MP3", "mp3") }

data class MediaInfo(
    val title: String,
    val uploader: String?,
    val thumbnail: String?,
    val durationSec: Int,
    /** Alturas de vídeo disponíveis (ex.: 2160, 1080, 720), da maior para a menor. */
    val heights: List<Int>,
)

data class GifOptions(val startSec: Double, val durationSec: Double, val width: Int, val fps: Int)

/** Tudo o que conversa com o yt-dlp fica aqui. Todas as funções bloqueiam: chame fora da thread principal. */
object Downloader {
    private const val PROCESS_ID = "baixador-download"
    private const val PREFS = "baixador"
    private const val KEY_LAST_UPDATE = "last_ytdlp_update"
    private const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000

    fun init(context: Context) {
        YoutubeDL.init(context)
        FFmpeg.init(context)
    }

    fun version(context: Context): String? = YoutubeDL.versionName(context) ?: YoutubeDL.version(context)

    /** YouTube muda com frequência e quebra o yt-dlp; atualizar resolve quase sempre. */
    fun update(context: Context): YoutubeDL.UpdateStatus? {
        val status = YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_UPDATE, System.currentTimeMillis()).apply()
        return status
    }

    fun shouldAutoUpdate(context: Context): Boolean {
        val last = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST_UPDATE, 0)
        return System.currentTimeMillis() - last > UPDATE_INTERVAL_MS
    }

    fun analyze(url: String): MediaInfo {
        val request = YoutubeDLRequest(url).addOption("--no-playlist")
        val info = YoutubeDL.getInfo(request)
        val heights = info.formats.orEmpty()
            .filter { it.vcodec != "none" && it.height > 0 }
            .map { it.height }
            .ifEmpty { if (info.height > 0) listOf(info.height) else emptyList() }
            .distinct()
            .sortedDescending()
        return MediaInfo(
            title = info.title ?: info.fulltitle ?: "Sem título",
            uploader = info.uploader,
            thumbnail = info.thumbnail,
            durationSec = info.duration,
            heights = heights,
        )
    }

    /**
     * Baixa para [outDir] e devolve o arquivo final.
     * [onProgress] recebe de 0 a 100 e a linha de status do yt-dlp.
     */
    fun download(
        url: String,
        outDir: File,
        mode: Mode,
        height: Int?,
        audioFormat: AudioFormat,
        gif: GifOptions,
        onProgress: (Float, String) -> Unit,
    ): File {
        outDir.mkdirs()
        val request = YoutubeDLRequest(url)
            .addOption("--no-playlist")
            .addOption("--no-mtime")
            .addOption("--newline")
            .addOption("-P", outDir.absolutePath)
            .addOption("-o", "%(title).70B [%(id)s].%(ext)s")

        when (mode) {
            Mode.VIDEO -> {
                val h = height?.let { "[height<=$it]" } ?: ""
                request
                    .addOption("-f", "bv*$h+ba/b$h/bv*+ba/b")
                    // Prefere H.264/AAC em MP4: toca em qualquer galeria e app.
                    .addOption("-S", "vcodec:h264,acodec:m4a,ext:mp4:m4a")
                    .addOption("--merge-output-format", "mp4")
            }

            Mode.AUDIO -> {
                request
                    .addOption("-f", "ba[ext=m4a]/ba/b")
                    .addOption("-x")
                    .addOption("--audio-format", audioFormat.ext)
                    .addOption("--audio-quality", "0")
                    .addOption("--embed-metadata")
            }

            Mode.GIF -> {
                val end = gif.startSec + gif.durationSec
                // Paleta gerada a partir do próprio trecho: GIF bem mais bonito e menor.
                val filter = "fps=${gif.fps},scale=${gif.width}:-2:flags=lanczos," +
                    "split[a][b];[a]palettegen=stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=4"
                request
                    // Não precisa de áudio, e uma resolução modesta basta para a conversão.
                    .addOption("-f", "bv*[height<=720]/b[height<=720]/bv*/b")
                    .addOption("--download-sections", "*${fmt(gif.startSec)}-${fmt(end)}")
                    .addOption("--recode-video", "gif")
                    .addOption("--postprocessor-args", "VideoConvertor+ffmpeg_o:-an -vf $filter -loop 0")
            }
        }

        YoutubeDL.execute(request, PROCESS_ID) { progress, _, line ->
            onProgress(progress.coerceIn(0f, 100f), line)
        }

        val wantedExt = when (mode) {
            Mode.VIDEO -> null
            Mode.AUDIO -> audioFormat.ext
            Mode.GIF -> "gif"
        }
        val files = outDir.listFiles().orEmpty().filter {
            it.isFile && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl")
        }
        return (files.filter { wantedExt == null || it.extension.equals(wantedExt, true) }.ifEmpty { files })
            .maxByOrNull { it.length() }
            ?: error("O download terminou, mas nenhum arquivo foi gerado.")
    }

    fun cancel() {
        YoutubeDL.destroyProcessById(PROCESS_ID)
    }

    private fun fmt(sec: Double) = String.format(Locale.US, "%.2f", sec)
}
