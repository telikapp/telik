package io.github.henry753951.airplayremote.battery

import io.github.henry753951.airplayremote.battery.BatteryRules.Device
import io.github.henry753951.airplayremote.battery.BatteryRules.Level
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

    // Spec 022: headsets connected over Bluetooth classic.

    @Test fun headsetLevel() {
        val v = BatteryRules.headset(BatteryRules.Values(), "k", "AirPods Max", 25)
        val p = BatteryRules.pills(v, 0, false).single()
        assertEquals(Device.HEADPHONES, p.device)
        assertEquals("AirPods Max", p.name)
        assertEquals(Level(Part.LEVEL, 25, false), p.levels.single())
    }

    @Test fun headsetUnknownLevelShowsNothing() {
        val v = BatteryRules.headset(BatteryRules.Values(), "k", "AirPods Max", 25)
        assertTrue(BatteryRules.headset(v, "k", "AirPods Max", -1).headsets.isEmpty())
        assertTrue(BatteryRules.headset(BatteryRules.Values(), "k", "Max", 101).headsets.isEmpty())
    }

    @Test fun headsetGoneOnDisconnect() {
        val v = BatteryRules.headset(BatteryRules.Values(), "k", "AirPods Max", 25)
        assertTrue(BatteryRules.pills(BatteryRules.headsetGone(v, "k"), 0, false).isEmpty())
        assertEquals(v, BatteryRules.headsetGone(v, "other"))
    }

    @Test fun headsetHasNoAgeLimit() {
        val v = BatteryRules.headset(BatteryRules.Values(), "k", "Sony WH-1000XM5", 70)
        assertEquals(1, BatteryRules.pills(v, 60 * minute, false).size)
    }

    @Test fun budsFrameWinsOverHeadset() {
        val ble = BatteryRules.buds(BatteryRules.Values(), pro, -60, 0)
        val v = BatteryRules.headset(ble, "k", "Andrew's AirPods Pro", 70)
        val p = BatteryRules.pills(v, 0, false).single()
        assertEquals("AirPods Pro 2", p.name)
        assertEquals(listOf(Part.LEFT, Part.RIGHT, Part.CASE), p.levels.map { it.part })
    }

    @Test fun headsetWinsOverSingleFrame() {
        val ble = BatteryRules.buds(BatteryRules.Values(), max, -60, 0)
        val v = BatteryRules.headset(ble, "k", "AirPods Max", 30)
        val p = BatteryRules.pills(v, 0, false).single()
        assertEquals(30, p.levels.single().percent)
        assertFalse(p.levels.single().charging)
    }

    @Test fun headsetWinsOverCaseOnlyFrame() {
        val ble = BatteryRules.buds(BatteryRules.Values(), pro.copy(left = null, right = null), -60, 0)
        val v = BatteryRules.headset(ble, "k", "AirPods Pro", 50)
        val p = BatteryRules.pills(v, 0, false).single()
        assertEquals(Device.BUDS, p.device)
        assertEquals("AirPods Pro", p.name)
        assertEquals(50, p.levels.single().percent)
    }

    @Test fun otherFamiliesKeepTwoPills() {
        val ble = BatteryRules.buds(BatteryRules.Values(), pro, -60, 0)
        val v = BatteryRules.headset(ble, "k", "AirPods Max", 40)
        assertEquals(listOf("AirPods Pro 2", "AirPods Max"), BatteryRules.pills(v, 0, false).map { it.name })
        val other = BatteryRules.headset(ble, "k", "Sony WH-1000XM5", 40)
        assertEquals(2, BatteryRules.pills(other, 0, false).size)
    }

    @Test fun oldFrameDoesNotHideHeadset() {
        val ble = BatteryRules.buds(BatteryRules.Values(), pro, -60, 0)
        val v = BatteryRules.headset(ble, "k", "AirPods Pro", 50)
        assertEquals(listOf(50), BatteryRules.pills(v, 11 * minute, false).single().levels.map { it.percent })
    }

    @Test fun family() {
        assertEquals(BatteryRules.Family.MAX, BatteryRules.family("AirPods Max"))
        assertEquals(BatteryRules.Family.PRO, BatteryRules.family("AirPods Pro 3"))
        assertEquals(BatteryRules.Family.AIRPODS, BatteryRules.family("airpods 4"))
        assertEquals(null, BatteryRules.family("Sony WH-1000XM5"))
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

    @Test fun ringShowsTheLowestLevelOfTheEntry() {
        val l = Level(Part.LEFT, 100, false)
        val r = Level(Part.RIGHT, 40, false)
        val c = Level(Part.CASE, 5, false)
        assertEquals(r, BatteryRules.lowest(BatteryRules.Pill(Device.BUDS, "AirPods", listOf(l, r, c))))
        assertEquals(null, BatteryRules.lowest(BatteryRules.Pill(Device.IPHONE, "iPhone", emptyList())))
    }

    private fun label(l: Level) = when (l.part) {
        Part.LEFT -> "L ${l.percent}"
        Part.RIGHT -> "R ${l.percent}"
        Part.CASE -> "case ${l.percent}"
        Part.LEVEL -> "${l.percent}%"
    }

    @Test fun screensaverLineHasEachPill() {
        val pills = listOf(
            BatteryRules.Pill(Device.IPHONE, "iPhone", listOf(Level(Part.LEVEL, 42, false))),
            BatteryRules.Pill(Device.BUDS, "AirPods Pro", listOf(Level(Part.LEFT, 15, false), Level(Part.RIGHT, 60, true))),
        )
        val s = BatteryRules.segments(pills, ::label)
        assertEquals("iPhone 42%   AirPods Pro L 15 R 60 \u26A1", s.joinToString("") { it.text })
        assertEquals(listOf(false, false, false, true, false), s.map { it.low })
    }

    @Test fun screensaverLineIsEmptyWithNoPills() = assertTrue(BatteryRules.segments(emptyList(), ::label).isEmpty())
}
