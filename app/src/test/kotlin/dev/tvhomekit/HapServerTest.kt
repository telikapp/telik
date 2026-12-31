package dev.tvhomekit

import java.io.EOFException
import java.net.SocketException
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Spec 033 US1: the HomeKit server over a real socket. */
class HapServerTest {
    private val store = MemoryStore()
    private var volume = 10
    private val database = HapDatabase(
        listOf(
            HapService(
                iid = 1,
                type = "D8",
                characteristics = listOf(
                    Characteristic(10, "B0", "uint8", listOf("pr", "pw", "ev"), { volume }, { volume = toInt(it) }),
                ),
            ),
        ),
    )
    private var pairingChanges = 0
    private val server = HapServer(store, database) { pairingChanges++ }
    private val port = server.start(0)

    private fun paired(id: String = "phone", seed: Byte = 9, admin: Boolean = true): HapClient {
        val client = HapClient(port, id, ByteArray(32) { seed })
        store.createUser(id, client.publicKey, admin)
        assertNull(client.verify().error)
        return client
    }

    private fun assertClosed(client: HapClient) {
        try {
            val answer = client.read()
            fail("the connection is open: ${answer.head}")
        } catch (_: EOFException) {
        } catch (_: SocketException) {
        }
    }

    @Test
    fun `pairing without the PIN is rejected`() {
        val client = HapClient(port)
        client.startSetup()
        assertEquals(Tlv.ERROR_AUTHENTICATION, client.finishSetup(ByteArray(0)).error)
        assertEquals(emptyList<String>(), store.users())
    }

    @Test
    fun `pairing after a wrong PIN is rejected`() {
        val client = HapClient(port)
        val (answer, key) = client.proveSetup("000-00-000")
        assertEquals(Tlv.ERROR_AUTHENTICATION, answer.error)
        assertEquals(Tlv.ERROR_AUTHENTICATION, client.finishSetup(key).error)
        assertEquals(emptyList<String>(), store.users())
    }

    @Test
    fun `a client that knows only the public values cannot finish`() {
        val client = HapClient(port)
        val start = client.startSetup().tlv
        val guess = SrpClient("111-22-333", start.getValue(Tlv.SALT), start.getValue(Tlv.PUBLIC_KEY))
        client.post(
            "/pair-setup", Tlv.STATE to Tlv.state(3), Tlv.PUBLIC_KEY to guess.publicKey, Tlv.PROOF to ByteArray(64),
        )
        for (key in listOf(ByteArray(0), guess.sessionKey)) {
            assertEquals(Tlv.ERROR_AUTHENTICATION, client.finishSetup(key).error)
        }
        assertEquals(emptyList<String>(), store.users())
    }

    @Test
    fun `the correct PIN pairs and then the controls work`() {
        val client = HapClient(port)
        val (answer, key) = client.proveSetup(store.pin)
        assertNull(answer.error)
        assertNull(client.finishSetup(key).error)
        assertEquals(listOf("phone"), store.users())
        assertTrue(store.userIsAdmin("phone"))
        assertEquals(1, pairingChanges)

        assertEquals(Tlv.ERROR_UNAVAILABLE, HapClient(port).startSetup().error)

        assertNull(client.verify().error)
        assertEquals(204, client.request("PUT", "/characteristics", """{"characteristics":[{"iid":10,"value":42}]}""".toByteArray()).status)
        val read = client.request("GET", "/characteristics?id=1.10")
        val item = JSONObject(String(read.body)).getJSONArray("characteristics").getJSONObject(0)
        assertEquals(42, item.getInt("value"))
        assertEquals(200, client.request("GET", "/accessories").status)
    }

    @Test
    fun `controls need a verified connection`() {
        val client = HapClient(port)
        assertEquals(470, client.request("GET", "/accessories").status)
        assertEquals(470, client.request("PUT", "/characteristics", "{}".toByteArray()).status)
        assertEquals(Tlv.ERROR_AUTHENTICATION, client.verify().error)
        assertEquals(470, client.post("/pairings", Tlv.METHOD to byteArrayOf(5)).status)
    }

    @Test
    fun `a wrong body length from the client does not stop the server`() {
        for (length in listOf("2000000000", "-1", "x")) {
            val client = HapClient(port)
            client.send("POST /pair-setup HTTP/1.1\r\nContent-Length: $length\r\n\r\n".toByteArray())
            assertClosed(client)
        }
        assertEquals(204, HapClient(port).request("POST", "/identify").status)
    }

    @Test
    fun `a TLV value longer than 255 bytes is joined`() {
        val value = ByteArray(600) { it.toByte() }
        val encoded = Tlv.encode(Tlv.PROOF to value, Tlv.STATE to Tlv.state(1))
        assertEquals(600 + 3 * 2 + 3, encoded.size)
        assertArrayEquals(value, Tlv.decode(encoded).getValue(Tlv.PROOF))
    }

    @Test
    fun `a head without an end is limited`() {
        var sent = 0
        val error = runCatching { HapRequest.read { sent++; 'a'.code } }.exceptionOrNull()
        assertTrue(error is java.io.IOException)
        assertEquals(16 * 1024, sent)
    }

    @Test
    fun `the start of another client does not break a pairing`() {
        val owner = HapClient(port)
        val (_, key) = owner.proveSetup(store.pin)
        HapClient(port, "other").startSetup()
        assertNull(owner.finishSetup(key).error)
    }

    @Test
    fun `only the first of two correct clients becomes the owner`() {
        val first = HapClient(port, "first")
        val second = HapClient(port, "second", ByteArray(32) { 3 })
        val firstKey = first.proveSetup(store.pin).second
        val secondKey = second.proveSetup(store.pin).second
        assertNull(first.finishSetup(firstKey).error)
        assertEquals(Tlv.ERROR_UNAVAILABLE, second.finishSetup(secondKey).error)
        assertEquals(listOf("first"), store.users())
    }

    @Test
    fun `pairing closes after 100 wrong PINs`() {
        val client = HapClient(port)
        repeat(100) {
            client.startSetup()
            val wrong = client.post(
                "/pair-setup",
                Tlv.STATE to Tlv.state(3), Tlv.PUBLIC_KEY to byteArrayOf(5), Tlv.PROOF to ByteArray(64),
            )
            assertEquals(Tlv.ERROR_AUTHENTICATION, wrong.error)
        }
        assertEquals(Tlv.ERROR_MAX_TRIES, client.startSetup().error)
    }

    @Test
    fun `a guest cannot change the users`() {
        paired("owner", 1)
        val guest = paired("guest", 2, admin = false)
        val add = guest.post(
            "/pairings",
            Tlv.METHOD to byteArrayOf(3),
            Tlv.IDENTIFIER to "evil".toByteArray(),
            Tlv.PUBLIC_KEY to ByteArray(32),
            Tlv.PERMISSIONS to byteArrayOf(1),
        )
        assertEquals(Tlv.ERROR_AUTHENTICATION, add.error)
        guest.post("/pairings", Tlv.METHOD to byteArrayOf(4), Tlv.IDENTIFIER to "owner".toByteArray())
        assertEquals(listOf("owner", "guest"), store.users())
    }

    @Test
    fun `a removed user loses the connection`() {
        val owner = paired("owner", 1)
        val guest = paired("guest", 2, admin = false)
        assertNull(owner.post("/pairings", Tlv.METHOD to byteArrayOf(4), Tlv.IDENTIFIER to "guest".toByteArray()).error)
        assertClosed(guest)
        assertEquals(200, owner.request("GET", "/accessories").status)
    }

    @Test
    fun `without an owner no user stays`() {
        val owner = paired("owner", 1)
        paired("guest", 2, admin = false)
        owner.post("/pairings", Tlv.METHOD to byteArrayOf(4), Tlv.IDENTIFIER to "owner".toByteArray())
        assertEquals(emptyList<String>(), store.users())
        assertClosed(owner)
    }

    @Test
    fun `an event goes only to a client that asked for it`() {
        val client = paired()
        val asked = """{"characteristics":[{"iid":10,"ev":true}]}""".toByteArray()
        assertEquals(204, client.request("PUT", "/characteristics", asked).status)
        volume = 33
        server.notifyChanged(11)
        server.notifyChanged(10)
        val event = client.read()
        assertTrue(event.head.startsWith("EVENT/1.0 200"))
        assertEquals(33, JSONObject(String(event.body)).getJSONArray("characteristics").getJSONObject(0).getInt("value"))
    }

    @Test
    fun `a changed frame closes the connection`() {
        val client = paired()
        client.socket.getOutputStream().write(byteArrayOf(4, 0) + ByteArray(20))
        assertClosed(client)
    }
}
