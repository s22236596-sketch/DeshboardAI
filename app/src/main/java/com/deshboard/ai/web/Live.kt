package com.deshboard.ai.web

import org.json.JSONObject
import org.jsoup.Jsoup
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Live numbers (weather, crypto, currency) straight from their data APIs. Search pages for these were days or months
 * old (round-6 bugs R6-1, R6-2). All three APIs are free and need no key; only the city / coin / currency is sent.
 * Every failure returns null, so the caller falls back to the normal web search.
 */
object Live {
    sealed class Ask {
        data class Weather(val city: String) : Ask()
        data class Crypto(val ids: List<String>) : Ask()
        data class Fx(val base: String, val quote: String) : Ask()
        data class Stock(val symbols: List<String>) : Ask()
    }

    data class Answer(val title: String, val url: String, val text: String)

    private fun words(list: String) = Regex("\\b($list)\\b", RegexOption.IGNORE_CASE)

    private val EXPLAIN = words("news|khabar|khabrein|headlines?|history|itihas|kyun|kyu|why|predict\\w*|prediction|analysis|essay|article|vibhag|kab|meaning|matlab|kavita|poem|shayari|story|kahani|nibandh|joke|song|geet|likho|write|explain")
    private val WEATHER = words("weather|mausam|temperature|temprature|taapman|tapman|barish|baarish|forecast")
    private val WEATHER_FILLER = (
        "weather mausam temperature temprature taapman tapman barish baarish rain forecast aaj aj kal parso today tonight " +
            "tomorrow abhi now current currently live latest ka ki ke ko me mein main mai in of the for at on is are am hai hain h ho " +
            "hoga hogi hoge kaisa kaisi kesa kesi kaise kese batao bata bataiye bataye do de dijiye please pls what whats how will it be " +
            "this week weekend hafte agle next din days day aur and or kya kitna kitni report update city sheher shahar shehar " +
            "search karo kar karke haal tell give show bta btao bataein bataen rahega rahegi rahe raha wahan yahan degree celsius humidity nami hawa wind garmi thand " +
            "sardi dhoop subah shaam raat mujhe se par jankari jaankari info check dekho dekh sakte sakta s india indian bharat"
        ).split(' ').toSet()

    private val COINS = linkedMapOf(
        "bitcoin|btc" to "bitcoin", "ethereum|eth" to "ethereum", "dogecoin|doge" to "dogecoin", "solana" to "solana",
        "xrp|ripple" to "ripple", "bnb|binance coin" to "binancecoin", "cardano" to "cardano", "litecoin" to "litecoin",
        "tether|usdt" to "tether", "shiba inu|shib" to "shiba-inu"
    ).mapKeys { words(it.key) }
    private val PRICE_WORD = words("price|rate|rates|bhav|bhaav|value|kimat|keemat|daam|kitne|kitna|worth|aaj|today|abhi|live|current")

    private val CURRENCIES = linkedMapOf(
        "canadian dollars?|cad" to "CAD", "australian dollars?|aud" to "AUD", "singapore dollars?|sgd" to "SGD",
        "dollars?|usd" to "USD", "euros?|eur" to "EUR", "pounds?|gbp" to "GBP", "dirhams?|aed" to "AED",
        "riyals?|sar" to "SAR", "yen|jpy" to "JPY", "rupaye|rupaya|rupay|rupees?|inr|rs" to "INR"
    ).mapKeys { words(it.key) }
    private val NOT_FX = words("gold|sona|sone|chandi|chaandi|silver|petrol|diesel|stock|share|sensex|nifty|bitcoin|btc|ethereum|crypto|iphone|phone|laptop")
    private val FX_WORD = words("rate|rates|exchange|to|in|me|mein|kitne|kitna|bhav|price|value|convert|badlo")
    /** Words that may stand next to a lone currency in a plain rate question: "aaj dollar ka rate kya hai". */
    private val FX_FILLER = (
        "aaj today abhi ka ki ke ko rate rates kya hai hain kitna kitne kitni kitna bhav bhaav price value exchange live current " +
            "the is what whats of in to me mein batao bata bataiye bataye please pls tell currency convert aur and ab"
        ).split(' ').toSet()

    fun detect(query: String): Ask? {
        if (EXPLAIN.containsMatchIn(query) || query.contains("://")) return null
        val coins = COINS.filterKeys { it.containsMatchIn(query) }.values.toList()
        if (coins.isNotEmpty()) return if (PRICE_WORD.containsMatchIn(query)) Ask.Crypto(coins.take(4)) else null
        fx(query)?.let { return it }
        stock(query)?.let { return it }
        if (!WEATHER.containsMatchIn(query)) return null
        val city = Regex("\\p{L}+").findAll(query.lowercase()).map { it.value }.filter { it !in WEATHER_FILLER }.toList()
        return if (city.size in 1..3) Ask.Weather(city.joinToString(" ")) else null
    }

    private fun fx(query: String): Ask.Fx? {
        if (NOT_FX.containsMatchIn(query)) return null
        var rest = query
        val found = ArrayList<Pair<Int, String>>()
        for ((re, code) in CURRENCIES) {
            val m = re.find(rest) ?: continue
            found.add(m.range.first to code)
            // Blank out the match (same length) so "canadian dollar" is not counted again as "dollar".
            rest = rest.replaceRange(m.range, " ".repeat(m.value.length))
        }
        val codes = found.sortedBy { it.first }.map { it.second }.distinct()
        if (codes.isEmpty() || codes == listOf("INR")) return null
        val foreign = codes.filter { it != "INR" }
        val base = foreign.first()
        val quote = when {
            "INR" in codes -> "INR"
            foreign.size > 1 -> foreign[1]
            // A lone "dollar ka rate" means rupees, but only when nothing else is being asked ("Tesla price in dollars" is not a rate).
            Regex("[\\p{L}\\p{N}]+").findAll(rest.lowercase()).map { it.value }.filter { w -> !w.all { c -> c.isDigit() } }.all { it in FX_FILLER } -> "INR"
            else -> return null
        }
        return if (FX_WORD.containsMatchIn(query)) Ask.Fx(base, quote) else null
    }

    fun fetch(ask: Ask, http: Http): Answer? = try {
        when (ask) {
            is Ask.Weather -> weather(ask.city, http)
            is Ask.Crypto -> get(
                http,
                "https://api.coingecko.com/api/v3/simple/price?ids=${ask.ids.joinToString(",")}" +
                    "&vs_currencies=usd,inr&include_24hr_change=true&include_last_updated_at=true"
            )?.let { formatCrypto(it, ask.ids, ZoneId.systemDefault()) }
            is Ask.Stock -> stocks(ask.symbols, http)
            is Ask.Fx -> get(http, "https://open.er-api.com/v6/latest/${ask.base}")?.let { formatFx(it, ask.base, ask.quote, ZoneId.systemDefault()) }
        }
    } catch (_: Exception) {
        null
    }

    private fun get(http: Http, url: String): JSONObject? {
        val r = http.getJson(url, null)
        return if (r.ok) JSONObject(r.text()) else null
    }

    // ---------------------------------------------------------------- share market

    private val BANK_NIFTY = words("bank\\s*nifty")
    private val SENSEX = words("sensex")
    private val NIFTY = words("nifty(\\s*50)?")
    private val NASDAQ = words("nasdaq")
    private val SHARE_MARKET = Regex("\\b(share|stock)\\s*market\\b", RegexOption.IGNORE_CASE)
    private val STOCK_EXPLAIN = words("hota|hoti|what is|samjh\\w*|sikh\\w*|learn|invest\\w*|how to")
    private val INDEX_NAMES = mapOf("^BSESN" to "Sensex", "^NSEI" to "Nifty 50", "^NSEBANK" to "Bank Nifty", "^IXIC" to "Nasdaq Composite")

    /** Sensex / Nifty / "share market" questions: a plain "share market" means the two big Indian indexes. */
    private fun stock(query: String): Ask.Stock? {
        if (STOCK_EXPLAIN.containsMatchIn(query)) return null
        val bank = BANK_NIFTY.find(query)
        val rest = if (bank != null) query.replaceRange(bank.range, " ".repeat(bank.value.length)) else query
        val syms = ArrayList<String>()
        if (SENSEX.containsMatchIn(rest)) syms.add("^BSESN")
        if (NIFTY.containsMatchIn(rest)) syms.add("^NSEI")
        if (bank != null) syms.add("^NSEBANK")
        if (NASDAQ.containsMatchIn(query)) syms.add("^IXIC")
        if (syms.isEmpty() && SHARE_MARKET.containsMatchIn(query)) { syms.add("^BSESN"); syms.add("^NSEI") }
        return if (syms.isEmpty()) null else Ask.Stock(syms)
    }

    private fun stocks(symbols: List<String>, http: Http): Answer? {
        val zone = ZoneId.systemDefault()
        val lines = symbols.mapNotNull { s ->
            get(http, "https://query1.finance.yahoo.com/v8/finance/chart/" + URLEncoder.encode(s, "UTF-8") + "?range=1d&interval=1d")?.let { formatStock(it, zone) }
        }
        if (lines.isEmpty()) return null
        return Answer(
            "Yahoo Finance: share market", "https://finance.yahoo.com/quote/" + URLEncoder.encode(symbols.first(), "UTF-8"),
            "Share market index (Yahoo Finance; market band ho to last close ka data hota hai):\n" + lines.joinToString("\n")
        )
    }

    fun formatStock(j: JSONObject, zone: ZoneId): String? {
        val meta = j.optJSONObject("chart")?.optJSONArray("result")?.optJSONObject(0)?.optJSONObject("meta") ?: return null
        val price = meta.optDouble("regularMarketPrice", Double.NaN)
        if (price.isNaN() || price <= 0) return null
        fun n(v: Double) = String.format(Locale.US, "%,.2f", v)
        var pct = meta.optDouble("regularMarketChangePercent", Double.NaN)
        if (pct.isNaN()) {
            val prev = meta.optDouble("chartPreviousClose", Double.NaN)
            if (!prev.isNaN() && prev > 0) pct = (price - prev) / prev * 100
        }
        val sym = meta.optString("symbol")
        return buildString {
            append(INDEX_NAMES[sym] ?: meta.optString("longName", sym)).append(": ").append(n(price))
            if (!pct.isNaN()) append(" (").append(String.format(Locale.US, "%+.2f%%", pct)).append(')')
            val hi = meta.optDouble("regularMarketDayHigh", Double.NaN)
            val lo = meta.optDouble("regularMarketDayLow", Double.NaN)
            if (!hi.isNaN() && !lo.isNaN()) append(", din ka high ").append(n(hi)).append(" / low ").append(n(lo))
            if (meta.has("regularMarketTime")) append(", data time ").append(stamp(meta.getLong("regularMarketTime"), zone))
        }
    }

    // ---------------------------------------------------------------- weather

    data class Place(val name: String, val lat: Double, val lon: Double)

    /** Prefers a sizeable Indian town over a same-named place elsewhere, otherwise the most populated match. */
    fun pickPlace(geo: JSONObject): Place? {
        val a = geo.optJSONArray("results") ?: return null
        val all = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        val best = all.filter { it.optString("country_code") == "IN" && it.optLong("population") >= 50_000 }.maxByOrNull { it.optLong("population") }
            ?: all.maxByOrNull { it.optLong("population") } ?: return null
        val name = listOf(best.optString("name"), best.optString("admin1"), best.optString("country"))
            .filter { it.isNotBlank() }.distinct().joinToString(", ")
        return Place(name, best.getDouble("latitude"), best.getDouble("longitude"))
    }

    /** "delhi ncr" finds nothing as a whole, so the first word is tried next. */
    fun placeQueries(city: String): List<String> = listOf(city, city.trim().substringBefore(' ')).filter { it.isNotBlank() }.distinct()

    private fun weather(city: String, http: Http): Answer? {
        var p: Place? = null
        for (q in placeQueries(city)) {
            val geo = get(http, "https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(q, "UTF-8")}&count=8&language=en&format=json") ?: continue
            p = pickPlace(geo)
            if (p != null) break
        }
        if (p == null) return null
        val f = get(
            http,
            "https://api.open-meteo.com/v1/forecast?latitude=${p.lat}&longitude=${p.lon}" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3"
        ) ?: return null
        return formatWeather(p.name, f)
    }

    fun sky(code: Int): String = when (code) {
        0 -> "aasman saaf"
        1 -> "zyadatar saaf"
        2 -> "kuch baadal"
        3 -> "ghane baadal"
        45, 48 -> "kohra"
        in 51..57 -> "boonda-baandi"
        61, 80 -> "halki barish"
        63, 66, 81 -> "barish"
        65, 67, 82 -> "tez barish"
        in 71..77, 85, 86 -> "barfbari"
        95 -> "bijli ke saath toofan"
        96, 99 -> "ole aur toofan"
        else -> "mausam code $code"
    }

    private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
    private val STAMP = DateTimeFormatter.ofPattern("d MMMM yyyy, h:mm a", Locale.ENGLISH)

    fun formatWeather(place: String, f: JSONObject): Answer {
        val c = f.getJSONObject("current")
        val d = f.getJSONObject("daily")
        val days = d.getJSONArray("time")
        val text = buildString {
            append("Live mausam: ").append(place).append(" (local time ").append(c.getString("time").replace('T', ' ')).append(")\n")
            append("Abhi: ").append(c.getDouble("temperature_2m")).append("°C, ").append(sky(c.getInt("weather_code")))
            append(", nami ").append(c.getInt("relative_humidity_2m")).append("%, hawa ").append(c.getDouble("wind_speed_10m")).append(" km/h")
            for (i in 0 until minOf(days.length(), 3)) {
                append('\n').append(listOf("Aaj", "Kal", "Parso")[i]).append(" (").append(LocalDate.parse(days.getString(i)).format(DAY)).append("): ")
                append("min ").append(d.getJSONArray("temperature_2m_min").getDouble(i)).append("°C, max ")
                append(d.getJSONArray("temperature_2m_max").getDouble(i)).append("°C, ")
                append(sky(d.getJSONArray("weather_code").getInt(i)))
                val rain = d.getJSONArray("precipitation_probability_max")
                if (!rain.isNull(i)) append(", barish ka chance ").append(rain.getInt(i)).append('%')
            }
        }
        return Answer("Open-Meteo mausam: $place", "https://open-meteo.com/", text)
    }

    // ---------------------------------------------------------------- crypto / currency

    /** 4426134 -> 44,26,134 */
    fun lakh(v: Long): String {
        val s = v.toString()
        if (s.length <= 3) return s
        var rest = s.dropLast(3)
        val parts = ArrayList<String>()
        while (rest.length > 2) {
            parts.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        parts.add(0, rest)
        return parts.joinToString(",") + "," + s.takeLast(3)
    }

    private fun money(v: Double, indian: Boolean): String = when {
        v >= 100 -> if (indian) lakh(Math.round(v)) else String.format(Locale.US, "%,d", Math.round(v))
        v >= 1 -> String.format(Locale.US, "%.2f", v)
        else -> String.format(Locale.US, "%.8f", v).trimEnd('0').trimEnd('.')
    }

    private fun stamp(epochSeconds: Long, zone: ZoneId): String = Instant.ofEpochSecond(epochSeconds).atZone(zone).format(STAMP)

    fun formatCrypto(j: JSONObject, ids: List<String>, zone: ZoneId): Answer? {
        val lines = ids.mapNotNull { id ->
            val o = j.optJSONObject(id) ?: return@mapNotNull null
            if (!o.has("usd")) return@mapNotNull null
            buildString {
                append(id.replaceFirstChar { it.uppercase() }).append(": $").append(money(o.getDouble("usd"), false))
                if (o.has("inr")) append(" (₹").append(money(o.getDouble("inr"), true)).append(')')
                if (!o.isNull("usd_24h_change")) append(", 24 ghante me ").append(String.format(Locale.US, "%+.2f%%", o.getDouble("usd_24h_change")))
                if (o.has("last_updated_at")) append(", data time ").append(stamp(o.getLong("last_updated_at"), zone))
            }
        }
        if (lines.isEmpty()) return null
        return Answer("CoinGecko live price", "https://www.coingecko.com/en/coins/${ids.first()}", "Live crypto price (CoinGecko):\n" + lines.joinToString("\n"))
    }

    fun formatFx(j: JSONObject, base: String, quote: String, zone: ZoneId): Answer? {
        val rate = j.optJSONObject("rates")?.optDouble(quote) ?: return null
        if (rate.isNaN() || rate <= 0) return null
        fun four(v: Double) = String.format(Locale.US, if (v >= 0.1) "%.2f" else "%.5f", v)
        val text = "Exchange rate (ExchangeRate-API, rate roz ek baar update hota hai, last update " +
            stamp(j.optLong("time_last_update_unix"), zone) + "):\n1 $base = ${four(rate)} $quote\n1 $quote = ${four(1 / rate)} $base"
        return Answer("ExchangeRate-API: $base to $quote", "https://www.exchangerate-api.com/", text)
    }
}

/** Official open-source apps from F-Droid, for when a web search finds no trustworthy APK (round-6 R6-3: VLC). */
object FDroid {
    /** Picks the newest APK that runs on [abi]. F-Droid's "suggested" build of VLC is x86_64, so the ABI must be checked. */
    fun pickApk(html: String, abi: String): String? {
        val abis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        for (v in Jsoup.parse(html, "https://f-droid.org/").select(".package-version")) {
            val url = v.select("a[href$=.apk]").firstOrNull()?.absUrl("href") ?: continue
            val listed = v.text().split(Regex("[\\s,]+")).filter { it in abis }
            if (listed.isEmpty() || abi in listed) return url
        }
        return null
    }

    /** The app's name must be made of words from the query and include its first word, so "Player" never matches VLC. */
    fun matches(name: String, tokens: List<String>): Boolean {
        val n = Regex("[\\p{L}\\p{N}]+").findAll(name.lowercase()).map { it.value }.toList()
        return tokens.isNotEmpty() && tokens.first() in n && n.all { it in tokens }
    }

    /** Popular apps need no search: F-Droid's search server often times out. */
    private val KNOWN = mapOf(
        "vlc" to ("VLC" to "org.videolan.vlc"),
        "termux" to ("Termux" to "com.termux"),
        "newpipe" to ("NewPipe" to "org.schabi.newpipe"),
        "antennapod" to ("AntennaPod" to "de.danoeh.antennapod"),
        "nextcloud" to ("Nextcloud" to "com.nextcloud.client")
    )
    /** Words that name an add-on or another product ("termux api", "vlc remote"): then the main app is not the answer. */
    private val OTHER_APP = setOf("api", "boot", "widget", "styling", "float", "tasker", "x11", "remote", "sync", "notes", "talk", "deck")

    private fun page(pkg: String) = "https://f-droid.org/en/packages/$pkg/"

    fun known(tokens: List<String>): Pair<String, String>? {
        val app = tokens.firstNotNullOfOrNull { KNOWN[it] } ?: return null
        return if (tokens.any { it in OTHER_APP }) null else app.first to page(app.second)
    }

    private fun search(tokens: List<String>, http: Http): Pair<String, String>? {
        // The short query first: the long one ("vlc media player") often returns nothing.
        for (q in listOf(tokens.firstOrNull().orEmpty(), tokens.joinToString(" ")).distinct()) {
            if (q.isBlank()) continue
            val apps = try {
                val r = http.getJson("https://search.f-droid.org/api/search_apps?q=${URLEncoder.encode(q, "UTF-8")}", null, 12_000)
                if (r.ok) JSONObject(r.text()).optJSONArray("apps") else null
            } catch (_: ToolError) {
                null
            } ?: continue
            for (i in 0 until apps.length()) {
                val o = apps.optJSONObject(i) ?: continue
                if (matches(o.optString("name"), tokens)) return o.optString("name") to o.optString("url")
            }
        }
        return null
    }

    fun find(query: String, abi: String, http: Http): DownloadItem? = try {
        val tokens = Pick.tokens(query)
        (known(tokens) ?: search(tokens, http))?.let { (name, page) ->
            // f-droid.org is sometimes very slow: one longer second try.
            val r = try { http.get(page, timeoutMs = 20_000) } catch (_: ToolError) { http.get(page, timeoutMs = 35_000) }
            val apk = if (r.ok) pickApk(r.text(), abi) else null
            apk?.let { DownloadItem("$name (F-Droid).apk", it, "apk", -1, "f-droid.org") }
        }
    } catch (_: Exception) {
        null
    }
}
