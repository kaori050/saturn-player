package io.github.kaori050.xplayer.library

import android.content.Context
import android.util.AtomicFile
import java.io.File

internal class MusicStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "my-music.json"))

    fun load(): MusicLibrary {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return MusicLibrary()
        return file.openRead().bufferedReader().use { LibraryJson.decode(it.readText()) }
    }

    fun save(library: MusicLibrary) {
        val bytes = LibraryJson.encode(library).toByteArray()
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
