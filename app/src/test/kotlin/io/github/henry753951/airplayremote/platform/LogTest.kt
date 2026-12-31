package io.github.henry753951.airplayremote.platform

import  java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogTest {
    private val file = File.createTempFile("log", ".txt").apply { deleteOnExit() }

    @Test fun keepsTheLastLinesInMemoryAndInTheFile() {
        val log = LogBuffer(file, limit = 3)
        for (i in 1..20) log.add("line $i")
        assertEquals("line 18\nline 19\nline 20\n", log.text())
        assertTrue(file.readLines().size <= 6)
        assertEquals(listOf("line 18", "line 19", "line 20"), LogBuffer(file, limit = 3).load())
    }

    @Test fun readsAFileOfAnOlderVersion() {
        file.writeText("a\nb")
        val log = LogBuffer(file, limit = 5)
        assertEquals(listOf("a", "b"), log.load())
        log.add("c")
        assertEquals(listOf("a", "b", "c"), LogBuffer(file, limit = 5).load())
    }

    @Test fun clearRemovesAll() {
        val log = LogBuffer(file)
        log.add("a")
        log.clear()
        assertFalse(file.exists())
        assertEquals("", log.text())
    }

    @Test fun aFileThatCannotBeWrittenKeepsTheLinesInMemory() {
        val log = LogBuffer(File("/nowhere/log.txt"))
        assertEquals(listOf("a"), log.add("a"))
    }

    @Test fun theLogTextsHoldNoUserData() {
        assertEquals("Track: title=6 artist=0 chars, 61 s", LogText.track("Secret", null, 61_000))
        assertEquals("AirPlay Video play: https @ 2.5s", LogText.video("https://host/path?token=abc", 2.5f))
        assertEquals("AirPlay Video play: unknown @ 0.0s", LogText.video("token=abc", 0f))
    }
}
