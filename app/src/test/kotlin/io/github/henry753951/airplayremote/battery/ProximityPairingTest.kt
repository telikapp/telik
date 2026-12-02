package io.github.henry753951.airplayremote.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximityPairingTest {
    private fun hex(s: String) = s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    /** Type, length, prefix, model (2 bytes), status, buds, flags and case, then the rest of the 25 bytes. */
    private fun frame(model: String, status: String, buds: String, flagsCase: String) =
        hex("07 19 01 $model $status $buds $flagsCase" + " 00".repeat(19))

    @Test fun statusBitSetPutsLeftInLowNibble() {
        val f = ProximityPairing.parse(frame("14 20", "2B", "98", "53"))!!
        assertEquals(0x2014, f.model)
        assertEquals("AirPods Pro 2", f.name)
        assertEquals(80, f.left)
        assertEquals(90, f.right)
        assertEquals(30, f.case)
        assertTrue(f.leftCharging)
        assertFalse(f.rightCharging)
        assertTrue(f.caseCharging)
        assertFalse(f.isSingle)
    }

    @Test fun statusBitClearFlipsBuds() {
        val f = ProximityPairing.parse(frame("0E 20", "0B", "98", "10"))!!
        assertEquals(90, f.left)
        assertEquals(80, f.right)
        assertFalse(f.leftCharging)
        assertTrue(f.rightCharging)
        assertFalse(f.caseCharging)
        assertEquals(0, f.case)
    }

    @Test fun unknownLevels() {
        val f = ProximityPairing.parse(frame("14 20", "2B", "FA", "0F"))!!
        assertEquals(100, f.left)
        assertNull(f.right)
        assertNull(f.case)
        assertTrue(f.hasLevel)
        val none = ProximityPairing.parse(frame("14 20", "2B", "FF", "0F"))!!
        assertFalse(none.hasLevel)
        // A nibble above 10 is not a level.
        assertNull(ProximityPairing.parse(frame("14 20", "2B", "CB", "0F"))!!.left)
    }

    @Test fun airpodsMax() {
        val f = ProximityPairing.parse(frame("1F 20", "01", "6F", "1F"))!!
        assertTrue(f.isSingle)
        assertEquals("AirPods Max", f.name)
        assertEquals(60, f.single)
        assertTrue(f.singleCharging)
        assertTrue(f.hasLevel)
    }

    @Test fun unknownModelIsGeneric() {
        val f = ProximityPairing.parse(frame("2F 20", "2B", "77", "05"))!!
        assertEquals(0x202F, f.model)
        assertEquals("AirPods", f.name)
        assertFalse(f.isSingle)
        assertEquals(70, f.left)
        assertEquals(50, f.case)
    }

    @Test fun skipsOtherMessages() {
        // A "nearby info" message (type 0x10) before the proximity pairing message.
        val data = hex("10 05 01 18 00 00 00") + frame("14 20", "2B", "55", "05")
        assertEquals(50, ProximityPairing.parse(data)!!.left)
    }

    @Test fun rejectsShortAndOtherTypes() {
        assertNull(ProximityPairing.parse(hex("07 19 01 14 20 2B")))
        assertNull(ProximityPairing.parse(hex("12 02 00 00")))
        assertNull(ProximityPairing.parse(ByteArray(0)))
    }

    @Test fun airpodsPro3FromTheTv() {
        // A full frame of AirPods Pro 3 with the case open, caught on 2026-12-02.
        val f = ProximityPairing.parse(hex("07 19 01 27 20 55 a9 b3 51 00 04 14 db e4 25 83 f6 e0 c5 cd 8e 00 10 69 ba 83 cd"))!!
        assertEquals(0x2027, f.model)
        assertEquals("AirPods Pro 3", f.name)
        // Status 0x55 has bit 0x20 clear, so the high nibble (0xa) is the left bud.
        assertEquals(100, f.left)
        assertEquals(90, f.right)
        assertEquals(30, f.case)
    }

    @Test fun rejectsEncryptedShortFrames() {
        assertNull(ProximityPairing.parse(hex("07 11 06 b4 86 96 71 7c be d8 89 d5 36 b6 1a e3 df f9 54")))
        assertNull(ProximityPairing.parse(hex("07 11 06 2d 20 00 05 ff ff f0 02 91 00 00 00 3f 6b 2f 44")))
    }
}
