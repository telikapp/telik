package io.github.henry753951.airplayremote.ancs

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothStatusCodes
import android.util.Log
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Apple Media Service client on the link of spec 017 (spec 019 plan D1 to D3). It uses the GATT queue of
 * [IphoneLink]. The callbacks from [IphoneLink] run on the link thread. The log holds ids and numbers only, never a
 * title, an artist or a player name.
 */
@SuppressLint("MissingPermission")
object IphoneMedia {
    private const val TAG = "IphoneMedia"
    private const val WRITE = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

    private val _media = MutableStateFlow<Ams.Media?>(null)

    /** What plays on the iPhone, or null with no active player or no link. */
    val media: StateFlow<Ams.Media?> = _media.asStateFlow()

    private val _ready = MutableStateFlow(false)

    /** The link has AMS: the commands can go to the iPhone. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Link thread only. */
    private var current = Ams.Media()

    /** The attributes asked from Entity Attribute, in the order of the reads (plan D2). Link thread only. */
    private val reads = ArrayDeque<Pair<Int, Int>>()

    /** Called by [IphoneLink] after the ANCS subscriptions are queued, with the services of a new discovery. */
    internal fun onServices(gatt: BluetoothGatt) {
        reset()
        val ams = gatt.getService(Ams.SERVICE)
        Log.i(TAG, "services: ams=${ams != null}")
        if (ams == null) return
        // Plan D1: subscribe first, then ask for the attributes.
        listOf(Ams.REMOTE_COMMAND, Ams.ENTITY_UPDATE).forEach { id ->
            val ch = ams.getCharacteristic(id) ?: return@forEach
            IphoneLink.queue {
                it.setCharacteristicNotification(ch, true)
                val d = ch.getDescriptor(Ancs.CCCD)
                d != null && it.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
            }
        }
        val update = ams.getCharacteristic(Ams.ENTITY_UPDATE) ?: return
        val player = Ams.subscribe(Ams.ENTITY_PLAYER, Ams.PLAYER_NAME, Ams.PLAYER_PLAYBACK, Ams.PLAYER_VOLUME)
        val track = Ams.subscribe(Ams.ENTITY_TRACK, Ams.TRACK_ARTIST, Ams.TRACK_ALBUM, Ams.TRACK_TITLE, Ams.TRACK_DURATION)
        listOf(player, track).forEach { value ->
            IphoneLink.queue { it.writeCharacteristic(update, value, WRITE) == BluetoothStatusCodes.SUCCESS }
        }
        _ready.value = true
    }

    /** A notification of an AMS characteristic. Gives false for a characteristic of another service. */
    internal fun onChanged(id: UUID, value: ByteArray): Boolean {
        when (id) {
            Ams.REMOTE_COMMAND -> {
                current = current.copy(commands = Ams.parseCommands(value))
                Log.i(TAG, "commands: ${current.commands.sorted()}")
            }
            Ams.ENTITY_UPDATE -> {
                val u = Ams.parseUpdate(value) ?: return true
                Log.i(TAG, "update: entity=${u.entity} attribute=${u.attribute} length=${u.value.length} truncated=${u.truncated}")
                current = current.with(u)
                if (u.truncated) readFull(u.entity, u.attribute)
            }
            else -> return false
        }
        publish()
        return true
    }

    /** The answer of a read. Gives false for a characteristic of another service. */
    internal fun onRead(id: UUID, value: ByteArray, status: Int): Boolean {
        if (id != Ams.ENTITY_ATTRIBUTE) return false
        val (entity, attribute) = reads.removeFirstOrNull() ?: return true
        Log.i(TAG, "full value: entity=$entity attribute=$attribute length=${value.size} status=$status")
        if (status == BluetoothGatt.GATT_SUCCESS) {
            current = current.with(Ams.Update(entity, attribute, false, String(value, Charsets.UTF_8)))
            publish()
        }
        return true
    }

    /** Called by [IphoneLink] when the link or its services go away. */
    internal fun reset() {
        current = Ams.Media()
        reads.clear()
        _ready.value = false
        _media.value = null
    }

    /** Play or Pause on the iPhone. Gives false with no AMS on the link. */
    fun playPause(): Boolean = send(listOf((_media.value ?: Ams.Media()).playPauseCommand()))

    fun next(): Boolean = send(listOf(Ams.CMD_NEXT))

    /** Find iPhone (plan D5): volume up to the top, then play. Gives false with no AMS on the link. */
    fun find(): Boolean {
        Log.i(TAG, "find: ${Ams.VOLUME_STEPS} volume steps, then play")
        return send(Ams.findCommands())
    }

    private fun send(commands: List<Int>): Boolean {
        if (!_ready.value) return false
        commands.forEach { cmd ->
            IphoneLink.queue {
                val ch = it.getService(Ams.SERVICE)?.getCharacteristic(Ams.REMOTE_COMMAND)
                ch != null && it.writeCharacteristic(ch, Ams.command(cmd), WRITE) == BluetoothStatusCodes.SUCCESS
            }
        }
        Log.i(TAG, "command: ${commands.last()} count=${commands.size}")
        return true
    }

    /** Plan D2: select the attribute on Entity Attribute, then read it. Both go to the queue one after the other. */
    private fun readFull(entity: Int, attribute: Int) {
        IphoneLink.queue {
            val ch = it.getService(Ams.SERVICE)?.getCharacteristic(Ams.ENTITY_ATTRIBUTE)
            ch != null && it.writeCharacteristic(ch, Ams.select(entity, attribute), WRITE) == BluetoothStatusCodes.SUCCESS
        }
        IphoneLink.queue {
            val ch = it.getService(Ams.SERVICE)?.getCharacteristic(Ams.ENTITY_ATTRIBUTE)
            val ok = ch != null && it.readCharacteristic(ch)
            if (ok) reads.addLast(entity to attribute)
            ok
        }
    }

    private fun publish() {
        _media.value = current.takeIf { it.player.isNotEmpty() }
    }
}
