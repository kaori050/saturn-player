package io.github.kaori050.xplayer

import android.graphics.Bitmap
import android.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.test.platform.app.InstrumentationRegistry
import io.github.kaori050.xplayer.streaming.Catalog
import io.github.kaori050.xplayer.streaming.Song
import io.github.kaori050.xplayer.streaming.item
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test

@UnstableApi
class ArtworkTest {
    @Test fun streamCovers() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val encoded = ByteArrayOutputStream()
        Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
            compress(Bitmap.CompressFormat.PNG, 100, encoded)
        }
        val requests = AtomicInteger()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            requests.incrementAndGet()
            val path = chain.request().url.encodedPath
            val body = if (path == "/valid") encoded.toByteArray() else byteArrayOf(1, 2)
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (path == "/missing") 404 else 200).message("fixture")
                .body(body.toResponseBody()).build()
        }.build()
        val loader = ArtworkLoader { client }
        val session = SessionArtwork(context, loader)
        val song = Song(Catalog.YT, "https://example.org/song", "One", "Artist", 60)
        fun cover(url: String?) = checkNotNull(session.loadBitmapFromMetadata(
            song.copy(cover = url).item().mediaMetadata)).get(10, TimeUnit.SECONDS)
        try {
            val url = "https://example.org/valid"
            val results = listOf(160, 960, 160).map { edge ->
                async { checkNotNull(loader.load(context, url, edge)) }
            }.awaitAll()
            check(results[0].width < results[1].width && results[0] === results[2])
            check(cover(url).getPixel(0, 0) == Color.CYAN)
            check(requests.get() == 1)
            val logo = cover(null)
            check(logo.getPixel(0, 0) == Color.BLACK)
            check(cover("https://example.org/missing").sameAs(logo))
            check(cover("https://example.org/corrupt").sameAs(logo))
            check(cover("https://example.org/corrupt").sameAs(logo))
            check(requests.get() == 3)
        } finally {
            session.close()
        }
    }
}
