package io.github.kaori050.xplayer.playback

import io.github.kaori050.xplayer.streaming.PlayerSources
import io.github.kaori050.xplayer.audio.*
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.AudioOffloadSupport
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val artwork by lazy { io.github.kaori050.xplayer.SessionArtwork(applicationContext) }
    private var session: MediaSession? = null
    private val files by lazy { LocalAudioResolver(applicationContext) }

    private val handler=Handler(Looper.getMainLooper())
    private val sleep=Runnable {
        session?.player?.pause()
        Sleep.until.value=0L
    }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val routes=object:AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices:Array<AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices:Array<AudioDeviceInfo>) = refresh()
    }
    private fun refresh() {
        val devices=audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        AudioBus.route(when {
            devices.any { it.type==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type==26 } -> "Bluetooth"
            devices.any { it.type in listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_USB_DEVICE) } -> "Наушники"
            else -> "Динамик"
        })
    }

    override fun onCreate() {
        super.onCreate()
        val prefs=getSharedPreferences("appearance",MODE_PRIVATE)
        val qualities=io.github.kaori050.xplayer.streaming.StreamQuality.entries
        val network=getSystemService(android.net.ConnectivityManager::class.java)
        io.github.kaori050.xplayer.streaming.StreamHttp.quality=qualities.firstOrNull { it.name==prefs.getString("quality","BALANCED") }
            ?: io.github.kaori050.xplayer.streaming.StreamQuality.BALANCED
        io.github.kaori050.xplayer.streaming.StreamHttp.metered={ network.isActiveNetworkMetered }
        val notifications = androidx.media3.session.DefaultMediaNotificationProvider.Builder(this)
            .setChannelName(io.github.kaori050.xplayer.R.string.app_name)
            .build()
        notifications.setSmallIcon(io.github.kaori050.xplayer.R.drawable.ic_notification)
        setMediaNotificationProvider(notifications)
        AudioBus.init(this)
        audio.registerAudioDeviceCallback(routes,handler)
        refresh()
        Sleep.schedule={ minutes ->
            handler.removeCallbacks(sleep)
            Sleep.until.value=if(minutes>0) System.currentTimeMillis()+minutes*60000L else 0L
            if(minutes>0) handler.postDelayed(sleep,minutes*60000L)
        }
        // Keep the software PCM chain active so EQ can be enabled mid-track.
        val renderers = object:NextRenderersFactory(this@PlaybackService) {
            override fun buildAudioSink(context:android.content.Context, enableFloatOutput:Boolean,
                enableAudioOutputPlaybackParams:Boolean):AudioSink =
                object:ForwardingAudioSink(DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf<AudioProcessor>(ToneProcessor()))
                    .build()) {
                    override fun supportsFormat(format:Format)=
                        getFormatSupport(format)!=AudioSink.SINK_FORMAT_UNSUPPORTED
                    override fun getFormatSupport(format:Format)=
                        if(format.sampleMimeType==MimeTypes.AUDIO_RAW) super.getFormatSupport(format)
                        else AudioSink.SINK_FORMAT_UNSUPPORTED
                    override fun getFormatOffloadSupport(format:Format)=AudioOffloadSupport.DEFAULT_UNSUPPORTED
                }
        }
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
                updateArtworkPriority()
            }

            override fun onPlaybackStateChanged(playbackState:Int) { updateArtworkPriority() }

            private fun updateArtworkPriority() {
                val current=player.currentMediaItem
                io.github.kaori050.xplayer.ArtworkPriority.waiting.value=
                    if(player.playbackState!=Player.STATE_READY && current?.mediaId?.startsWith("stream:")==true)
                        current.mediaMetadata.artworkUri?.toString()?.takeIf { it.startsWith("https://") }
                    else null
            }

            override fun onPlayerError(error: PlaybackException) {
                io.github.kaori050.xplayer.ArtworkPriority.waiting.value=null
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
        session = MediaSession.Builder(this, player).setBitmapLoader(artwork).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onDestroy() {
        audio.unregisterAudioDeviceCallback(routes)
        Sleep.schedule(0)
        Sleep.schedule={}
        session?.run {
            player.release()
            release()
        }
        session = null
        io.github.kaori050.xplayer.ArtworkPriority.waiting.value=null
        artwork.close()
        files.close()
        super.onDestroy()
    }
}

object Sleep {
    val until=MutableStateFlow(0L)
    var schedule:(Int)->Unit={}
}
