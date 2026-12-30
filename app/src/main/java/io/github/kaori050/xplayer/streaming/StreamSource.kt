package io.github.kaori050.xplayer.streaming

import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.*
import androidx.media3.exoplayer.upstream.Allocator
import kotlinx.coroutines.*
import kotlinx.coroutines.android.asCoroutineDispatcher
import java.io.IOException

internal fun Song.item(): MediaItem = MediaItem.Builder().setMediaId(id)
    .setUri(Uri.Builder().scheme("xxstream").authority(source.name).appendQueryParameter("page", page).build())
    .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(author)
        .setDurationMs(seconds.takeIf { it>0 }?.times(1000L)).setArtworkUri(cover?.let { Uri.parse(it) } ?: Uri.parse("saturnart:logo")).build())
    .build()

@UnstableApi
internal class PlayerSources(private val local: MediaSource.Factory) : MediaSource.Factory by local {
    private val network by lazy {
        OkHttpDataSource.Factory(StreamHttp.client).setUserAgent(StreamHttp.AGENT)
    }

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val uri = requireNotNull(mediaItem.localConfiguration).uri
        if (uri.scheme != "xxstream") return local.createMediaSource(mediaItem)
        return StreamSource(mediaItem, uri, network)
    }
}

/** Resolve on preparation, never while building the queue. Keep signed URLs out of the session. */
@UnstableApi
private class StreamSource(
    private val original: MediaItem,
    private val uri: Uri,
    private val network: OkHttpDataSource.Factory
) : CompositeMediaSource<Unit>() {
    private var child: MediaSource? = null
    private var pending: Job? = null
    private var failure: IOException? = null

    override fun getMediaItem() = original

    override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
        super.prepareSourceInternal(mediaTransferListener)
        val dispatcher = Handler(checkNotNull(Looper.myLooper())).asCoroutineDispatcher()
        pending = CoroutineScope(dispatcher).launch {
            try {
                val link = withTimeoutOrNull(30_000) {
                    StreamHttp.run {
                        val source = Catalog.valueOf(requireNotNull(uri.authority))
                        StreamCatalog.resolve(source, requireNotNull(uri.getQueryParameter("page")))
                    }
                } ?: throw IOException("Stream resolution timed out")
                ensureActive()
                val direct = original.buildUpon().setUri(link.url)
                    .setMimeType(if (link.hls) MimeTypes.APPLICATION_M3U8 else MimeTypes.AUDIO_UNKNOWN)
                    .build()
                val resolved = DefaultMediaSourceFactory(network).createMediaSource(direct)
                child = resolved
                prepareChildSource(Unit, resolved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = IOException("Unable to resolve audio", e)
            }
        }
    }

    override fun maybeThrowSourceInfoRefreshError() {
        failure?.let { throw it }
        super.maybeThrowSourceInfoRefreshError()
    }

    override fun onChildSourceInfoRefreshed(childSourceId: Unit, mediaSource: MediaSource, newTimeline: Timeline) {
        refreshSourceInfo(object : ForwardingTimeline(newTimeline) {
            override fun getWindow(index: Int, window: Timeline.Window, projectionUs: Long): Timeline.Window =
                super.getWindow(index, window, projectionUs).apply { mediaItem = original }
        })
    }

    override fun createPeriod(id: MediaSource.MediaPeriodId, allocator: Allocator, startPositionUs: Long) =
        checkNotNull(child).createPeriod(id, allocator, startPositionUs)

    override fun releasePeriod(mediaPeriod: MediaPeriod) = checkNotNull(child).releasePeriod(mediaPeriod)

    override fun releaseSourceInternal() {
        pending?.cancel()
        pending = null
        super.releaseSourceInternal()
        child = null
        failure = null
    }
}
