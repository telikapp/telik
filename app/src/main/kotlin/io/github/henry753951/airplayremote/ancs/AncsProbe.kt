package io.github.henry753951.airplayremote.ancs

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import android.widget.Toast

/**
 * Spec 017 phase 1: the prototype. The TV advertises as an LE accessory that asks for ANCS. When the iPhone connects,
 * Telik opens a GATT client on the same link, subscribes to ANCS and shows each new notification as a toast.
 * Started and stopped from adb only. The log holds the app id and the lengths, never the title or the text.
 */
@SuppressLint("MissingPermission")
object AncsProbe {
    private const val TAG = "AncsProbe"
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var server: BluetoothGattServer? = null
    private var client: BluetoothGatt? = null
    private val reader = Ancs.AttributeReader()
    private val ops = ArrayDeque<(BluetoothGatt) -> Boolean>()
    private var busy = false

    val running get() = server != null

    fun start(context: Context): String {
        if (running) return "ancs probe: already running"
        val ctx = context.applicationContext
        val bm = ctx.getSystemService(BluetoothManager::class.java) ?: return "ancs probe: no bluetooth"
        val adapter = bm.adapter ?: return "ancs probe: no bluetooth"
        val advertiser = adapter.bluetoothLeAdvertiser ?: return "ancs probe: no LE advertiser"
        app = ctx
        server = bm.openGattServer(ctx, serverCallback)
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        // iOS lists only a device with a name, so the name goes into the main packet. A legacy packet has 31 bytes:
        // the name and the 128-bit solicitation do not fit together, so the solicitation goes into the scan response.
        val data = AdvertiseData.Builder().setIncludeDeviceName(true).build()
        val scan = AdvertiseData.Builder().addServiceSolicitationUuid(ParcelUuid(Ancs.SERVICE)).build()
        advertiser.startAdvertising(settings, data, scan, advertiseCallback)
        Log.i(TAG, "start: name=${adapter.name} bonded=${adapter.bondedDevices.size}")
        return "ancs probe: started"
    }

    fun stop(context: Context): String {
        val bm = context.getSystemService(BluetoothManager::class.java)
        bm?.adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
        client?.close()
        client = null
        server?.close()
        server = null
        ops.clear()
        busy = false
        reader.reset()
        Log.i(TAG, "stop")
        return "ancs probe: stopped"
    }

    /** Runs the positive or the negative action of [uid] on the iPhone. */
    fun action(uid: Long, positive: Boolean): String {
        val gatt = client ?: return "ancs probe: no iPhone"
        val cp = gatt.getService(Ancs.SERVICE)?.getCharacteristic(Ancs.CONTROL_POINT) ?: return "ancs probe: no ANCS"
        enqueue { it.writeCharacteristic(cp, Ancs.performAction(uid, if (positive) Ancs.ACTION_POSITIVE else Ancs.ACTION_NEGATIVE), BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothStatusCodes.SUCCESS }
        return "ancs probe: action sent"
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) { Log.i(TAG, "advertising") }
        override fun onStartFailure(errorCode: Int) { Log.w(TAG, "advertising failed: $errorCode") }
    }

    private val serverCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            Log.i(TAG, "server link: state=$newState status=$status bond=${device.bondState} type=${device.type}")
            if (newState == BluetoothProfile.STATE_CONNECTED && client == null) {
                val ctx = app ?: return
                // The same LE link: Android reuses the connection that the iPhone opened.
                client = device.connectGatt(ctx, false, clientCallback, BluetoothDevice.TRANSPORT_LE)
            }
        }
    }

    private val clientCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.i(TAG, "client link: state=$newState status=$status bond=${gatt.device.bondState}")
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> gatt.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    gatt.close()
                    if (client == gatt) client = null
                    ops.clear()
                    busy = false
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val ancs = gatt.getService(Ancs.SERVICE)
            Log.i(TAG, "services: status=$status count=${gatt.services.size} ancs=${ancs != null}")
            if (ancs == null) {
                gatt.services.forEach { Log.i(TAG, "service ${it.uuid}") }
                return
            }
            // Data Source first, then Notification Source: the order that the ANCS specification asks for.
            listOf(Ancs.DATA_SOURCE, Ancs.NOTIFICATION_SOURCE).forEach { id ->
                val ch = ancs.getCharacteristic(id) ?: return@forEach
                enqueue {
                    it.setCharacteristicNotification(ch, true)
                    val d = ch.getDescriptor(Ancs.CCCD)
                    d != null && it.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
                }
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            Log.i(TAG, "subscribe ${descriptor.characteristic.uuid}: status=$status bond=${gatt.device.bondState}")
            next(gatt)
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) {
            Log.i(TAG, "control point: status=$status")
            next(gatt)
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            when (ch.uuid) {
                Ancs.NOTIFICATION_SOURCE -> {
                    val e = Ancs.parseEvent(value) ?: return
                    Log.i(TAG, "event=${e.event} flags=${e.flags} category=${e.category} uid=${e.uid}")
                    if (!e.isNew) return
                    val cp = ch.service.getCharacteristic(Ancs.CONTROL_POINT) ?: return
                    enqueue { it.writeCharacteristic(cp, Ancs.getAttributes(e.uid), BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == BluetoothStatusCodes.SUCCESS }
                }
                Ancs.DATA_SOURCE -> {
                    val n = reader.feed(value) ?: return
                    Log.i(TAG, "notification uid=${n.uid} app=${n.app} title=${n.title.length} chars message=${n.message.length} chars")
                    val text = listOf(n.title, n.message).filter { it.isNotEmpty() }.joinToString(": ")
                    main.post { app?.let { Toast.makeText(it, "iPhone · $text", Toast.LENGTH_LONG).show() } }
                }
            }
        }
    }

    private fun enqueue(op: (BluetoothGatt) -> Boolean) {
        ops.addLast(op)
        client?.let { if (!busy) next(it) }
    }

    private fun next(gatt: BluetoothGatt) {
        busy = false
        while (ops.isNotEmpty()) {
            val op = ops.removeFirst()
            if (op(gatt)) {
                busy = true
                return
            }
            Log.w(TAG, "gatt operation refused")
        }
    }
}
