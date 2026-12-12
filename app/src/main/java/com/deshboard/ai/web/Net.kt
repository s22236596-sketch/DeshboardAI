package com.deshboard.ai.web

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Error whose message is safe to show to the user and to feed back to the model. */
class ToolError(message: String, cause: Throwable? = null) : Exception(message, cause)

object Urls {
    private val urlRe = Regex("""https?://[^\s<>"'`]+""", RegexOption.IGNORE_CASE)

    private fun trimTail(s0: String): String {
        var s = s0
        while (s.isNotEmpty()) {
            val drop = when (s.last()) {
                '.', ',', ';', ':', '!', '?', '"', '\'', '*' -> true
                ')' -> s.count { it == '(' } < s.count { it == ')' }
                ']' -> s.count { it == '[' } < s.count { it == ']' }
                else -> false
            }
            if (!drop) break
            s = s.dropLast(1)
        }
        return s
    }

    /**
     * Small models often add trailing words ("https://x.com ye page padho"), markdown, or drop the scheme.
     * Returns a clean absolute http(s) URL, or null when nothing usable is in [raw].
     */
    fun clean(raw: String?): String? {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return null
        val m = urlRe.find(t)
        var s: String
        if (m != null) {
            s = trimTail(m.value)
        } else {
            s = trimTail(t.split(Regex("\\s+")).first().trim('<', '>', '[', ']', '(', ')', '*'))
            if (s.isEmpty()) return null
            if (s.startsWith("//")) s = "https:$s"
            else if (!s.contains("://")) {
                if (!s.contains('.') || s.startsWith(".") || s.endsWith(".")) return null
                s = "https://$s"
            }
        }
        s = Regex("^https?://", RegexOption.IGNORE_CASE).replace(s) { it.value.lowercase() }
        return try {
            val u = URL(s)
            val p = u.protocol.lowercase()
            if ((p != "http" && p != "https") || u.host.isNullOrBlank()) null else s
        } catch (_: Exception) {
            null
        }
    }

    fun host(url: String): String = try {
        URL(url).host.removePrefix("www.")
    } catch (_: Exception) {
        ""
    }

    /** Stable key for caches / de-duplication. */
    fun key(url: String): String = url.substringBefore('#').trimEnd('/').lowercase()

    fun fileName(url: String): String {
        val path = try { URL(url).path } catch (_: Exception) { "" }
        val last = path.substringAfterLast('/').substringBefore(';')
        return try { java.net.URLDecoder.decode(last, "UTF-8") } catch (_: Exception) { last }
    }
}

object Net {
    const val UA = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0 Mobile Safari/537.36 DeshboardAI/0.4"
    /** Some sites (e.g. w3.org) answer 403 to a Chrome-looking UA without browser headers; a plain "compatible" UA gets through. */
    const val UA_ALT = "Mozilla/5.0 (compatible; DeshboardAI/0.5)"
    const val HTML_ACCEPT = "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5"

    /** True for addresses on the public internet; false for loopback / LAN / link-local / CGNAT etc. */
    fun isPublic(a: InetAddress): Boolean {
        if (a.isAnyLocalAddress || a.isLoopbackAddress || a.isLinkLocalAddress || a.isSiteLocalAddress || a.isMulticastAddress) return false
        val b = a.address
        if (b.size == 4) {
            val x = b[0].toInt() and 0xff
            val y = b[1].toInt() and 0xff
            if (x == 0 || x >= 240) return false
            if (x == 100 && y in 64..127) return false
        } else if (b.size == 16) {
            val x = b[0].toInt() and 0xff
            if ((x and 0xfe) == 0xfc) return false
        }
        return true
    }
}

/**
 * Minimal HttpURLConnection wrapper. Every hop (including redirects) is checked so the AI cannot be tricked
 * into reading private/LAN addresses. [upgradeHttp] rewrites http:// to https:// (Android blocks cleartext anyway).
 */
class Http(private val allowPrivate: Boolean = false, private val upgradeHttp: Boolean = true) {

    class Resp(
        val url: String,
        val code: Int,
        val type: String,
        val length: Long,
        val bytes: ByteArray,
        val truncated: Boolean,
        val disposition: String?
    ) {
        val ok: Boolean get() = code in 200..299
        val mime: String get() = type.substringBefore(';').trim().lowercase()
        val charsetName: String? get() = Regex("charset=([\\w-]+)", RegexOption.IGNORE_CASE).find(type)?.groupValues?.get(1)
        fun text(): String {
            val cs = try { charsetName?.let { java.nio.charset.Charset.forName(it) } } catch (_: Exception) { null }
            return String(bytes, cs ?: Charsets.UTF_8)
        }
    }

    fun guard(url: String) {
        val u = try { URL(url) } catch (e: Exception) { throw ToolError("URL sahi nahi hai: $url") }
        val proto = u.protocol.lowercase()
        if (proto != "http" && proto != "https") throw ToolError("Sirf http/https links allowed hain.")
        if (!allowPrivate) {
            val addrs = try {
                InetAddress.getAllByName(u.host)
            } catch (e: Exception) {
                throw ToolError("Internet connection nahi hai ya site nahi mili (DNS fail): ${u.host}. Wi-Fi / mobile data check karo.")
            }
            if (addrs.any { !Net.isPublic(it) }) throw ToolError("Ye private/local address hai, safety ke liye block: ${u.host}")
        }
    }

    private inline fun <T> net(block: () -> T): T = try {
        block()
    } catch (e: ToolError) {
        throw e
    } catch (e: UnknownHostException) {
        throw ToolError("Internet connection nahi hai ya site nahi mili (DNS fail). Wi-Fi / mobile data check karo.", e)
    } catch (e: SocketTimeoutException) {
        throw ToolError("Site ne time par jawab nahi diya (timeout).", e)
    } catch (e: SSLException) {
        throw ToolError("Secure (HTTPS) connection fail hua: ${e.message ?: ""}".trim(), e)
    } catch (e: IOException) {
        throw ToolError("Network error: ${e.message ?: e.javaClass.simpleName}", e)
    }

    private fun connect(start: String, method: String, headers: Map<String, String>, body: ByteArray?, timeoutMs: Int): HttpURLConnection {
        var url = start
        var ua = Net.UA
        var retriedUa = false
        for (hop in 0..7) {
            if (upgradeHttp && url.startsWith("http://", ignoreCase = true)) url = "https://" + url.substring(7)
            guard(url)
            val c = URL(url).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = timeoutMs
            c.readTimeout = timeoutMs
            c.requestMethod = method
            c.setRequestProperty("User-Agent", ua)
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.doOutput = true
                c.setFixedLengthStreamingMode(body.size)
                c.outputStream.use { it.write(body) }
            }
            val code = c.responseCode
            if (method != "POST" && !retriedUa && (code == 403 || code == 406)) {
                c.disconnect()
                retriedUa = true
                ua = Net.UA_ALT
                continue
            }
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc.isNullOrBlank()) throw ToolError("Redirect bina address ke (HTTP $code)")
                url = try { URL(URL(url), loc).toString() } catch (e: Exception) { throw ToolError("Redirect address galat hai") }
                continue
            }
            return c
        }
        throw ToolError("Bahut zyada redirects")
    }

    private fun readBody(c: HttpURLConnection, maxBytes: Int): Pair<ByteArray, Boolean> {
        val stream: InputStream = try {
            if (c.responseCode >= 400) c.errorStream else c.inputStream
        } catch (_: IOException) {
            c.errorStream
        } ?: return ByteArray(0) to false
        stream.use { s ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val n = s.read(buf)
                if (n < 0) break
                if (total + n > maxBytes) {
                    out.write(buf, 0, maxBytes - total)
                    return out.toByteArray() to true
                }
                out.write(buf, 0, n)
                total += n
            }
            return out.toByteArray() to false
        }
    }

    private fun toResp(c: HttpURLConnection, maxBytes: Int): Resp {
        val (bytes, truncated) = readBody(c, maxBytes)
        return Resp(c.url.toString(), c.responseCode, c.contentType ?: "", c.contentLengthLong, bytes, truncated, c.getHeaderField("Content-Disposition"))
    }

    fun get(url: String, maxBytes: Int = 2_500_000, timeoutMs: Int = 15_000, accept: String = Net.HTML_ACCEPT, referer: String? = null): Resp = net {
        val headers = HashMap<String, String>()
        headers["Accept"] = accept
        headers["Accept-Language"] = "en-IN,en;q=0.9,hi;q=0.8"
        if (referer != null) headers["Referer"] = referer
        val c = connect(url, "GET", headers, null, timeoutMs)
        try { toResp(c, maxBytes) } finally { c.disconnect() }
    }

    /** Headers only (no body). Falls back to a 1-byte ranged GET when the server rejects HEAD. */
    fun probe(url: String, timeoutMs: Int = 8_000): Resp? = try {
        net {
            var c = connect(url, "HEAD", mapOf("Accept" to "*/*"), null, timeoutMs)
            if (c.responseCode in 400..499) {
                c.disconnect()
                c = connect(url, "GET", mapOf("Accept" to "*/*", "Range" to "bytes=0-0"), null, timeoutMs)
            }
            try {
                var len = c.contentLengthLong
                val range = c.getHeaderField("Content-Range")
                if (range != null && range.contains('/')) len = range.substringAfter('/').trim().toLongOrNull() ?: len
                Resp(c.url.toString(), c.responseCode, c.contentType ?: "", len, ByteArray(0), false, c.getHeaderField("Content-Disposition"))
            } finally {
                c.disconnect()
            }
        }
    } catch (_: ToolError) {
        null
    }

    fun postJson(url: String, bearer: String?, json: String, timeoutMs: Int = 40_000): Resp = net {
        val headers = HashMap<String, String>()
        headers["Content-Type"] = "application/json"
        headers["Accept"] = "application/json"
        if (!bearer.isNullOrBlank()) headers["Authorization"] = "Bearer $bearer"
        val c = connect(url, "POST", headers, json.toByteArray(Charsets.UTF_8), timeoutMs)
        try { toResp(c, 4_000_000) } finally { c.disconnect() }
    }

    fun getJson(url: String, bearer: String?, timeoutMs: Int = 20_000): Resp = net {
        val headers = HashMap<String, String>()
        headers["Accept"] = "application/json"
        if (!bearer.isNullOrBlank()) headers["Authorization"] = "Bearer $bearer"
        val c = connect(url, "GET", headers, null, timeoutMs)
        try { toResp(c, 1_000_000) } finally { c.disconnect() }
    }

    /** Streams a (possibly large) download. [block] gets the response metadata and the body stream. */
    fun <T> stream(url: String, timeoutMs: Int = 20_000, block: (meta: Resp, body: InputStream) -> T): T = net {
        val c = connect(url, "GET", mapOf("Accept" to "*/*"), null, timeoutMs)
        try {
            val code = c.responseCode
            if (code !in 200..299) throw ToolError("Server ne HTTP $code diya, file nahi mili.")
            val meta = Resp(c.url.toString(), code, c.contentType ?: "", c.contentLengthLong, ByteArray(0), false, c.getHeaderField("Content-Disposition"))
            c.inputStream.use { block(meta, it) }
        } finally {
            c.disconnect()
        }
    }
}
