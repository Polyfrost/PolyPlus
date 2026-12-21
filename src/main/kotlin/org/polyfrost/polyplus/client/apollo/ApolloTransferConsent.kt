package org.polyfrost.polyplus.client.apollo

import java.util.Hashtable
import javax.naming.directory.InitialDirContext

/**
 * Apollo's transfer consent: a transfer skips the prompt when the target's `mc_transfer_accept_from` TXT records
 * (on the target host and each parent domain) list the server the player is on now. Entries are comma separated and
 * `*.example.com` matches any subdomain of example.com.
 */
object ApolloTransferConsent {
    private const val PREFIX = "mc_transfer_accept_from="
    private val IPV4 = Regex("\\d{1,3}(\\.\\d{1,3}){3}")

    /** Blocks on DNS; call it off the render thread. */
    fun allows(target: String, source: String): Boolean {
        val sourceHost = host(source) ?: return false
        // the whitelist is the union over all names, so the first name that allows the source settles it
        return queryNames(target).any { name -> allows(whitelist(txt(name)), sourceHost) }
    }

    /** The target host and its parent domains, down to the registrable two-label name; none for an IP address. */
    fun queryNames(target: String): List<String> {
        val host = host(target) ?: return emptyList()
        val labels = host.split('.')
        if (labels.size < 2) return emptyList()
        return (0..labels.size - 2).map { labels.drop(it).joinToString(".") }
    }

    fun whitelist(records: List<String>): List<String> = records
        .map { record -> record.trim().split(Regex("\"\\s*\"")).joinToString("") { it.trim('"', ' ') } }
        .filter { it.startsWith(PREFIX, ignoreCase = true) }
        .flatMap { it.substring(PREFIX.length).split(',') }
        .map { it.trim().lowercase().removeSuffix(".") }
        .filter { it.isNotEmpty() }

    fun allows(whitelist: List<String>, sourceHost: String): Boolean = whitelist.any { entry ->
        if (entry.startsWith("*.")) sourceHost.endsWith(entry.substring(1)) else sourceHost == entry
    }

    /** Lowercase host without port or trailing dot, or null for an IP literal or nothing. */
    fun host(address: String): String? {
        if (address.isBlank()) return null
        // 26.4 addresses can carry `id@host` and `host?key=value` routing properties
        val bare = address.substringBeforeLast('?').substringAfter('@')
        val host = ServerPinger.parse(bare).first.lowercase().removeSuffix(".")
        if (host.isEmpty() || ':' in host || IPV4.matches(host)) return null
        return host
    }

    private fun txt(name: String): List<String> = runCatching {
        val env = Hashtable<String, String>()
        env["java.naming.factory.initial"] = "com.sun.jndi.dns.DnsContextFactory"
        env["com.sun.jndi.dns.timeout.initial"] = "1000"
        env["com.sun.jndi.dns.timeout.retries"] = "1"
        val attribute = InitialDirContext(env).getAttributes(name, arrayOf("TXT")).get("TXT") ?: return@runCatching emptyList()
        (0 until attribute.size()).map { attribute.get(it).toString() }
    }.getOrDefault(emptyList())
}
