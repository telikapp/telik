package io.github.henry753951.airplayremote.battery

import io.github.henry753951.airplayremote.battery.BatteryRules.Device
import io.github.henry753951.airplayremote.battery.BatteryRules.Part
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryRulesTest {
    private val pro = ProximityPairing.Frame(0x2014, 80, 75, 30, false, true, false)
    private val max = ProximityPairing.Frame(0x201F, null, null, null, false, false, false, single = 15, singleCharging = true)
    private val minute = 60_000L

    @Test fun iphoneLevel() {
        val v = BatteryRules.iphone(BatteryRules.Values(), byteArrayOf(42), 1_000)
        val pills = BatteryRules.pills(v, 1_000, linkUp = true)
        assertEquals(1, pills.size)
        assertEquals(Device.IPHONE, pills[0].device)
        assertEquals(42, pills[0].levels.single().percent)
        assertFalse(pills[0].levels.single().low)
    }

    @Test fun iphoneBadValueKeepsOld() {
        val v = BatteryRules.iphone(BatteryRules.Values(), byteArrayOf(42), 0)
        assertEquals(v, BatteryRules.iphone(v, byteArrayOf(101), 5))
        assertEquals(v, BatteryRules.iphone(v, ByteArray(0), 5))
        assertEquals(v, BatteryRules.iphone(v, null, 5))
    }

    @Test fun iphoneStaysWhileLinkIsUp() {
        val v = BatteryRules.iphone(BatteryRules.Values(), byteArrayOf(20), 0)
        assertEquals(1, BatteryRules.pills(v, 60 * minute, linkUp = true).size)
        assertEquals(1, BatteryRules.pills(v, 10 * minute, linkUp = false).size)
        assertTrue(BatteryRules.pills(v, 10 * minute + 1, linkUp = false).isEmpty())
        assertTrue(BatteryRules.pills(v, 0, linkUp = true)[0].levels[0].low)
    }

    @Test fun budsPill() {
        val v = BatteryRules.buds(BatteryRules.Values(), pro, -60, 0)
        val p = BatteryRules.pills(v, 0, linkUp = false).single()
        assertEquals(Device.BUDS, p.device)
        assertEquals("AirPods Pro 2", p.name)
        assertEquals(listOf(Part.LEFT, Part.RIGHT, Part.CASE), p.levels.map { it.part })
        assertEquals(listOf(80, 75, 30), p.levels.map { it.percent })
        assertEquals(listOf(false, true, false), p.levels.map { it.charging })
    }

    @Test fun budsSkipUnknownParts() {
        val v = BatteryRules.buds(BatteryRules.Values(), pro.copy(right = null, case = null), -60, 0)
        assertEquals(listOf(Part.LEFT), BatteryRules.pills(v, 0, false).single().levels.map { it.part })
    }

    @Test fun maxHasOneLevel() {
        val v = BatteryRules.buds(BatteryRules.Values(), max, -60, 0)
        val p = BatteryRules.pills(v, 0, false).single()
        assertEquals(Device.HEADPHONES, p.device)
        assertEquals(Part.LEVEL, p.levels.single().part)
        assertTrue(p.levels.single().low)
        assertTrue(p.levels.single().charging)
    }

    @Test fun budsGoAwayAfterTenMinutes() {
        val v = BatteryRules.buds(BatteryRules.Values(), pro, -60, 0)
        assertEquals(1, BatteryRules.pills(v, 10 * minute, false).size)
        assertTrue(BatteryRules.pills(v, 10 * minute + 1, false).isEmpty())
    }

    @Test fun weakFrameIsIgnored() {
        val v = BatteryRules.buds(BatteryRules.Values(), pro, -90, 0)
        assertTrue(v.buds.isEmpty())
    }

    @Test fun strongerFrameWinsInOneScan() {
        val near = BatteryRules.buds(BatteryRules.Values(), pro, -50, 0)
        val far = pro.copy(left = 10)
        assertEquals(80, BatteryRules.buds(near, far, -80, 1_000).buds[0x2014]!!.frame.left)
        // In the next scan window the newer frame wins.
        assertEquals(10, BatteryRules.buds(near, far, -80, minute).buds[0x2014]!!.frame.left)
    }

    @Test fun frameWithoutLevelIsIgnored() {
        val empty = pro.copy(left = null, right = null, case = null)
        assertTrue(BatteryRules.buds(BatteryRules.Values(), empty, -50, 0).buds.isEmpty())
    }

    @Test fun iphoneFirstThenModels() {
        var v = BatteryRules.iphone(BatteryRules.Values(), byteArrayOf(50), 0)
        v = BatteryRules.buds(v, max, -60, 0)
        v = BatteryRules.buds(v, pro, -60, 0)
        assertEquals(listOf(Device.IPHONE, Device.BUDS, Device.HEADPHONES), BatteryRules.pills(v, 0, true).map { it.device })
    }

    @Test fun aRisingIphoneLevelShowsCharging() {
        var v = BatteryRules.iphone(BatteryRules.Values(), byteArrayOf(30), 0)
        assertFalse(BatteryRules.pills(v, 0, true).single().levels.single().charging)
        v = BatteryRules.iphone(v, byteArrayOf(31), 1_000)
        assertTrue(BatteryRules.pills(v, 2_000, true).single().levels.single().charging)
        assertFalse(BatteryRules.pills(v, 1_000 + BatteryRules.RISING_MS + 1, true).single().levels.single().charging)
        v = BatteryRules.iphone(v, byteArrayOf(30), 3_000)
        assertFalse(BatteryRules.pills(v, 3_000, true).single().levels.single().charging)
    }

    @Test fun compactBuds() {
        fun buds(vararg l: BatteryRules.Level) = BatteryRules.Pill(Device.BUDS, "AirPods", l.toList())
        val l = BatteryRules.Level(Part.LEFT, 100, false)
        val r = BatteryRules.Level(Part.RIGHT, 90, true)
        val c = BatteryRules.Level(Part.CASE, 30, false)
        assertEquals(listOf(BatteryRules.Level(Part.LEVEL, 90, true)), BatteryRules.compact(buds(l, r, c)))
        val low = BatteryRules.Level(Part.RIGHT, 40, false)
        assertEquals(listOf(l, low), BatteryRules.compact(buds(l, low, c)))
        assertEquals(listOf(c), BatteryRules.compact(buds(c)))
        val phone = BatteryRules.Pill(Device.IPHONE, "iPhone", listOf(BatteryRules.Level(Part.LEVEL, 61, false)))
        assertEquals(phone.levels, BatteryRules.compact(phone))
    }
}
