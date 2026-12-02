package io.github.henry753951.airplayremote.ancs

import java.util.UUID

/**
 * Apple Notification Center Service (ANCS): the byte formats only, with no Android code (spec 017).
 * Reference: Apple, "ANCS Specification", the Notification Source, Control Point and Data Source characteristics.
 */
object Ancs {
    val SERVICE: UUID = UUID.fromString("7905F431-B5CE-4E99-A40F-4B1E122D00D0")
    val NOTIFICATION_SOURCE: UUID = UUID.fromString("9FBF120D-6301-42D9-8C58-25E699A21DBD")
    val CONTROL_POINT: UUID = UUID.fromString("69D1D8F3-45E1-49A8-9821-9BBDFDAAD9D9")
    val DATA_SOURCE: UUID = UUID.fromString("22EAC6E9-24D6-4BB5-BE44-B36ACE7C7BFB")
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")

    const val EVENT_ADDED = 0
    const val EVENT_MODIFIED = 1
    const val EVENT_REMOVED = 2

    const val FLAG_SILENT = 1
    const val FLAG_IMPORTANT = 2
    const val FLAG_PRE_EXISTING = 4
    const val FLAG_POSITIVE_ACTION = 8
    const val FLAG_NEGATIVE_ACTION = 16

    const val ATTR_APP = 0
    const val ATTR_TITLE = 1
    const val ATTR_SUBTITLE = 2
    const val ATTR_MESSAGE = 3

    const val ACTION_POSITIVE = 0
    const val ACTION_NEGATIVE = 1

    private const val CMD_GET_NOTIFICATION_ATTRIBUTES = 0
    private const val CMD_PERFORM_ACTION = 2

    /** One packet of the Notification Source. */
    data class Event(val event: Int, val flags: Int, val category: Int, val count: Int, val uid: Long) {
        fun has(flag: Int) = flags and flag != 0

        /** A new notification that should show: not silent and not there before the link. */
        val isNew get() = event == EVENT_ADDED && !has(FLAG_SILENT) && !has(FLAG_PRE_EXISTING)
    }

    /** The attributes of one notification. A missing attribute is an empty string. */
    data class Notification(val uid: Long, val app: String, val title: String, val message: String)

    fun parseEvent(b: ByteArray): Event? {
        if (b.size < 8) return null
        return Event(b.u8(0), b.u8(1), b.u8(2), b.u8(3), b.u32(4))
    }

    /** The Control Point command that asks for the app, the title and the message of [uid]. */
    fun getAttributes(uid: Long, titleMax: Int = 64, messageMax: Int = 256): ByteArray =
        byteArrayOf(CMD_GET_NOTIFICATION_ATTRIBUTES.toByte()) + uid.le32() +
            byteArrayOf(ATTR_APP.toByte()) +
            byteArrayOf(ATTR_TITLE.toByte()) + titleMax.le16() +
            byteArrayOf(ATTR_MESSAGE.toByte()) + messageMax.le16()

    /** The Control Point command that runs the positive or the negative action of [uid]. */
    fun performAction(uid: Long, action: Int): ByteArray =
        byteArrayOf(CMD_PERFORM_ACTION.toByte()) + uid.le32() + byteArrayOf(action.toByte())

    /**
     * Joins the Data Source packets of one Get Notification Attributes answer. The answer can come in more than one
     * packet. [feed] gives the notification when all [expected] attributes arrived, else null.
     */
    class AttributeReader(private val expected: Int = 3) {
        private var buf = ByteArray(0)

        fun feed(packet: ByteArray): Notification? {
            buf += packet
            if (buf.isEmpty() || buf.u8(0) != CMD_GET_NOTIFICATION_ATTRIBUTES) {
                buf = ByteArray(0)
                return null
            }
            if (buf.size < 5) return null
            val uid = buf.u32(1)
            val values = HashMap<Int, String>()
            var i = 5
            while (values.size < expected) {
                if (buf.size < i + 3) return null
                val id = buf.u8(i)
                val len = buf.u8(i + 1) or (buf.u8(i + 2) shl 8)
                if (buf.size < i + 3 + len) return null
                values[id] = String(buf, i + 3, len, Charsets.UTF_8)
                i += 3 + len
            }
            buf = ByteArray(0)
            return Notification(uid, values[ATTR_APP].orEmpty(), values[ATTR_TITLE].orEmpty(), values[ATTR_MESSAGE].orEmpty())
        }

        fun reset() {
            buf = ByteArray(0)
        }
    }

    private fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF
    private fun ByteArray.u32(i: Int) =
        u8(i).toLong() or (u8(i + 1).toLong() shl 8) or (u8(i + 2).toLong() shl 16) or (u8(i + 3).toLong() shl 24)
    private fun Long.le32() = ByteArray(4) { ((this shr (8 * it)) and 0xFF).toByte() }
    private fun Int.le16() = byteArrayOf((this and 0xFF).toByte(), ((this shr 8) and 0xFF).toByte())
}
