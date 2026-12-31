package io.github.henry753951.airplayremote.platform

import java.io.File
import java.io.IOException

/**
 * The app log: the last [limit] lines in memory and in [file]. A new line is added to the end of the file. The file is
 * written again only when it has two times more lines than the limit, so one line does not cost one full write.
 */
class LogBuffer(private val file: File, private val limit: Int = 10_000) {
    private val lines = ArrayDeque<String>()
    private var inFile = 0

    @Synchronized
    fun load(): List<String> {
        val text = try { if (file.exists()) file.readText() else "" } catch (_: IOException) { "" }
        val old = text.lines().filter { it.isNotEmpty() }
        // Lines that came before the load are in the file too, because add() writes them there.
        lines.clear()
        lines.addAll(old.takeLast(limit))
        // A file of an older version has no line end at the end. Write it again before the next line.
        inFile = if (text.isEmpty() || text.endsWith('\n')) old.size else limit * 2
        return lines.toList()
    }

    @Synchronized
    fun add(line: String): List<String> {
        // One entry is one line in the file, else a load gives other entries.
        val flat = line.replace('\n', ' ')
        lines.addLast(flat)
        while (lines.size > limit) lines.removeFirst()
        try {
            if (inFile >= limit * 2) {
                file.writeText(text())
                inFile = lines.size
            } else {
                file.appendText(flat + "\n")
                inFile++
            }
        } catch (_: IOException) {
            // A full disk loses the line in the file only.
        }
        return lines.toList()
    }

    @Synchronized
    fun clear() {
        lines.clear()
        file.delete()
        inFile = 0
    }

    @Synchronized
    fun text(): String = lines.joinToString("") { it + "\n" }
}
