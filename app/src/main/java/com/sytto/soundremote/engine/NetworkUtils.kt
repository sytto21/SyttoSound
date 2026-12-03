package com.sytto.soundremote.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * Utilidades de descubrimiento en red local sin root (SSDP + escaneo /24 + Wake-on-LAN).
 */
object NetworkUtils {
    const val DEFAULT_TV_IP = "192.168.1.34"
    const val TV_MAC = "68:72:c3:42:66:da"
    private const val TV_WSS_PORT = 8002

    fun isPortOpen(ip: String, port: Int = TV_WSS_PORT, timeoutMs: Int = 400): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun discoverTvIp(
        verifyTv: suspend (String) -> TvMatch
    ): String? = withContext(Dispatchers.IO) {
        val ssdpCandidates = discoverViaSsdp()
        pickBestCandidate(ssdpCandidates, verifyTv)?.let { return@withContext it }

        val subnetPrefix = getLocalSubnetPrefix() ?: DEFAULT_TV_IP.substringBeforeLast(".")
        val scanCandidates = scanSubnetForPort(subnetPrefix, TV_WSS_PORT)
        pickBestCandidate(scanCandidates, verifyTv)
    }

    private suspend fun pickBestCandidate(
        candidates: Set<String>,
        verifyTv: suspend (String) -> TvMatch
    ): String? {
        if (candidates.isEmpty()) return null
        var fallbackSamsungIp: String? = null
        for (ip in candidates) {
            when (verifyTv(ip)) {
                TvMatch.EXACT_MAC -> return ip
                TvMatch.SAMSUNG_TV -> if (fallbackSamsungIp == null) fallbackSamsungIp = ip
                TvMatch.NONE -> Unit
            }
        }
        return fallbackSamsungIp
    }

    private fun discoverViaSsdp(timeoutMs: Int = 1200): Set<String> {
        val found = linkedSetOf<String>()
        val targets = listOf(
            "urn:samsung.com:device:RemoteControlReceiver:1",
            "upnp:rootdevice"
        )
        try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 350
                val multicastAddr = InetAddress.getByName("239.255.255.250")
                for (st in targets) {
                    val query = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: 239.255.255.250:1900\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 1\r\n")
                        append("ST: $st\r\n\r\n")
                    }.toByteArray()
                    socket.send(DatagramPacket(query, query.size, multicastAddr, 1900))
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        socket.receive(pkt)
                        val resp = String(pkt.data, 0, pkt.length)
                        if (resp.contains("samsung", ignoreCase = true) ||
                            resp.contains(":8001", ignoreCase = true) ||
                            resp.contains(":8002", ignoreCase = true) ||
                            resp.contains("RemoteControlReceiver", ignoreCase = true)
                        ) {
                            pkt.address?.hostAddress?.let { found.add(it) }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Continuar hasta agotar deadline
                    }
                }
            }
        } catch (_: Exception) {
        }
        return found
    }

    private suspend fun scanSubnetForPort(prefix: String, port: Int): Set<String> = coroutineScope {
        val semaphore = Semaphore(64)
        val jobs = (1..254).map { host ->
            val ip = "$prefix.$host"
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    if (isPortOpen(ip, port, timeoutMs = 280)) ip else null
                }
            }
        }
        jobs.awaitAll().filterNotNull().toCollection(linkedSetOf())
    }

    private fun getLocalSubnetPrefix(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (nif in interfaces.toList()) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in nif.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        return host.substringBeforeLast(".")
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun sendWol(mac: String = TV_MAC, hintIp: String? = null) {
        try {
            val macBytes = mac.split(":").map { it.toInt(16).toByte() }.toByteArray()
            val bytes = ByteArray(6 + 16 * 6)
            for (i in 0..5) bytes[i] = 0xFF.toByte()
            for (i in 6 until bytes.size step 6) {
                System.arraycopy(macBytes, 0, bytes, i, 6)
            }

            val targets = linkedSetOf("255.255.255.255")
            val subnetFromHint = hintIp?.trim()?.takeIf { it.count { c -> c == '.' } == 3 }
                ?.substringBeforeLast(".")
            if (!subnetFromHint.isNullOrBlank()) {
                targets.add("$subnetFromHint.255")
            }
            getLocalSubnetPrefix()?.let { targets.add("$it.255") }

            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (target in targets) {
                    runCatching {
                        val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(target), 9)
                        socket.send(packet)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    enum class TvMatch {
        EXACT_MAC,
        SAMSUNG_TV,
        NONE
    }
}
