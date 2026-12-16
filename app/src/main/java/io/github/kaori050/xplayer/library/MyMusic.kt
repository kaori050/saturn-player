package io.github.kaori050.xplayer.library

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
import androidx.compose.material3.*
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
    state: MusicState, model: MusicViewModel, player: Player?,
    playerError: String?, dismissPlayerError: () -> Unit
) {
    val library = state.library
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
            model.scan(uri)
        }
    }
    val enabled = state.ready && !state.busy
    BackHandler(enabled = album != null && !editing) { albumId = null }
    Scaffold(bottomBar = { if (player != null) NowPlaying(player) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Моя музыка", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = { model.draftTracks.clear(); editing = true }, enabled = enabled && library.tracks.isNotEmpty()) {
                    Text("+ Альбом")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { if (folder == null) picker.launch(null) else folderMenu = true },
                        enabled = enabled
                    ) { SingleLine(folder?.let { it.name + "  ▾" } ?: "Выбрать папку") }
                    DropdownMenu(expanded = folderMenu, onDismissRequest = { folderMenu = false }) {
                        library.folders.forEach { item ->
                            DropdownMenuItem(text = { SingleLine(item.name) }, onClick = {
                                folderMenu = false
                                albumId = null
                                model.select(item)
                            })
                        }
                        DropdownMenuItem(text = { Text("+ Добавить папку") }, onClick = {
                            folderMenu = false
                            picker.launch(null)
                        })
                    }
                }
                if (folder != null && album == null) {
                    TextButton(onClick = { model.scan(Uri.parse(folder.uri)) }, enabled = enabled) {
                        Text("Обновить")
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
                    Text("Вернуть доступ к папке «" + missing.name + "»")
                }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.error != null && !editing) {
                TextButton(onClick = { if (state.ready) model.dismissError() else model.load() }) {
                    Text(state.error + if (state.ready) " ×" else " · Повторить")
                }
            }
            if (playerError != null) TextButton(onClick = dismissPlayerError) { Text(playerError) }
            if (library.albums.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(album == null, { albumId = null }, { Text("Папка") }) }
                    items(library.albums, key = { it.id }) { item ->
                        FilterChip(album == item, { albumId = item.id }, { SingleLine(item.name) })
                    }
                }
            }
            if (tracks.isEmpty() && enabled) {
                Text(when {
                    album != null -> "Треки альбома недоступны. Обновите исходную папку."
                    folder == null -> "Выберите папку с музыкой. Вложенные папки тоже попадут в список."
                    else -> "В этой папке нет треков."
                }, Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (tracks.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text((album?.name ?: "Треки") + " · " + tracks.size, Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(enabled = player != null, onClick = { player?.playList(tracks, 0) }) {
                        Text("Слушать всё")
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
        if (id != null) albumId = id
    })
}

private fun Player.playList(tracks: List<Track>, index: Int) {
    val items = tracks.map { song ->
        MediaItem.Builder().setMediaId(song.uri).setUri(song.uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist).build())
            .build()
    }
    setMediaItems(items, index, 0L)
    prepare()
    play()
}

@Composable
private fun NowPlaying(player: Player) {
    var current by remember(player) { mutableStateOf(player.currentMediaItem) }
    var playing by remember(player) { mutableStateOf(player.playWhenReady && player.playbackState != Player.STATE_ENDED) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                current = player.currentMediaItem
                playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val song = current ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SingleLine(song.mediaMetadata.title?.toString().orEmpty()) }
            TextButton(onClick = {
                if (playing) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition(0)
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    player.play()
                }
            }) { Text(if (playing) "Пауза" else "Играть") }
        }
    }
}

@Composable
private fun SingleLine(value: String) {
    Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TrackRow(track: Track, selected: Boolean? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val seconds = track.durationMs / 1000
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (selected != null) Checkbox(selected, null, Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            SingleLine(track.title)
            Text(track.artist.ifBlank { track.filename }, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (track.durationMs > 0) "%d:%02d".format(seconds / 60, seconds % 60) else "—",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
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
        title = { Text("Новый альбом") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text("Название") },
                    singleLine = true, enabled = !state.busy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!byFolder, { byFolder = false }, { Text("Треки · " + checked.size) })
                    FilterChip(byFolder, { byFolder = true }, { Text("Папка") })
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
            }) { Text("Создать") }
        },
        dismissButton = { TextButton({ onClose(null) }, enabled = !state.busy) { Text("Отмена") } }
    )
}
