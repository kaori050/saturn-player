package io.github.kaori050.xplayer

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.*
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    override fun attachBaseContext(newBase:android.content.Context) { super.attachBaseContext(Language.wrap(newBase)) }
    private var connection: ListenableFuture<MediaController>? = null
    private var controller by mutableStateOf<MediaController?>(null)
    private var playerError by mutableStateOf<String?>(null)
    private val listener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            playerError = if (controller?.currentMediaItem?.mediaId?.startsWith("stream:") == true)
                tr(R.string.ui_stream_unavailable_check_your_network_or_try_ano_27)
            else tr(R.string.ui_cannot_play_file_check_folder_access_and_format_26)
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
            val prefs=remember { getSharedPreferences("appearance",MODE_PRIVATE) }
            var theme by remember { mutableIntStateOf(prefs.getInt("theme",0)) }
            var style by remember { mutableStateOf(PlayerStyle.entries.firstOrNull { it.name==prefs.getString("style","SATURN") } ?: PlayerStyle.SATURN) }
            var appearance by rememberSaveable { mutableStateOf(false) }
            val dark=theme==2 || (theme==0 && androidx.compose.foundation.isSystemInDarkTheme())
            val colors=if(dark) darkColorScheme(
                background=Color(0xFF101010),surface=Color(0xFF1B1B1B),
                primary=Color.White,onPrimary=Color(0xFF101010),
                onBackground=Color.White,onSurface=Color.White,
                surfaceContainer=Color(0xff202020),surfaceContainerHigh=Color(0xff282828),
                surfaceContainerHighest=Color(0xff343434),surfaceContainerLow=Color(0xff181818),
                surfaceContainerLowest=Color(0xff101010),surfaceTint=Color.Transparent,
                secondary=Color.White, onPrimaryContainer=Color.White, error=Color.White,
                onSurfaceVariant=Color.White,secondaryContainer=Color(0xFF414141),onSecondaryContainer=Color.White
            ) else lightColorScheme(
                background=Color(0xFFF2F2F2),surface=Color.White,
                primary=Color(0xFF101010),onPrimary=Color.White,
                onBackground=Color(0xFF101010),onSurface=Color(0xFF101010),
                onSurfaceVariant=Color(0xFF858585),secondaryContainer=Color(0xFFDEDEDE),onSecondaryContainer=Color.Black
            )
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window,window.decorView).apply {
                    isAppearanceLightStatusBars=!dark
                    isAppearanceLightNavigationBars=!dark
                }
            }
            MaterialTheme(colorScheme=colors) {
                var online by rememberSaveable { mutableStateOf(false) }
                var settings by rememberSaveable { mutableStateOf(false) }
                var about by rememberSaveable { mutableStateOf(false) }
                var accounts by rememberSaveable { mutableStateOf(false) }
                var languages by rememberSaveable { mutableStateOf(false) }
                if(languages) AlertDialog({ languages=false },title={ Text(localLabel("Language")) },text={
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Language.options.forEach { (tag,label) ->
                            TextButton({ Language.set(this@MainActivity,tag); languages=false; settings=false; recreate() }) { Text(label+if(Language.selected(this@MainActivity)==tag) " ✓" else "") }
                        }
                    }
                },confirmButton={ TextButton({ languages=false }) { Text(localLabel("Close")) } })
                var quality by remember { mutableStateOf(StreamQuality.entries.firstOrNull { it.name==prefs.getString("quality","BALANCED") } ?: StreamQuality.BALANCED) }
                SideEffect { StreamHttp.quality=quality }
                if(about) About(state.library) { about=false }
                if(accounts) StreamingAccounts { accounts=false }
                if(appearance) AppearancePicker(theme,style,{ theme=it; prefs.edit().putInt("theme",it).apply() },
                    { style=it; prefs.edit().putString("style",it.name).apply() },{ appearance=false })
                if (settings) {
                    AlertDialog(
                        onDismissRequest = { settings = false },
                        title = { Text(tr(R.string.ui_settings_2)) },
                        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                            androidx.compose.foundation.Image(
                                androidx.compose.ui.res.painterResource(R.drawable.saturn),
                                getString(R.string.app_name),
                                Modifier.fillMaxWidth().height(132.dp),
                                contentScale=androidx.compose.ui.layout.ContentScale.Crop
                            )
                            Text(getString(R.string.app_name) + " · " + BuildConfig.VERSION_NAME + "\nGPL-3.0-only",
                                Modifier.padding(top=14.dp))
                            TextButton({
                                theme=(theme+1)%3
                                prefs.edit().putInt("theme",theme).apply()
                            }) { Text(tr(R.string.ui_theme_7)+listOf(tr(R.string.ui_system_4),tr(R.string.ui_light_5),tr(R.string.ui_dark_6))[theme]) }
                            TextButton({ settings=false; appearance=true }) { Text(localLabel("Appearance")+" · "+style.label) }
                            TextButton({ quality=StreamQuality.entries[(quality.ordinal+1)%StreamQuality.entries.size]
                                prefs.edit().putString("quality",quality.name).apply() }) { Text(localLabel("Streaming quality")+" · "+quality.label) }
                            TextButton({ settings=false; languages=true }) { Text(localLabel("Language")) }
                            TextButton({ settings=false; accounts=true }) { Text(tr(R.string.ui_streaming_services_142)) }
                            TextButton({ settings=false; about=true }) { Text(tr(R.string.ui_about_143)) }
                        } },
                        confirmButton = { TextButton({ settings = false }) { Text(tr(R.string.ui_close_3)) } }
                    )
                }
                val screens = rememberSaveableStateHolder()
                var hasTrack by remember { mutableStateOf(false) }
                var equalizer by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                Scaffold { padding ->
                    Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).padding(bottom=if(hasTrack) 94.dp else 0.dp)) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            PrimaryTabRow(selectedTabIndex = if (online) 1 else 0, modifier = Modifier.weight(1f)) {
                                Tab(!online, { online = false }, text = { Text(tr(R.string.ui_my_music_0)) })
                                Tab(online, { online = true }, text = { Text(tr(R.string.ui_streaming_1)) })
                            }
                            IconButton({ appearance = true },Modifier.semantics { contentDescription = tr(R.string.ui_appearance_113) }) {
                                Text("◐",style=MaterialTheme.typography.titleLarge)
                            }
                            IconButton({ settings = true }, Modifier.semantics { contentDescription = tr(R.string.ui_settings_2) }) {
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
                controller?.let { PlayerOverlay(it,model,streaming,playerError,{ equalizer=true },style) { present -> hasTrack=present } }
                if(equalizer) androidx.compose.ui.window.Dialog({ equalizer=false },
                    androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
                    EqualizerScreen { equalizer=false }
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
                    playerError = tr(R.string.ui_service_unavailable_tap_to_retry_28)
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
