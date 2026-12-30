package io.github.kaori050.xplayer.library

import org.junit.Test
import java.io.File

class LibraryTest {
    private val a = Track("content://music/1", "Вечер", "Артист", "трек.flac", 245123)
    private val b = Track("content://music/2", "Вечер", "", "2.ape", 0)
    private val f = Folder("content://music/tree/1", "Music", listOf(a))
    private val g = Folder("content://music/tree/2", "Music", listOf(b))
    private val live = Album("Папка", f.uri, emptyList())
    private val manual = Album("В пути", null, listOf(b.uri, a.uri))
    private val library = MusicLibrary(albums = listOf(live, manual)).withFolder(f).withFolder(g)

    @Test fun emptyLibrary() {
        check(LibraryJson.decode(LibraryJson.encode(MusicLibrary())) == MusicLibrary())
    }

    @Test fun restart() {
        val temp = File.createTempFile("my-music", ".json")
        try {
            temp.writeText(LibraryJson.encode(library))
            val restored = LibraryJson.decode(temp.readText())
            check(restored == library)
            check(restored.current == g)
            check(restored.songs(restored.albums.last()) == listOf(b, a))
            check(restored.songs(restored.albums.first()) == listOf(a))
        } finally {
            temp.delete()
        }
    }

    @Test fun refresh() {
        val updated = library.withFolder(f.copy(tracks = emptyList()))
        check(updated.folders.size == 2)
        check(updated.songs(live).isEmpty())
        check(updated.songs(manual) == listOf(b))
        val restored = LibraryJson.decode(LibraryJson.encode(updated)).withFolder(f)
        check(restored.songs(manual) == listOf(b, a))
        check(restored.songs(live) == listOf(a))
    }

    @Test fun metadataRoundTripAndLegacyDefaults() {
        val oldJson="""{"version":1,"selected":"f","folders":[{"uri":"f","name":"Folder","tracks":[{"uri":"a","title":"A","artist":"X","file":"a.flac","duration":12}]}],"albums":[]}"""
        val old=LibraryJson.decode(oldJson)
        check(old.tracks.single().album=="")
        val t=a.copy(album="A",albumArtist="Artist",genre="Jazz",year=2020,trackNumber=2,disc=1,bytes=999,format="FLAC",added=123,modified=124)
        val newer=MusicLibrary(folders=listOf(f.copy(tracks=listOf(t))))
        check(LibraryJson.decode(LibraryJson.encode(newer))==newer)
    }

    @Test fun albumIndexAndSorting() {
        val first=a.copy(album="One",genre="Jazz",artist="Band",trackNumber=2)
        val second=b.copy(album="One",genre="Jazz",artist="Band",trackNumber=1)
        val index=LibraryIndex(MusicLibrary(folders=listOf(f.copy(tracks=listOf(first,second)))))
        check(index.albums.single().tracks==listOf(second,first))
        check(index.artists.single().tracks.size==2)
        check(index.genres.single().name=="Jazz")
        check(index.sorted(listOf(first,second),TrackSort.NUMBER,true)==listOf(first,second))
        check(index.matches(first,"jazz"))
    }

    @Test fun invalidData() {
        check(runCatching { LibraryJson.decode("{") }.isFailure)
        check(runCatching { LibraryJson.decode("""{"version":99,"folders":[],"albums":[],"selected":""}""") }.isFailure)
    }
}
