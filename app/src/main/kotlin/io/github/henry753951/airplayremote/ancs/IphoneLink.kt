package io.github.henry753951.airplayremote.ancs

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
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
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelUuid
import android.util.Log
import io.github.henry753951.airplayremote.battery.IphoneBattery
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Bluetooth LE link to the iPhone (spec 017 plan D1 to D5). The TV advertises as an accessory that asks for ANCS.
 * When the iPhone connects, Telik opens a GATT client on the same link and subscribes to ANCS.
 * All GATT calls and callbacks run on one thread. The log holds the app id and the lengths, never the title or the text.
 */
@SuppressLint("MissingPermission")
object IphoneLink {
    private const val TAG = "IphoneLink"

    enum class Status { OFF, NO_PERMISSION, NO_BLUETOOTH, WAITING, PAIRING, CONNECTED, NO_ANCS }

    data class State(val status: Status, val name: String? = null)

    interface Listener {
        /**
         * A new notification. [actions]: the notification has a positive or a negative action. [quiet]: it goes to
         * the list only, with no panel: the burst after the subscription (spec 031 FR-009) or a silent notification
         * (FR-021).
         */
        fun onNotification(n: Ancs.Notification, actions: Boolean, quiet: Boolean)
        fun onRemoved(uid: Long)
        /** Spec 031 FR-007: new attributes of a notification that came before. */
        fun onModified(n: Ancs.Notification)
        /** Spec 031 FR-003: the iPhone has these uids now. The others went away while the link was down. */
        fun onSync(uids: Set<Long>)
    }

    val PERMISSIONS = arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)

    private val _state = MutableStateFlow(State(Status.OFF))
    val state: StateFlow<State> = _state.asStateFlow()

    private val handler by lazy { Handler(HandlerThread("iphone-link").apply { start() }.looper) }
    private var app: Context? = null
    private var listener: Listener? = null
    private var server: BluetoothGattServer? = null
    private var client: BluetoothGatt? = null
    private var on = false
    /** Spec 031 FR-001: the asked uids. The reader takes the count of an answer by its uid. */
    private val asks = Ancs.Asks()
    private val reader = Ancs.AttributeReader { asks.count(it) }
    /** Spec 031 FR-003: the uids that the iPhone has, collected from the subscription until a quiet time. */
    private val present = mutableSetOf<Long>()
    private var syncing = false
    private const val SYNC_QUIET_MS = 3_000L
    private val syncDone = Runnable {
        if (!syncing) return@Runnable
        syncing = false
        Log.i(TAG, "sync: present=${present.size}")
        listener?.onSync(present.toSet())
        present.clear()
    }
    private val ops = ArrayDeque<(BluetoothGatt) -> Boolean>()
    private var busy = false
    /** Discoveries without ANCS on this link. iOS shows ANCS only after the link is encrypted. */
    private var tries = 0
    private const val MAX_TRIES = 5
    private const val RETRY_MS = 1_500L
    /** Spec 029: the look for ANCS after the fast tries, while the link stays. */
    private const val SLOW_MS = 30_000L
    /** Spec 029: tries to open the link while Bluetooth is not ready, and tries to start the advertisement. */
    private var openTries = 0
    private var advertiseTries = 0
    private var receiver: BroadcastReceiver? = null
    private val reopen = Runnable { if (on) { close(); open() } }
    private val readvertise = Runnable { if (on && server != null) advertise(true) }
    /** The last code of a refused ANCS write, for the log. */
    private var lastCode = BluetoothStatusCodes.SUCCESS
    /** New GATT clients after a refused operation before the subscriptions passed. */
    private var stalls = 0
    /** Spec 029: addresses of linked devices that are not an iPhone, until the feature stops. */
    private val ignored = mutableSetOf<String>()

    fun hasPermissions(context: Context) =
        PERMISSIONS.all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    fun start(context: Context, l: Listener) {
        val ctx = context.applicationContext
        handler.post {
            app = ctx
            listener = l
            if (on) return@post
            on = true
            listen(ctx)
            open()
        }
    }

    fun stop() = handler.post {
        on = false
        app?.let { ctx -> receiver?.let { runCatching { ctx.unregisterReceiver(it) } } }
        receiver = null
        ignored.clear()
        handler.removeCallbacks(reopen)
        close()
        _state.value = State(Status.OFF)
    }

    private fun listen(ctx: Context) {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val adapterState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                Log.i(TAG, "adapter: state=$adapterState")
                if (!on) return
                when (LinkRules.onAdapter(adapterState)) {
                    LinkRules.Step.OPEN -> {
                        openTries = 0
                        handler.removeCallbacks(reopen)
                        close()
                        open()
                    }
                    LinkRules.Step.CLOSE -> {
                        handler.removeCallbacks(reopen)
                        close()
                        _state.value = State(Status.NO_BLUETOOTH)
                    }
                    LinkRules.Step.NONE -> Unit
                }
            }
        }
        ctx.registerReceiver(r, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), null, handler, Context.RECEIVER_NOT_EXPORTED)
        receiver = r
    }

    /** Runs the positive or the negative action of [uid] on the iPhone. */
    fun action(uid: Long, positive: Boolean) = handler.post {
        val cp = client?.getService(Ancs.SERVICE)?.getCharacteristic(Ancs.CONTROL_POINT) ?: return@post
        val id = if (positive) Ancs.ACTION_POSITIVE else Ancs.ACTION_NEGATIVE
        enqueue {
            val ok = it.writeCharacteristic(cp, Ancs.performAction(uid, id), WRITE) == BluetoothStatusCodes.SUCCESS
            if (ok) asks.sentOther()
            ok
        }
    }

    private const val WRITE = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

    private fun open() {
        val ctx = app ?: return
        if (!hasPermissions(ctx)) {
            _state.value = State(Status.NO_PERMISSION)
            return
        }
        val bm = ctx.getSystemService(BluetoothManager::class.java)
        val adapter = bm?.adapter
        if (adapter == null || !adapter.isEnabled || adapter.bluetoothLeAdvertiser == null) {
            _state.value = State(Status.NO_BLUETOOTH)
            // The adapter can be on before the advertiser is ready, and then no broadcast comes.
            handler.removeCallbacks(reopen)
            handler.postDelayed(reopen, LinkRules.openDelayMs(++openTries))
            return
        }
        val gatt = bm.openGattServer(ctx, serverCallback)
        if (gatt == null) {
            // Bluetooth is on but does not give a server yet. An advertisement without it leads to no service.
            Log.w(TAG, "no GATT server")
            _state.value = State(Status.NO_BLUETOOTH)
            handler.removeCallbacks(reopen)
            handler.postDelayed(reopen, LinkRules.openDelayMs(++openTries))
            return
        }
        server = gatt
        openTries = 0
        advertiseTries = 0
        stalls = 0
        advertise(true)
        _state.value = State(Status.WAITING, adapter.name)
        Log.i(TAG, "start: bonded=${adapter.bondedDevices.size}")
    }

    private fun close() {
        handler.removeCallbacks(readvertise)
        advertise(false)
        client?.close()
        client = null
        server?.close()
        server = null
        ops.clear()
        asks.clear()
        endSync()
        busy = false
        reader.reset()
    }

    private fun advertise(start: Boolean) {
        val advertiser = app?.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeAdvertiser ?: return
        runCatching { advertiser.stopAdvertising(advertiseCallback) }
        if (!start) return
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        // Plan D1: iOS lists only a device with a name. The name and the 128-bit solicitation do not fit into one
        // legacy packet, so the solicitation goes into the scan response.
        val data = AdvertiseData.Builder().setIncludeDeviceName(true).build()
        val scan = AdvertiseData.Builder().addServiceSolicitationUuid(ParcelUuid(Ancs.SERVICE)).build()
        runCatching { advertiser.startAdvertising(settings, data, scan, advertiseCallback) }
            .onFailure { Log.w(TAG, "advertising failed: ${it.javaClass.simpleName}") }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            handler.post { advertiseTries = 0 }
        }

        override fun onStartFailure(errorCode: Int) {
            handler.post {
                val wait = LinkRules.advertiseRetryMs(errorCode, ++advertiseTries)
                Log.w(TAG, "advertising failed: $errorCode try=$advertiseTries retry=${wait != null}")
                if (wait != null) handler.postDelayed(readvertise, wait)
            }
        }
    }

    private val serverCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            handler.post { onServerLink(device, newState) }
        }
    }

    private fun onServerLink(device: BluetoothDevice, newState: Int) {
        Log.i(TAG, "link: state=$newState bond=${device.bondState}")
        if (!on || device.address in ignored) return
        val ctx = app ?: return
        when (newState) {
            BluetoothProfile.STATE_CONNECTED -> if (client == null) {
                // Plan D2: Android reuses the link that the iPhone opened.
                client = device.connectGatt(ctx, false, clientCallback, BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, handler)
            }
            BluetoothProfile.STATE_DISCONNECTED -> if (client == null || client?.device == device) {
                dropClient()
                _state.value = State(Status.WAITING, _state.value.name)
                advertise(true)
            }
        }
    }

    /** A link that came while another device held the client. */
    private fun takeNextLink() {
        val bm = app?.getSystemService(BluetoothManager::class.java) ?: return
        val next = bm.getConnectedDevices(BluetoothProfile.GATT_SERVER).firstOrNull { it.address !in ignored } ?: return
        onServerLink(next, BluetoothProfile.STATE_CONNECTED)
    }

    private fun dropClient() {
        // Android gives the number of a closed client to the next one. The late close keeps the two numbers different.
        client?.let { old -> handler.postDelayed({ old.close() }, LATE_CLOSE_MS) }
        client = null
        ops.clear()
        asks.clear()
        endSync()
        busy = false
        tries = 0
        reader.reset()
        if (on) _state.value = State(Status.WAITING, _state.value.name)
    }

    private val clientCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.i(TAG, "client: state=$newState status=$status")
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> gatt.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> if (client == gatt) dropClient()
            }
        }

        override fun onServiceChanged(gatt: BluetoothGatt) {
            Log.i(TAG, "services changed")
            gatt.discoverServices()
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val ancs = gatt.getService(Ancs.SERVICE)
            Log.i(TAG, "services: status=$status count=${gatt.services.size} ancs=${ancs != null} try=$tries")
            if (ancs == null && LinkRules.foreign(gatt.services.map { it.uuid })) {
                // Spec 029: the BLE remote of the TV also links to this server. Leave its link alone.
                val device = gatt.device
                ignored += device.address
                Log.i(TAG, "not an iPhone: ignored=${ignored.size}")
                dropClient()
                takeNextLink()
                return
            }
            if (ancs == null) {
                // Android gives the services from its cache, and the cache can be from a link without ANCS. Clear it
                // and look again. Another device has no ANCS at all.
                if (++tries < MAX_TRIES) {
                    Log.i(TAG, "cache refresh: ${refresh(gatt)}")
                    handler.postDelayed({ if (client == gatt) gatt.discoverServices() }, RETRY_MS)
                } else if (client == gatt) {
                    // Spec 029: keep the link. iOS shows ANCS after it encrypts the link and then sends Service
                    // Changed (onServiceChanged). A dropped link made iOS stop connecting in the TV check.
                    if (tries == MAX_TRIES) Log.i(TAG, "no ANCS: wait for the iPhone")
                    _state.value = State(Status.NO_ANCS, _state.value.name)
                    // One pending look per client: onServiceChanged also starts a discovery.
                    handler.removeCallbacksAndMessages(gatt)
                    handler.postDelayed({
                        if (client == gatt) {
                            refresh(gatt)
                            gatt.discoverServices()
                        }
                    }, gatt, SLOW_MS)
                }
                return
            }
            // A new list of services makes the old handles invalid: subscribe again from the start.
            tries = 0
            ops.clear()
            asks.clear()
            endSync()
            busy = false
            reader.reset()
            if (gatt.device.bondState != BluetoothDevice.BOND_BONDED) _state.value = State(Status.PAIRING, _state.value.name)
            // Plan D3: Data Source first, then Notification Source.
            listOf(Ancs.DATA_SOURCE, Ancs.NOTIFICATION_SOURCE).forEach { id ->
                val ch = ancs.getCharacteristic(id) ?: return@forEach
                enqueue {
                    it.setCharacteristicNotification(ch, true)
                    val d = ch.getDescriptor(Ancs.CCCD) ?: return@enqueue false
                    lastCode = it.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    lastCode == BluetoothStatusCodes.SUCCESS
                }
            }
            // Spec 020: the battery of the iPhone, after ANCS.
            IphoneBattery.ops(gatt).forEach(::enqueue)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            Log.i(TAG, "subscribe: status=$status")
            if (status == BluetoothGatt.GATT_SUCCESS && descriptor.characteristic.uuid == Ancs.NOTIFICATION_SOURCE) {
                stalls = 0
                _state.value = State(Status.CONNECTED, _state.value.name)
                // Spec 031 FR-003: iOS now sends the notifications that it has, with the flag PreExisting.
                present.clear()
                syncing = true
                handler.removeCallbacks(syncDone)
                handler.postDelayed(syncDone, SYNC_QUIET_MS)
            }
            next(gatt)
        }

        override fun onCharacteristicWrite(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, status: Int) {
            if (ch.uuid == Ancs.CONTROL_POINT) {
                // Spec 031 FR-002: iOS refuses the command of a notification that went away (0xA3). It sends no answer.
                val refused = asks.written(status == BluetoothGatt.GATT_SUCCESS)
                if (refused != null) Log.i(TAG, "control point: status=$status uid=$refused")
                else if (status != BluetoothGatt.GATT_SUCCESS) Log.w(TAG, "control point: status=$status")
            }
            next(gatt)
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) {
            when (ch.uuid) {
                Ancs.NOTIFICATION_SOURCE -> onEvent(ch, value)
                Ancs.DATA_SOURCE -> onData(value)
                else -> IphoneBattery.onValue(ch, value)
            }
        }

        override fun onCharacteristicRead(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) IphoneBattery.onValue(ch, value)
            next(gatt)
        }
    }

    private fun onEvent(ch: BluetoothGattCharacteristic, value: ByteArray) {
        val e = Ancs.parseEvent(value) ?: return
        Log.i(TAG, "event=${e.event} flags=${e.flags} category=${e.category} uid=${e.uid}")
        if (e.event == Ancs.EVENT_REMOVED) {
            asks.removed(e.uid)
            present.remove(e.uid)
            listener?.onRemoved(e.uid)
            return
        }
        if (syncing && e.event == Ancs.EVENT_ADDED) {
            present += e.uid
            handler.removeCallbacks(syncDone)
            handler.postDelayed(syncDone, SYNC_QUIET_MS)
        }
        val ask = e.ask(syncing) ?: return
        val cp = ch.service.getCharacteristic(Ancs.CONTROL_POINT) ?: return
        enqueue {
            val ok = it.writeCharacteristic(cp, Ancs.getAttributes(e.uid, ask.actions), WRITE) == BluetoothStatusCodes.SUCCESS
            if (ok) asks.sent(e.uid, ask)
            ok
        }
    }

    private fun onData(value: ByteArray) {
        val n = reader.feed(value) ?: return
        val ask = asks.answered(n.uid) ?: return
        Log.i(TAG, "notification: uid=${n.uid} app=${n.app} title=${n.title.length} subtitle=${n.subtitle.length} message=${n.message.length} modified=${ask.modified} quiet=${ask.silent}")
        if (ask.modified) listener?.onModified(n) else listener?.onNotification(n, ask.actions, ask.silent)
    }

    private fun endSync() {
        syncing = false
        present.clear()
        handler.removeCallbacks(syncDone)
    }

    /**
     * Clears the GATT cache of the device. `refresh` is not in the public API, but it has no target limit, and BLE
     * libraries use it for this case. Gives false when the call is not there.
     */
    private fun refresh(gatt: BluetoothGatt): Boolean = runCatching {
        gatt.javaClass.getMethod("refresh").invoke(gatt) as Boolean
    }.getOrDefault(false)

    private fun enqueue(op: (BluetoothGatt) -> Boolean) {
        ops.addLast(op)
        client?.let { if (!busy) next(it) }
    }

    /**
     * Runs the next operation after the current callback returns: inside the callback the stack can still be busy.
     * A refused operation runs again up to [MAX_REFUSALS] times.
     */
    private fun next(gatt: BluetoothGatt) {
        busy = false
        if (ops.isEmpty()) return
        busy = true
        handler.postDelayed({ run(gatt, 0) }, OP_GAP_MS)
    }

    private fun run(gatt: BluetoothGatt, refusals: Int) {
        if (client != gatt) return
        val op = ops.firstOrNull() ?: run { busy = false; return }
        val blocked = when (tryOp(gatt, op)) {
            true -> {
                ops.removeFirst()
                return
            }
            null -> true
            false -> false
        }
        if (!blocked && refusals + 1 < MAX_REFUSALS) {
            handler.postDelayed({ run(gatt, refusals + 1) }, RETRY_OP_MS)
        } else {
            giveUp(gatt, blocked)
        }
    }

    /**
     * Null when Android blocks the operation. FR-008: Android can apply the closed handles of the TV remote to this
     * link, and then it throws on each try.
     */
    private fun tryOp(gatt: BluetoothGatt, op: (BluetoothGatt) -> Boolean): Boolean? = try {
        op(gatt)
    } catch (e: SecurityException) {
        Log.w(TAG, "gatt operation blocked: ${e.javaClass.simpleName}")
        null
    }

    private fun giveUp(gatt: BluetoothGatt, blocked: Boolean) {
        if (!blocked) Log.w(TAG, "gatt operation refused: code=$lastCode")
        val ctx = app
        if (ctx != null && LinkRules.newClient(_state.value.status == Status.CONNECTED, stalls)) {
            // Spec 029: after a write fails during the encryption of the link, the client refuses every operation.
            stalls++
            newClient(ctx, gatt)
        } else if (ctx != null && blocked) {
            // The queue waits, and a new client tries again later. The link stays.
            handler.postDelayed({ if (client == gatt) newClient(ctx, gatt) }, gatt, SLOW_MS)
        } else {
            ops.removeFirst()
            busy = false
            next(gatt)
        }
    }

    private fun newClient(ctx: Context, old: BluetoothGatt) {
        Log.i(TAG, "new client ($stalls)")
        dropClient()
        client = old.device.connectGatt(ctx, false, clientCallback, BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, handler)
    }

    private const val OP_GAP_MS = 20L
    private const val RETRY_OP_MS = 200L
    private const val LATE_CLOSE_MS = 2_000L
    private const val MAX_REFUSALS = 5
}
