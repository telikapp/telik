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
    /** More notifications than the queue holds: the panel shows only this count. */
    val more: Int = 0,
    /** Spec 031 FR-006: the subject of a mail, the sender in a group chat. */
    val subtitle: String = "",
) {
    val hasActions get() = positive.isNotEmpty() || negative.isNotEmpty()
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
 * The order of the panels (spec 017 edge cases): one shows at a time. At most [max] wait. More notifications go into
 * one panel with their count, which shows after the waiting ones.
 */
class PanelQueue(private val max: Int = 3) {
    private val waiting = ArrayDeque<Panel>()
    private var extra = 0
    var current: Panel? = null
        private set

    /** Adds [p]. Gives true when the panel on the screen must change now. */
    fun offer(p: Panel): Boolean {
        // A call goes first: it needs an answer now.
        if (p.hasActions) {
            current?.let { if (!it.hasActions) waiting.addFirst(it) }
            current = p
            trim()
            return true
        }
        if (current == null) {
            current = p
            return true
        }
        waiting.addLast(p)
        trim()
        return false
    }

    /** The current panel closed. Gives the next panel or null. */
    fun next(): Panel? {
        current = waiting.removeFirstOrNull() ?: if (extra > 0) {
            Panel(uid = -1, bundle = "", app = "", title = "", message = "", more = extra).also { extra = 0 }
        } else null
        return current
    }

    /** Spec 031 FR-007: new text for a panel that waits or shows. Gives true when it is on the screen. */
    fun update(p: Panel): Boolean {
        // The event of a change has no action flags: the panel keeps its actions.
        fun keep(old: Panel) = p.copy(positive = old.positive, negative = old.negative)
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
        extra = 0
        current = null
    }

    private fun trim() {
        while (waiting.size > max) {
            waiting.removeLast()
            extra++
        }
    }
}
