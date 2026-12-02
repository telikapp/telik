package io.github.henry753951.airplayremote.battery

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Spec 020: the last battery values in memory. The Home screen reads them through [BatteryRules.pills]. */
object BatteryStore {
    private val _values = MutableStateFlow(BatteryRules.Values())
    val values: StateFlow<BatteryRules.Values> = _values.asStateFlow()

    fun iphone(raw: ByteArray?) = _values.update { BatteryRules.iphone(it, raw, SystemClock.elapsedRealtime()) }

    fun buds(frame: ProximityPairing.Frame, rssi: Int) =
        _values.update { BatteryRules.buds(it, frame, rssi, SystemClock.elapsedRealtime()) }
}
