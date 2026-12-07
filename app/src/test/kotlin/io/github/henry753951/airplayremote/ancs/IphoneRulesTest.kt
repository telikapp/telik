package io.github.henry753951.airplayremote.ancs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IphoneRulesTest {
    private val n = Ancs.Notification(5, "ph.telegra.Telegraph", "Мама", "Ты где?", "Ответить", "Отклонить")

    private fun p(uid: Long, actions: Boolean = false) =
        Panel(uid, "b", "App", "t$uid", "m", if (actions) "Yes" else "", if (actions) "No" else "")

    @Test fun aPanelHasTheAppNameAndTheText() {
        val panel = IphoneRules.panel(n, "Telegram", emptySet(), private = false, actions = false)!!
        assertEquals("Telegram", panel.app)
        assertEquals("Мама", panel.title)
        assertEquals("Ты где?", panel.message)
        assertFalse(panel.hasActions)
    }

    @Test fun thePrivateModeHidesTheText() =
        assertEquals("", IphoneRules.panel(n, null, emptySet(), private = true, actions = false)!!.message)

    @Test fun anAppThatIsOffGivesNoPanel() =
        assertNull(IphoneRules.panel(n, null, setOf("ph.telegra.Telegraph"), private = false, actions = false))

    @Test fun actionsAreKeptOnlyWhenTheEventHasThem() =
        assertTrue(IphoneRules.panel(n, null, emptySet(), private = false, actions = true)!!.hasActions)

    @Test fun aClearActionAloneTakesNoKeys() {
        val clear = n.copy(positive = "", negative = "Clear")
        assertFalse(IphoneRules.panel(clear, null, emptySet(), private = false, actions = true)!!.hasActions)
    }

    @Test fun withNoNameTheTableGivesOne() {
        assertEquals("Telegram", IphoneRules.panel(n, null, emptySet(), false, false)!!.app)
        assertEquals("Mybank", AppNames.name("com.example.mybank"))
    }

    @Test fun theOffListRoundTrips() {
        val off = setOf("b.two", "a.one")
        assertEquals(off, IphoneRules.parseOff(IphoneRules.formatOff(off)))
        assertEquals(emptySet<String>(), IphoneRules.parseOff("\n \n"))
    }

    @Test fun parsesTheLookupAnswer() {
        val json = """{"resultCount":1,"results":[{"trackName":"Telegram Messenger","artworkUrl100":"https://is1.example/a.jpg"}]}"""
        assertEquals("Telegram Messenger" to "https://is1.example/a.jpg", IphoneRules.parseLookup(json))
        assertNull(IphoneRules.parseLookup("""{"resultCount":0,"results":[]}"""))
        assertNull(IphoneRules.parseLookup("not json"))
    }

    @Test fun anHttpIconIsDropped() {
        val json = """{"results":[{"trackName":"X","artworkUrl100":"http://a/b.jpg"}]}"""
        assertEquals("X" to null, IphoneRules.parseLookup(json))
    }

    @Test fun theQueueShowsOneAtATime() {
        val q = PanelQueue()
        assertTrue(q.offer(p(1)))
        assertFalse(q.offer(p(2)))
        assertEquals(1L, q.current!!.uid)
        assertEquals(2L, q.next()!!.uid)
        assertNull(q.next())
    }

    @Test fun moreThanThreeWaitingDropTheOldest() {
        // Spec 031 FR-012: the oldest that waits goes to the list only. No panel "N more".
        val q = PanelQueue(max = 3)
        (1L..6L).forEach { q.offer(p(it)) }
        assertEquals(3, q.pending)
        assertEquals(listOf(4L, 5L, 6L), List(3) { q.next()!!.uid })
        assertNull(q.next())
    }

    @Test fun aCallInTheQueueIsNotDropped() {
        val q = PanelQueue(max = 1)
        q.offer(p(1))
        q.offer(p(2, actions = true))
        q.offer(p(3))
        q.offer(p(4))
        assertEquals(2L, q.current!!.uid)
        assertEquals(listOf(4L), List(q.pending) { q.next()!!.uid })
    }

    @Test fun messagesOfTheChatOnTheScreenUpdateThePanel() {
        // Spec 031 FR-010.
        val q = PanelQueue()
        val chat = { uid: Long, text: String -> Panel(uid, "tg", "Telegram", "Маша", text) }
        assertTrue(q.offer(chat(1, "a")))
        assertTrue(q.offer(chat(2, "b")))
        assertTrue(q.offer(chat(3, "c")))
        assertEquals(3, q.current!!.count)
        assertEquals("c", q.current!!.message)
        assertEquals(3L, q.current!!.uid)
        assertEquals(0, q.pending)
    }

    @Test fun messagesOfAWaitingChatJoinItsPanel() {
        val q = PanelQueue()
        q.offer(Panel(1, "tg", "Telegram", "Маша", "a"))
        assertFalse(q.offer(Panel(2, "tg", "Telegram", "Петя", "b")))
        assertFalse(q.offer(Panel(3, "tg", "Telegram", "Петя", "c")))
        assertEquals(1, q.pending)
        val next = q.next()!!
        assertEquals(2, next.count)
        assertEquals("c", next.message)
    }

    @Test fun theShowTimeGrowsWithTheText() {
        assertEquals(5_000L, IphoneRules.showMs(Panel(1, "b", "A", "t", "short")))
        assertEquals(7_000L, IphoneRules.showMs(Panel(1, "b", "A", "", "x".repeat(150))))
        assertEquals(10_000L, IphoneRules.showMs(Panel(1, "b", "A", "", "x".repeat(2000))))
        assertEquals(30_000L, IphoneRules.showMs(p(1, actions = true)))
    }

    @Test fun theModeFollowsTheSettingAndTheVideo() {
        assertEquals(IphoneRules.Mode.COMPACT, IphoneRules.mode(IphoneRules.PANEL_COMPACT, video = true, actions = false))
        assertEquals(IphoneRules.Mode.FULL, IphoneRules.mode(IphoneRules.PANEL_COMPACT, video = false, actions = false))
        assertEquals(IphoneRules.Mode.FULL, IphoneRules.mode(IphoneRules.PANEL_FULL, video = true, actions = false))
        assertEquals(IphoneRules.Mode.LIST, IphoneRules.mode(IphoneRules.PANEL_LIST, video = false, actions = false))
        assertEquals(IphoneRules.Mode.FULL, IphoneRules.mode(IphoneRules.PANEL_LIST, video = true, actions = true))
    }

    @Test fun aCallGoesFirstAndTheOldPanelWaits() {
        val q = PanelQueue()
        q.offer(p(1))
        assertTrue(q.offer(p(9, actions = true)))
        assertEquals(9L, q.current!!.uid)
        assertEquals(1L, q.next()!!.uid)
    }

    @Test fun removeTellsWhenThePanelIsOnTheScreen() {
        val q = PanelQueue()
        q.offer(p(1))
        q.offer(p(2))
        assertFalse(q.remove(2))
        assertTrue(q.remove(1))
        assertNull(q.next())
    }

    @Test fun thePrivateModeHidesTheSubtitle() {
        val mail = n.copy(subtitle = "Счёт")
        assertEquals("Счёт", IphoneRules.panel(mail, null, emptySet(), private = false, actions = false)!!.subtitle)
        assertEquals("", IphoneRules.panel(mail, null, emptySet(), private = true, actions = false)!!.subtitle)
    }

    @Test fun anUpdateChangesTheTextAndKeepsTheActions() {
        val q = PanelQueue()
        q.offer(p(1, actions = true))
        q.offer(p(2))
        assertTrue(q.update(p(1).copy(message = "new")))
        assertEquals("new", q.current!!.message)
        assertTrue(q.current!!.hasActions)
        assertFalse(q.update(p(2).copy(message = "two")))
        assertEquals("two", q.next()!!.message)
        assertFalse(q.update(p(9)))
    }

    @Test fun duringVideoOnlyCallsShowWhenTheOwnerAsks() {
        assertEquals(IphoneRules.Mode.LIST, IphoneRules.mode(IphoneRules.PANEL_FULL, video = true, actions = false, callsOnly = true))
        assertEquals(IphoneRules.Mode.FULL, IphoneRules.mode(IphoneRules.PANEL_FULL, video = false, actions = false, callsOnly = true))
        assertEquals(IphoneRules.Mode.FULL, IphoneRules.mode(IphoneRules.PANEL_COMPACT, video = true, actions = true, callsOnly = true))
    }

    private val ok = 23
    private val back = 4
    private val left = 21

    @Test fun okAnswersTheCall() {
        val k = CallKeys()
        assertEquals(CallKeys.Result.TAKE, k.on(ok, isDown = true, repeat = 0, heldMs = 0))
        assertEquals(CallKeys.Result.POSITIVE, k.on(ok, isDown = false, repeat = 0, heldMs = 120))
    }

    @Test fun aShortBackClosesAndALongBackDeclines() {
        val k = CallKeys(longMs = 600)
        k.on(back, true, 0, 0)
        assertEquals(CallKeys.Result.CLOSE, k.on(back, false, 0, 200))
        k.on(back, true, 0, 0)
        assertEquals(CallKeys.Result.TAKE, k.on(back, true, 1, 500))
        assertEquals(CallKeys.Result.NEGATIVE, k.on(back, false, 0, 800))
    }

    @Test fun otherKeysGoToTheApp() {
        val k = CallKeys()
        assertEquals(CallKeys.Result.PASS, k.on(left, true, 0, 0))
        assertEquals(CallKeys.Result.PASS, k.on(left, false, 0, 50))
    }

    @Test fun aKeyUpWithoutItsDownGoesToTheApp() {
        // The key went down before the panel showed: the app has the down, so it gets the up too.
        val k = CallKeys()
        assertEquals(CallKeys.Result.PASS, k.on(ok, isDown = false, repeat = 0, heldMs = 100))
        assertEquals(CallKeys.Result.PASS, k.on(back, isDown = true, repeat = 3, heldMs = 900))
        assertEquals(CallKeys.Result.PASS, k.on(back, isDown = false, repeat = 0, heldMs = 1000))
    }
}
