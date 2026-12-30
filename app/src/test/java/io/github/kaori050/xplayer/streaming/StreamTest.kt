package io.github.kaori050.xplayer.streaming

import org.junit.Test

class StreamTest {
    private val song = Song(Catalog.YT, "https://music.youtube.com/watch?v=abc", "Ночь", "X", 187)
    private val other = Song(Catalog.SC, "https://soundcloud.com/x/night", "Ночь", "X", 185)

    @Test fun roundTrip() {
        val library = StreamLibrary().toggle(song).create("В пути", song)
        val both = library.toggle(other, library.mixes.single().id)
        val json = both.encode()
        check("streamUrl" !in json && "googlevideo" !in json)
        check(StreamLibrary.decode(json) == both)
        check(StreamLibrary.decode(json).mixes.single().songs == listOf(song, other))
        check(StreamLibrary.decode(StreamLibrary().encode()) == StreamLibrary())
    }

    @Test fun independentLists() {
        val library = StreamLibrary().create("A", song).create("B", song).toggle(song)
        val updated = library.toggle(song, library.mixes.first().id)
        check(updated.mixes.first().songs.isEmpty())
        check(updated.mixes.last().songs == listOf(song))
        check(updated.favorites == listOf(song))
        check(updated.toggle(song.copy(title = "New title")).favorites.isEmpty())
        check(updated.toggle(other).favorites.size == 2)
    }

    @Test fun savedArtwork() {
        val covered = song.copy(cover = "https://cdn.example.org/album.jpg")
        val original = StreamLibrary().toggle(covered).create("Mix", covered)
        check(StreamLibrary.decode(original.encode()) == original)
        check(StreamLibrary.decode(original.encode().replace("https://cdn", "http://cdn"))
            .favorites.single().cover == null)
    }

    @Test fun preferModerateArtwork() {
        check(listOf(0, -1, 120, 640, 1920).minBy(::artworkScore) == 640)
        check(listOf(-1, 128, 512, 2048).minBy(::artworkScore) == 512)
    }

    @Test fun bitrate() {
        val opus = AudioLink("https://cdn/a", Encoding.OPUS, 64, false)
        val aac = AudioLink("https://cdn/b", Encoding.M4A, 96, true)
        val mp3 = AudioLink("https://cdn/c", Encoding.MP3, 128, false)
        check(chooseAudio(listOf(mp3, aac, opus.copy(kbps = 128), opus)) == opus)
        check(chooseAudio(listOf(opus.copy(kbps = 256), aac, mp3)) == aac)
        check(chooseAudio(listOf(mp3, aac.copy(kbps = 160), aac)) == aac)
        check(chooseAudio(listOf(mp3)) == mp3)
    }

    @Test fun qualitySelection() {
        val low=AudioLink("https://cdn/a",Encoding.OPUS,48,false)
        val high=AudioLink("https://cdn/b",Encoding.M4A,256,false)
        val medium=AudioLink("https://cdn/c",Encoding.OPUS,64,false)
        check(chooseAudio(listOf(high,medium,low),StreamQuality.DATA_SAVER)==low)
        check(chooseAudio(listOf(high,medium,low),StreamQuality.HIGH)==high)
        check(chooseAudio(listOf(high,medium,low),StreamQuality.AUTOMATIC)==medium)
    }

    @Test fun noInsecureUrl() {
        check(chooseAudio(emptyList()) == null)
        check(chooseAudio(listOf(AudioLink("http://cdn/a", Encoding.OPUS, 64, false))) == null)
    }
}
