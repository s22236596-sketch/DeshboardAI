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

    private val APP_EXT = setOf("apk", "xapk", "apks", "exe", "msi", "dmg")
    private val TRUSTED = listOf(
        "github.com", "githubusercontent.com", "f-droid.org", "gitlab.com", "videolan.org", "google.com", "mozilla.org",
        "whatsapp.com", "whatsapp.net", "telegram.org", "signal.org", "python.org", "termux.dev"
    )

    /** "termuxcommands.com" is not Termux (round-5 bug R5-2): the site name must BE the asked name, not just contain it. */
    fun isTrustedApp(item: DownloadItem, tokens: List<String>): Boolean {
        val host = Urls.host(item.url).lowercase()
        if (TRUSTED.any { host == it || host.endsWith(".$it") }) return true
        val labels = host.split('.')
        return labels.size >= 2 && labels[labels.size - 2] in tokens
    }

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
        return ok.filter { matches(tokens, it) && (it.ext.lowercase() !in APP_EXT || isTrustedApp(it, tokens)) }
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
    private val PRICE = words("price|rate|rates|bhav|bhaav|kimat|keemat|exchange|stock|share|sensex|nifty|bitcoin|btc|ethereum|eth|crypto|gold|sona|sone|chandi|chaandi|silver|petrol|diesel|dollar|usd")
    private val TODAY = words("aaj|today|abhi|right now|this moment")
    private val LATEST = words("latest|newest|naya|nayi|naye|current version|abhi ka|new models?")
    private val FIN = words("bitcoin|btc|ethereum|eth|crypto|gold|sona|sone|chandi|chaandi|silver|dollar|usd|inr|euro|exchange rate|sensex|nifty|stock|share price")

    fun plan(query: String): Plan = when {
        NEWS.containsMatchIn(query) -> Plan("news", if (TODAY.containsMatchIn(query)) "day" else "week")
        SPORT.containsMatchIn(query) -> Plan("news", "week")
        WEATHER.containsMatchIn(query) -> Plan("general", null, 3)
        PRICE.containsMatchIn(query) -> Plan("general", null, 6)
        TODAY.containsMatchIn(query) -> Plan("general", "week")
        LATEST.containsMatchIn(query) -> Plan("general", "year")
        else -> Plan("general", null)
    }

    // ---- result cleaning (round-5: old dates, tag/topic pages, social posts and conflicting prices) ----

    private val MON = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    // Whole month words only: "22 market" is not 22 March and "5 jankari" is not 5 January.
    private val MON_RE = "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?![a-z])"
    private val D_MON = Regex("\\b(\\d{1,2})(?:st|nd|rd|th)?[\\s\\-/,]+$MON_RE\\.?(?:[\\s\\-/,]+(\\d{4}))?", RegexOption.IGNORE_CASE)
    private val MON_D = Regex("\\b$MON_RE\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?\\b", RegexOption.IGNORE_CASE)
    private val ISO = Regex("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b")

    private fun mk(y: Int?, m: Int, d: Int, today: java.time.LocalDate): java.time.LocalDate? = try {
        var date = java.time.LocalDate.of(y ?: today.year, m, d)
        if (y == null && date.isAfter(today.plusDays(30))) date = date.minusYears(1)
        date
    } catch (_: Exception) { null }

    /** First explicit date written in a text (\"25 Feb 2026\", \"Oct 12, 2026\", \"2026-12-04\"); a missing year means this year. */
    fun mentionedDate(text: String, today: java.time.LocalDate): java.time.LocalDate? {
        ISO.find(text)?.let { m -> mk(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt(), today)?.let { return it } }
        D_MON.find(text)?.let { m ->
            mk(m.groupValues[3].toIntOrNull(), MON.indexOf(m.groupValues[2].lowercase().take(3)) + 1, m.groupValues[1].toInt(), today)?.let { return it }
        }
        MON_D.find(text)?.let { m ->
            mk(m.groupValues[3].toIntOrNull(), MON.indexOf(m.groupValues[1].lowercase().take(3)) + 1, m.groupValues[2].toInt(), today)?.let { return it }
        }
        return null
    }

    private fun dateOf(h: Tavily.Hit, today: java.time.LocalDate): java.time.LocalDate? =
        mentionedDate(h.title + " " + h.url.replace('-', ' ').replace('_', ' ') + " " + h.date + " " + h.snippet.take(120), today)

    private fun days(h: Tavily.Hit, today: java.time.LocalDate): Long? =
        dateOf(h, today)?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) }

    private val LISTING = Regex("/(tag|tags|topic|topics|category|categories|archive|archives)/|/page/\\d+|[?&]page=\\d+", RegexOption.IGNORE_CASE)
    fun isListing(url: String): Boolean = LISTING.containsMatchIn(url)

    private val JUNK = listOf("webhook.site", "pastebin.com", "facebook.com", "fb.com", "instagram.com", "tiktok.com", "pinterest.com")
    fun isJunk(url: String): Boolean {
        val h = Urls.host(url).lowercase()
        return JUNK.any { h == it || h.endsWith(".$it") }
    }

    private val FIN_TRUST = listOf(
        "coinmarketcap.com", "coingecko.com", "binance.com", "coinbase.com", "crypto.com", "coindesk.com", "kraken.com", "investing.com",
        "tradingview.com", "finance.yahoo.com", "bloomberg.com", "reuters.com", "xe.com", "x-rates.com", "wise.com", "goodreturns.in",
        "bankbazaar.com", "livemint.com", "economictimes.indiatimes.com", "moneycontrol.com", "ibjarates.com", "business-standard.com",
        "ndtv.com", "timesofindia.indiatimes.com", "hindustantimes.com", "indiatoday.in", "rbi.org.in", "nseindia.com", "bseindia.com", "screener.in"
    )

    fun isFinance(query: String): Boolean = FIN.containsMatchIn(query)

    private val INDIA_ITEM = words("gold|sona|sone|chandi|chaandi|silver|petrol|diesel")
    private val INDIA_RATES = listOf(
        "goodreturns.in", "livemint.com", "economictimes.indiatimes.com", "moneycontrol.com", "ndtv.com", "business-standard.com",
        "hindustantimes.com", "timesofindia.indiatimes.com", "indiatoday.in", "bankbazaar.com"
    )

    /** Indian retail rates are searched only on sites that publish a dated daily table (round-6 R6-4: a July page was used). */
    fun domainsFor(query: String): List<String> = if (INDIA_ITEM.containsMatchIn(query)) INDIA_RATES else emptyList()

    /** The same article as /lite, /amp, ?amp or an m. host (round-6 R6-2 showed one article as two sources). */
    fun canonical(url: String): String = Urls.key(url)
        .substringAfter("://")
        .replace(Regex("^(www|m|amp)\\."), "")
        .replace(Regex("[?&](amp|outputtype=amp)(=[^&]*)?$"), "")
        .replace(Regex("/(lite|amp)(?=/|$)"), "")

    private val VIDEO = listOf("youtube.com", "youtu.be", "dailymotion.com")
    fun isVideo(url: String): Boolean {
        val h = Urls.host(url).lowercase()
        return VIDEO.any { h == it || h.endsWith(".$it") }
    }

    private val SCORE = words("score|scores")
    private val AMOUNT = Regex("(₹|\\bRs\\.?)\\s?\\d|\\d{1,3}(,\\d{2,3})+")

    /** Words that mark the value lines of a page; empty for questions where the app need not open a page itself. */
    fun valueKeys(query: String): List<String> {
        val q = query.lowercase()
        val keys = ArrayList<String>()
        if (Regex("\\b(gold|sona|sone)\\b").containsMatchIn(q)) keys += listOf("gold", "carat", "karat", "24k", "22k", "सोना", "10 gram", "gram")
        if (Regex("\\b(silver|chandi|chaandi)\\b").containsMatchIn(q)) keys += listOf("silver", "चांदी", "per kg", "1 kg", "kg")
        if (Regex("\\b(petrol|diesel)\\b").containsMatchIn(q)) keys += listOf("petrol", "diesel", "litre")
        if (Regex("\\b(score|scores)\\b").containsMatchIn(q)) keys += listOf("runs", "wicket", "overs", "won by", "need", "/")
        return keys
    }

    /** Lines of a page that carry the asked value, so a snippet without numbers is not the end of the road (R5-13, R6-4). */
    fun excerpt(text: String, query: String, max: Int = 700): String {
        val keys = valueKeys(query)
        if (keys.isEmpty()) return ""
        val rate = !SCORE.containsMatchIn(query)
        val out = StringBuilder()
        for (line in text.split('\n').map { it.trim() }.distinct()) {
            if (line.length !in 8..220 || line.none { it.isDigit() }) continue
            val l = line.lowercase()
            // For a rate only lines with a money amount count; table rows carry no keyword of their own.
            if (rate) {
                if (!AMOUNT.containsMatchIn(line) || (keys.none { it in l } && '|' !in line)) continue
            } else if (keys.none { it in l }) continue
            if (out.length + line.length > max) break
            out.append(line).append('\n')
        }
        return out.toString().trim()
    }

    /** Prices from many random sites disagree by thousands (round-5 R5-4). Money queries keep only well-known finance sites, at most 3. */
    fun prefer(hits: List<Tavily.Hit>, query: String): List<Tavily.Hit> {
        if (!isFinance(query)) return hits
        val trusted = hits.filter { h -> val host = Urls.host(h.url).lowercase(); FIN_TRUST.any { host == it || host.endsWith(".$it") } }
        return (if (trusted.isNotEmpty()) trusted else hits).take(3)
    }

    /** Drops junk, tag/topic list pages and results whose own date is too old for a live question. Never returns less than it must. */
    fun clean(hits: List<Tavily.Hit>, plan: Plan, today: java.time.LocalDate): List<Tavily.Hit> {
        var h = hits
        h.filter { !isJunk(it.url) }.takeIf { it.size >= 2 }?.let { h = it }
        val live = plan.maxAgeHours != null || plan.range == "day"
        if (live) {
            h.filter { !isListing(it.url) }.takeIf { it.size >= 2 }?.let { h = it }
            val maxDays = if (plan.maxAgeHours != null) 3 else 4
            h.filter { x -> (days(x, today) ?: 0L) <= maxDays }.takeIf { it.isNotEmpty() }?.let { h = it }
        }
        return h
    }

    /** True when every result that shows a date is too old for a live question. */
    fun allStale(hits: List<Tavily.Hit>, today: java.time.LocalDate, maxDays: Int = 3): Boolean {
        val d = hits.map { days(it, today) }
        return d.isNotEmpty() && d.all { it != null && it > maxDays }
    }
}

/** Query fixes for words a search engine reads wrongly (round-5 R5-3: "dollar to rupaye" returned Indonesian rupiah). */
object Query {
    private val RUPEE = Regex("\\b(rupaye|rupaya|rupay|rupee|rupees|rs)\\b|\u20b9", RegexOption.IGNORE_CASE)
    private val OTHER = Regex("\\b(rupiah|idr|lkr|pkr|npr|mur)\\b", RegexOption.IGNORE_CASE)
    private val INR = Regex("\\binr\\b", RegexOption.IGNORE_CASE)
    private val FX = Regex("\\b(dollar|dollars|usd|euro|eur|pound|gbp|dirham|aed|yen|jpy)\\b", RegexOption.IGNORE_CASE)

    fun normalize(q: String): String {
        if (RUPEE.containsMatchIn(q) && FX.containsMatchIn(q) && !OTHER.containsMatchIn(q) && !INR.containsMatchIn(q)) return "$q INR Indian rupee"
        return q
    }
}

/** Chat title from the first message (round-5: \"padho\" for a message that was only a link). */
object Title {
    private val URL = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    fun make(firstLine: String?): String {
        if (firstLine == null) return "Naya Chat"
        val noUrl = firstLine.replace(URL, "").replace(Regex("\\s+"), " ").trim()
        val host = URL.find(firstLine)?.value?.let { Urls.clean(it) }?.let { Urls.host(it) }.orEmpty()
        val t = when {
            host.isNotBlank() && noUrl.length < 12 -> (host + " " + noUrl).trim()
            noUrl.isNotBlank() -> noUrl
            host.isNotBlank() -> host
            else -> firstLine
        }
        return t.take(42)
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

    private val STORE_MD = Regex("""\[([^\]]{1,80})]\((https?://play\.google\.com/store/apps/details\?id=([A-Za-z0-9._]+)[^)\s]*)\)""", RegexOption.IGNORE_CASE)
    private val STORE_URL = Regex("""https?://play\.google\.com/store/apps/details\?id=([A-Za-z0-9._]+)\S*""", RegexOption.IGNORE_CASE)

    /**
     * Round 14: a model wrote PUBG Mobile with the app id of WeChat (com.tencent.mm). Play Store ids written from memory are
     * never kept: only an id that a tool (or the user) really produced stays in the reply.
     */
    fun cleanStore(text: String, known: Collection<String>): String {
        if (!text.contains("play.google.com", ignoreCase = true)) return text
        val ids = known.flatMap { k -> STORE_URL.findAll(k).map { it.groupValues[1].lowercase() }.toList() }.toSet()
        return text.split("```").mapIndexed { i, part ->
            if (i % 2 == 1) part else {
                val a = STORE_MD.replace(part) { m -> if (m.groupValues[3].lowercase() in ids) m.value else m.groupValues[1] + " (link confirm nahi hua)" }
                STORE_URL.replace(a) { m -> if (m.groupValues[1].lowercase() in ids) m.value else "(link confirm nahi hua)" }
            }
        }.joinToString("```")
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
