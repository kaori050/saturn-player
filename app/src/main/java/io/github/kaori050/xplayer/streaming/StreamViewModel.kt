package io.github.kaori050.xplayer.streaming

import io.github.kaori050.xplayer.R
import io.github.kaori050.xplayer.tr

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.schabi.newpipe.extractor.Page

data class StreamState(
    val library: StreamLibrary? = null,
    val saving: Boolean = false,
    val error: String? = null,
    val results: List<Song> = emptyList(),
    val loading: Boolean = false,
    val searched: Boolean = false,
    val more: Boolean = false,
    val notice: String? = null
)

class StreamViewModel(app: Application) : AndroidViewModel(app) {
    private val store = StreamStore(app)
    private val state = MutableStateFlow(StreamState())
    val ui = state.asStateFlow()
    private var searchJob: Job? = null
    private var term = ""
    private val cursors = mutableMapOf<Catalog, Page>()
    private val writes = Mutex()

    init { load() }

    fun load() {
        viewModelScope.launch {
            try {
                val library = withContext(Dispatchers.IO) { store.load() }
                state.value = state.value.copy(library = library, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.value = state.value.copy(error = tr(R.string.ui_cannot_open_collections_retry_79))
            }
        }
    }

    fun edit(change: (StreamLibrary) -> StreamLibrary) {
        viewModelScope.launch {
            writes.withLock {
                val old = state.value.library ?: return@withLock
                state.value = state.value.copy(saving = true, error = null)
                try {
                    val updated = withContext(Dispatchers.IO) { change(old).also(store::save) }
                    state.value = state.value.copy(library = updated, saving = false)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    state.value = state.value.copy(saving = false, error = tr(R.string.ui_cannot_save_changes_80))
                }
            }
        }
    }

    fun search(query: String, source: Catalog?) {
        if (query.isBlank()) return
        searchJob?.cancel()
        term = query.trim()
        cursors.clear()
        state.value = state.value.copy(results = emptyList(), searched = true)
        fetch(source?.let { listOf(it) } ?: Catalog.entries)
    }

    fun more() {
        if (!state.value.loading && cursors.isNotEmpty()) fetch(cursors.keys.toList())
    }

    private fun fetch(sources: List<Catalog>) {
        val query = term
        state.value = state.value.copy(loading = true, notice = null, more = false)
        searchJob = viewModelScope.launch {
            val failed = mutableListOf<String>()
            sources.map { source ->
                launch {
                    val next = cursors[source]
                    try {
                        val page = withTimeoutOrNull(30_000) { StreamHttp.run { StreamCatalog.search(source, query, next) } }
                            ?: throw java.io.IOException("Search timed out")
                        ensureActive()
                        cursors.remove(source)
                        page.more?.let { cursors[source] = it }
                        val combined = (state.value.results + page.songs).distinctBy { it.id }
                        state.value = state.value.copy(results = combined)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        ensureActive()
                        failed.add(source.label)
                    }
                }
            }.joinAll()
            ensureActive()
            state.value = state.value.copy(loading = false, more = cursors.isNotEmpty(),
                notice = if (failed.isEmpty()) null else tr(R.string.ui_no_response_from_81) + failed.joinToString())
        }
    }
}
