package io.github.henry753951.airplayremote.ancs

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationStoreTest {
    private fun n(key: String, time: Long, uid: Long? = null) = StoredNotification(key, uid, "p", "App", "t", "m", time)

    @Test fun theNewestIsFirstAndAKeyIsThereOnce() {
        var list = NotificationStore.add(emptyList(), n("a", 1))
        list = NotificationStore.add(list, n("b", 2))
        list = NotificationStore.add(list, n("a", 3))
        assertEquals(listOf("a", "b"), list.map { it.key })
        assertEquals(3L, list.first().time)
    }

    @Test fun theListKeepsAtMostMax() {
        var list = emptyList<StoredNotification>()
        repeat(NotificationStore.MAX + 5) { list = NotificationStore.add(list, n("k$it", it.toLong())) }
        assertEquals(NotificationStore.MAX, list.size)
        assertEquals("k${NotificationStore.MAX + 4}", list.first().key)
    }

    @Test fun onlyCardsAfterTheLastLookAreUnread() {
        val list = listOf(n("a", 10), n("b", 20), n("c", 30))
        assertEquals(3, NotificationStore.unread(list, 0))
        assertEquals(1, NotificationStore.unread(list, 20))
    }

    @Test fun theIphoneCardsComeFirst() {
        val all = NotificationStore.merge(listOf(n("i", 1, uid = 7)), listOf(n("t", 99)))
        assertEquals(listOf("i", "t"), all.map { it.key })
    }

    @Test fun syncKeepsTheCardsThatTheIphoneHas() {
        val list = listOf(n("i1", 1, uid = 1), n("i2", 2, uid = 2), n("t", 3))
        val (keep, removed) = NotificationStore.keep(list, setOf(2L))
        assertEquals(listOf("i2", "t"), keep.map { it.key })
        assertEquals(listOf(1L), removed)
    }

    @Test fun anUpdateKeepsThePlaceAndTheTime() {
        val list = listOf(n("a", 10, uid = 1), n("b", 20, uid = 2))
        val (next, found) = NotificationStore.update(list, n("b", 99, uid = 2).copy(text = "new"))
        assertEquals(true, found)
        assertEquals(listOf("a", "b"), next.map { it.key })
        assertEquals(20L, next[1].time)
        assertEquals("new", next[1].text)
        assertEquals(false, NotificationStore.update(list, n("c", 1)).second)
    }
}
