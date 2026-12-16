package io.github.kaori050.xplayer.playback

import io.github.kaori050.xplayer.streaming.PlayerSources
import androidx.media3.datasource.HttpDataSource
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val files by lazy { LocalAudioResolver(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        val renderers = NextRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val dataSources = ResolvingDataSource.Factory(DefaultDataSource.Factory(this), files)
        val player = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(PlayerSources(DefaultMediaSourceFactory(dataSources)))
            .setUseLazyPreparation(true)
            .setLoadControl(DefaultLoadControl.Builder()
                .setBufferDurationsMsForStreaming(10_000, 25_000, 1_000, 2_500)
                .build())
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        player.addListener(object : Player.Listener {
            private var retried: String? = null

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (mediaItem?.mediaId != retried) retried = null
            }

            override fun onPlayerError(error: PlaybackException) {
                val song = player.currentMediaItem
                val http = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                if (song != null && song.mediaId.startsWith("stream:") &&
                    http?.responseCode in setOf(401, 403, 410) && retried != song.mediaId) {
                    retried = song.mediaId
                    val position = player.currentPosition.coerceAtLeast(0)
                    val index = player.currentMediaItemIndex
                    player.replaceMediaItem(index, song)
                    player.seekTo(index, position)
                    player.prepare()
                    return
                }
                player.pause()
            }
        })
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        files.close()
        super.onDestroy()
    }
}
