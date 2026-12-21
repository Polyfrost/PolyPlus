package org.polyfrost.polyplus.client.apollo

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Hashtable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import javax.naming.directory.InitialDirContext

/**
 * Measures a server's ping with the Minecraft status protocol (handshake, status, ping/pong), which every server
 * from 1.7 on answers. Plain sockets, so it works the same on every Minecraft version. Addresses on the player's own
 * machine or network are never pinged, since the server picks the addresses.
 */
object ServerPinger {
    private const val DEFAULT_PORT = 25565
    private const val STATUS_PROTOCOL = 47
    private const val MAX_STATUS_BYTES = 1 shl 20
    private const val MAX_PINGED = 10

    /** Round-trip time in milliseconds, or null when the server did not answer within [timeoutMs]. */
    fun ping(address: String, timeoutMs: Int): Int? = runCatching {
        val (host, port) = parse(address)
        val (target, targetPort) = srv(address.trim()) ?: (host to port)
        val ip = InetAddress.getByName(target)
        require(!isLocal(ip)) { "$address is a local address" }
        Socket().use { socket ->
            // the read timeout starts over with every byte, so a slow drip needs a limit of its own
            CompletableFuture.delayedExecutor(2L * timeoutMs, TimeUnit.MILLISECONDS).execute(socket::close)
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress(ip, targetPort), timeoutMs)
            val out = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())
            packet(out) {
                varint(it, 0x00)
                varint(it, STATUS_PROTOCOL)
                // the address as given, not the SRV target: proxies route by it
                string(it, host)
                it.writeShort(port)
                varint(it, 1)
            }
            packet(out) { varint(it, 0x00) }
            readPacket(input)
            val sent = System.nanoTime()
            packet(out) {
                varint(it, 0x01)
                it.writeLong(sent)
            }
            readPacket(input)
            ((System.nanoTime() - sent) / 1_000_000).toInt()
        }
    }.getOrNull()

    /** Each address once, paired with whether to ping it: like Lunar Client, only the first 10; the rest time out. */
    fun plan(servers: List<String>): List<Pair<String, Boolean>> = servers.distinct().mapIndexed { i, server -> server to (i < MAX_PINGED) }

    internal fun isLocal(ip: InetAddress): Boolean =
        ip.isLoopbackAddress || ip.isAnyLocalAddress || ip.isSiteLocalAddress || ip.isLinkLocalAddress || ip.isMulticastAddress ||
            (ip is Inet6Address && ip.address[0].toInt() and 0xFE == 0xFC)

    /** host:port, [ipv6]:port, or a bare host on the default port. */
    fun parse(address: String): Pair<String, Int> {
        val trimmed = address.trim()
        if (trimmed.startsWith("[")) {
            val end = trimmed.indexOf(']')
            require(end > 0) { "Bad address $address" }
            val port = trimmed.substring(end + 1).removePrefix(":").toIntOrNull() ?: DEFAULT_PORT
            return trimmed.substring(1, end) to port
        }
        val colon = trimmed.lastIndexOf(':')
        if (colon > 0 && trimmed.indexOf(':') == colon) {
            return trimmed.substring(0, colon) to (trimmed.substring(colon + 1).toIntOrNull() ?: DEFAULT_PORT)
        }
        return trimmed to DEFAULT_PORT
    }

    /** Where a bare host's `_minecraft._tcp` SRV record points, like vanilla; an address with a port has none. */
    private fun srv(host: String): Pair<String, Int>? = runCatching {
        if (':' in host) return@runCatching null
        val env = Hashtable<String, String>()
        env["java.naming.factory.initial"] = "com.sun.jndi.dns.DnsContextFactory"
        env["com.sun.jndi.dns.timeout.initial"] = "2000"
        val record = InitialDirContext(env).getAttributes("_minecraft._tcp.$host", arrayOf("SRV")).get("srv")?.get()?.toString()
            ?: return@runCatching null
        val parts = record.split(' ')
        parts[3].removeSuffix(".") to parts[2].toInt()
    }.getOrNull()

    private fun packet(out: DataOutputStream, body: (DataOutputStream) -> Unit) {
        val buffer = ByteArrayOutputStream()
        body(DataOutputStream(buffer))
        varint(out, buffer.size())
        buffer.writeTo(out)
        out.flush()
    }

    private fun readPacket(input: DataInputStream) {
        val length = readVarint(input)
        require(length in 1..MAX_STATUS_BYTES) { "Bad status packet length $length" }
        input.skipNBytes(length.toLong())
    }

    private fun string(out: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        varint(out, bytes.size)
        out.write(bytes)
    }

    private fun varint(out: DataOutputStream, value: Int) {
        var remaining = value
        while (remaining and 0x7F.inv() != 0) {
            out.writeByte((remaining and 0x7F) or 0x80)
            remaining = remaining ushr 7
        }
        out.writeByte(remaining)
    }

    private fun readVarint(input: DataInputStream): Int {
        var value = 0
        for (shift in 0 until 35 step 7) {
            val b = input.readUnsignedByte()
            value = value or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) return value
        }
        throw IllegalArgumentException("Varint is too long")
    }
}
