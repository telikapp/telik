package io.github.henry753951.airplayremote.battery

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log

/**
 * Spec 020 plan D3: short scans for the AirPods frame while the Home screen shows. The log holds the model number
 * and the levels, never the address of a device.
 */
@SuppressLint("MissingPermission")
object AirPodsScanner {
    private const val TAG = "BatteryScan"
    private const val WINDOW_MS = 8_000L
    private const val PERIOD_MS = 60_000L
    private const val THROTTLE_MS = 30_000L
    private const val MAX_STARTS = 4

    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var on = false
    private var scanning = false
    /** The start times of the recent scans, for the limit of Android. */
    private val starts = ArrayDeque<Long>()
    /** Models already in the log in this run, so the log does not repeat each frame. */
    private val logged = mutableMapOf<Int, ProximityPairing.Frame>()

    fun hasPermission(context: Context) =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

    /** Starts the windows: one now, then one each minute. Call it when the Home screen shows. */
    fun start(context: Context) {
        app = context.applicationContext
        if (on) return
        on = true
        main.post(window)
    }

    /** Stops the windows. Call it when the Home screen goes. */
    fun stop() {
        on = false
        main.removeCallbacks(window)
        main.removeCallbacks(end)
        scan(false)
    }

    private val window: Runnable = object : Runnable {
        override fun run() {
            if (!on) return
            scan(true)
            main.postDelayed(end, WINDOW_MS)
            main.postDelayed(this, PERIOD_MS)
        }
    }

    private val end = Runnable { scan(false) }

    private fun scanner() = app?.getSystemService(BluetoothManager::class.java)?.adapter
        ?.takeIf { it.isEnabled }?.bluetoothLeScanner

    private fun scan(start: Boolean) {
        if (!start) {
            if (scanning) runCatching { scanner()?.stopScan(callback) }
            scanning = false
            return
        }
        val ctx = app ?: return
        if (scanning || !hasPermission(ctx)) return
        val scanner = scanner() ?: return
        // Android blocks an app that starts more than 5 scans in 30 seconds. Skip this window then.
        val now = SystemClock.elapsedRealtime()
        starts.removeAll { now - it > THROTTLE_MS }
        if (starts.size >= MAX_STARTS) return
        // The filter lets only the proximity pairing frames of Apple through.
        val filter = ScanFilter.Builder()
            .setManufacturerData(ProximityPairing.APPLE, byteArrayOf(ProximityPairing.TYPE.toByte()), byteArrayOf(0xFF.toByte()))
            .build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        runCatching { scanner.startScan(listOf(filter), settings, callback) }
            .onSuccess { scanning = true; starts.add(now) }
            .onFailure { Log.w(TAG, "scan failed: ${it.javaClass.simpleName}") }
    }

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val data = result.scanRecord?.getManufacturerSpecificData(ProximityPairing.APPLE) ?: return
            val frame = ProximityPairing.parse(data) ?: return
            if (logged[frame.model] != frame) {
                logged[frame.model] = frame
                Log.i(
                    TAG,
                    "model=0x%04X rssi=%d left=%s right=%s case=%s single=%s".format(
                        java.util.Locale.ROOT,
                        frame.model, result.rssi, frame.left, frame.right, frame.case, frame.single,
                    ),
                )
            }
            BatteryStore.buds(frame, result.rssi)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            Log.w(TAG, "scan failed: $errorCode")
        }
    }
}
