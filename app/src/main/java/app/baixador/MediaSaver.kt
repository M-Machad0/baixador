package app.baixador

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import java.io.File
import java.io.IOException

/** Copia o arquivo baixado para a galeria (vídeo e GIF) ou para Músicas (áudio). */
object MediaSaver {
    private const val FOLDER = "InBaixador"

    fun save(context: Context, file: File, mode: Mode): Uri {
        val ext = file.extension.lowercase()
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)

        val (collection, mimeType, relativePath) = when {
            ext == "gif" -> Triple(
                MediaStore.Images.Media.getContentUri(volume),
                "image/gif",
                "${Environment.DIRECTORY_PICTURES}/$FOLDER",
            )
            mode == Mode.AUDIO -> Triple(
                MediaStore.Audio.Media.getContentUri(volume),
                mime ?: "audio/mp4",
                "${Environment.DIRECTORY_MUSIC}/$FOLDER",
            )
            else -> Triple(
                MediaStore.Video.Media.getContentUri(volume),
                mime ?: "video/mp4",
                "${Environment.DIRECTORY_MOVIES}/$FOLDER",
            )
        }

        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("Não foi possível criar o arquivo na galeria.")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            } ?: throw IOException("Não foi possível gravar na galeria.")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    fun mimeOf(context: Context, uri: Uri): String = context.contentResolver.getType(uri) ?: "*/*"
}
