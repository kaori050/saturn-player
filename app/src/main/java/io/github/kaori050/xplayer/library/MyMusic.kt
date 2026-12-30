package io.github.kaori050.xplayer.library

import io.github.kaori050.xplayer.R
import io.github.kaori050.xplayer.tr

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.platform.LocalContext
import io.github.kaori050.xplayer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import android.content.Context
import androidx.compose.material3.*
import io.github.kaori050.xplayer.ThemedChip as FilterChip
import io.github.kaori050.xplayer.ThemedDialog as AlertDialog
import io.github.kaori050.xplayer.ThemedTextButton as TextButton
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import java.util.UUID

@Composable
fun MyMusic(
    state: MusicState, model: MusicViewModel, player: Player?
) {
    val library = state.library
    val context=LocalContext.current
    val preferences=remember { context.getSharedPreferences("library-view",Context.MODE_PRIVATE) }
    var category by rememberSaveable { mutableStateOf(Category.FOLDERS) }
    var groupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var browsingFolders by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var folderMenu by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var albumId by rememberSaveable { mutableStateOf<String?>(null) }
    val album = library.albums.find { it.id == albumId }
    val folder = library.current
    val tracks = remember(library, album) {
        if (album != null) library.songs(album) else folder?.tracks.orEmpty()
    }
    val picker = rememberLauncherForActivityResult(OpenDocumentTree()) { uri ->
        if (uri != null) {
            albumId = null
            category=Category.FOLDERS
            browsingFolders=false
            groupKey=null
            model.scan(uri)
        }
    }
    val enabled = state.ready && !state.busy
    BackHandler(enabled = album != null && !editing) { albumId = null }
    val tokens=designTokens
    Column(Modifier.fillMaxSize().padding(horizontal = tokens.spacing.edge)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(R.string.ui_library_8), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { model.draftTracks.clear(); editing = true }, enabled = enabled && library.tracks.isNotEmpty()) {
                Text(tr(R.string.ui_album_9))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { if (folder == null) picker.launch(null) else folderMenu = true },
                    enabled = enabled
                ) { SingleLine(folder?.let { it.name + "  ▾" } ?: tr(R.string.ui_choose_folder_10)) }
                DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                    library.folders.forEach { item ->
                        DropdownMenuItem(text = { SingleLine(item.name) }, onClick = {
                            folderMenu = false
                            albumId = null
                            category=Category.FOLDERS; browsingFolders=false; query=""; groupKey=null
                            model.select(item)
                        })
                    }
                    DropdownMenuItem(text = { Text(tr(R.string.ui_add_folder_11)) }, onClick = {
                        folderMenu = false
                        picker.launch(null)
                    })
                }
            }
            if (folder != null && album == null) {
                TextButton(onClick = { model.scan(Uri.parse(folder.uri)) }, enabled = enabled) {
                    Text(tr(R.string.ui_refresh_12))
                }
            }
        }
        val missing = remember(library, album, state.missingGrants) {
            val ids = album?.trackUris?.toHashSet().orEmpty()
            library.folders.firstOrNull { source ->
                source.uri in state.missingGrants && when {
                    album == null -> source.uri == folder?.uri
                    album.folderUri != null -> source.uri == album.folderUri
                    else -> source.tracks.any { it.uri in ids }
                }
            }
        }
        if (missing != null) {
            TextButton(enabled = enabled, onClick = { picker.launch(Uri.parse(missing.uri)) }) {
                Text(tr(R.string.ui_restore_folder_access_24) + missing.name + "»")
            }
        }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.error != null && !editing) {
            TextButton(onClick = { if (state.ready) model.dismissError() else model.load() }) {
                Text(state.error + if (state.ready) " ×" else tr(R.string.ui_retry_25))
            }
        }
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            items(Category.entries) { choice ->
                FilterChip(category==choice,{ category=choice; browsingFolders=choice==Category.FOLDERS; groupKey=null; albumId=null; query="" },{ Text(choice.label) })
            }
        }
        ThemedSearchBar(query,{ query=it; groupKey=null },Modifier.fillMaxWidth(),hint=tr(R.string.ui_search_library_129))
        if(tokens.library==LibraryStyle.SLEEVE && category==Category.FOLDERS && !browsingFolders && query.isBlank() && albumId==null &&
            with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp()>650.dp } && library.tracks.isNotEmpty()) {
            val collection=remember(library) { LibraryIndex(library).albums.take(10) }
            if(collection.isNotEmpty()) {
                Text(tr(R.string.ui_albums_114),style=MaterialTheme.typography.titleLarge,modifier=Modifier.padding(top=6.dp))
                LazyRow(horizontalArrangement=Arrangement.spacedBy(tokens.spacing.gap)) {
                    items(collection,key={ it.key }) { group ->
                        ThemedAlbumCard(group.name,group.detail,group.tracks.firstOrNull()?.uri.orEmpty(),true,
                            { category=Category.ALBUMS; groupKey=group.key },Modifier.width(136.dp))
                    }
                }
            }
        }
        if(category!=Category.FOLDERS || browsingFolders || query.isNotBlank()) {
            IndexedLibrary(library,category,query,groupKey,{ groupKey=it },preferences,player,Modifier.weight(1f))
        } else {
        if (library.albums.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(album == null, { albumId = null }, { Text(tr(R.string.ui_folder_13)) }) }
                items(library.albums, key = { it.id }) { item ->
                    FilterChip(album == item, { albumId = item.id }, { SingleLine(if(item.id=="xx-favorites") io.github.kaori050.xplayer.localLabel("Favorites") else item.name) })
                }
            }
        }
        if (tracks.isEmpty() && enabled) {
            Text(when {
                album != null -> tr(R.string.ui_album_tracks_unavailable_refresh_the_source_fold_23)
                folder == null -> tr(R.string.ui_choose_a_music_folder_subfolders_are_included_22)
                else -> tr(R.string.ui_no_tracks_in_this_folder_21)
            }, Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (tracks.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((album?.name ?: tr(R.string.ui_tracks_14)) + " · " + tracks.size, Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                ThemedButton(enabled = player != null, onClick = { player?.playList(tracks, 0) }) {
                    Text(tr(R.string.ui_play_all_16))
                }
            }
            key(albumId, folder?.uri) {
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(tracks, key = { _, track -> track.uri }) { index, track ->
                        TrackRow(track, enabled = player != null) { player?.playList(tracks, index) }
                    }
                }
            }
        }
    }
    }
    if (editing && state.ready) AlbumDialog(state, model.draftTracks, model::create, onClose = { id ->
        model.draftTracks.clear()
        editing = false
        if (id != null) { category=Category.FOLDERS; browsingFolders=false; query=""; albumId = id }
    })
}

internal fun Player.playList(tracks: List<Track>, index: Int) {
    val items = tracks.map { song ->
        MediaItem.Builder().setMediaId(song.uri).setUri(song.uri)
            .setMediaMetadata(MediaMetadata.Builder().setArtworkUri(io.github.kaori050.xplayer.localArtwork(song.uri)).setTitle(song.title).setArtist(song.artist).setAlbumTitle(song.album).setAlbumArtist(song.albumArtist).setGenre(song.genre).setSubtitle(song.filename).setDurationMs(song.durationMs.takeIf { it>0 }).build())
            .build()
    }
    setMediaItems(items, index, 0L)
    prepare()
    play()
}

@Composable
private fun SingleLine(value: String) {
    Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TrackRow(track: Track, selected: Boolean? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val seconds=track.durationMs/1000
    ThemedTrackRow(track.title,track.artist.ifBlank { track.filename },track.uri,
        if(track.durationMs>0) "%d:%02d".format(seconds/60,seconds%60) else "—",enabled,selected,onClick)
}

@Composable
private fun AlbumDialog(state: MusicState, checked: SnapshotStateList<String>, save: (Album) -> Unit, onClose: (String?) -> Unit) {
    val library = state.library
    val id = rememberSaveable { UUID.randomUUID().toString() }
    var name by rememberSaveable { mutableStateOf("") }
    var byFolder by rememberSaveable { mutableStateOf(false) }
    var folderUri by rememberSaveable { mutableStateOf(library.current?.uri) }
    val selection = remember(checked.toList()) { checked.toHashSet() }
    val hasSongs = if (byFolder) library.folders.any { it.uri == folderUri && it.tracks.isNotEmpty() }
        else checked.isNotEmpty()
    LaunchedEffect(library, id) { if (library.albums.any { it.id == id }) onClose(id) }
    AlertDialog(
        onDismissRequest = { if (!state.busy) onClose(null) },
        title = { Text(tr(R.string.ui_new_album_17)) },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text(tr(R.string.ui_name_18)) },
                    singleLine = true, enabled = !state.busy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!byFolder, { byFolder = false }, { Text(tr(R.string.ui_tracks_15) + checked.size) })
                    FilterChip(byFolder, { byFolder = true }, { Text(tr(R.string.ui_folder_13)) })
                }
                if (state.error != null) Text(state.error)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    if (byFolder) {
                        items(library.folders, key = { it.uri }) { item ->
                            Row(Modifier.fillMaxWidth().clickable { folderUri = item.uri }.padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(folderUri == item.uri, null, Modifier.padding(end = 12.dp))
                                SingleLine(item.name + " · " + item.tracks.size)
                            }
                        }
                    } else {
                        items(library.tracks, key = { it.uri }) { song ->
                            val marked = song.uri in selection
                            TrackRow(song, marked) {
                                if (marked) checked.remove(song.uri) else checked.add(song.uri)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && hasSongs && !state.busy, onClick = {
                save(Album(name.trim(), if (byFolder) folderUri else null,
                    if (byFolder) emptyList() else checked.toList(), id))
            }) { Text(tr(R.string.ui_create_19)) }
        },
        dismissButton = { TextButton({ onClose(null) }, enabled = !state.busy) { Text(tr(R.string.ui_cancel_20)) } }
    )
}

@Composable
private fun IndexedLibrary(library:MusicLibrary,category:Category,query:String,key:String?,select:(String?)->Unit,
    prefs:android.content.SharedPreferences,player:Player?,modifier:Modifier) {
    val index=remember(library) { LibraryIndex(library) }
    val tokens=designTokens
    val defaultGrid=tokens.library in listOf(LibraryStyle.DISC,LibraryStyle.RECORD,LibraryStyle.SLEEVE,LibraryStyle.TILES)
    var gridChoice by remember { mutableStateOf<Boolean?>(if(prefs.contains("grid")) prefs.getBoolean("grid",false) else null) }
    val grid=gridChoice ?: defaultGrid
    var menu by remember { mutableStateOf(false) }
    var sort by remember(category) {
        mutableStateOf(TrackSort.entries.firstOrNull { it.name==prefs.getString("sort:"+category.name,null) }
            ?: when(category) { Category.RECENT -> TrackSort.ADDED; Category.ALBUMS -> TrackSort.NUMBER; else -> TrackSort.TITLE })
    }
    var desc by remember(category) { mutableStateOf(prefs.getBoolean("descending:"+category.name,category==Category.RECENT)) }
    val groups=remember(index,category,query) {
        val entries=if(query.isBlank()) index.groups(category) else
            listOf(Category.ALBUMS,Category.ARTISTS,Category.GENRES,Category.PLAYLISTS,Category.FOLDERS)
                .flatMap(index::groups)
        entries.filter { query.isBlank() || it.name.contains(query,true) || it.detail.contains(query,true) }
    }
    val selected=groups.firstOrNull { it.key==key }
    val tracks=remember(index,category,selected,query,sort,desc) {
        val source=selected?.tracks ?: when {
            query.isNotBlank() -> library.tracks.filter { index.matches(it,query) }
            category==Category.FAVORITES -> library.albums.find { it.id=="xx-favorites" }?.let(library::songs).orEmpty()
            category==Category.TRACKS || category==Category.RECENT -> library.tracks
            else -> emptyList()
        }
        index.sorted(source,sort,desc)
    }
    val sortedGroups=remember(groups,sort,desc) {
        val comparator=when(sort) {
            TrackSort.TITLE,TrackSort.ALBUM -> compareBy<Group> { it.name.lowercase() }
            TrackSort.ARTIST -> compareBy<Group> { it.detail.lowercase() }
            TrackSort.YEAR -> compareBy<Group> { it.tracks.minOfOrNull { t -> t.year } ?: 0 }
            TrackSort.DURATION -> compareBy<Group> { it.tracks.sumOf { t -> t.durationMs } }
            TrackSort.ADDED -> compareBy<Group> { it.tracks.maxOfOrNull { t -> t.added } ?: 0L }
            TrackSort.NUMBER -> compareBy<Group> { it.tracks.minOfOrNull { t -> t.trackNumber } ?: 0 }
        }.thenBy { it.name.lowercase() }
        groups.sortedWith(if(desc) comparator.reversed() else comparator)
    }
    val listing=selected==null && groups.isNotEmpty()
    BackHandler(key!=null) { select(null) }
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            if(selected!=null) TextButton({ select(null) }) { Text("‹") }
            Text(selected?.name ?: category.label,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
            if(listing && category==Category.ALBUMS) TextButton({ gridChoice=!grid; prefs.edit().putBoolean("grid",!grid).apply() }) { Text(if(grid) tr(R.string.ui_list_130) else tr(R.string.ui_grid_131)) }
            Box {
                TextButton({ menu=true }) { Text(tr(R.string.ui_sort_132)) }
                DropdownMenu(menu,{ menu=false }) {
                    TrackSort.entries.forEach { option ->
                        DropdownMenuItem({ Text(option.label+if(sort==option) " ✓" else "") },{ sort=option; prefs.edit().putString("sort:"+category.name,option.name).apply(); menu=false })
                    }
                    DropdownMenuItem({ Text(if(desc) tr(R.string.ui_descending_133) else tr(R.string.ui_ascending_134)) },{ desc=!desc; prefs.edit().putBoolean("descending:"+category.name,desc).apply(); menu=false })
                }
            }
        }
        if(selected!=null && category==Category.ALBUMS && tokens.library!=LibraryStyle.SIMPLE) {
            ThemedSurfaceRow(selected=true) {
                ThemedArtwork(selected.tracks.firstOrNull()?.uri.orEmpty(),Modifier.size(64.dp),edgePx=320,album=true)
                Column(Modifier.weight(1f).padding(start=tokens.spacing.gap)) {
                    Text(selected.name,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(selected.detail,style=MaterialTheme.typography.bodySmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        if(tracks.isNotEmpty()) Row {
            TextButton({ player?.shuffleModeEnabled=false; player?.playList(tracks,0) },enabled=player!=null) { Text(tr(R.string.ui_play_all_16)) }
            TextButton({ player?.shuffleModeEnabled=true; player?.playList(tracks,tracks.indices.random()) },enabled=player!=null) { Text(tr(R.string.ui_shuffle_41)) }
        }
        if(listing && grid && category==Category.ALBUMS && query.isBlank()) {
            LazyVerticalGrid(GridCells.Adaptive(if(tokens.library==LibraryStyle.SLEEVE) 155.dp else 130.dp),Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                items(sortedGroups,key={ it.key }) { group ->
                    ThemedAlbumCard(group.name,group.detail,group.tracks.firstOrNull()?.uri.orEmpty(),true,{ select(group.key) })
                }
            }
        } else LazyColumn(Modifier.weight(1f)) {
            if(listing) items(sortedGroups,key={ it.key }) { group ->
                ThemedAlbumCard(group.name,group.detail.ifBlank { Language.quantity(R.plurals.track_count,group.tracks.size) },
                    group.tracks.firstOrNull()?.uri.orEmpty(),false,{ select(group.key) })
            }
            if(selected!=null && category==Category.ARTISTS) {
                val albums=index.albums.filter { album -> album.tracks.any { t -> t.artist.equals(selected.name,true) } }
                items(albums,key={ it.key }) { a ->
                    TextButton({ player?.playList(a.tracks,0) },enabled=player!=null) { Thumbnail(a.tracks.firstOrNull()?.uri.orEmpty()); SingleLine(a.name) }
                }
            }
            itemsIndexed(tracks,key={ _,track -> "track:"+track.uri }) { i,track ->
                TrackRow(track,enabled=player!=null) { player?.playList(tracks,i) }
            }
            if(groups.isEmpty() && tracks.isEmpty()) item { Text(tr(R.string.ui_no_tracks_135),Modifier.padding(vertical=20.dp)) }
        }
    }
}
