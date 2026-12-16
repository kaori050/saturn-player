package io.github.kaori050.xplayer.library

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.IOException

internal class FolderScanner(private val context: Context) {
    private val resolver = context.contentResolver
    private val extensions = setOf("mp3", "flac", "alac", "ogg", "oga", "opus", "wav", "ape",
        "wma", "m4a", "aac", "aiff", "mp4", "mkv", "webm", "mov", "m4v", "wmv", "asf", "avi", "3gp")

    suspend fun scan(tree: Uri): Folder {
        resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val root = DocumentsContract.getTreeDocumentId(tree)
        val rootUri = DocumentsContract.buildDocumentUriUsingTree(tree, root)
        val label = resolver.query(rootUri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: root.substringAfterLast('/')
        val pending = ArrayDeque<String>()
        val seen = hashSetOf<String>()
        val tracks = mutableListOf<Track>()
        pending.add(root)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
        while (pending.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val parent = pending.removeFirst()
            if (!seen.add(parent)) continue
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
            val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException()
            cursor.use {
                if (it.extras.getBoolean(DocumentsContract.EXTRA_LOADING)) throw IOException()
                while (it.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val id = it.getString(0)
                    val name = it.getString(1) ?: id.substringAfterLast('/')
                    val mime = it.getString(2).orEmpty()
                    when {
                        mime == Document.MIME_TYPE_DIR -> pending.add(id)
                        mime.startsWith("audio/") || name.substringAfterLast('.', "").lowercase() in extensions -> {
                            val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                            readTrack(uri, name, mime)?.let(tracks::add)
                        }
                    }
                }
            }
        }
        return Folder(tree.toString(), label, tracks.distinctBy { it.uri }.sortedBy { it.title.lowercase() })
    }

    private fun readTrack(uri: Uri, filename: String, mime: String): Track? {
        var title = filename.substringBeforeLast('.')
        var artist = ""
        var duration = 0L
        try {
            MediaMetadataRetriever().use { reader ->
                reader.setDataSource(context, uri)
                fun tag(key: Int) = reader.extractMetadata(key)?.trim().orEmpty()
                if (mime.startsWith("video/") &&
                    tag(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes" &&
                    tag(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != "yes") return null
                title = tag(MediaMetadataRetriever.METADATA_KEY_TITLE).ifBlank { title }
                artist = tag(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                duration = tag(MediaMetadataRetriever.METADATA_KEY_DURATION).toLongOrNull() ?: 0L
            }
        } catch (e: SecurityException) {
            throw e
        } catch (_: Exception) {
            // Android may not recognize a format that FFmpeg can decode.
        }
        return Track(uri.toString(), title, artist, filename, duration)
    }
}
