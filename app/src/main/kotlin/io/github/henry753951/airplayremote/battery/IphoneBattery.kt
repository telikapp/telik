package io.github.henry753951.airplayremote.battery

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothStatusCodes
import android.util.Log
import java.util.UUID

/**
 * Spec 020 plan D1: the Battery Service of the iPhone on the link of spec 017. `IphoneLink` runs the operations of
 * [ops] in its queue and gives the values to [onValue].
 */
@SuppressLint("MissingPermission")
object IphoneBattery {
    private const val TAG = "IphoneBattery"
    val SERVICE: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val LEVEL: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")
    private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /** One read, then a notify subscription when the iPhone allows it. Empty when the iPhone has no Battery Service. */
    fun ops(gatt: BluetoothGatt): List<(BluetoothGatt) -> Boolean> {
        val ch = gatt.getService(SERVICE)?.getCharacteristic(LEVEL)
        Log.i(TAG, "service=${ch != null}")
        if (ch == null) return emptyList()
        val read: (BluetoothGatt) -> Boolean = { it.readCharacteristic(ch) }
        if (ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0) return listOf(read)
        val subscribe: (BluetoothGatt) -> Boolean = {
            it.setCharacteristicNotification(ch, true)
            val d = ch.getDescriptor(CCCD)
            d != null && it.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
        }
        return listOf(read, subscribe)
    }

    /** A read answer or a notify. Gives false for another characteristic. */
    fun onValue(ch: BluetoothGattCharacteristic, value: ByteArray): Boolean {
        if (ch.uuid != LEVEL) return false
        Log.i(TAG, "level=${value.firstOrNull()?.toInt()?.and(0xFF)}")
        BatteryStore.iphone(value)
        return true
    }
}
