package io.github.henry753951.airplayremote.mcp

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet6Address
import java.net.InetAddress

/** The HTTP side of the agent server (spec 011 D2, D3): pure, so it has unit tests. */
object McpHttp {
    const val PORT = 8766
    const val PATH = "/mcp"
    const val MAX_BODY = 1 shl 20
    private const val MAX_LINE = 8192
    private const val MAX_HEADERS = 64

    class Request(val method: String, val path: String, val headers: Map<String, String>, val body: ByteArray, val query: String = "") {
        fun header(name: String): String? = headers[name.lowercase()]
        fun params(): Map<String, String> = McpHttp.form(query)
        fun form(): Map<String, String> = McpHttp.form(String(body, Charsets.UTF_8))
    }

    class BadRequest(val status: Int, message: String) : Exception(message)

    /** Reads one request. Header names are in lower case. */
    fun read(input: InputStream): Request {
        val line = readLine(input) ?: throw BadRequest(400, "empty")
        val parts = line.split(' ')
        if (parts.size < 3 || !parts[2].startsWith("HTTP/")) throw BadRequest(400, "request line")
        val headers = HashMap<String, String>()
        while (true) {
            val h = readLine(input) ?: break
            if (h.isEmpty()) break
            if (headers.size >= MAX_HEADERS) throw BadRequest(431, "headers")
            val colon = h.indexOf(':')
            if (colon <= 0) throw BadRequest(400, "header")
            headers[h.substring(0, colon).trim().lowercase()] = h.substring(colon + 1).trim()
        }
        if (headers["transfer-encoding"] != null) throw BadRequest(411, "length required")
        val length = headers["content-length"]?.let { it.toIntOrNull() ?: throw BadRequest(400, "length") } ?: 0
        if (length < 0 || length > MAX_BODY) throw BadRequest(413, "too large")
        val body = ByteArray(length)
        var off = 0
        while (off < length) {
            val n = input.read(body, off, length - off)
            if (n < 0) throw BadRequest(400, "short body")
            off += n
        }
        return Request(parts[0], parts[1].substringBefore('?'), headers, body, parts[1].substringAfter('?', ""))
    }

    private fun readLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (out.size() == 0) null else out.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
            if (out.size() > MAX_LINE) throw BadRequest(431, "line")
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /** Only the local network: loopback, link-local, private IPv4 and IPv6 unique local (FR-011). */
    fun isLocal(address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress) return true
        val b = address.address
        if (address is Inet6Address) {
            if ((b[0].toInt() and 0xFE) == 0xFC) return true
            // An IPv4 address in IPv6 form (::ffff:a.b.c.d).
            if (b.size == 16 && (0 until 10).all { b[it].toInt() == 0 } && b[10].toInt() == -1 && b[11].toInt() == -1) {
                return isLocal(InetAddress.getByAddress(b.copyOfRange(12, 16)))
            }
        }
        // Public IPv4 and IPv6, and 100.64/10 of carrier NAT, are not local.
        return false
    }

    /** A name that only the home network can give: an address, a name with no dot, or a private domain. */
    fun isHomeHost(host: String): Boolean {
        val name = host.substringBefore(':').lowercase().trimEnd('.')
        return IPV4.matches(name) || (name.isNotEmpty() && '.' !in name) || HOME_DOMAINS.any { name.endsWith(it) }
    }

    /**
     * Where a request comes from (spec 012 D3). cloudflared connects from the loopback address with the public name
     * of the tunnel. A public name without the tunnel is a web page that points its name to the TV (DNS rebinding).
     */
    enum class Origin { HOME, TUNNEL, FOREIGN }

    fun origin(host: String?, loopback: Boolean, tunnelHeader: Boolean): Origin = when {
        loopback && tunnelHeader -> Origin.TUNNEL
        host == null || isHomeHost(host) -> Origin.HOME
        loopback -> Origin.TUNNEL
        else -> Origin.FOREIGN
    }

    private val IPV4 = Regex("[0-9]{1,3}([.][0-9]{1,3}){3}")
    private val HOME_DOMAINS = listOf(".local", ".lan", ".home", ".internal", ".home.arpa")

    /** `a=1&b=x%20y` to a map. The last value of a key wins. */
    fun form(text: String): Map<String, String> = text.split('&').filter { it.isNotEmpty() }.associate { part ->
        fun dec(s: String) = runCatching { java.net.URLDecoder.decode(s, "UTF-8") }.getOrDefault("")
        dec(part.substringBefore('=')) to dec(part.substringAfter('=', ""))
    }

    fun response(
        status: Int,
        body: String? = null,
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
    ): ByteArray {
        val bytes = body?.toByteArray(Charsets.UTF_8) ?: ByteArray(0)
        val head = StringBuilder("HTTP/1.1 $status ${reason(status)}\r\n")
        if (body != null) head.append("Content-Type: $contentType\r\n")
        head.append("Content-Length: ${bytes.size}\r\n")
        if (status == 405) head.append("Allow: POST\r\n")
        if (status == 401 && "WWW-Authenticate" !in headers) head.append("WWW-Authenticate: Bearer\r\n")
        headers.forEach { (k, v) -> head.append(k).append(": ").append(v.replace("\r", "").replace("\n", "")).append("\r\n") }
        head.append("Cache-Control: no-store\r\nConnection: close\r\n\r\n")
        return head.toString().toByteArray(Charsets.UTF_8) + bytes
    }

    private fun reason(status: Int) = when (status) {
        200 -> "OK"; 201 -> "Created"; 202 -> "Accepted"; 302 -> "Found"; 400 -> "Bad Request"; 401 -> "Unauthorized"; 403 -> "Forbidden"
        404 -> "Not Found"; 405 -> "Method Not Allowed"; 411 -> "Length Required"; 413 -> "Payload Too Large"
        415 -> "Unsupported Media Type"; 431 -> "Request Header Fields Too Large"; else -> "Error"
    }
}
