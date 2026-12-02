package io.github.henry753951.airplayremote.battery

/**
 * Spec 020 plan D2: the "proximity pairing" frame (type 0x07) in the Apple manufacturer data of AirPods.
 * The decoding follows OpenPods. It has no Android code.
 */
object ProximityPairing {
    const val APPLE = 0x004C
    const val TYPE = 0x07
    private const val UNKNOWN = 0xF
    /** Bytes from the type byte up to the case nibble. */
    private const val MIN_SIZE = 8
    private const val FULL_LENGTH = 0x19
    private const val FULL_PREFIX = 0x01

    /** A level is a percent, or null when the frame has no value. */
    data class Frame(
        val model: Int,
        val left: Int?,
        val right: Int?,
        val case: Int?,
        val leftCharging: Boolean,
        val rightCharging: Boolean,
        val caseCharging: Boolean,
        /** AirPods Max: one battery in [single]. */
        val single: Int? = null,
        val singleCharging: Boolean = false,
    ) {
        val isSingle get() = model in SINGLE
        val name get() = NAMES[model] ?: "AirPods"
        val hasLevel get() = if (isSingle) single != null else left != null || right != null || case != null
    }

    /** Model numbers as Apple writes them (the two bytes are little endian in the frame). */
    private val NAMES = mapOf(
        0x2002 to "AirPods", 0x200F to "AirPods 2", 0x2013 to "AirPods 3",
        0x2019 to "AirPods 4", 0x201B to "AirPods 4",
        0x200E to "AirPods Pro", 0x2014 to "AirPods Pro 2", 0x2024 to "AirPods Pro 2", 0x2027 to "AirPods Pro 3",
        0x200A to "AirPods Max", 0x201F to "AirPods Max",
    )
    private val SINGLE = setOf(0x200A, 0x201F)

    /**
     * Reads [data], the manufacturer data of company [APPLE] without the company id. The data can hold more than one
     * Apple message (type, length, value). Gives null when no proximity pairing message is there.
     */
    fun parse(data: ByteArray): Frame? {
        var i = 0
        while (i + 1 < data.size) {
            val type = data[i].toInt() and 0xFF
            val length = data[i + 1].toInt() and 0xFF
            if (type == TYPE) return parseMessage(data, i)
            i += 2 + length
        }
        return null
    }

    private fun parseMessage(data: ByteArray, at: Int): Frame? {
        if (data.size - at < MIN_SIZE) return null
        fun byte(n: Int) = data[at + n].toInt() and 0xFF
        // Only the full frame (length 0x19, prefix 0x01) has the levels in clear text. The short frame
        // (length 0x11, prefix 0x06) is encrypted: its bytes are random, so it gives no level.
        if (byte(1) != FULL_LENGTH || byte(2) != FULL_PREFIX) return null
        val model = byte(3) or (byte(4) shl 8)
        // OpenPods: the low nibble of byte 6 goes with charging bit 0x1, the high nibble with bit 0x2. Bit 0x20 of
        // the status set: the left bud is in the low nibble. Clear: the buds change places.
        val leftLow = byte(5) and 0x20 != 0
        val low = byte(6) and 0xF
        val high = byte(6) shr 4
        val flags = byte(7) shr 4
        val lowCharging = flags and 0x1 != 0
        val highCharging = flags and 0x2 != 0
        val left = level(if (leftLow) low else high)
        return Frame(
            model = model,
            left = left,
            right = level(if (leftLow) high else low),
            case = level(byte(7) and 0xF),
            leftCharging = if (leftLow) lowCharging else highCharging,
            rightCharging = if (leftLow) highCharging else lowCharging,
            caseCharging = flags and 0x4 != 0,
            // AirPods Max: OpenPods reads the one battery as the left bud, with charging bit 0x1.
            single = left,
            singleCharging = lowCharging,
        )
    }

    /** 0 to 10 is the level in tens of percent. 0xF and other values mean "unknown". */
    private fun level(nibble: Int): Int? = if (nibble == UNKNOWN || nibble > 10) null else nibble * 10
}
