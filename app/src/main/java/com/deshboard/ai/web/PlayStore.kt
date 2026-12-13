package com.deshboard.ai.web

import java.net.URLEncoder

/** Play Store app search without any key: reads the public search page. */
object PlayStore {
    data class App(val id: String, val name: String, val dev: String, val rating: String) {
        val url: String get() = "https://play.google.com/store/apps/details?id=$id"
    }

    fun searchUrl(q: String): String =
        "https://play.google.com/store/search?q=" + URLEncoder.encode(q.trim(), "UTF-8") + "&c=apps&hl=en_IN&gl=IN"

    private val LINK = Regex("""href="/store/apps/details\?id=([A-Za-z0-9._]+)"""")
    private val TEXT = Regex(""">([^<>{}]{2,80})<""")
    private val RATING = Regex("""^\d\.\d$""")
    private val NOT_NAME = setOf("star", "info", "install", "google play", "play pass", "play points", "gift cards")

    private fun unescape(s: String): String = s.replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"")
        .replace("&lt;", "<").replace("&gt;", ">").trim()

    fun parse(html: String, max: Int = 6): List<App> {
        val links = LINK.findAll(html).toList()
        val out = LinkedHashMap<String, App>()
        for ((i, m) in links.withIndex()) {
            val id = m.groupValues[1]
            if (id in out) continue
            val next = links.getOrNull(i + 1)?.range?.first ?: html.length
            val chunk = html.substring(m.range.last, minOf(next, m.range.last + 5000).coerceAtLeast(m.range.last))
            val texts = TEXT.findAll(chunk).map { unescape(it.groupValues[1]) }.filter { it.isNotBlank() }.take(10).toList()
            val name = texts.firstOrNull() ?: continue
            if (name.lowercase() in NOT_NAME || RATING.matches(name)) continue
            val dev = texts.getOrNull(1)?.takeIf { !RATING.matches(it) && it.lowercase() !in NOT_NAME }.orEmpty()
            out[id] = App(id, name, dev, texts.firstOrNull { RATING.matches(it) }.orEmpty())
            if (out.size >= max) break
        }
        return out.values.toList()
    }

    fun search(q: String, http: Http = Http()): List<App> {
        if (q.isBlank()) throw ToolError("Play Store par kya dhundna hai? App ka naam do.")
        val r = http.get(searchUrl(q), maxBytes = 2_500_000)
        if (!r.ok) throw ToolError("Play Store ne HTTP ${r.code} diya.")
        return parse(r.text())
    }

    fun line(a: App): String = "- [" + a.name.replace("[", "(").replace("]", ")").take(80) + "](" + a.url + ")" +
        (if (a.dev.isNotBlank()) " - " + a.dev.take(40) else "") + (if (a.rating.isNotBlank()) " - ★ " + a.rating else "")
}
