package io.github.henry753951.airplayremote.mcp

import io.github.henry753951.airplayremote.sleep.FakeTv
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerToolTest {
    private val token = "ABCD-EFGH-JKLM-NPQR-STUV-WXYZ-23"
    private val tv = FakeTv()
    private val powerCalls = mutableListOf<String>()
    private val protocol = McpProtocol(listOf(powerTool(tv.timer) { powerCalls += it; "power: on" }), "test")

    private fun route(args: String, auth: String? = "Bearer $token", remote: Boolean = false): Pair<Int, String?> {
        val body = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"power","arguments":$args}}"""
        val request = McpHttp.Request("POST", "/mcp", auth?.let { mapOf("authorization" to it) } ?: emptyMap(), body.toByteArray())
        return protocol.route(request, clientLocal = true, remote = remote) { it == "Bearer $token" }
    }

    private fun result(args: String): JSONObject {
        val (status, body) = route(args)
        assertEquals(200, status)
        return JSONObject(body!!).getJSONObject("result")
    }

    private fun JSONObject.text(): String = getJSONArray("content").getJSONObject(0).getString("text")

    private fun ok(args: String) = result(args).also { assertFalse(it.text(), it.getBoolean("isError")) }.text()
    private fun error(args: String) = result(args).also { assertTrue(it.text(), it.getBoolean("isError")) }.text()

    @Test fun setsReadsAndCancelsTheTimer() {
        assertEquals("sleep timer: 60 min left", ok("""{"action":"timer","minutes":60}"""))
        assertEquals(tv.time + 60 * 60_000L, tv.timer.end.value)
        tv.pass(10 * 60_000L)
        assertEquals("power: on; sleep timer: 50 min left", ok("""{"action":"status"}"""))
        assertEquals("sleep timer: off", ok("""{"action":"cancel_timer"}"""))
        assertNull(tv.timer.end.value)
        assertEquals("power: on; sleep timer: off", ok("{}"))
        tv.pass(120 * 60_000L)
        assertTrue(tv.standbyCalls.isEmpty())
    }

    @Test fun theAgentAndTheHomeScreenShareTheTimer() {
        tv.timer.next()
        assertEquals("power: on; sleep timer: 30 min left", ok("{}"))
        ok("""{"action":"timer","minutes":45}""")
        tv.timer.next()
        assertEquals("power: on; sleep timer: 60 min left", ok("{}"))
    }

    @Test fun onAndOffStayAsTheyWere() {
        assertEquals("power: on", ok("""{"action":"off"}"""))
        assertEquals("power: on", ok("""{"action":"on"}"""))
        assertEquals(listOf("off", "on"), powerCalls)
    }

    @Test fun refusesWrongMinutes() {
        for (args in listOf(
            """{"action":"timer"}""",
            """{"action":"timer","minutes":0}""",
            """{"action":"timer","minutes":-5}""",
            """{"action":"timer","minutes":481}""",
            """{"action":"timer","minutes":"soon"}""",
        )) error(args)
        assertNull(tv.timer.end.value)
    }

    @Test fun offWithMinutesDoesNotTurnTheTvOff() {
        error("""{"action":"off","minutes":60}""")
        assertTrue(powerCalls.isEmpty())
        assertNull(tv.timer.end.value)
    }

    @Test fun saysWhyTheTimerCannotStart() {
        tv.access = false
        assertEquals(NO_ACCESSIBILITY, error("""{"action":"timer","minutes":60}"""))
        tv.access = true
        tv.on = false
        assertTrue(error("""{"action":"timer","minutes":60}""").contains("standby"))
        assertNull(tv.timer.end.value)
    }

    @Test fun withoutATokenTheTimerDoesNotChange() {
        tv.timer.start(30)
        val end = tv.timer.end.value
        for (remote in listOf(false, true)) for (auth in listOf(null, "Bearer WRONG")) {
            for (args in listOf("""{"action":"timer","minutes":60}""", """{"action":"cancel_timer"}""", "{}")) {
                val (status, body) = route(args, auth, remote)
                assertEquals(401, status)
                assertFalse(body!!.contains("sleep timer"))
            }
        }
        assertEquals(end, tv.timer.end.value)
        assertTrue(powerCalls.isEmpty())
    }
}
