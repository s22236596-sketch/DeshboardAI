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

/** Decides when a search must ask for fresh results (round-2 bug R2-4: five different stale Bitcoin prices). */
object Fresh {
    data class Plan(val topic: String, val range: String?)

    private val LIVE = Regex(
        "\\b(price|rate|rates|bhav|bhaav|kimat|keemat|exchange|stock|share|sensex|nifty|bitcoin|btc|ethereum|eth|crypto|gold|sona|chandi|silver|petrol|diesel|dollar|usd|score|scores|live|weather|mausam|temperature)\\b",
        RegexOption.IGNORE_CASE
    )
    private val NEWS = Regex("\\b(news|khabar|khabrein|headlines?|breaking|samachar)\\b", RegexOption.IGNORE_CASE)
    private val TODAY = Regex("\\b(aaj|today|abhi|right now|this moment)\\b", RegexOption.IGNORE_CASE)

    fun plan(query: String): Plan = when {
        NEWS.containsMatchIn(query) -> Plan("news", if (TODAY.containsMatchIn(query)) "day" else "week")
        LIVE.containsMatchIn(query) -> Plan("general", "day")
        TODAY.containsMatchIn(query) -> Plan("general", "week")
        else -> Plan("general", null)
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
