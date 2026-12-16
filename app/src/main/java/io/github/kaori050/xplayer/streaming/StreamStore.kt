package io.github.kaori050.xplayer.streaming

import android.content.Context
import android.util.AtomicFile
import java.io.File

internal class StreamStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "streaming.json"))

    fun load(): StreamLibrary {
        if (!file.baseFile.exists() && !File(file.baseFile.path + ".bak").exists()) return StreamLibrary()
        return file.openRead().bufferedReader().use { StreamLibrary.decode(it.readText()) }
    }

    fun save(library: StreamLibrary) {
        val bytes = library.encode().toByteArray()
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            throw e
        }
    }
}
