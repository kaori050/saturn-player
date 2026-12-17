package io.github.kaori050.xplayer.streaming

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import io.github.kaori050.xplayer.SaturnText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player

@Composable
internal fun StreamingScreen(vm: StreamViewModel, state: StreamState, player: Player?) {
    var section by rememberSaveable { mutableStateOf("search") }
    var query by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf<Catalog?>(null) }
    var adding by remember { mutableStateOf<Song?>(null) }
    var creating by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val library = state.library
    val mix = library?.mixes?.find { it.id == section }
    val favorites = remember(library) { library?.favorites.orEmpty().mapTo(hashSetOf()) { it.id } }
    val songs = when (section) {
        "search" -> state.results
        "favorites" -> library?.favorites.orEmpty()
        else -> mix?.songs.orEmpty()
    }
    fun submit() {
        focus.clearFocus()
        vm.search(query, source)
    }
    BackHandler(section != "search" && !creating && adding == null) { section = "search" }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).imePadding()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(section == "search", { section = "search" }, { Text("Поиск") }) }
            item { FilterChip(section == "favorites", { section = "favorites" }, { Text("Избранное") }) }
            item { TextButton({ creating = true }, enabled = library != null) { Text("+ Плейлист") } }
            items(library?.mixes.orEmpty(), key = { it.id }) { list ->
                FilterChip(section == list.id, { section = list.id }, { Text(list.name) })
            }
        }
        if (state.error != null) {
            TextButton({ if (library == null) vm.load() }) { Text(state.error) }
        }
        if (section == "search") {
            OutlinedTextField(query, { query = it.take(160) }, Modifier.fillMaxWidth(),
                placeholder = { Text("Трек или исполнитель") }, singleLine = true,
                trailingIcon = { TextButton({ submit() }, enabled = query.isNotBlank()) { Text("Найти") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submit() }))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf<Catalog?>(null) + Catalog.entries) { provider ->
                    FilterChip(source == provider, { source = provider }, { Text(provider?.label ?: "Все") })
                }
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.notice?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(mix?.name ?: "Избранное", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton({ player?.startSongs(songs, 0) }, enabled = player != null && songs.isNotEmpty()) {
                    Text("Слушать всё")
                }
            }
        }
        if (songs.isEmpty()) {
            val hint = when {
                section != "search" -> "Добавьте треки из поиска с помощью ♥ или +"
                state.loading || state.notice != null -> ""
                state.searched -> "Треки не найдены"
                else -> "Введите название и нажмите «Найти»"
            }
            if (hint.isNotEmpty()) Text(hint, Modifier.padding(vertical = 18.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        key(section) {
            LazyColumn(Modifier.weight(1f)) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val liked = song.id in favorites
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clickable(enabled = player != null) {
                            focus.clearFocus()
                            player?.startSongs(if (section == "search") listOf(song) else songs,
                                if (section == "search") 0 else index)
                        }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            io.github.kaori050.xplayer.Thumbnail(song.cover.orEmpty())
                            Column(Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(song.author, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                val time = if (song.seconds > 0) "%d:%02d".format(song.seconds / 60, song.seconds % 60) else "—"
                                Text(song.source.label + " · " + time, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton({ vm.edit { it.toggle(song) } }, enabled = library != null && !state.saving,
                            modifier = Modifier.semantics {
                                contentDescription = if (liked) "Убрать из избранного" else "В избранное"
                            }) { Text(if (liked) "♥" else "♡", fontSize = 23.sp) }
                        IconButton({ adding = song }, enabled = library != null && !state.saving,
                            modifier = Modifier.semantics { contentDescription = "Изменить плейлисты" }) {
                            Text(if (mix == null) "+" else "⋯", fontSize = 23.sp)
                        }
                    }
                }
                if (section == "search" && state.more) item {
                    TextButton(vm::more, Modifier.fillMaxWidth()) { Text("Ещё результаты") }
                }
            }
        }
    }

    val song = adding
    if (creating) {
        var name by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { creating = false },
            title = { Text("Новый плейлист") },
            text = { OutlinedTextField(name, { name = it.take(64) }, singleLine = true, label = { Text("Название") }) },
            confirmButton = {
                TextButton({
                    val title = name.trim()
                    vm.edit { it.create(title, song) }
                    creating = false
                    adding = null
                }, enabled = name.isNotBlank() && !state.saving) { Text("Создать") }
            },
            dismissButton = { TextButton({ creating = false }) { Text("Отмена") } })
    } else if (song != null && library != null) {
        AlertDialog(onDismissRequest = { adding = null }, title = { Text("Плейлисты") },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    item { TextButton({ creating = true }) { Text("+ Новый плейлист") } }
                    items(library.mixes, key = { it.id }) { list ->
                        val included = list.songs.any { it.id == song.id }
                        Row(Modifier.fillMaxWidth().clickable(enabled = !state.saving) {
                            vm.edit { it.toggle(song, list.id) }
                        }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(included, null, Modifier.padding(end = 12.dp))
                            Text(list.name)
                        }
                    }
                }
            },
            confirmButton = { TextButton({ adding = null }) { Text("Готово") } })
    }
}

private fun Player.startSongs(songs: List<Song>, index: Int) {
    setMediaItems(songs.map { it.item() }, index, 0L)
    prepare()
    play()
}
