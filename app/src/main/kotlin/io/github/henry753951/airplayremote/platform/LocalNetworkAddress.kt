package io.github.henry753951.airplayremote.platform

import android.content.Context
import android.net.ConnectivityManager
import java.net.InetAddress
import java.net.Inet4Address
import java.net.NetworkInterface

object LocalNetworkAddress {
    fun get(context: Context): String? {
        // 1. The link addresses of the active network
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            if (network != null) {
                cm.getLinkProperties(network)?.linkAddresses?.forEach { usable(it.address)?.let { host -> return host } }
            }
        } catch (_: Exception) {}

        // 2. Iterate NetworkInterfaces (works for both Wi-Fi and Ethernet on all Android versions)
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in interfaces) {
                if (intf.isLoopback || !intf.isUp) continue
                for (addr in intf.inetAddresses) usable(addr)?.let { return it }
            }
        } catch (_: Exception) {}

        return null
    }

    /** The text of a non-loopback IPv4 address, or null. */
    private fun usable(addr: InetAddress): String? {
        if (addr !is Inet4Address || addr.isLoopbackAddress) return null
        val host = addr.hostAddress
        return host?.takeIf { it.isNotBlank() && it != "0.0.0.0" && it != "127.0.0.1" }
    }
}
