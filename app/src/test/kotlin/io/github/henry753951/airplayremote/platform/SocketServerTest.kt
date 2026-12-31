package io.github.henry753951.airplayremote.platform

import io.github.henry753951.airplayremote.shortcuts.ShortcutAction
import io.github.henry753951.airplayremote.shortcuts.ShortcutServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Spec 033 US1: a client cannot stop a server of the TV. */
class SocketServerTest {
    private val uncaught = Collections.synchronizedList(mutableListOf<Throwable>())
    private val before = Thread.getDefaultUncaughtExceptionHandler()
    private val servers = mutableListOf<SocketServer>()

    init {
        // On Android an exception that reaches this handler stops the app.
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
    }

    @After fun clean() {
        servers.forEach { it.stop() }
        Thread.setDefaultUncaughtExceptionHandler(before)
        assertEquals(emptyList<Throwable>(), uncaught)
    }

    private fun server(workers: Int = 1, handle: (Socket) -> Unit) =
        SocketServer("Test", workers, handle).also { servers += it; assertTrue(it.start(0)) }

    private fun client(server: SocketServer) = Socket("127.0.0.1", server.port!!).apply { soTimeout = 5_000 }

    private fun ask(server: SocketServer, text: String): String = client(server).use {
        it.getOutputStream().write(text.toByteArray())
        String(it.getInputStream().readBytes())
    }

    @Test fun errorsOfOneClientDoNotStopTheNextOne() {
        val errors = ArrayDeque(listOf(SocketTimeoutException(), IllegalStateException(), IOException()))
        val s = server { c -> errors.removeFirstOrNull()?.let { throw it }; c.getOutputStream().write("ok".toByteArray()) }
        repeat(3) { assertEquals("", ask(s, "")) }
        assertEquals("ok", ask(s, ""))
    }

    @Test fun clientsAboveTheQueueLimitAreClosed() {
        val hold = CountDownLatch(1)
        val s = server { hold.await(10, TimeUnit.SECONDS) }
        val waiting = List(1 + 32) { client(s).also { Thread.sleep(3) } }
        assertEquals(-1, client(s).getInputStream().read())
        hold.countDown()
        waiting.forEach { it.close() }
    }

    @Test fun aSlowClientMeetsTheDeadlineOfTheRequest() {
        val done = CountDownLatch(1)
        val s = server { c ->
            try { DeadlineInput.buffered(c, 300).readBytes() } catch (_: SocketTimeoutException) { done.countDown() }
        }
        client(s).use { c ->
            // One byte each 50 ms: a plain socket timeout of 300 ms never ends this.
            val slow = Thread { runCatching { while (true) { c.getOutputStream().write(1); Thread.sleep(50) } } }.apply { start() }
            assertTrue(done.await(3, TimeUnit.SECONDS))
            slow.interrupt()
        }
    }

    @Test fun startsAgainAfterAStopAndReportsABusyPort() {
        val s = server { }
        val other = SocketServer("Other", 1) { }
        assertFalse(other.start(s.port!!))
        s.stop()
        assertNull(s.port)
        assertTrue(s.start(0))
    }

    private val actions = Collections.synchronizedList(mutableListOf<ShortcutAction>())
    private fun shortcuts() = server { c -> ShortcutServer.serve(c, { "TOKEN-TOKEN" }) { actions += it } }

    @Test fun shortcutsRunOnlyWithTheToken() {
        val s = shortcuts()
        assertTrue(ask(s, "POST /v1/key?name=play HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 401"))
        assertEquals(emptyList<ShortcutAction>(), actions)
        val ok = ask(s, "POST /v1/key?name=play HTTP/1.1\r\nAuthorization: Bearer TOKEN-TOKEN\r\n\r\n")
        assertTrue(ok, ok.startsWith("HTTP/1.1 200 OK"))
        assertTrue(ok, ok.endsWith("""{"status":200,"result":"ok"}"""))
        assertEquals(listOf<ShortcutAction>(ShortcutAction.Key("play")), actions)
    }

    @Test fun shortcutsAnswerABadRequest() {
        val s = shortcuts()
        assertTrue(ask(s, "hello\r\n\r\n").startsWith("HTTP/1.1 400"))
        assertTrue(ask(s, "GET /" + "a".repeat(9000) + " HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 431"))
        client(s).use { it.setSoLinger(true, 0) }
        assertTrue(ask(s, "GET /none HTTP/1.1\r\nAuthorization: Bearer TOKEN-TOKEN\r\n\r\n").startsWith("HTTP/1.1 404"))
    }
}
