package io.github.kaori050.xplayer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.kaori050.xplayer.library.*
import io.github.kaori050.xplayer.streaming.*
import io.github.kaori050.xplayer.audio.*
import kotlinx.coroutines.*
import kotlin.math.*

import android.content.Intent
import android.net.Uri
import android.media.MediaMetadataRetriever
import android.media.MediaExtractor
import android.media.MediaFormat
import io.github.kaori050.xplayer.playback.Sleep

private fun MediaItem.online():Song? {
    if(!mediaId.startsWith("stream:")) return null
    val parts=mediaId.split(':',limit=3)
    return Song(Catalog.valueOf(parts[1]),parts[2],titleText,byline,(mediaMetadata.durationMs ?: 0L)/1000,
        mediaMetadata.artworkUri?.toString()?.takeIf { it.startsWith("https://") })
}

private const val LIKED="xx-favorites"
fun favorite(item:MediaItem,music:MusicViewModel,streams:StreamViewModel,onlyAdd:Boolean) {
    val song=item.online()
    if(song!=null) streams.edit { lib ->
        if(onlyAdd && lib.favorites.any { it.id==song.id }) lib else lib.toggle(song)
    } else {
        val existing=music.ui.value.library.albums.any { it.id==LIKED && item.mediaId in it.trackUris }
        if(!existing || !onlyAdd) music.change(LIKED,listOf(item.mediaId),existing)
    }
}

@Composable
fun PlayerMenu(p:Player,item:MediaItem,music:MusicViewModel,streams:StreamViewModel,panel:String,show:(String)->Unit) {
    if(panel.isEmpty() || panel=="eq") return
    val local by music.ui.collectAsStateWithLifecycle()
    val remote by streams.ui.collectAsStateWithLifecycle()
    val until by Sleep.until.collectAsStateWithLifecycle()
    val lib=remote.library
    val song=item.online()
    val liked=if(song!=null) lib?.favorites?.any { it.id==song.id }==true
        else local.library.albums.any { it.id==LIKED && item.mediaId in it.trackUris }
    val ready=if(song==null) local.ready && !local.busy else lib!=null && !remote.saving
    val context=LocalContext.current
    val haptic=LocalHapticFeedback.current
    val dismiss={ show("") }
    if(panel=="menu") {
        DropdownMenu(true,dismiss) {
            fun select(name:String)=show(name)
            DropdownMenuItem({ Text(tr(R.string.ui_equalizer_47)) },{ select("eq") })
            DropdownMenuItem({ Text(tr(R.string.ui_appearance_113)) },{ select("appearance") })
            DropdownMenuItem({ Text(if(liked) tr(R.string.ui_remove_from_favorites_49) else tr(R.string.ui_add_to_favorites_48)) },{
                favorite(item,music,streams,false)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                dismiss()
            },enabled=ready)
            DropdownMenuItem({ Text(tr(R.string.ui_add_to_playlist_50)) },{ select("add") },enabled=ready)
            DropdownMenuItem({ Text(tr(R.string.ui_repeat_51)+listOf(tr(R.string.ui_off_52),tr(R.string.ui_one_53),tr(R.string.ui_all_54))[p.repeatMode]) },{
                p.repeatMode=(p.repeatMode+1)%3
                dismiss()
            })
            DropdownMenuItem({ Text(tr(R.string.ui_track_info_55)) },{ select("info") })
            if(item.byline.isNotBlank()) DropdownMenuItem({ Text(tr(R.string.ui_go_to_artist_56)) },{ select("artist") })
            DropdownMenuItem({ Text(tr(R.string.ui_share_57)) },{
                val send=Intent(Intent.ACTION_SEND)
                if(song!=null) send.setType("text/plain").putExtra(Intent.EXTRA_TEXT,song.page)
                else send.setType("audio/*").putExtra(Intent.EXTRA_STREAM,Uri.parse(item.mediaId))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                runCatching { context.startActivity(Intent.createChooser(send,null)) }
                    .onFailure { show("shareError") }.onSuccess { dismiss() }
            })
            DropdownMenuItem({ Text(tr(R.string.ui_sleep_timer_58)+if(until>0) " · "+android.text.format.DateFormat.format("HH:mm",until) else "") },{ select("sleep") })
        }
        return
    }
    var name by remember(panel) { mutableStateOf("") }
    val saving=panel=="save" || panel=="add"
    val selected=remember(panel,item) { if(panel=="save") List(p.mediaItemCount) { p.getMediaItemAt(it) } else listOf(item) }
    val songs=selected.mapNotNull { it.online() }.distinctBy { it.id }
    val uris=selected.filter { !it.mediaId.startsWith("stream:") }.map { it.mediaId }.distinct()
    fun save(id:String?) {
        if(songs.isNotEmpty()) streams.edit { old ->
            old.copy(mixes=if(id==null) old.mixes+Mix(name.trim(),songs)
                else old.mixes.map { if(it.id==id) it.copy(songs=(it.songs+songs).distinctBy { track -> track.id }) else it })
        }
        if(uris.isNotEmpty()) {
            if(id==null) music.create(Album(name.trim(),null,uris)) else music.change(id,uris)
        }
        dismiss()
    }
    AlertDialog(dismiss,title={ Text(when(panel) {
        "shareError"->tr(R.string.ui_cannot_open_menu_64)
        "sleep"->tr(R.string.ui_sleep_timer_58)
        "info"->tr(R.string.ui_track_info_55)
        "artist"->item.byline
        else->if(panel=="save") tr(R.string.ui_save_queue_63) else tr(R.string.ui_add_to_playlist_50)
    }) },text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            when(panel) {
                "shareError"->Unit
                "sleep"->listOf(10,20,30,45,60,90,0).forEach { min ->
                    TextButton({ Sleep.schedule(min); dismiss() }) { Text(if(min==0) tr(R.string.ui_turn_off_59) else "$min min") }
                }
                "info"->Info(p,item,song)
                "artist"->{
                    val artistTracks=if(song==null) local.library.tracks.filter { it.artist==item.byline }.map {
                        MediaItem.Builder().setMediaId(it.uri).setUri(it.uri).setMediaMetadata(
                            androidx.media3.common.MediaMetadata.Builder().setArtworkUri(localArtwork(it.uri)).setTitle(it.title).setArtist(it.artist).setSubtitle(it.filename)
                                .setDurationMs(it.durationMs.takeIf { ms -> ms>0 }).build()).build()
                    } else (remote.results+lib?.favorites.orEmpty()+lib?.mixes.orEmpty().flatMap { it.songs }+song)
                        .distinctBy { it.id }.filter { it.author==item.byline }.map { it.item() }
                    if(song!=null) TextButton({ streams.search(item.byline,song.source); show("results") }) { Text(tr(R.string.ui_search_in_61)+song.source.label) }
                    artistTracks.forEachIndexed { i,t ->
                        TextButton({ p.setMediaItems(artistTracks,i,0); p.prepare(); p.play(); dismiss() }) { Thumbnail(t.artSource); Text(t.titleText) }
                    }
                }
                "results"->{
                    if(remote.loading) LinearProgressIndicator()
                    remote.notice?.let { Text(it) }
                    remote.error?.let { Text(it) }
                    remote.results.forEachIndexed { i,t ->
                        TextButton({ p.setMediaItems(remote.results.map { it.item() },i,0); p.prepare(); p.play(); dismiss() }) { Thumbnail(t.cover.orEmpty()); Text(t.title) }
                    }
                }
                else->{
                    OutlinedTextField(name,{ name=it.take(80) },label={ Text(tr(R.string.ui_new_collection_62)) },singleLine=true)
                    if(song!=null) lib?.mixes?.forEach { m ->
                        TextButton({ save(m.id) },enabled=ready) { Text(m.name) }
                    } else local.library.albums.filter { it.folderUri==null }.forEach { a ->
                        TextButton({ save(a.id) },enabled=ready) { Text(a.name) }
                    }
                }
            }
        }
    },confirmButton={ if(saving) TextButton({ save(null) },enabled=ready && name.isNotBlank()) { Text(tr(R.string.ui_create_19)) } },
        dismissButton={ TextButton(dismiss) { Text(tr(R.string.ui_close_3)) } })
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun Info(p:Player,item:MediaItem,song:Song?) {
    val context=LocalContext.current
    val details by produceState("",item) {
        value=withContext(Dispatchers.IO) {
            buildString {
                appendLine(item.titleText)
                if(item.byline.isNotBlank()) appendLine(item.byline)
                appendLine(song?.source?.label ?: tr(R.string.ui_local_file_60))
                if(song==null) {
                    val uri=Uri.parse(item.mediaId)
                    val mmr=MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(context,uri)
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { appendLine(it) }
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { appendLine(it) }
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { appendLine("${it/1000} kbps") }
                        if(android.os.Build.VERSION.SDK_INT>=31) {
                            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.let { appendLine("$it bit") }
                        }
                        context.contentResolver.openAssetFileDescriptor(uri,"r")?.use {
                            if(it.length>=0) appendLine(android.text.format.Formatter.formatFileSize(context,it.length))
                        }
                    } catch(_:Exception) { } finally { mmr.release() }
                }
            }
        }
    }
    Text(details)
    if(p.duration>0) Text(clock(p.duration))
    p.currentTracks.groups.filter { it.type==androidx.media3.common.C.TRACK_TYPE_AUDIO }.forEach { group ->
        for(i in 0 until group.length) if(group.isTrackSelected(i)) {
            val format=group.getTrackFormat(i)
            (format.codecs ?: format.sampleMimeType)?.let { Text(it) }
            if(format.sampleRate>0) Text("${format.sampleRate} Hz")
            if(song!=null && format.bitrate>0) Text("${format.bitrate/1000} kbps")
        }
    }
}
