package io.github.henry753951.airplayremote.ancs

/**
 * The iPhone notifications that the TV already showed. iOS sends some of them again as new after a reconnect.
 * The uid alone is not enough: an iPhone counts from the start again after its own restart, so a new notification
 * can have an old uid. The same uid with other text is a new notification.
 */
class ShownOnce(private val limit: Int = 500) {
    private val seen = LinkedHashMap<Long, Int>()

    /** Gives false when the TV showed [n] before. */
    @Synchronized
    fun add(n: Ancs.Notification): Boolean {
        val content = listOf(n.app, n.title, n.subtitle, n.message).hashCode()
        if (seen[n.uid] == content) return false
        seen.remove(n.uid)
        seen[n.uid] = content
        if (seen.size > limit) seen.remove(seen.keys.first())
        return true
    }

    @Synchronized
    fun remove(uid: Long) { seen.remove(uid) }

    /** Keeps the uids that the iPhone still has. */
    @Synchronized
    fun keep(uids: Set<Long>) { seen.keys.retainAll(uids) }

    @Synchronized
    fun clear() = seen.clear()
}
