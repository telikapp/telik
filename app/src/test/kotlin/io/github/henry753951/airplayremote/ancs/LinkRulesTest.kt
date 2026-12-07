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
}
