package io.github.kaori050.xplayer

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.kaori050.xplayer.streaming.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.*
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import io.github.kaori050.xplayer.library.*
import io.github.kaori050.xplayer.playback.PlaybackService

@UnstableApi
class MainActivity : ComponentActivity() {
    private var connection: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)
    private var playerError by mutableStateOf<String?>(null)
    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            playerError = if (controller?.currentMediaItem?.mediaId?.startsWith("stream:") == true)
                "Поток недоступен. Проверьте сеть или выберите другой результат."
            else "Не удалось воспроизвести файл. Проверьте доступ к папке и формат."
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING) playerError = null
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[MusicViewModel::class.java]
        val streaming = ViewModelProvider(this)[StreamViewModel::class.java]
        setContent {
            val state by model.ui.collectAsStateWithLifecycle()
            MaterialTheme(colorScheme = darkColorScheme(
                background = Color(0xFF131313), surface = Color(0xFF191919),
                surfaceContainerHigh = Color(0xFF282828), surfaceVariant = Color(0xFF323232),
                primary = Color(0xFFE2E2E2), onPrimary = Color(0xFF151515),
                secondaryContainer = Color(0xFF414141), onSecondaryContainer = Color.White,
                onBackground = Color(0xFFF2F2F2), onSurface = Color(0xFFF2F2F2),
                onSurfaceVariant = Color(0xFFB4B4B4), outline = Color(0xFF777777)
            )) {
                var online by rememberSaveable { mutableStateOf(false) }
                var settings by rememberSaveable { mutableStateOf(false) }
                if (settings) {
                    AlertDialog(
                        onDismissRequest = { settings = false },
                        title = { Text("Настройки") },
                        text = { Text("XX Player · " + BuildConfig.VERSION_NAME + "\nGPL-3.0-only") },
                        confirmButton = { TextButton({ settings = false }) { Text("Закрыть") } }
                    )
                }
                val screens = rememberSaveableStateHolder()
                Scaffold(bottomBar = { controller?.let { NowPlaying(it) } }) { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            PrimaryTabRow(selectedTabIndex = if (online) 1 else 0, modifier = Modifier.weight(1f)) {
                                Tab(!online, { online = false }, text = { Text("Моя музыка") })
                                Tab(online, { online = true }, text = { Text("Стримминг") })
                            }
                            IconButton({ settings = true }, Modifier.semantics { contentDescription = "Настройки" }) {
                                Text("⚙", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        playerError?.let { message ->
                            TextButton({
                                if (controller == null) connect()
                                playerError = null
                            }) { Text(message) }
                        }
                        screens.SaveableStateProvider(online) {
                            if (online) {
                                val streams by streaming.ui.collectAsStateWithLifecycle()
                                StreamingScreen(streaming, streams, controller)
                            } else MyMusic(state, model, controller)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ViewModelProvider(this)[MusicViewModel::class.java].checkAccess()
        connect()
    }

    private fun connect() {
        disconnect()
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        connection = future
        future.addListener({
            if (connection === future) {
                try {
                    controller = future.get().also { it.addListener(listener) }
                    playerError = null
                } catch (_: Exception) {
                    playerError = "Сервис недоступен. Нажмите, чтобы повторить."
                }
            }
        }, mainExecutor)
    }

    private fun disconnect() {
        controller?.removeListener(listener)
        controller = null
        val old = connection
        connection = null
        old?.let { MediaController.releaseFuture(it) }
    }

    override fun onStop() {
        disconnect()
        super.onStop()
    }
}
