package io.github.kaori050.xplayer.library

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal class MusicStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "my-music.json"))

    private fun <T> JSONArray.objects(read: (JSONObject) -> T) =
        List(length()) { read(getJSONObject(it)) }

    fun load(): MusicLibrary {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return MusicLibrary()
        val root = JSONObject(file.openRead().bufferedReader().use { it.readText() })
        require(root.getInt("version") == 1)
        return MusicLibrary(
            root.getJSONArray("folders").objects { f ->
                Folder(f.getString("uri"), f.getString("name"), f.getJSONArray("tracks").objects { t ->
                    Track(t.getString("uri"), t.getString("title"), t.getString("artist"),
                        t.getString("file"), t.getLong("duration"))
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

    fun save(library: MusicLibrary) {
        val root = JSONObject().put("version", 1).put("selected", library.selected)
        root.put("folders", JSONArray(library.folders.map { f ->
            JSONObject().put("uri", f.uri).put("name", f.name)
                .put("tracks", JSONArray(f.tracks.map { t ->
                    JSONObject().put("uri", t.uri).put("title", t.title)
                        .put("artist", t.artist).put("file", t.filename).put("duration", t.durationMs)
                }))
        }))
        root.put("albums", JSONArray(library.albums.map { a ->
            JSONObject().put("id", a.id).put("name", a.name)
                .put("folder", a.folderUri.orEmpty()).put("tracks", JSONArray(a.trackUris))
        }))
        val bytes = root.toString().toByteArray()
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
