package io.github.henry753951.airplayremote.audiooutput.protocol

import java.io.IOException
import java.util.Locale

/** The status line and the headers of an RTSP response. */
internal class RtspHead(val code: Int, val statusLine: String, val headers: Map<String, String>) {
    val cseq: Int? get() = headers["cseq"]?.toIntOrNull()
    val bodyLength: Int get() = responseBodyLength(headers["content-length"])

    companion object {
        /** A status line without a number is an error. The reader must not wait for more data: the head is complete. */
        fun parse(head: String): RtspHead {
            val lines = head.split("\r\n")
            val code = lines[0].split(' ').getOrNull(1)?.toIntOrNull() ?: throw IOException("Invalid AirPlay status line")
            val headers = HashMap<String, String>()
            for (line in lines.drop(1)) {
                val colon = line.indexOf(':')
                if (colon > 0) headers[line.substring(0, colon).trim().lowercase(Locale.US)] = line.substring(colon + 1).trim()
            }
            return RtspHead(code, lines[0], headers)
        }
    }
}
