package dev.tvhomekit

import java.io.InputStream
import java.math.BigInteger
import java.net.Socket

internal class MemoryStore : PairingStore {
    override val pin = "123-45-678"
    override val mac = "02:00:00:00:00:01"
    override val seed = ByteArray(32) { 7 }
    private val keys = LinkedHashMap<String, ByteArray>()
    private val admins = HashSet<String>()

    @Synchronized
    override fun users() = keys.keys.toList()

    @Synchronized
    override fun createUser(id: String, publicKey: ByteArray, admin: Boolean) {
        keys[id] = publicKey
        if (admin) admins += id else admins -= id
    }

    @Synchronized
    override fun removeUser(id: String) {
        keys -= id
        admins -= id
    }

    @Synchronized
    override fun userPublicKey(id: String) = keys[id]

    @Synchronized
    override fun userIsAdmin(id: String) = id in admins
}

/** The iPhone side of HomeKit, as far as the tests need it. */
internal class HapClient(port: Int, val id: String = "phone", private val seed: ByteArray = ByteArray(32) { 9 }) {
    val socket = Socket("127.0.0.1", port).apply { soTimeout = 5_000 }
    val publicKey = HapCrypto.ed25519Public(seed)
    private var writeKey: ByteArray? = null
    private var readKey: ByteArray? = null
    private var writeCounter = 0L
    private var readCounter = 0L
    private var plain = ByteArray(0)

    class Response(val status: Int, val head: String, val body: ByteArray) {
        val tlv get() = Tlv.decode(body)
        val error get() = tlv[Tlv.ERROR]?.first()?.toInt()
    }

    fun request(method: String, path: String, body: ByteArray = ByteArray(0)): Response {
        send("$method $path HTTP/1.1\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray() + body)
        return read()
    }

    fun post(path: String, vararg items: Pair<Int, ByteArray>) = request("POST", path, Tlv.encode(*items))

    fun send(message: ByteArray) {
        val key = writeKey
        if (key == null) {
            socket.getOutputStream().write(message)
            return
        }
        val header = byteArrayOf(message.size.toByte(), (message.size shr 8).toByte())
        socket.getOutputStream().write(header + HapCrypto.seal(key, HapCrypto.nonce(writeCounter++), message, header))
    }

    fun read(): Response {
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(next().toInt().toChar())
        val length = Regex("Content-Length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        return Response(head.split(" ")[1].toInt(), head.toString(), ByteArray(length) { next() })
    }

    private fun next(): Byte {
        val key = readKey
        if (key == null) {
            val value = socket.getInputStream().read()
            if (value < 0) throw java.io.EOFException()
            return value.toByte()
        }
        if (plain.isEmpty()) {
            val header = exact(socket.getInputStream(), 2)
            val length = (header[0].toInt() and 0xFF) or ((header[1].toInt() and 0xFF) shl 8)
            plain = HapCrypto.open(
                key, HapCrypto.nonce(readCounter++), exact(socket.getInputStream(), length + 16), header,
            )!!
        }
        return plain[0].also { plain = plain.copyOfRange(1, plain.size) }
    }

    private fun exact(stream: InputStream, size: Int) = ByteArray(size) {
        stream.read().also { if (it < 0) throw java.io.EOFException() }.toByte()
    }

    /** M5 with the given SRP session key. */
    fun finishSetup(sessionKey: ByteArray): Response {
        val key = HapCrypto.hkdf(sessionKey, "Pair-Setup-Encrypt-Salt", "Pair-Setup-Encrypt-Info")
        val signed = HapCrypto.hkdf(
            sessionKey, "Pair-Setup-Controller-Sign-Salt", "Pair-Setup-Controller-Sign-Info",
        ) + id.toByteArray() + publicKey
        val inner = Tlv.encode(
            Tlv.IDENTIFIER to id.toByteArray(),
            Tlv.PUBLIC_KEY to publicKey,
            Tlv.SIGNATURE to HapCrypto.ed25519Sign(seed, signed),
        )
        return post(
            "/pair-setup",
            Tlv.STATE to Tlv.state(5),
            Tlv.ENCRYPTED to HapCrypto.seal(key, HapCrypto.nonce("PS-Msg05"), inner),
        )
    }

    fun startSetup() = post("/pair-setup", Tlv.STATE to Tlv.state(1), Tlv.METHOD to byteArrayOf(0))

    /** M1 and M3. The result has the session key only for a correct PIN. */
    fun proveSetup(pin: String): Pair<Response, ByteArray> {
        val start = startSetup().tlv
        val srp = SrpClient(pin, start.getValue(Tlv.SALT), start.getValue(Tlv.PUBLIC_KEY))
        val answer = post(
            "/pair-setup",
            Tlv.STATE to Tlv.state(3),
            Tlv.PUBLIC_KEY to srp.publicKey,
            Tlv.PROOF to srp.proof,
        )
        return answer to srp.sessionKey
    }

    fun verify(): Response {
        val curve = HapCrypto.Curve()
        val start = post("/pair-verify", Tlv.STATE to Tlv.state(1), Tlv.PUBLIC_KEY to curve.publicKey).tlv
        val server = start.getValue(Tlv.PUBLIC_KEY)
        val shared = curve.shared(server)
        val key = HapCrypto.hkdf(shared, "Pair-Verify-Encrypt-Salt", "Pair-Verify-Encrypt-Info")
        val inner = Tlv.encode(
            Tlv.IDENTIFIER to id.toByteArray(),
            Tlv.SIGNATURE to HapCrypto.ed25519Sign(seed, curve.publicKey + id.toByteArray() + server),
        )
        val answer = post(
            "/pair-verify",
            Tlv.STATE to Tlv.state(3),
            Tlv.ENCRYPTED to HapCrypto.seal(key, HapCrypto.nonce("PV-Msg03"), inner),
        )
        if (answer.error == null) {
            readKey = HapCrypto.hkdf(shared, "Control-Salt", "Control-Read-Encryption-Key")
            writeKey = HapCrypto.hkdf(shared, "Control-Salt", "Control-Write-Encryption-Key")
        }
        return answer
    }
}

/** The client side of SRP-6a with the group of HomeKit (RFC 5054, 3072 bits). */
internal class SrpClient(pin: String, salt: ByteArray, serverPublicKey: ByteArray) {
    val publicKey: ByteArray
    val sessionKey: ByteArray
    val proof: ByteArray

    init {
        val n = SrpServer.N
        val g = SrpServer.G
        fun bytes(value: BigInteger) = value.toByteArray().dropWhile { it.toInt() == 0 }.toByteArray()
        fun pad(value: BigInteger) = bytes(value).let { ByteArray(384 - it.size) + it }
        val secret = BigInteger(1, HapCrypto.randomBytes(32))
        val a = g.modPow(secret, n)
        val b = BigInteger(1, serverPublicKey)
        val k = BigInteger(1, HapCrypto.sha512(bytes(n), pad(g)))
        val x = BigInteger(1, HapCrypto.sha512(salt, HapCrypto.sha512("Pair-Setup:$pin".toByteArray())))
        val u = BigInteger(1, HapCrypto.sha512(pad(a), pad(b)))
        val s = b.subtract(k.multiply(g.modPow(x, n))).mod(n).modPow(secret.add(u.multiply(x)), n)
        publicKey = bytes(a)
        sessionKey = HapCrypto.sha512(bytes(s))
        val group = BigInteger(1, HapCrypto.sha512(bytes(n))).xor(BigInteger(1, HapCrypto.sha512(bytes(g))))
        proof = HapCrypto.sha512(
            bytes(group), HapCrypto.sha512("Pair-Setup".toByteArray()), salt, bytes(a), bytes(b), sessionKey,
        )
    }
}
