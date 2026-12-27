package dev.ujhhgtg.via.common

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.InetAddresses
import android.os.Build
import dev.ujhhgtg.via.browser.UrlParser
import dev.ujhhgtg.via.ui.ViaActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale

/** Local-network detection (`.local` mDNS, RFC 1918/3927/4193 private ranges, link-local, Android 17 LNP). */
object LocalNetworkAccess {
    fun hasPermission(context: Context): Boolean = Build.VERSION.SDK_INT < 37 ||
        context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

    /**
     * Pure-Kotlin local-network check without DNS or Android framework stubs (aligned with Via 7.7.0 `sj3.s`
     * plus single-label intranet hostnames and IPv4-mapped IPv6 addresses).
     */
    fun isLocalNetworkUrl(url: String?): Boolean {
        val rawHost = extractHttpHost(url) ?: return false
        return isLocalNetworkHost(rawHost)
    }

    /** Checks whether a normalized host string (without port) targets a `.local` mDNS or private/LAN address. */
    fun isLocalNetworkHost(rawHost: String): Boolean {
        val normalized = UrlParser.normalizeDots(rawHost.trim()).trimEnd('.').lowercase(Locale.ROOT)
        if (normalized.isEmpty()) return false
        if (normalized == "localhost" || normalized.endsWith(".localhost")) return false

        // mDNS `.local` (must have a non-empty label before `.local`).
        if (normalized.endsWith(".local")) {
            return normalized.length > 6 && !normalized.startsWith(".")
        }

        // Bracketed or raw IPv6 literal.
        if (normalized.startsWith('[') && normalized.endsWith(']')) {
            return isLocalIpv6Literal(normalized.substring(1, normalized.length - 1))
        }
        if (':' in normalized) {
            return isLocalIpv6Literal(normalized)
        }

        // Strict dotted-quad IPv4 literal (no leading zeros like 010).
        parseStrictIpv4(normalized)?.let { octets ->
            return isLocalIpv4Octets(octets)
        }

        // Single-label intranet hostnames (e.g., `router`, `nas`) excluding `localhost` handled above.
        return '.' !in normalized
    }

    /** No DNS on the browser's ordinary navigation path; includes active IPv6 LAN prefix check on device. */
    fun isKnownLocalUrl(context: Context, url: String): Boolean {
        if (isLocalNetworkUrl(url)) return true
        val rawHost = extractHttpHost(url) ?: return false
        val stripped = rawHost.removeSurrounding("[", "]").substringBefore('%')
        val address = numericAddress(stripped) ?: return false
        return isLocalAddress(context, address)
    }

    /** Resolve only explicit transfer/sync endpoints or a failed main-document request. */
    fun resolveLocalUrl(context: Context, url: String, completed: (Boolean) -> Unit) {
        val rawHost = extractHttpHost(url)
        if (rawHost == null) { completed(false); return }
        if (isKnownLocalUrl(context, url)) { completed(true); return }
        val normalized = rawHost.removeSurrounding("[", "]").substringBefore('%').trimEnd('.').lowercase(Locale.ROOT)
        if (numericAddress(normalized) != null || parseStrictIpv4(normalized) != null || ':' in normalized ||
            normalized == "localhost" || normalized.endsWith(".localhost")
        ) {
            completed(false)
            return
        }
        val app = context.applicationContext
        applicationIoScope.launch {
            val local = try { InetAddress.getAllByName(normalized).any { isLocalAddress(app, it) } }
                catch (error: CancellationException) { throw error }
                catch (_: Exception) { false }
            withContext(Dispatchers.Main) { completed(local) }
        }
    }

    fun check(
        context: Context,
        url: String,
        resolveHost: Boolean = true,
        allowPrompt: Boolean = true,
        completed: (Boolean) -> Unit,
    ) {
        if (hasPermission(context)) { completed(true); return }
        fun checked(local: Boolean) {
            when {
                !local || hasPermission(context) -> completed(true)
                !allowPrompt -> completed(false)
                else -> request(context, completed)
            }
        }
        if (resolveHost) resolveLocalUrl(context, url, ::checked)
        else checked(isKnownLocalUrl(context, url))
    }

    fun request(context: Context, completed: (Boolean) -> Unit) {
        if (hasPermission(context)) { completed(true); return }
        activity(context)?.requestLocalNetworkPermission(completed) ?: completed(false)
    }

    fun activity(context: Context): ViaActivity? {
        var current = context
        while (current is ContextWrapper) {
            if (current is ViaActivity) return current
            current = current.baseContext
        }
        return null
    }

    internal fun extractHttpHost(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()
        val afterScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            else -> return null
        }
        if (afterScheme.isEmpty()) return null
        var authorityEnd = afterScheme.length
        for (i in afterScheme.indices) {
            val c = afterScheme[i]
            if (c == '/' || c == '?' || c == '#') {
                authorityEnd = i
                break
            }
        }
        val authority = afterScheme.substring(0, authorityEnd)
        val hostPort = authority.substringAfterLast('@')
        if (hostPort.isEmpty()) return null
        return if (hostPort.startsWith('[')) {
            val close = hostPort.indexOf(']')
            if (close < 0) null else hostPort.substring(0, close + 1)
        } else {
            hostPort.substringBefore(':').takeIf(String::isNotEmpty)
        }
    }

    private fun parseStrictIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for (i in 0 until 4) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3) return null
            if (part.length > 1 && part[0] == '0') return null
            var value = 0
            for (ch in part) {
                if (ch !in '0'..'9') return null
                value = value * 10 + (ch - '0')
            }
            if (value > 255) return null
            octets[i] = value
        }
        return octets
    }

    private fun isLocalIpv4Octets(o: IntArray): Boolean {
        val a = o[0]
        val b = o[1]
        // Loopback 127.0.0.0/8 and unspecified 0.0.0.0 never cross LNP boundaries.
        if (a == 127 || (a == 0 && b == 0 && o[2] == 0 && o[3] == 0)) return false
        return a == 10 || // 10.0.0.0/8 (RFC 1918)
            (a == 172 && b in 16..31) || // 172.16.0.0/12 (RFC 1918)
            (a == 192 && b == 168) || // 192.168.0.0/16 (RFC 1918)
            (a == 169 && b == 254) || // 169.254.0.0/16 (RFC 3927 link-local)
            (a in 224..239) // 224.0.0.0/4 (multicast)
    }

    private fun isLocalIpv6Literal(raw: String): Boolean {
        val addr = raw.substringBefore('%').lowercase(Locale.ROOT)
        if (addr.isEmpty()) return false

        // Handle IPv4-mapped IPv6 (`::ffff:192.168.1.1`).
        if (addr.startsWith("::ffff:")) {
            val tail = addr.substring(7)
            parseStrictIpv4(tail)?.let { return isLocalIpv4Octets(it) }
        }

        // Strict IPv6 hextet validation (mirrors 7.7.0 `sj3.s`).
        if ((addr.startsWith(':') && !addr.startsWith("::")) || (addr.endsWith(':') && !addr.endsWith("::"))) {
            return false
        }
        val firstDouble = addr.indexOf("::")
        if (firstDouble >= 0 && firstDouble != addr.lastIndexOf("::")) return false
        val groups = addr.split(':').filter(String::isNotEmpty)
        if (firstDouble >= 0) {
            if (groups.size >= 8) return false
        } else if (groups.size != 8) {
            return false
        }
        for (group in groups) {
            if (group.length > 4) return false
            for (ch in group) {
                if (ch !in '0'..'9' && ch !in 'a'..'f') return false
            }
        }
        val firstGroup = addr.substringBefore(':')
        if (firstGroup.length != 4) return false
        val firstHextet = firstGroup.toIntOrNull(16) ?: return false
        return firstHextet in 0xfc00..0xfdff || // fc00::/7 ULA (RFC 4193)
            firstHextet in 0xfe80..0xfebf || // fe80::/10 link-local
            firstHextet in 0xff00..0xffff // ff00::/8 multicast
    }

    private fun numericAddress(host: String): InetAddress? = runCatching {
        if (InetAddresses.isNumericAddress(host)) InetAddresses.parseNumericAddress(host) else null
    }.getOrNull()

    private fun isLocalAddress(context: Context, address: InetAddress): Boolean {
        if (address.isLoopbackAddress || address.isAnyLocalAddress) return false
        if (address.isSiteLocalAddress || address.isLinkLocalAddress || address.isMulticastAddress) return true
        if (address is Inet6Address) {
            if (address.address[0].toInt() and 0xfe == 0xfc) return true
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val network = manager.activeNetwork ?: return false
            return manager.getLinkProperties(network)?.linkAddresses?.any {
                it.address is Inet6Address && it.prefixLength > 0 && sharesPrefix(it.address, it.prefixLength, address)
            } == true
        }
        return false
    }

    private fun sharesPrefix(prefix: InetAddress, length: Int, address: InetAddress): Boolean {
        val expected = prefix.address
        val actual = address.address
        if (expected.size != actual.size) return false
        val whole = length / 8
        for (index in 0 until whole) if (expected[index] != actual[index]) return false
        val remaining = length % 8
        if (remaining == 0) return true
        val mask = (0xff shl (8 - remaining)) and 0xff
        return expected[whole].toInt() and mask == actual[whole].toInt() and mask
    }
}
