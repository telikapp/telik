package io.github.henry753951.airplayremote.ancs

import org.json.JSONObject

/** What the panel shows for one notification (spec 017 US2, US4). No Android code. */
data class Panel(
    val uid: Long,
    val bundle: String,
    val app: String,
    val title: String,
    val message: String,
    val positive: String = "",
    val negative: String = "",
    /** Spec 031 FR-006: the subject of a mail, the sender in a group chat. */
    val subtitle: String = "",
    /** Spec 031 FR-010: the number of notifications of this chat in the panel. The text is of the newest one. */
    val count: Int = 1,
) {
    val hasActions get() = positive.isNotEmpty() || negative.isNotEmpty()

    /** Spec 031 FR-010: the notifications of one chat: the same app and the same title. */
    val chat get() = bundle + "\u0000" + title
}

object IphoneRules {
    /** The panel of [n], or null when the owner turned its app off. [private] hides the text (FR-005). */
    fun panel(n: Ancs.Notification, appName: String?, off: Set<String>, private: Boolean, actions: Boolean): Panel? {
        if (n.app in off) return null
        // iOS gives most notifications a "Clear" negative action. Only a positive action (a call) makes the panel take
        // the keys of the remote.
        val keys = actions && n.positive.isNotEmpty()
        return Panel(
            uid = n.uid,
            bundle = n.app,
            app = appName ?: AppNames.name(n.app),
            title = n.title,
            subtitle = if (private) "" else n.subtitle,
            message = if (private) "" else n.message,
            positive = if (keys) n.positive else "",
            negative = if (keys) n.negative else "",
        )
    }

    /** The owner's list of apps that are off: bundle ids, one per line. */
    fun parseOff(s: String): Set<String> = s.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun formatOff(off: Set<String>): String = off.sorted().joinToString("\n")

    /** The name and the icon address of an app from the App Store lookup answer, or null. */
    fun parseLookup(json: String): Pair<String, String?>? = runCatching {
        val r = JSONObject(json).optJSONArray("results")?.optJSONObject(0) ?: return null
        val name = r.optString("trackName").takeIf { it.isNotBlank() } ?: return null
        val icon = listOf("artworkUrl100", "artworkUrl60", "artworkUrl512").firstNotNullOfOrNull { k ->
            r.optString(k).takeIf { it.startsWith("https://") }
        }
        name to icon
    }.getOrNull()

    /** Spec 031 FR-011: 5 s, 1 s more for each 60 characters of text, at most 10 s. A panel with actions: 30 s. */
    fun showMs(p: Panel): Long {
        if (p.hasActions) return 30_000L
        val chars = p.title.length + p.subtitle.length + p.message.length
        return (5_000L + 1_000L * (chars / 60)).coerceAtMost(10_000L)
    }

    /** Spec 031 FR-013: how the panel shows. */
    enum class Mode { FULL, COMPACT, LIST }

    /**
     * The look of a panel for the "Panel" setting [setting] ("full", "compact" or "list"). During video, "compact" gives
     * one line. A panel with actions always shows in full: it needs an answer. [callsOnly]: during video, only a panel
     * with actions shows.
     */
    fun mode(setting: String, video: Boolean, actions: Boolean, callsOnly: Boolean = false): Mode = when {
        actions -> Mode.FULL
        setting == PANEL_LIST -> Mode.LIST
        // Spec 031 FR-022: "Only calls during video".
        callsOnly && video -> Mode.LIST
        setting == PANEL_FULL -> Mode.FULL
        video -> Mode.COMPACT
        else -> Mode.FULL
    }

    const val PANEL_FULL = "full"
    const val PANEL_COMPACT = "compact"
    const val PANEL_LIST = "list"
}

/** Names of common iPhone apps for a TV with no network. Else the last part of the bundle id. */
object AppNames {
    private val known = mapOf(
        "com.apple.MobileSMS" to "Messages",
        "com.apple.mobilephone" to "Phone",
        "com.apple.facetime" to "FaceTime",
        "com.apple.mobilemail" to "Mail",
        "com.apple.mobilecal" to "Calendar",
        "com.apple.reminders" to "Reminders",
        "com.apple.Home" to "Home",
        "ph.telegra.Telegraph" to "Telegram",
        "net.whatsapp.WhatsApp" to "WhatsApp",
        "com.burbn.instagram" to "Instagram",
        "com.google.Gmail" to "Gmail",
        "com.vk.vkclient" to "VK",
        "ru.yandex.mobile" to "Yandex",
        "com.tinyspeck.chatlyio" to "Slack",
    )

    fun name(bundle: String): String =
        known[bundle] ?: bundle.substringAfterLast('.').ifEmpty { bundle }.replaceFirstChar { it.uppercase() }
}

/**
 * The order of the panels (spec 017 edge cases, spec 031 FR-010, FR-012): one shows at a time. A notification of the
 * chat of a panel goes into that panel. At most [max] wait: the oldest one that waits goes to the list only.
 */
class PanelQueue(private val max: Int = 3) {
    private val waiting = ArrayDeque<Panel>()
    var current: Panel? = null
        private set

    /** The number of panels that wait: the panel on the screen shows it as "+N". */
    val pending get() = waiting.size

    /** Adds [p]. Gives true when the panel on the screen must change now and stay its full time again. */
    fun offer(p: Panel): Boolean {
        // A call goes first: it needs an answer now.
        if (p.hasActions) {
            current?.let { if (!it.hasActions) waiting.addFirst(it) }
            current = p
            trim()
            return true
        }
        val c = current
        if (c == null) {
            current = p
            return true
        }
        if (!c.hasActions && c.chat == p.chat) {
            current = p.copy(count = c.count + p.count)
            return true
        }
        val i = waiting.indexOfFirst { !it.hasActions && it.chat == p.chat }
        if (i >= 0) {
            waiting[i] = p.copy(count = waiting[i].count + p.count)
            return false
        }
        waiting.addLast(p)
        trim()
        return false
    }

    /** The current panel closed. Gives the next panel or null. */
    fun next(): Panel? {
        current = waiting.removeFirstOrNull()
        return current
    }

    /** Spec 031 FR-007: new text for a panel that waits or shows. Gives true when it is on the screen. */
    fun update(p: Panel): Boolean {
        // The event of a change has no action flags: the panel keeps its actions and its count.
        fun keep(old: Panel) = p.copy(positive = old.positive, negative = old.negative, count = old.count)
        val i = waiting.indexOfFirst { it.uid == p.uid }
        if (i >= 0) waiting[i] = keep(waiting[i])
        val c = current?.takeIf { it.uid == p.uid } ?: return false
        current = keep(c)
        return true
    }

    /** The iPhone removed [uid]. Gives true when it was on the screen. */
    fun remove(uid: Long): Boolean {
        waiting.removeAll { it.uid == uid }
        return current?.uid == uid
    }

    fun clear() {
        waiting.clear()
        current = null
    }

    private fun trim() {
        while (waiting.size > max) {
            val i = waiting.indexOfFirst { !it.hasActions }
            if (i < 0) break
            waiting.removeAt(i)
        }
    }
}

/**
 * Spec 031 FR-020: the keys of the remote while a panel with actions shows. The panel takes no focus: the accessibility
 * service gives each key here first. OK runs the positive action, a long Back the negative one, a short Back closes the
 * panel. The other keys go to the app on the screen.
 */
class CallKeys(private val longMs: Long = 600L) {
    enum class Result { PASS, TAKE, POSITIVE, NEGATIVE, CLOSE }

    /** The key that went down while the panel showed. A key up without it goes to the app. */
    private var down = 0

    fun reset() {
        down = 0
    }

    /** [down]: true for a key down. [heldMs]: the time from the key down to this event. */
    fun on(keyCode: Int, isDown: Boolean, repeat: Int, heldMs: Long): Result {
        val ok = keyCode in OK
        if (!ok && keyCode != BACK) return Result.PASS
        if (isDown) {
            if (repeat == 0) down = keyCode
            return if (down == keyCode) Result.TAKE else Result.PASS
        }
        if (down != keyCode) return Result.PASS
        down = 0
        return when {
            ok -> Result.POSITIVE
            heldMs >= longMs -> Result.NEGATIVE
            else -> Result.CLOSE
        }
    }

    private companion object {
        // KeyEvent.KEYCODE_DPAD_CENTER, KEYCODE_ENTER, KEYCODE_NUMPAD_ENTER, KEYCODE_BACK: no Android code here.
        val OK = setOf(23, 66, 160)
        const val BACK = 4
    }
}
