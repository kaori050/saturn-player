package io.github.kaori050.xplayer

import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.kaori050.xplayer.library.*

@Composable
internal fun About(library:MusicLibrary,close:()->Unit) {
    val context=LocalContext.current
    val index=remember(library) { LibraryIndex(library) }
    val root="https://github.com/kaori050/saturn-player"
    var licenses by remember { mutableStateOf(false) }
    fun open(url:String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url))) }
    }
    if(licenses) {
        val notices=remember { context.assets.open("licenses/NOTICES.md").bufferedReader().use { it.readText() } }
        AlertDialog({ licenses=false },title={ Text(tr(R.string.ui_open_source_licenses_146)) },text={
            Column(Modifier.verticalScroll(rememberScrollState())) { Text(notices) }
        },confirmButton={ TextButton({ licenses=false }) { Text(tr(R.string.ui_close_3)) } })
    }
    AlertDialog(close,title={ Text(tr(R.string.ui_about_143)) },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.saturn),null,Modifier.fillMaxWidth().height(116.dp))
            Text("Saturn Player",style=MaterialTheme.typography.headlineSmall)
            Text(BuildConfig.VERSION_NAME+" · GPL-3.0-only")
            Text(tr(R.string.ui_a_lightweight_music_player_for_android_154))
            HorizontalDivider()
            TextButton({ open(root) }) { Text(tr(R.string.ui_source_code_144)) }
            TextButton({ open("$root#readme") }) { Text(tr(R.string.ui_documentation_145)) }
            TextButton({ licenses=true }) { Text(tr(R.string.ui_open_source_licenses_146)) }
            TextButton({ open("$root/blob/main/CHANGELOG.md") }) { Text(tr(R.string.ui_changelog_147)) }
            HorizontalDivider()
            Text(tr(R.string.ui_developer_148),style=MaterialTheme.typography.titleMedium)
            TextButton({ open("https://github.com/kaori050") }) { Text("kaori050") }
            HorizontalDivider()
            Text(tr(R.string.ui_feedback_149),style=MaterialTheme.typography.titleMedium)
            TextButton({ open("$root/issues/new") }) { Text(tr(R.string.ui_report_a_bug_request_a_feature_150)) }
            TextButton({ open("$root/issues") }) { Text("GitHub Issues") }
            HorizontalDivider()
            Text(tr(R.string.ui_library_statistics_151),style=MaterialTheme.typography.titleMedium)
            val seconds=library.tracks.sumOf { it.durationMs.coerceAtLeast(0) }/1000
            val values=remember(library) { listOf(
                tr(R.string.ui_tracks_14) to library.tracks.size.toString(),
                tr(R.string.ui_albums_114) to index.albums.size.toString(),
                tr(R.string.ui_artists_115) to index.artists.size.toString(),
                tr(R.string.ui_genres_116) to index.genres.size.toString(),
                tr(R.string.ui_playlists_70) to library.albums.count { it.id!="xx-favorites" }.toString(),
                tr(R.string.ui_total_duration_152) to "%02d:%02d:%02d".format(seconds/3600,seconds/60%60,seconds%60),
                tr(R.string.ui_total_size_153) to Formatter.formatFileSize(context,library.tracks.sumOf { it.bytes })
            ) }
            if(library.tracks.any { it.bytes==0L || it.added==0L }) Text(tr(R.string.refresh_metadata),style=MaterialTheme.typography.bodySmall)
            values.forEach { (name,value) ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Text(name); Text(value) }
            }
        }
    },confirmButton={ TextButton(close) { Text(tr(R.string.ui_close_3)) } })
}
