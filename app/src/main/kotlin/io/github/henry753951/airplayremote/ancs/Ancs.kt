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
    const val ATTR_POSITIVE_LABEL = 6
    const val ATTR_NEGATIVE_LABEL = 7

    const val CATEGORY_INCOMING_CALL = 1

    const val ACTION_POSITIVE = 0
    const val ACTION_NEGATIVE = 1

    private const val CMD_GET_NOTIFICATION_ATTRIBUTES = 0
    private const val CMD_PERFORM_ACTION = 2

    /** One packet of the Notification Source. */
    data class Event(val event: Int, val flags: Int, val category: Int, val count: Int, val uid: Long) {
        fun has(flag: Int) = flags and flag != 0

        /** A new notification that should show: not silent and not there before the link. */
        val isNew get() = event == EVENT_ADDED && !has(FLAG_SILENT) && !has(FLAG_PRE_EXISTING)

        /** Spec 031 FR-021: a new silent notification: for the list, with no panel. */
        val isSilentNew get() = event == EVENT_ADDED && has(FLAG_SILENT) && !has(FLAG_PRE_EXISTING)

        /** Spec 031 FR-007: a change of a notification that the TV can know. */
        val isModified get() = event == EVENT_MODIFIED && !has(FLAG_SILENT)

        val hasActions get() = has(FLAG_POSITIVE_ACTION) || has(FLAG_NEGATIVE_ACTION)

        /**
         * What Telik asks for this event, or null. [syncing]: the event came in the burst after the subscription. In
         * the TV check on 2026-12-07, iOS sent some old notifications in that burst without the flag PreExisting. They
         * go to the list only (spec 031 FR-009).
         */
        fun ask(syncing: Boolean): Asks.Ask? = when {
            isModified -> Asks.Ask(hasActions, modified = true)
            isNew -> Asks.Ask(hasActions, silent = syncing)
            isSilentNew -> Asks.Ask(hasActions, silent = true)
            else -> null
        }
    }

    /** The attributes of one notification. A missing attribute is an empty string. */
    data class Notification(
        val uid: Long,
        val app: String,
        val title: String,
        val message: String,
        val positive: String = "",
        val negative: String = "",
        val subtitle: String = "",
    )

    fun parseEvent(b: ByteArray): Event? {
        if (b.size < 8) return null
        return Event(b.u8(0), b.u8(1), b.u8(2), b.u8(3), b.u32(4))
    }

    /**
     * The Control Point command that asks for the app, the title, the subtitle and the message of [uid]. With [actions],
     * it also asks for the labels of the two actions. [count] gives the number of attributes in the answer. The limits
     * are in bytes: a Cyrillic letter takes 2, an emoji 4 (spec 031 FR-005).
     */
    fun getAttributes(uid: Long, actions: Boolean = false, titleMax: Int = 128, messageMax: Int = 512): ByteArray {
        var b = byteArrayOf(CMD_GET_NOTIFICATION_ATTRIBUTES.toByte()) + uid.le32() +
            byteArrayOf(ATTR_APP.toByte()) +
            byteArrayOf(ATTR_TITLE.toByte()) + titleMax.le16() +
            byteArrayOf(ATTR_SUBTITLE.toByte()) + titleMax.le16() +
            byteArrayOf(ATTR_MESSAGE.toByte()) + messageMax.le16()
        if (actions) b += byteArrayOf(ATTR_POSITIVE_LABEL.toByte(), ATTR_NEGATIVE_LABEL.toByte())
        return b
    }

    fun count(actions: Boolean) = if (actions) 6 else 4

    /** The Control Point command that runs the positive or the negative action of [uid]. */
    fun performAction(uid: Long, action: Int): ByteArray =
        byteArrayOf(CMD_PERFORM_ACTION.toByte()) + uid.le32() + byteArrayOf(action.toByte())

    /**
     * Joins the Data Source packets of one Get Notification Attributes answer. The answer can come in more than one
     * packet. [feed] gives the notification when all attributes arrived, else null. [expected] gives the number of
     * attributes that Telik asked for a uid, or null for a uid that Telik did not ask for (spec 031 FR-001).
     */
    class AttributeReader(private val expected: (Long) -> Int? = { 4 }) {
        private var buf = ByteArray(0)

        fun feed(packet: ByteArray): Notification? {
            buf += packet
            if (buf.isEmpty() || buf.u8(0) != CMD_GET_NOTIFICATION_ATTRIBUTES) {
                buf = ByteArray(0)
                return null
            }
            if (buf.size < 5) return null
            val uid = buf.u32(1)
            val count = expected(uid) ?: run {
                buf = ByteArray(0)
                return null
            }
            val values = HashMap<Int, String>()
            var i = 5
            while (values.size < count) {
                if (buf.size < i + 3) return null
                val id = buf.u8(i)
                val len = buf.u8(i + 1) or (buf.u8(i + 2) shl 8)
                if (buf.size < i + 3 + len) return null
                values[id] = utf8(buf.copyOfRange(i + 3, i + 3 + len))
                i += 3 + len
            }
            buf = ByteArray(0)
            return Notification(
                uid,
                values[ATTR_APP].orEmpty(),
                values[ATTR_TITLE].orEmpty(),
                values[ATTR_MESSAGE].orEmpty(),
                values[ATTR_POSITIVE_LABEL].orEmpty(),
                values[ATTR_NEGATIVE_LABEL].orEmpty(),
                values[ATTR_SUBTITLE].orEmpty(),
            )
        }

        fun reset() {
            buf = ByteArray(0)
        }
    }

    /** The text of [b]. A UTF-8 sequence that the limit cut at the end is dropped, not shown as a "?" sign. */
    fun utf8(b: ByteArray): String {
        var end = b.size
        // Find the start byte of the last sequence: at most 3 continuation bytes (10xxxxxx) before it.
        var start = end - 1
        while (start >= 0 && end - start <= 4 && (b[start].toInt() and 0xC0) == 0x80) start--
        if (start >= 0) {
            val lead = b[start].toInt() and 0xFF
            val need = when {
                lead >= 0xF0 -> 4
                lead >= 0xE0 -> 3
                lead >= 0xC0 -> 2
                else -> 1
            }
            if (end - start < need) end = start
        }
        return String(b, 0, end, Charsets.UTF_8)
    }

    /**
     * The uids that Telik asked attributes for, in order, with what it asked (spec 031 FR-001, FR-002). The answers
     * come by uid, so an ask without an answer does not shift the others. At most [max] wait: the oldest goes first.
     */
    class Asks(private val max: Int = 64) {
        data class Ask(val actions: Boolean, val modified: Boolean = false, val silent: Boolean = false)

        private val asks = LinkedHashMap<Long, Ask>()
        /** The uid of the Get Notification Attributes command that waits for its write callback. */
        private var inFlight: Long? = null

        val size get() = asks.size

        /** A command for [uid] went to the Control Point. */
        fun sent(uid: Long, ask: Ask) {
            asks.remove(uid)
            asks[uid] = ask
            inFlight = uid
            while (asks.size > max) asks.remove(asks.keys.first())
        }

        /** Another command (an action) went to the Control Point. */
        fun sentOther() {
            inFlight = null
        }

        /** The write callback of the last command. A refused command has no answer: forget its uid. */
        fun written(ok: Boolean): Long? {
            val uid = inFlight
            inFlight = null
            if (!ok && uid != null) asks.remove(uid)
            return uid.takeIf { !ok }
        }

        fun count(uid: Long): Int? = asks[uid]?.let { Ancs.count(it.actions) }

        /** The answer of [uid] arrived. */
        fun answered(uid: Long): Ask? = asks.remove(uid)

        fun removed(uid: Long) {
            asks.remove(uid)
        }

        fun clear() {
            asks.clear()
            inFlight = null
        }
    }

    private fun ByteArray.u8(i: Int) = this[i].toInt() and 0xFF
    private fun ByteArray.u32(i: Int) =
        u8(i).toLong() or (u8(i + 1).toLong() shl 8) or (u8(i + 2).toLong() shl 16) or (u8(i + 3).toLong() shl 24)
    private fun Long.le32() = ByteArray(4) { ((this shr (8 * it)) and 0xFF).toByte() }
    private fun Int.le16() = byteArrayOf((this and 0xFF).toByte(), ((this shr 8) and 0xFF).toByte())
}
