package io.github.henry753951.airplayremote.battery

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.util.Log
import java.util.Locale

/**
 * Spec 022 plan D1: the levels of headphones connected over Bluetooth classic. Android keeps the level that the
 * headset sends over HFP. Telik listens while the Home screen shows. It does not scan. The log holds only numbers:
 * no name and no address of a device. Call [start] and [stop] on the main thread.
 */
@SuppressLint("MissingPermission")
object HeadsetBattery {
    private const val TAG = "BatteryHeadset"
    /** Hidden in the SDK. The level is 0 to 100, -1 is unknown. */
    private const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val UNKNOWN = -1
    private val PROFILES = intArrayOf(BluetoothProfile.A2DP, BluetoothProfile.HEADSET)

    private var app: Context? = null
    private var on = false
    private val proxies = mutableMapOf<Int, BluetoothProfile>()
    private var readFailed = false

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** Listens and reads the connected devices once. Call it when the Home screen shows. */
    fun start(context: Context) {
        if (on || !hasPermission(context)) return
        val ctx = context.applicationContext
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        app = ctx
        on = true
        // Plan D2: a device that went while the Home screen was hidden does not stay.
        BatteryStore.clearHeadsets()
        val filter = IntentFilter().apply {
            addAction(ACTION_BATTERY)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
        }
        // Exported: the Bluetooth app sends these broadcasts, and it is not the system uid.
        ctx.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        PROFILES.forEach { runCatching { adapter.getProfileProxy(ctx, listener, it) } }
    }

    /** Stops to listen. Call it when the Home screen goes. */
    fun stop() {
        if (!on) return
        on = false
        val ctx = app ?: return
        runCatching { ctx.unregisterReceiver(receiver) }
        closeProxies(ctx)
    }

    private fun closeProxies(ctx: Context) {
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
        proxies.forEach { (profile, proxy) -> runCatching { adapter?.closeProfileProxy(profile, proxy) } }
        proxies.clear()
    }

    private val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            val ctx = app
            if (!on || ctx == null) {
                runCatching { ctx?.getSystemService(BluetoothManager::class.java)?.adapter?.closeProfileProxy(profile, proxy) }
                return
            }
            proxies[profile] = proxy
            runCatching { proxy.connectedDevices }.getOrNull().orEmpty().forEach { read(it, "first") }
        }

        override fun onServiceDisconnected(profile: Int) {
            proxies.remove(profile)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
            when (intent.action) {
                ACTION_BATTERY -> put(device, intent.getIntExtra(EXTRA_LEVEL, UNKNOWN), "change")
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> gone(device)
                else -> when (intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)) {
                    BluetoothProfile.STATE_CONNECTED -> read(device, "connect")
                    BluetoothProfile.STATE_DISCONNECTED -> gone(device)
                }
            }
        }
    }

    /** The first read: the hidden `BluetoothDevice.getBatteryLevel()`. A failure skips it: the broadcast comes later. */
    @SuppressLint("PrivateApi", "DiscouragedPrivateApi", "SoonBlockedPrivateApi", "BlockedPrivateApi")
    private fun read(device: BluetoothDevice, source: String) {
        val level = runCatching { BluetoothDevice::class.java.getMethod("getBatteryLevel").invoke(device) as? Int }
            .onFailure {
                if (!readFailed) Log.w(TAG, "getBatteryLevel failed: ${it.javaClass.simpleName}")
                readFailed = true
            }
            .getOrNull() ?: return
        put(device, level, source)
    }

    private fun put(device: BluetoothDevice, level: Int, source: String) {
        val name = runCatching { device.alias ?: device.name }.getOrNull() ?: "Bluetooth"
        val type = runCatching { device.bluetoothClass?.deviceClass }.getOrNull() ?: 0
        Log.i(TAG, "%s level=%d class=0x%04X".format(Locale.ROOT, source, level, type))
        BatteryStore.headset(device.address, name, level)
    }

    private fun gone(device: BluetoothDevice) {
        Log.i(TAG, "disconnected")
        BatteryStore.headsetGone(device.address)
    }
}
