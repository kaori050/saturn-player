package io.github.kaori050.xplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import io.github.kaori050.xplayer.streaming.StreamHttp
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Request
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

// Don't expose a URI pointing at audio as an image to external controllers.
internal fun localArtwork(uri: String): Uri = Uri.fromParts("saturnart", uri, null)

private const val MB = 1024 * 1024
internal val artwork = ArtworkLoader()

// Only the active streaming track is deferred, not cached images or unrelated list rows.
// MediaSession's bitmap request remains asynchronous and cannot block preparation.
internal object ArtworkPriority {
    val waiting = MutableStateFlow<String?>(null)
}

internal class ArtworkLoader(private val client: () -> okhttp3.OkHttpClient = { StreamHttp.client }) {
    private val pixels = object : LruCache<String, Bitmap>(16 * MB) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val encoded = object : LruCache<String, ByteArray>(6 * MB) {
        override fun sizeOf(key: String, value: ByteArray) = value.size
    }
    private val misses = LruCache<String, Long>(512)
    private val locks = Array(64) { Mutex() }
    val workers = Dispatchers.IO.limitedParallelism(3)
    private val http by lazy {
        client().newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
    }

    private suspend fun read(context: Context, source: String): ByteArray? {
        val uri = Uri.parse(source)
        return when (uri.scheme) {
            "content" -> MediaMetadataRetriever().use {
                it.setDataSource(context, uri)
                it.embeddedPicture
            }
            "https" -> {
                // Wait for audio preparation for an uncached current cover, bounded to
                // the stream resolution deadline. A canceled composition cancels its HTTP call.
                withTimeoutOrNull(26_000) { ArtworkPriority.waiting.first { it!=source } }
                suspendCancellableCoroutine { continuation ->
                    val call=http.newCall(Request.Builder().url(source).build())
                    continuation.invokeOnCancellation { call.cancel() }
                    call.enqueue(object: Callback {
                        override fun onFailure(call:Call,e:IOException) {
                            if(continuation.isActive) continuation.resume(null)
                        }
                        override fun onResponse(call:Call,response:Response) {
                            val bytes=runCatching {
                                response.use {
                                    if(!it.isSuccessful || it.body.contentLength()>4L*MB) null
                                    else it.body.source().let { stream ->
                                        if(stream.request(4L*MB+1)) null else stream.readByteArray()
                                    }
                                }
                            }.getOrNull()
                            if(continuation.isActive) continuation.resume(bytes)
                        }
                    })
                }
            }
            else -> null
        }
    }

    fun decode(bytes: ByteArray, edge: Int): Bitmap? {
        if (bytes.isEmpty() || bytes.size > 16 * MB) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        val side = maxOf(options.outWidth, options.outHeight)
        if (minOf(options.outWidth, options.outHeight) <= 0 || side > 32768) return null
        options.inJustDecodeBounds = false
        options.inSampleSize = 1
        while (side / options.inSampleSize > edge * 3 / 2) options.inSampleSize *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    fun cached(source: String, edge: Int): Bitmap? = pixels.get("$edge:$source")

    suspend fun load(context: Context, source: String, edge: Int): Bitmap? = withContext(workers) {
        if (source.isBlank()) return@withContext null
        locks[source.hashCode() and 63].withLock {
            ensureActive()
            cached(source, edge)?.let { return@withLock it }
            if ((misses.get(source) ?: 0L) > SystemClock.elapsedRealtime()) return@withLock null
            val bitmap = try {
                val data = encoded.get(source) ?: read(context, source)
                data?.let { bytes ->
                    decode(bytes, edge)?.also {
                        if (bytes.size <= 2 * MB) encoded.put(source, bytes)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (bitmap == null) misses.put(source, SystemClock.elapsedRealtime() + 30_000)
            else pixels.put("$edge:$source", bitmap)
            bitmap
        }
    }
}

@UnstableApi
internal class SessionArtwork(private val context: Context, private val loader: ArtworkLoader = artwork) : BitmapLoader {
    private val scope = CoroutineScope(SupervisorJob() + loader.workers)
    private val logo by lazy {
        val mark = BitmapFactory.decodeResource(context.resources, R.drawable.saturn_foreground,
            BitmapFactory.Options().apply { inScaled = false })
        Bitmap.createBitmap(mark.width, mark.height, Bitmap.Config.ARGB_8888).also {
            android.graphics.Canvas(it).apply {
                drawColor(android.graphics.Color.BLACK)
                drawBitmap(mark, 0f, 0f, null)
            }
        }
    }

    override fun supportsMimeType(mimeType: String) = mimeType.startsWith("image/")
    override fun decodeBitmap(data: ByteArray) = scope.future {
        runCatching { loader.decode(data, 512) }.getOrNull() ?: logo
    }

    override fun loadBitmap(uri: Uri) = scope.future {
        val source = when (uri.scheme) {
            "saturnart" -> uri.schemeSpecificPart.orEmpty().takeIf { it.startsWith("content://") }
            "https" -> uri.toString()
            else -> null
        }
        source?.let { loader.load(context, it, 512) } ?: logo
    }

    fun close() = scope.cancel()
}
