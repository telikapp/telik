package io.github.henry753951.airplayremote.playback.audio

import  java.io.ByteArrayOutputStream
import  java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DmapParserTest {
    private fun item(tag: String, body: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        write(tag.toByteArray()); write(ByteBuffer.allocate(4).putInt(body.size).array()); write(body)
    }.toByteArray()

    @Test fun readsANestedTrack() {
        val track = item("minm", "Song".toByteArray()) + item("astm", byteArrayOf(0, 0, 1, 0))
        val map = DmapParser.parse(item("mlit", track))["mlit"] as Map<*, *>
        assertEquals("Song", map["minm"])
        assertEquals(256L, map["astm"])
    }

    @Test fun deepContainersDoNotUseTheWholeStack() {
        var data = ByteArray(0)
        repeat(20_000) { data = if (data.size < 160_000) item("mlit", data) else data }
        assertTrue(DmapParser.parse(data).containsKey("mlit"))
    }

    @Test fun aWrongLengthEndsTheRead() {
        assertEquals(emptyMap<String, Any>(), DmapParser.parse("minm".toByteArray() + byteArrayOf(-1, -1, -1, -1)))
        assertEquals(emptyMap<String, Any>(), DmapParser.parse("minm".toByteArray() + byteArrayOf(0, 0, 0, 9, 1)))
    }

    @Test fun anIpv6AddressHasBrackets() {
        assertEquals("[fe80::1]:3689", DacpController.authority("fe80::1", 3689))
        assertEquals("10.0.0.2:3689", DacpController.authority("10.0.0.2", 3689))
    }
}
