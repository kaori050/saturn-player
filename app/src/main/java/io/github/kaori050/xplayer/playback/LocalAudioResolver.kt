package io.github.kaori050.xplayer.playback

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.CountDownLatch

/** Runs on Media3 loader threads. Keep one seekable conversion for reopens and seeks. */
@UnstableApi
internal class LocalAudioResolver(private val context: Context) : ResolvingDataSource.Resolver {
    private val resolver = context.contentResolver
    private var cached: Pair<Uri, File>? = null
    private var closed = false

    override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
        val uri = dataSpec.uri
        try {
            synchronized(this) {
                if (closed) throw InterruptedIOException()
                cached?.let { (source, file) ->
                    if (source == uri && file.isFile) return dataSpec.withUri(Uri.fromFile(file))
                }
            }
            if (!requiresConversion(uri)) return dataSpec
            val file = convert(uri)
            synchronized(this) {
                if (closed) {
                    file.delete()
                    throw InterruptedIOException()
                }
                cached?.second?.delete()
                cached = uri to file
            }
            return dataSpec.withUri(Uri.fromFile(file))
        } catch (e: RuntimeException) {
            throw IOException("Cannot open local audio", e)
        } catch (e: LinkageError) {
            throw IOException("Native audio decoder unavailable", e)
        }
    }

    private fun requiresConversion(uri: Uri): Boolean {
        val name = when (uri.scheme) {
            "file" -> uri.lastPathSegment
            "content" -> {
                if (resolver.getType(uri) in legacyTypes) return true
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment
            }
            else -> throw IOException("Expected a local content:// or file:// URI")
        }
        return name?.substringAfterLast('.')?.lowercase() in legacyExtensions
    }

    private fun convert(uri: Uri): File {
        val input = if (uri.scheme == "content") {
            FFmpegKitConfig.getSafParameterForRead(context, uri)
        } else {
            File(requireNotNull(uri.path)).absolutePath
        }
        val output = File.createTempFile("xx-audio-", ".flac", context.cacheDir)
        val done = CountDownLatch(1)
        var keep = false
        try {
            val args = arrayOf(
                "-nostdin", "-v", "error", "-y", "-protocol_whitelist", "file,saf",
                "-i", input, "-map", "0:a:0", "-vn", "-sn", "-dn",
                "-c:a", "flac", "-compression_level", "0", output.absolutePath
            )
            val job = FFmpegKit.executeWithArgumentsAsync(args, { done.countDown() })
            try {
                done.await()
            } catch (e: InterruptedException) {
                FFmpegKit.cancel(job.sessionId)
                Thread.currentThread().interrupt()
                throw InterruptedIOException("Audio conversion cancelled")
            }
            if (!ReturnCode.isSuccess(job.returnCode) || output.length() == 0L) {
                throw IOException("FFmpeg could not convert this audio track")
            }
            keep = true
            return output
        } finally {
            if (!keep) output.delete()
        }
    }

    @Synchronized
    fun close() {
        closed = true
        cached?.second?.delete()
        cached = null
    }

    private companion object {
        val legacyExtensions = setOf("ape", "wma", "asf", "wmv")
        val legacyTypes = setOf("audio/ape", "audio/x-ape", "audio/x-ms-wma", "video/x-ms-asf", "video/x-ms-wmv")
    }
}
