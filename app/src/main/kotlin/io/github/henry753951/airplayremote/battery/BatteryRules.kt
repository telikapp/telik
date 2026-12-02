package io.github.henry753951.airplayremote.battery

/**
 * Spec 020: the last battery values and the pills of the Home screen. Times are in milliseconds since the boot.
 * It has no Android code.
 */
object BatteryRules {
    /** FR-005: a value older than this goes away. */
    const val MAX_AGE_MS = 10 * 60_000L
    /** FR-004: a level of this percent or less is low. */
    const val LOW = 20
    /** Plan D3: weaker frames are AirPods of a neighbor. */
    const val MIN_RSSI = -85

    /** [risingAt]: the time of the last rise of [level]. The Battery Service has no charging state, so a rise means charging. */
    data class Iphone(val level: Int, val at: Long, val risingAt: Long? = null)

    /** Plan D1: the iPhone shows charging this long after the last rise of its level. */
    const val RISING_MS = 5 * 60_000L

    data class Buds(val frame: ProximityPairing.Frame, val rssi: Int, val at: Long)

    data class Values(val iphone: Iphone? = null, val buds: Map<Int, Buds> = emptyMap())

    enum class Device { IPHONE, BUDS, HEADPHONES }

    enum class Part { LEFT, RIGHT, CASE, LEVEL }

    /** One level on a pill. The UI gives the label of [part]. */
    data class Level(val part: Part, val percent: Int, val charging: Boolean) {
        val low get() = percent <= LOW
    }

    data class Pill(val device: Device, val name: String, val levels: List<Level>)

    /** A new iPhone level. Battery Level is one byte, 0 to 100. */
    fun iphone(values: Values, raw: ByteArray?, now: Long): Values {
        val level = raw?.firstOrNull()?.toInt()?.and(0xFF)?.takeIf { it <= 100 } ?: return values
        val old = values.iphone
        val risingAt = when {
            old == null -> null
            level > old.level -> now
            level < old.level -> null
            else -> old.risingAt
        }
        return values.copy(iphone = Iphone(level, now, risingAt))
    }

    /**
     * A new AirPods frame. One value per model: a stronger frame of the same model wins while both are fresh, so the
     * AirPods of a neighbor do not replace the near ones.
     */
    fun buds(values: Values, frame: ProximityPairing.Frame, rssi: Int, now: Long): Values {
        if (rssi < MIN_RSSI || !frame.hasLevel) return values
        val old = values.buds[frame.model]
        if (old != null && now - old.at < SAME_SCAN_MS && old.rssi > rssi) return values
        return values.copy(buds = values.buds + (frame.model to Buds(frame, rssi, now)))
    }

    /** Frames of one scan window come in this time. */
    private const val SAME_SCAN_MS = 10_000L

    /**
     * The pills to show, the iPhone first. [linkUp]: the link to the iPhone is up, so its value stays (plan D1).
     */
    fun pills(values: Values, now: Long, linkUp: Boolean): List<Pill> = buildList {
        values.iphone?.takeIf { linkUp || fresh(it.at, now) }?.let {
            val charging = it.risingAt != null && now - it.risingAt <= RISING_MS
            add(Pill(Device.IPHONE, "iPhone", listOf(Level(Part.LEVEL, it.level, charging))))
        }
        values.buds.values.filter { fresh(it.at, now) }.sortedBy { it.frame.model }.forEach { b ->
            val f = b.frame
            if (f.isSingle) {
                f.single?.let { add(Pill(Device.HEADPHONES, f.name, listOf(Level(Part.LEVEL, it, f.singleCharging)))) }
            } else {
                val levels = listOfNotNull(
                    f.left?.let { Level(Part.LEFT, it, f.leftCharging) },
                    f.right?.let { Level(Part.RIGHT, it, f.rightCharging) },
                    f.case?.let { Level(Part.CASE, it, f.caseCharging) },
                )
                if (levels.isNotEmpty()) add(Pill(Device.BUDS, f.name, levels))
            }
        }
    }

    /** Spec 023: buds within this many percent show one number. */
    const val SAME_BUDS = 10

    /**
     * Spec 023 US2: the levels of a pill for the top bar. Buds within [SAME_BUDS] percent show one number (the lower one).
     * The case shows only when no bud level is known.
     */
    fun compact(pill: Pill): List<Level> {
        if (pill.device != Device.BUDS) return pill.levels
        val left = pill.levels.firstOrNull { it.part == Part.LEFT }
        val right = pill.levels.firstOrNull { it.part == Part.RIGHT }
        val case = pill.levels.firstOrNull { it.part == Part.CASE }
        return when {
            left != null && right != null && kotlin.math.abs(left.percent - right.percent) <= SAME_BUDS ->
                listOf(Level(Part.LEVEL, minOf(left.percent, right.percent), left.charging || right.charging))
            left != null || right != null -> listOfNotNull(left, right)
            else -> listOfNotNull(case)
        }
    }

    private fun fresh(at: Long, now: Long) = now - at <= MAX_AGE_MS
}
