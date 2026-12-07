package io.github.henry753951.airplayremote.ancs

import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.AdvertiseCallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkRulesTest {
    @Test fun bluetoothOnOpensTheLink() =
        assertEquals(LinkRules.Step.OPEN, LinkRules.onAdapter(BluetoothAdapter.STATE_ON))

    @Test fun bluetoothGoingOffClosesTheLink() {
        assertEquals(LinkRules.Step.CLOSE, LinkRules.onAdapter(BluetoothAdapter.STATE_TURNING_OFF))
        assertEquals(LinkRules.Step.CLOSE, LinkRules.onAdapter(BluetoothAdapter.STATE_OFF))
    }

    @Test fun otherStatesDoNothing() {
        assertEquals(LinkRules.Step.NONE, LinkRules.onAdapter(BluetoothAdapter.STATE_TURNING_ON))
        assertEquals(LinkRules.Step.NONE, LinkRules.onAdapter(BluetoothAdapter.ERROR))
    }

    @Test fun openTriesWaitLongerUpToOneMinute() {
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L, 60_000L), (1..7).map(LinkRules::openDelayMs))
        assertEquals(2_000L, LinkRules.openDelayMs(0))
    }

    @Test fun aFailedAdvertisementTriesAgainFiveTimes() {
        val busy = AdvertiseCallback.ADVERTISE_FAILED_TOO_MANY_ADVERTISERS
        assertEquals(listOf(1_000L, 2_000L, 3_000L, 4_000L), (1..4).map { LinkRules.advertiseRetryMs(busy, it) })
        assertNull(LinkRules.advertiseRetryMs(busy, LinkRules.MAX_ADVERTISE_TRIES))
    }

    @Test fun aRunningOrUnsupportedAdvertisementGetsNoRetry() {
        assertNull(LinkRules.advertiseRetryMs(AdvertiseCallback.ADVERTISE_FAILED_ALREADY_STARTED, 1))
        assertNull(LinkRules.advertiseRetryMs(AdvertiseCallback.ADVERTISE_FAILED_FEATURE_UNSUPPORTED, 1))
    }

    @Test fun aRefusedSetupOpensANewClientThreeTimes() =
        assertEquals(listOf(true, true, true, false), (0..3).map { LinkRules.newClient(connected = false, stalls = it) })

    @Test fun aRefusedOperationOnALiveLinkKeepsTheClient() =
        assertEquals(false, LinkRules.newClient(connected = true, stalls = 0))

    private fun uuid(short: String) = java.util.UUID.fromString("0000$short-0000-1000-8000-00805f9b34fb")

    @Test fun theTvRemoteIsNotAnIphone() {
        val remote = listOf("1800", "1801", "180a", "1812", "180f").map(::uuid)
        assertEquals(true, LinkRules.foreign(remote))
    }

    @Test fun aDeviceWithAncsOrWithoutHidCanBeTheIphone() {
        assertEquals(false, LinkRules.foreign(listOf(uuid("1800"), uuid("180a"))))
        assertEquals(false, LinkRules.foreign(listOf(uuid("1812"), Ancs.SERVICE)))
    }
}
