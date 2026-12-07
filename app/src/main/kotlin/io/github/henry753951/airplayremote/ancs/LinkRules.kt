package io.github.henry753951.airplayremote.ancs

import android.bluetooth.BluetoothAdapter
import android.bluetooth.le.AdvertiseCallback
import java.util.UUID

/** Spec 029: a restart of the Bluetooth stack removes the GATT server and the advertisement of Telik. */
object LinkRules {
    enum class Step { OPEN, CLOSE, NONE }

    fun onAdapter(state: Int): Step = when (state) {
        BluetoothAdapter.STATE_ON -> Step.OPEN
        BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> Step.CLOSE
        else -> Step.NONE
    }

    /** 2 s, 4 s, 8 s and so on, at most 60 s. [attempt] starts at 1. */
    fun openDelayMs(attempt: Int): Long = (2_000L shl (attempt - 1).coerceIn(0, 5)).coerceAtMost(60_000L)

    const val MAX_ADVERTISE_TRIES = 5
    const val MAX_STALLS = 3
    private val HID: UUID = UUID.fromString("00001812-0000-1000-8000-00805f9b34fb")

    /** A device with HID and without ANCS is a remote or a keyboard, not an iPhone. */
    fun foreign(services: List<UUID>): Boolean = HID in services && Ancs.SERVICE !in services

    /** A refused operation before the subscriptions passed: open a new GATT client, at most [MAX_STALLS] times. */
    fun newClient(connected: Boolean, stalls: Int): Boolean = !connected && stalls < MAX_STALLS

    /** Null: no new try. A running advertisement or a missing chip feature does not get better with a retry. */
    fun advertiseRetryMs(errorCode: Int, attempt: Int): Long? = when {
        errorCode == AdvertiseCallback.ADVERTISE_FAILED_ALREADY_STARTED -> null
        errorCode == AdvertiseCallback.ADVERTISE_FAILED_FEATURE_UNSUPPORTED -> null
        attempt >= MAX_ADVERTISE_TRIES -> null
        else -> 1_000L * attempt
    }
}
