package io.github.kaori050.xplayer.library

import io.github.kaori050.xplayer.localLabel

enum class Category(private val rawLabel:String) {
    TRACKS("Tracks"), ALBUMS("Albums"), ARTISTS("Artists"), GENRES("Genres"),
    FOLDERS("Folders"), PLAYLISTS("Playlists"), FAVORITES("Favorites"), RECENT("Recently added");
    val label:String get()=localLabel(rawLabel)
}

enum class TrackSort(private val rawLabel:String) {
    TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), YEAR("Year"), DURATION("Duration"),
    ADDED("Date added"), NUMBER("Track number");
    val label:String get()=localLabel(rawLabel)
}

internal data class Group(val key:String,val name:String,val detail:String,val tracks:List<Track>)

internal class LibraryIndex(private val library:MusicLibrary) {
    val albums by lazy {
        library.tracks.groupBy { it.album.lowercase() to it.albumArtist.ifBlank { it.artist }.lowercase() }
            .map { (key,tracks) ->
                val first=tracks.first()
                Group("album:${key.first.length}:${key.first}${key.second}",first.album.ifBlank { localLabel("Unknown album") },
                    first.albumArtist.ifBlank { first.artist }.ifBlank { localLabel("Unknown artist") },tracks.sortedWith(albumOrder))
            }.sortedBy { it.name.lowercase() }
    }
    val artists by lazy { group("artist", { it.artist }, localLabel("Unknown artist")) }
    val genres by lazy { group("genre", { it.genre }, localLabel("Unknown genre")) }
    private fun group(prefix:String,value:(Track)->String,unknown:String)=library.tracks.groupBy { value(it).lowercase() }
        .map { (key,tracks) -> Group("$prefix:$key",value(tracks.first()).ifBlank { unknown },"",tracks) }
        .sortedBy { it.name.lowercase() }

    fun groups(category:Category):List<Group> = when(category) {
        Category.ALBUMS -> albums
        Category.ARTISTS -> artists
        Category.GENRES -> genres
        Category.FOLDERS -> library.folders.map { Group(it.uri,it.name,"",it.tracks) }
        Category.PLAYLISTS -> library.albums.filter { it.id!="xx-favorites" }.map { Group(it.id,it.name,"",library.songs(it)) }
        else -> emptyList()
    }

    fun matches(track:Track,query:String)=listOf(track.title,track.artist,track.album,track.albumArtist,track.genre,track.filename)
        .any { it.contains(query,ignoreCase=true) }
    fun sorted(tracks:List<Track>,sort:TrackSort,descending:Boolean):List<Track> {
        val cmp=when(sort) {
            TrackSort.TITLE -> compareBy<Track> { it.title.lowercase() }
            TrackSort.ARTIST -> compareBy<Track> { it.artist.lowercase() }
            TrackSort.ALBUM -> compareBy<Track> { it.album.lowercase() }
            TrackSort.YEAR -> compareBy<Track> { it.year }
            TrackSort.DURATION -> compareBy<Track> { it.durationMs }
            TrackSort.ADDED -> compareBy<Track> { it.added }
            TrackSort.NUMBER -> albumOrder
        }.thenBy { it.title.lowercase() }.thenBy { it.uri }
        return tracks.sortedWith(if(descending) cmp.reversed() else cmp)
    }

    companion object {
        val albumOrder=compareBy<Track>({ it.disc.takeIf { n -> n>0 } ?: 1 },{ it.trackNumber.takeIf { n -> n>0 } ?: Int.MAX_VALUE },{ it.title.lowercase() })
    }
}
