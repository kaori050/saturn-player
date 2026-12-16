package io.github.kaori050.xplayer.library

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MusicState(
    val library: MusicLibrary = MusicLibrary(),
    val busy: Boolean = false,
    val ready: Boolean = false,
    val error: String? = null,
    val missingGrants: Set<String> = emptySet()
)

class MusicViewModel(app: Application) : AndroidViewModel(app) {
    private val store = MusicStore(app)
    private val scanner = FolderScanner(app)
    private val state = MutableStateFlow(MusicState())
    val ui = state.asStateFlow()

    // Keep large selections out of the activity saved-state Bundle.
    internal val draftTracks = mutableStateListOf<String>()

    init { load() }

    private fun missingGrants(library: MusicLibrary): Set<String> {
        val granted = getApplication<Application>().contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }.mapTo(hashSetOf()) { it.uri.toString() }
        return library.folders.map { it.uri }.filterNot { it in granted }.toSet()
    }

    fun checkAccess() {
        val snapshot = state.value
        if (!snapshot.ready || snapshot.busy) return
        viewModelScope.launch {
            val missing = withContext(Dispatchers.IO) { missingGrants(snapshot.library) }
            if (state.value === snapshot) state.value = snapshot.copy(missingGrants = missing)
        }
    }

    fun load() = update("Не удалось прочитать медиатеку", loading = true) { store.load() }

    fun scan(uri: Uri) = update("Не удалось открыть папку. Выберите её заново.") {
        it.withFolder(scanner.scan(uri))
    }

    fun select(folder: Folder) = update("Не удалось сохранить выбор") {
        it.copy(selected = folder.uri)
    }

    fun create(album: Album) = update("Не удалось сохранить альбом") {
        require(album.name.isNotBlank() && it.songs(album).isNotEmpty())
        it.copy(albums = it.albums + album)
    }

    fun change(id:String, uris:List<String>, remove:Boolean=false) = update("Не удалось обновить подборку") { lib ->
        val old=lib.albums.find { it.id==id && it.folderUri==null }
            ?: Album("Избранное",null,emptyList(),id)
        val next=if(remove) old.trackUris-uris.toSet() else (old.trackUris+uris).distinct()
        lib.copy(albums=lib.albums.filterNot { it.id==id }+old.copy(trackUris=next))
    }

    fun dismissError() { state.value = state.value.copy(error = null) }

    private fun update(message: String, loading: Boolean = false, change: suspend (MusicLibrary) -> MusicLibrary) {
        val old = state.value
        if (old.busy || (!loading && !old.ready)) return
        state.value = old.copy(busy = true, error = null)
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val next = change(old.library)
                    if (!loading) store.save(next)
                    MusicState(next, ready = true, missingGrants = missingGrants(next))
                }
                state.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = old.copy(error = message)
            }
        }
    }
}
