package io.github.kaori050.xplayer.library

import java.util.UUID

data class Track(
    val uri: String, val title: String, val artist: String,
    val filename: String, val durationMs: Long,
    val album: String = "", val albumArtist: String = "", val genre: String = "",
    val year: Int = 0, val trackNumber: Int = 0, val disc: Int = 0,
    val bytes: Long = 0, val format: String = "", val added: Long = 0, val modified: Long = 0
)
data class Folder(val uri: String, val name: String, val tracks: List<Track>)
data class Album(
    val name: String, val folderUri: String?, val trackUris: List<String>,
    val id: String = UUID.randomUUID().toString()
)
data class MusicLibrary(
    val folders: List<Folder> = emptyList(),
    val albums: List<Album> = emptyList(),
    val selected: String = ""
) {
    val current get() = folders.find { it.uri == selected } ?: folders.firstOrNull()
    val tracks by lazy { folders.flatMap { it.tracks }.distinctBy { it.uri } }
    private val byUri by lazy { tracks.associateBy { it.uri } }

    fun songs(album: Album): List<Track> = if (album.folderUri != null) {
        folders.find { it.uri == album.folderUri }?.tracks.orEmpty()
    } else album.trackUris.mapNotNull { byUri[it] }

    fun withFolder(folder: Folder) = copy(
        folders = folders.filterNot { it.uri == folder.uri } + folder,
        selected = folder.uri
    )
}
