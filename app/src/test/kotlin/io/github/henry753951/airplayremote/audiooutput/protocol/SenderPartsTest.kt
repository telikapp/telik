package io.github.henry753951.airplayremote.audiooutput.protocol

import  java.io.IOException
import  kotlin.math.PI
import  kotlin.math.abs
import  kotlin.math.sin
import  org.junit.Assert.assertThrows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SenderPartsTest {
    private fun tone(frames: Int, rate: Int, start: Int = 0) = ShortArray(frames * 2) { i ->
        (10_000 * sin(2 * PI * 440 * (start + i / 2) / rate)).toInt().toShort()
    }

    /** The old buffer held half of the frames, so the sound of a 48 kHz source got later and later. */
    @Test fun a48kHzSourceKeepsItsSpeed() {
        val r = StereoResampler(44_100)
        val out = ArrayList<Short>()
        for (block in 0 until 100) out += r.process(tone(480, 48_000, block * 480), 48_000).toList()
        val frames = out.size / 2
        assertTrue("frames=$frames", frames in 44_000..44_100)
        // The tone keeps its pitch: 440 Hz has 880 sign changes in one second.
        val left = out.filterIndexed { i, _ -> i % 2 == 0 }.drop(200)
        val crossings = left.zipWithNext().count { (a, b) -> (a < 0) != (b < 0) }
        assertTrue("crossings=$crossings", abs(crossings - 876) <= 6)
        assertTrue(left.maxOf { it.toInt() } in 9_500..10_500)
    }

    @Test fun theOutputRatePassesWithoutAChange() {
        val pcm = tone(10, 44_100)
        assertTrue(StereoResampler(44_100).process(pcm, 44_100) === pcm)
        assertEquals(0, StereoResampler(44_100).process(pcm, 0).size)
    }

    @Test fun readsAResponseHead() {
        val h = RtspHead.parse("RTSP/1.0 200 OK\r\nCSeq: 7\r\ncontent-LENGTH: 12\r\nbad line")
        assertEquals(200, h.code)
        assertEquals(7, h.cseq)
        assertEquals(12, h.bodyLength)
    }

    @Test fun aBadStatusLineIsAnErrorAndNotAnEndlessWait() {
        for (head in listOf("", "RTSP/1.0", "RTSP/1.0 abc OK", "garbage\r\nCSeq: 1")) {
            assertThrows(IOException::class.java) { RtspHead.parse(head) }
        }
    }
}
