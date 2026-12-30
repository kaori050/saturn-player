package io.github.kaori050.xplayer.library

import org.json.JSONArray
import org.json.JSONObject

internal object LibraryJson {
    private fun <T> JSONArray.objects(read: (JSONObject) -> T) =
        List(length()) { read(getJSONObject(it)) }

    fun decode(text: String): MusicLibrary {
        val root = JSONObject(text)
        require(root.getInt("version") == 1)
        return MusicLibrary(
            root.getJSONArray("folders").objects { f ->
                Folder(f.getString("uri"), f.getString("name"), f.getJSONArray("tracks").objects { t ->
                    Track(t.getString("uri"), t.getString("title"), t.getString("artist"),
                        t.getString("file"), t.getLong("duration"),
                        t.optString("album"), t.optString("albumArtist"), t.optString("genre"),
                        t.optInt("year"), t.optInt("trackNumber"), t.optInt("disc"),
                        t.optLong("bytes"), t.optString("format"), t.optLong("added"), t.optLong("modified"))
                })
            },
            root.getJSONArray("albums").objects { a ->
                val ids = a.getJSONArray("tracks")
                Album(a.getString("name"), a.optString("folder").ifEmpty { null },
                    List(ids.length()) { ids.getString(it) }, a.getString("id"))
            },
            root.getString("selected")
        )
    }

    fun encode(library: MusicLibrary): String {
        val root = JSONObject().put("version", 1).put("selected", library.selected)
        root.put("folders", JSONArray(library.folders.map { f ->
            JSONObject().put("uri", f.uri).put("name", f.name)
                .put("tracks", JSONArray(f.tracks.map { t ->
                    JSONObject().put("uri", t.uri).put("title", t.title)
                        .put("artist", t.artist).put("file", t.filename).put("duration", t.durationMs)
                        .put("album",t.album).put("albumArtist",t.albumArtist).put("genre",t.genre)
                        .put("year",t.year).put("trackNumber",t.trackNumber).put("disc",t.disc)
                        .put("bytes",t.bytes).put("format",t.format).put("added",t.added).put("modified",t.modified)
                }))
        }))
        root.put("albums", JSONArray(library.albums.map { a ->
            JSONObject().put("id", a.id).put("name", a.name)
                .put("folder", a.folderUri.orEmpty()).put("tracks", JSONArray(a.trackUris))
        }))
        return root.toString()
    }
}
