package com.deshboard.ai.web

/** Which download candidates are worth showing to the user (round-2 bug R2-2: store installers instead of the asked app). */
object Pick {
    private val STOP = setOf(
        "download", "downloads", "downlod", "apk", "pdf", "zip", "file", "files", "link", "links", "url", "for", "the", "and",
        "latest", "free", "android", "app", "apps", "official", "kaise", "kese", "ka", "ki", "ke", "ko", "se", "ye", "yeh", "wo", "woh",
        "hai", "hain", "karo", "kar", "do", "de", "batao", "bata", "dikhao", "dikha", "mat", "nahi", "chahiye", "mujhe", "please", "pls",
        "new", "version", "setup", "install", "installer", "full", "mod", "pro", "best", "with", "from", "this", "that", "aur", "mein",
        "par", "ek", "mera", "meri", "mere", "apna", "direct", "seedha", "site", "website", "page"
    )

    private val STORE_START = Regex(
        "^(apkpure|apkcombo|uptodown|aptoide|apkmonk|happymod|9apps|getjar|mobogenie|apk[-_ ]?installer|apkmirror[-_ ]?installer)",
        RegexOption.IGNORE_CASE
    )

    fun tokens(query: String): List<String> =
        Regex("[\\p{L}\\p{N}]+").findAll(query.lowercase()).map { it.value }
            .filter { it.length >= 3 && it !in STOP && !it.all { c -> c.isDigit() } }
            .distinct().toList()

    /** True for the installer app of a third-party app store (APKPure_3.20.apk ...), unless the user asked for that store. */
    fun isStoreInstaller(name: String, query: String): Boolean {
        val n = name.trim()
        val m = STORE_START.find(n) ?: return false
        return !query.lowercase().contains(m.value.lowercase().take(5))
    }

    fun matches(tokens: List<String>, item: DownloadItem): Boolean {
        if (tokens.isEmpty()) return true
        val hay = (item.name + " " + item.url + " " + item.from).lowercase()
        return tokens.any { it in hay }
    }

    /**
     * Drops store installers and, when the query names something, everything that does not mention it.
     * Matching items come first. An empty result is a valid answer ("nothing trustworthy found").
     */
    fun filter(items: List<DownloadItem>, query: String): List<DownloadItem> {
        val tokens = tokens(query)
        val ok = items.filter { !isStoreInstaller(it.name, query) }
        return ok.filter { matches(tokens, it) }
    }
}

/**
 * Decides how fresh a search must be. Live pages (prices, weather) keep an old publish date, so Tavily's time_range
 * drops exactly those pages; they need max_age_hours instead (round-4 bugs R4-2, R4-4).
 */
object Fresh {
    data class Plan(val topic: String, val range: String?, val maxAgeHours: Int? = null)

    private fun words(list: String) = Regex("\\b($list)\\b", RegexOption.IGNORE_CASE)

    private val NEWS = words("news|khabar|khabrein|headlines?|breaking|samachar")
    private val SPORT = words("score|scores|match|cricket|ipl|football")
    private val WEATHER = words("weather|mausam|temperature|temprature")
    private val PRICE = words("price|rate|rates|bhav|bhaav|kimat|keemat|exchange|stock|share|sensex|nifty|bitcoin|btc|ethereum|eth|crypto|gold|sona|chandi|silver|petrol|diesel|dollar|usd")
    private val TODAY = words("aaj|today|abhi|right now|this moment")

    fun plan(query: String): Plan = when {
        NEWS.containsMatchIn(query) -> Plan("news", if (TODAY.containsMatchIn(query)) "day" else "week")
        SPORT.containsMatchIn(query) -> Plan("news", "week")
        WEATHER.containsMatchIn(query) -> Plan("general", null, 3)
        PRICE.containsMatchIn(query) -> Plan("general", null, 6)
        TODAY.containsMatchIn(query) -> Plan("general", "week")
        else -> Plan("general", null)
    }
}

/** A small model invents addresses (round-4 bug R4-1). Only URLs that a tool or the user really gave may stay. */
object Links {
    private val URL = Regex("""https?://[^\s<>"'`)\]]+""", RegexOption.IGNORE_CASE)
    private val DOMAIN = Regex("""\b([a-z0-9-]+\.)+(com|org|net|in|io|dev|app|gov|edu|co)\b""", RegexOption.IGNORE_CASE)

    fun find(text: String): List<String> = URL.findAll(text).map { it.value.trimEnd('.', ',', ';', ':', '!', '?', '*') }.toList()

    /** Domains the user typed without "https://" ("python.org par jao"). */
    fun bareDomains(text: String): List<String> = DOMAIN.findAll(text).map { "https://" + it.value }.toList()

    private fun norm(u: String) = u.substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()
    private fun host(u: String) = norm(u).substringBefore('/').substringBefore('?')
    private fun site(u: String): String {
        val p = host(u).split('.')
        val n = if (p.size > 2 && p.last().length == 2 && p[p.size - 2].length <= 3) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    fun clean(text: String, known: Collection<String>): String {
        if (!text.contains("://")) return text
        val real = known.mapNotNull { find(it).firstOrNull() }
        val keys = real.map { norm(it) }.toSet()
        val hosts = real.map { host(it) }.toSet()
        return text.split("```").mapIndexed { i, part ->
            if (i % 2 == 1) part else URL.replace(part) { m ->
                val u = m.value.trimEnd('.', ',', ';', ':', '!', '?', '*')
                val tail = m.value.substring(u.length)
                val ok = norm(u) in keys || (norm(u) == host(u) && host(u) in hosts)
                (if (ok) u else real.firstOrNull { site(it) == site(u) } ?: "(link confirm nahi hua)") + tail
            }
        }.joinToString("```")
    }
}

/** Joins a "Continue" reply onto the text that was already there (round-1 bug B2: "jaaoSorry yaar!"). */
object Join {
    private val APOLOGY = Regex("^\\s*(sorry|maaf|maafi|my bad|apologies|oops)\\b[^.!?\\n]*[.!?]+\\s*", RegexOption.IGNORE_CASE)
    private val STARTS_BLOCK = Regex("^(#{1,6}\\s|[-*+]\\s|\\d+[.)]\\s|```|>\\s)")

    private fun insideCode(s: String): Boolean = s.split("```").size % 2 == 0

    fun merge(base: String, addRaw: String): String {
        var add = addRaw.trimStart('\n', '\r')
        if (add.isBlank()) return base
        // A model that says "Sorry ..." instead of continuing produced nothing useful: keep the old text as it is.
        val ap = APOLOGY.find(add)
        if (ap != null) {
            val rest = add.substring(ap.range.last + 1)
            if (rest.trim().length < 200) return base
            add = rest.trimStart()
        }
        if (base.isEmpty()) return add
        // The model sometimes repeats the last words it already wrote.
        val maxOverlap = minOf(base.length, add.length, 240)
        for (len in maxOverlap downTo 12) {
            if (base.endsWith(add.substring(0, len))) {
                add = add.substring(len)
                break
            }
        }
        if (add.isBlank()) return base
        val last = base.last()
        val first = add.first()
        if (last.isWhitespace() || first.isWhitespace()) return base + add
        if (first in ".,;:!?)]}%") return base + add
        if (STARTS_BLOCK.containsMatchIn(add)) return base + "\n" + add
        if (insideCode(base)) return base + "\n" + add
        return base + " " + add
    }
}
