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

    /** The Battery Service of the iPhone gives only the level, with no charging state. */
    data class Iphone(val level: Int, val at: Long)

    data class Buds(val frame: ProximityPairing.Frame, val rssi: Int, val at: Long)

    /** Spec 022: a headset connected over Bluetooth classic. Android gives only the level. */
    data class Headset(val name: String, val level: Int)

    /** [headsets]: the connected devices by a key that stays in memory (the address). */
    data class Values(
        val iphone: Iphone? = null,
        val buds: Map<Int, Buds> = emptyMap(),
        val headsets: Map<String, Headset> = emptyMap(),
    )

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
        return values.copy(iphone = Iphone(level, now))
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

    /**
     * Spec 022: a new level of a connected device. A level outside 0 to 100 (Android gives -1 for "unknown") removes
     * the device, so Telik shows no guess.
     */
    fun headset(values: Values, key: String, name: String, level: Int): Values =
        if (level !in 0..100) headsetGone(values, key)
        else values.copy(headsets = values.headsets + (key to Headset(name, level)))

    /** Spec 022: the device disconnected. */
    fun headsetGone(values: Values, key: String): Values =
        if (key in values.headsets) values.copy(headsets = values.headsets - key) else values

    /** Frames of one scan window come in this time. */
    private const val SAME_SCAN_MS = 10_000L

    /**
     * The pills to show: the iPhone, the AirPods frames, then the connected devices. [linkUp]: the link to the iPhone
     * is up, so its value stays (plan D1). Spec 022 plan D3: one product gives one pill.
     */
    fun pills(values: Values, now: Long, linkUp: Boolean): List<Pill> = buildList {
        values.iphone?.takeIf { linkUp || fresh(it.at, now) }?.let {
            add(Pill(Device.IPHONE, "iPhone", listOf(Level(Part.LEVEL, it.level, false))))
        }
        val frames = values.buds.values.filter { fresh(it.at, now) }.sortedBy { it.frame.model }
            .mapNotNull { budsPill(it.frame) }
        val headsets = values.headsets.entries.sortedBy { it.key }.map { it.value }
        // A connected device of the same family as a frame with left or right gives no pill.
        val shown = headsets.filter { h ->
            val family = family(h.name)
            frames.none { family != null && family(it.name) == family && it.hasBuds }
        }
        val replaced = shown.mapNotNull { family(it.name) }.toSet()
        frames.filter { it.hasBuds || family(it.name) !in replaced }.forEach { add(it) }
        shown.forEach { h ->
            val device = if (family(h.name) == Family.MAX || family(h.name) == null) Device.HEADPHONES else Device.BUDS
            add(Pill(device, h.name, listOf(Level(Part.LEVEL, h.level, false))))
        }
    }

    private fun budsPill(f: ProximityPairing.Frame): Pill? {
        if (f.isSingle) {
            return f.single?.let { Pill(Device.HEADPHONES, f.name, listOf(Level(Part.LEVEL, it, f.singleCharging))) }
        }
        val levels = listOfNotNull(
            f.left?.let { Level(Part.LEFT, it, f.leftCharging) },
            f.right?.let { Level(Part.RIGHT, it, f.rightCharging) },
            f.case?.let { Level(Part.CASE, it, f.caseCharging) },
        )
        return if (levels.isEmpty()) null else Pill(Device.BUDS, f.name, levels)
    }

    private val Pill.hasBuds get() = levels.any { it.part == Part.LEFT || it.part == Part.RIGHT }

    /** Spec 022 plan D3: the product family in a name. A renamed device keeps it in most cases. */
    enum class Family { MAX, PRO, AIRPODS }

    fun family(name: String): Family? {
        val n = name.lowercase(java.util.Locale.ROOT)
        return when {
            "airpods max" in n -> Family.MAX
            "airpods pro" in n -> Family.PRO
            "airpods" in n -> Family.AIRPODS
            else -> null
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

    /** Spec 034 FR-006: the level of the ring, the lowest of the levels on the entry. */
    fun lowest(pill: Pill): Level? = compact(pill).minByOrNull { it.percent }

    /** Spec 030: one part of the screensaver line. A low part shows in red. */
    data class Segment(val text: String, val low: Boolean)

    /** Spec 030: the pills as one line, the same levels as the top bar. [label] gives the text of a level. */
    fun segments(pills: List<Pill>, label: (Level) -> String): List<Segment> = buildList {
        pills.forEachIndexed { i, pill ->
            add(Segment((if (i > 0) "   " else "") + pill.name, false))
            compact(pill).forEach { add(Segment(" " + label(it) + if (it.charging) " \u26A1" else "", it.low)) }
        }
    }

    private fun fresh(at: Long, now: Long) = now - at <= MAX_AGE_MS
}
