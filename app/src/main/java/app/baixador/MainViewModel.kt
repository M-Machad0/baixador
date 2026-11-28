package app.baixador

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UiState(
    val ready: Boolean = false,
    val initError: String? = null,
    val ytdlpVersion: String? = null,
    val updating: Boolean = false,

    val url: String = "",
    val analyzing: Boolean = false,
    val info: MediaInfo? = null,

    val mode: Mode = Mode.VIDEO,
    val height: Int? = null,
    val audioFormat: AudioFormat = AudioFormat.MP3,
    val gifStart: String = "0",
    val gifDuration: String = "10",
    val gifWidth: Int = 480,
    val gifFps: Int = 12,

    val downloading: Boolean = false,
    val progress: Float = 0f,
    val progressLine: String = "",

    val message: String? = null,
    val error: String? = null,
    val savedUri: Uri? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private var job: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Downloader.init(ctx)
                _state.update { it.copy(ready = true, ytdlpVersion = Downloader.version(ctx)) }
            } catch (e: Exception) {
                _state.update { it.copy(initError = "Falha ao preparar o app: ${e.message}") }
                return@launch
            }
            // O yt-dlp embutido envelhece rápido; atualiza sozinho uma vez por dia.
            if (Downloader.shouldAutoUpdate(ctx)) updateYtdlp(silent = true)
        }
    }

    fun onUrlChange(url: String) = _state.update {
        if (url == it.url) it else it.copy(url = url, info = null, error = null, message = null, savedUri = null)
    }

    fun setMode(mode: Mode) = _state.update { it.copy(mode = mode) }
    fun setHeight(h: Int) = _state.update { it.copy(height = h) }
    fun setAudioFormat(f: AudioFormat) = _state.update { it.copy(audioFormat = f) }
    fun setGifStart(v: String) = _state.update { it.copy(gifStart = v.filter { c -> c.isDigit() || c == '.' || c == ':' }) }
    fun setGifDuration(v: String) = _state.update { it.copy(gifDuration = v.filter { c -> c.isDigit() || c == '.' }) }
    fun setGifWidth(w: Int) = _state.update { it.copy(gifWidth = w) }
    fun setGifFps(f: Int) = _state.update { it.copy(gifFps = f) }

    fun analyze() {
        val url = _state.value.url.trim()
        if (url.isEmpty()) return
        job = viewModelScope.launch {
            _state.update { it.copy(analyzing = true, error = null, message = null, info = null, savedUri = null) }
            try {
                val info = withContext(Dispatchers.IO) { Downloader.analyze(url) }
                val defaultHeight = info.heights.firstOrNull { it <= 1080 } ?: info.heights.firstOrNull()
                // Vídeo curto (como os "GIFs" do X): já sugere o vídeo inteiro.
                val gifDuration = if (info.durationSec in 1..15) info.durationSec.toString() else "10"
                _state.update { it.copy(info = info, height = defaultHeight, gifStart = "0", gifDuration = gifDuration) }
            } catch (e: Exception) {
                _state.update { it.copy(error = friendlyError(e)) }
            } finally {
                _state.update { it.copy(analyzing = false) }
            }
        }
    }

    fun download() {
        val s = _state.value
        val url = s.url.trim()
        if (url.isEmpty() || s.downloading) return

        val gif = if (s.mode == Mode.GIF) {
            val start = parseTime(s.gifStart)
            val dur = s.gifDuration.toDoubleOrNull()
            if (start == null || dur == null || dur <= 0) {
                _state.update { it.copy(error = "Confira o início e a duração do GIF.") }
                return
            }
            if (dur > 30) {
                _state.update { it.copy(error = "Para o GIF, use no máximo 30 segundos (fica enorme acima disso).") }
                return
            }
            GifOptions(start, dur, s.gifWidth, s.gifFps)
        } else GifOptions(0.0, 10.0, s.gifWidth, s.gifFps)

        job = viewModelScope.launch {
            _state.update {
                it.copy(downloading = true, progress = 0f, progressLine = "Iniciando…", error = null, message = null, savedUri = null)
            }
            val workDir = File(ctx.cacheDir, "downloads/${System.currentTimeMillis()}")
            try {
                val uri = withContext(Dispatchers.IO) {
                    val file = Downloader.download(url, workDir, s.mode, s.height, s.audioFormat, gif) { p, line ->
                        _state.update { it.copy(progress = p, progressLine = describe(line)) }
                    }
                    _state.update { it.copy(progressLine = "Salvando…") }
                    MediaSaver.save(ctx, file, s.mode)
                }
                val where = when (s.mode) {
                    Mode.AUDIO -> "Salvo em Música/InBaixador"
                    Mode.GIF -> "GIF salvo na galeria (Imagens/InBaixador)"
                    Mode.VIDEO -> "Vídeo salvo na galeria (Filmes/InBaixador)"
                }
                _state.update { it.copy(message = where, savedUri = uri) }
            } catch (e: YoutubeDL.CanceledException) {
                _state.update { it.copy(message = "Download cancelado.") }
            } catch (e: Exception) {
                _state.update { it.copy(error = friendlyError(e)) }
            } finally {
                withContext(Dispatchers.IO) { workDir.deleteRecursively() }
                _state.update { it.copy(downloading = false) }
            }
        }
    }

    fun cancel() {
        Downloader.cancel()
    }

    fun updateYtdlp(silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(updating = true) }
            try {
                val status = withContext(Dispatchers.IO) { Downloader.update(ctx) }
                _state.update { it.copy(ytdlpVersion = Downloader.version(ctx)) }
                if (!silent) {
                    val msg = if (status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) "Motor de download já está na versão mais nova."
                    else "Motor de download atualizado."
                    _state.update { it.copy(message = msg, error = null) }
                }
            } catch (e: Exception) {
                if (!silent) _state.update { it.copy(error = "Não consegui atualizar: ${e.message}") }
            } finally {
                _state.update { it.copy(updating = false) }
            }
        }
    }

    fun clearMessages() = _state.update { it.copy(message = null, error = null) }

    /** Aceita "75", "75.5", "1:15" ou "1:02:03". */
    private fun parseTime(text: String): Double? {
        val parts = text.trim().split(":")
        if (parts.isEmpty() || parts.size > 3) return null
        var total = 0.0
        for (p in parts) total = total * 60 + (p.toDoubleOrNull() ?: return null)
        return total
    }

    private fun describe(line: String): String = when {
        line.contains("[Merger]") -> "Juntando vídeo e áudio…"
        line.contains("[ExtractAudio]") -> "Convertendo áudio…"
        line.contains("[VideoConvertor]") -> "Gerando o GIF…"
        line.contains("[download]") -> line.substringAfter("[download]").trim()
        else -> line.take(80)
    }

    private fun friendlyError(e: Exception): String {
        val raw = e.message.orEmpty()
        val last = raw.lineSequence().lastOrNull { it.contains("ERROR") } ?: raw.lineSequence().lastOrNull { it.isNotBlank() } ?: ""
        return when {
            "Unsupported URL" in raw -> "Esse link não é suportado. Cole o link de um post do X ou de um vídeo do YouTube."
            "Sign in to confirm" in raw || "not a bot" in raw ->
                "O YouTube pediu verificação anti-robô. Tente de novo mais tarde ou em outra rede (Wi-Fi/dados)."
            "No video could be found" in raw -> "Esse post do X não tem vídeo."
            "Private video" in raw || "protected" in raw.lowercase() -> "Esse vídeo é privado ou a conta é protegida."
            "Unable to resolve host" in raw || "Failed to resolve" in raw || "Network is unreachable" in raw -> "Sem internet."
            else -> "Deu erro: ${last.removePrefix("ERROR:").trim().ifEmpty { e.javaClass.simpleName }}\n\nSe for YouTube, tente “Atualizar motor”."
        }
    }
}
