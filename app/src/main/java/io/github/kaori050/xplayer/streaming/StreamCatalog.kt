package io.github.kaori050.xplayer.streaming

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.soundcloud.linkHandler.SoundcloudSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

internal object StreamHttp {
    const val AGENT = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    val client by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS).followSslRedirects(false).build()
    }
}

private class ExtractorDownloader : Downloader() {
    private val http = StreamHttp.client.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()

    override fun execute(request: Request): Response {
        if (Thread.currentThread().isInterrupted) throw InterruptedIOException()
        val builder = okhttp3.Request.Builder().url(request.url())
        if (!request.url().startsWith("https://")) throw IOException("HTTPS required")
        builder.header("User-Agent", StreamHttp.AGENT)
        for ((key, values) in request.headers()) {
            builder.removeHeader(key)
            values.forEach { builder.addHeader(key, it) }
        }
        val method = request.httpMethod()
        val body = request.dataToSend()?.toRequestBody()
            ?: if (method in listOf("POST", "PUT", "PATCH")) ByteArray(0).toRequestBody() else null
        http.newCall(builder.method(method, body).build()).execute().use { result ->
            if (result.code == 429) throw ReCaptchaException("Rate limited", request.url())
            return Response(result.code, result.message, result.headers.toMultimap(),
                result.body.string(), result.request.url.toString())
        }
    }
}

internal data class Results(val songs: List<Song>, val more: Page?)

internal object StreamCatalog {
    init { NewPipe.init(ExtractorDownloader()) }

    private fun service(source: Catalog): StreamingService = when (source) {
        Catalog.YT -> ServiceList.YouTube
        Catalog.SC -> ServiceList.SoundCloud
    }

    fun search(source: Catalog, query: String, next: Page?): Results {
        val filter = when (source) {
            Catalog.YT -> YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
            Catalog.SC -> SoundcloudSearchQueryHandlerFactory.TRACKS
        }
        val search = service(source).getSearchExtractor(query, listOf(filter), "")
        val page = if (next == null) {
            search.fetchPage()
            search.initialPage
        } else search.getPage(next)
        val songs = page.items.filterIsInstance<StreamInfoItem>()
            .filter { it.url.startsWith("https://") }
            .map { Song(source, it.url, it.name, it.uploaderName.orEmpty(), it.duration,
                it.thumbnails.filter { image -> image.url.startsWith("https://") }
                    .minByOrNull { image -> artworkScore(image.width) }?.url) }
        return Results(songs, page.nextPage?.takeIf { Page.isValid(it) })
    }

    fun resolve(source: Catalog, page: String): AudioLink {
        val extractor = service(source).getStreamExtractor(page)
        extractor.fetchPage()
        val links = extractor.audioStreams.mapNotNull { audio ->
            if (!audio.isUrl) return@mapNotNull null
            val hls = when (audio.deliveryMethod) {
                DeliveryMethod.PROGRESSIVE_HTTP -> false
                DeliveryMethod.HLS -> true
                else -> return@mapNotNull null
            }
            val encoding = when (audio.format) {
                MediaFormat.OPUS, MediaFormat.WEBMA_OPUS -> Encoding.OPUS
                MediaFormat.M4A -> Encoding.M4A
                MediaFormat.MP3 -> Encoding.MP3
                else -> return@mapNotNull null
            }
            // Media3's HLS extractor does not handle Ogg/Opus segments.
            if (hls && audio.format == MediaFormat.OPUS) return@mapNotNull null
            val rate = audio.averageBitrate.takeIf { it > 0 } ?: (audio.bitrate / 1000)
            AudioLink(audio.content, encoding, rate, hls)
        }
        return chooseAudio(links) ?: throw IOException("No supported audio stream")
    }
}
