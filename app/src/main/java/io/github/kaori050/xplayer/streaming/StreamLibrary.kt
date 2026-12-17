package io.github.kaori050.xplayer.streaming

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class Catalog(val label: String) { YT("YouTube Music"), SC("SoundCloud") }

data class Song(
    val source: Catalog, val page: String, val title: String, val author: String, val seconds: Long, val cover:String?=null
) {
    val id get() = "stream:${source.name}:$page"
}

data class Mix(val name: String, val songs: List<Song>, val id: String = UUID.randomUUID().toString())

data class StreamLibrary(
    val favorites: List<Song> = emptyList(),
    val mixes: List<Mix> = emptyList()
) {
    fun create(name: String, song: Song?): StreamLibrary {
        require(name.isNotBlank())
        return copy(mixes = mixes + Mix(name.trim(), listOfNotNull(song)))
    }

    fun toggle(song: Song, mixId: String? = null): StreamLibrary {
        fun List<Song>.changed() = if (any { it.id == song.id }) filterNot { it.id == song.id } else this + song
        return if (mixId == null) copy(favorites = favorites.changed())
        else copy(mixes = mixes.map { if (it.id == mixId) it.copy(songs = it.songs.changed()) else it })
    }

    fun encode(): String {
        fun entries(songs: List<Song>) = JSONArray(songs.map {
            JSONObject().put("source", it.source.name).put("page", it.page)
                .put("title", it.title).put("author", it.author).put("seconds", it.seconds).put("cover",it.cover)
        })
        return JSONObject().put("version", 1).put("favorites", entries(favorites))
            .put("mixes", JSONArray(mixes.map {
                JSONObject().put("id", it.id).put("name", it.name).put("songs", entries(it.songs))
            })).toString()
    }

    companion object {
        fun decode(json: String): StreamLibrary {
            val root = JSONObject(json)
            require(root.getInt("version") == 1)
            fun songs(array: JSONArray) = List(array.length()) { index ->
                val t = array.getJSONObject(index)
                Song(Catalog.valueOf(t.getString("source")), t.getString("page"),
                    t.getString("title"), t.getString("author"), t.getLong("seconds"),t.optString("cover").takeIf { it.startsWith("https://") })
            }
            val mixes = root.getJSONArray("mixes")
            return StreamLibrary(songs(root.getJSONArray("favorites")), List(mixes.length()) { i ->
                val m = mixes.getJSONObject(i)
                Mix(m.getString("name"), songs(m.getJSONArray("songs")), m.getString("id"))
            })
        }
    }
}

internal enum class Encoding { OPUS, M4A, MP3 }
internal data class AudioLink(val url: String, val encoding: Encoding, val kbps: Int, val hls: Boolean)

// Prefer 64 kb/s Opus or 96 kb/s AAC. Keep high-rate renditions as a last resort.
internal fun chooseAudio(links: List<AudioLink>): AudioLink? = links
    .filter { it.url.startsWith("https://") }
    .minWithOrNull(compareBy<AudioLink>(
        { it.kbps > 160 }, { it.encoding.ordinal },
        { if (it.kbps <= 0) 1000 else kotlin.math.abs(it.kbps - if (it.encoding == Encoding.OPUS) 64 else 96) },
        { it.hls }
    ))

// Prefer an image near 640px. A missing width is less useful than any measured image.
internal fun artworkScore(width: Int): Int =
    if (width <= 0) Int.MAX_VALUE else kotlin.math.abs(width - 640)
