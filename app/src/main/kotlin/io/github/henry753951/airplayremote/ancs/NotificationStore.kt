package io.github.henry753951.airplayremote.ancs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** One card of the notification list on the Home screen (spec 017 US5). */
data class StoredNotification(
    /** The key of a TV notification, or "iphone:<uid>". */
    val key: String,
    /** The ANCS uid of an iPhone notification, or null for a notification of the TV. */
    val iphoneUid: Long?,
    /** The bundle id of the iPhone app, or the package of the TV app. */
    val pkg: String,
    val app: String,
    val title: String,
    val text: String,
    /** Wall clock time in ms. */
    val time: Long,
)

/**
 * The notifications for the list on the Home screen. All of it stays in memory: no file and no log (FR-006).
 * The iPhone notifications are those of this link only.
 */
object NotificationStore {
    const val MAX = 50

    private val _iphone = MutableStateFlow<List<StoredNotification>>(emptyList())
    val iphone: StateFlow<List<StoredNotification>> = _iphone
    private val _tv = MutableStateFlow<List<StoredNotification>>(emptyList())
    val tv: StateFlow<List<StoredNotification>> = _tv
    /** The time of the last look at the list. Newer cards are unread. */
    private val _seen = MutableStateFlow(0L)
    val seen: StateFlow<Long> = _seen

    fun addIphone(n: StoredNotification) = _iphone.update { add(it, n) }

    fun removeIphone(uid: Long) = _iphone.update { list -> list.filterNot { it.iphoneUid == uid } }

    /** Spec 031 FR-003: keeps the iPhone cards of [uids] only. Gives the uids of the removed cards. */
    fun keepIphone(uids: Set<Long>): List<Long> {
        var removed = emptyList<Long>()
        _iphone.update { list ->
            val (keep, drop) = keep(list, uids)
            removed = drop
            keep
        }
        return removed
    }

    /** Spec 031 FR-007: new text for a card that is there. Gives false when the card is not there. */
    fun updateIphone(n: StoredNotification): Boolean {
        var found = false
        _iphone.update { list ->
            val (next, f) = update(list, n)
            found = f
            next
        }
        return found
    }

    fun clearIphone() { _iphone.value = emptyList() }

    fun setTv(list: List<StoredNotification>) { _tv.value = list.sortedByDescending { it.time }.take(MAX) }

    fun markRead(now: Long) { _seen.value = now }

    /** The newest first, the same key only once, at most [MAX]. */
    fun add(list: List<StoredNotification>, n: StoredNotification): List<StoredNotification> =
        (listOf(n) + list.filterNot { it.key == n.key }).take(MAX)

    /** The cards of [list] whose uid is in [uids], and the uids of the other ones. */
    fun keep(list: List<StoredNotification>, uids: Set<Long>): Pair<List<StoredNotification>, List<Long>> {
        val (keep, drop) = list.partition { it.iphoneUid == null || it.iphoneUid in uids }
        return keep to drop.mapNotNull { it.iphoneUid }
    }

    /** [list] with the card of the key of [n] replaced by [n] at the same place and with the same time. */
    fun update(list: List<StoredNotification>, n: StoredNotification): Pair<List<StoredNotification>, Boolean> {
        val i = list.indexOfFirst { it.key == n.key }
        if (i < 0) return list to false
        return list.toMutableList().apply { this[i] = n.copy(time = list[i].time) } to true
    }

    /** The iPhone cards first, then the cards of the TV. */
    fun merge(iphone: List<StoredNotification>, tv: List<StoredNotification>) = iphone + tv

    fun unread(list: List<StoredNotification>, seen: Long) = list.count { it.time > seen }
}
