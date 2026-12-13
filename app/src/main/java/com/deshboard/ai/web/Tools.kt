package com.deshboard.ai.web

import android.content.Context
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.ToolProvider
import com.google.ai.edge.litertlm.tool
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The tools the on-device model can call for one reply. Everything they find is recorded in [evidence]
 * (numbered sources, images, download cards, step log) so the UI can show it next to the answer.
 *
 * Results handed back to the model are kept short: a 2B model has a small context and every extra
 * thousand characters costs seconds on a phone.
 */
class WebTools(
    private val ctx: Context?,
    private val key: String,
    val evidence: Evidence,
    private val allowDownload: Boolean,
    private val http: Http = Http(),
    private val earlier: List<String> = emptyList(),
    private val onChange: () -> Unit = {}
) {
    private val pages = LinkedHashMap<String, String>() // download page url -> label
    private val files = LinkedHashMap<String, String>() // direct file url -> name

    fun hasLinks(): Boolean = pages.isNotEmpty() || files.isNotEmpty()

    /** True when [answer] shows none of the download pages or files that were found. */
    fun missingLinks(answer: String): Boolean = pages.keys.ifEmpty { files.keys }.let { all -> all.isNotEmpty() && all.none { it in answer } }

    /** The found links as clickable lines, for a reply in which the model left them out. */
    fun linkBlock(): String = buildString {
        if (pages.isNotEmpty()) append("Download page:\n").append(pages.entries.joinToString("\n") { "- [${it.value}](${it.key})" })
        if (files.isNotEmpty()) append("\n\nSeedhi file:\n").append(files.entries.take(3).joinToString("\n") { "- [${it.value}](${it.key})" })
    }.trim()

    /** Cards, source chips and the short text for the model. */
    private fun report(f: Hub.Found): String {
        f.pages.forEach { pages[it.url] = it.label; evidence.cite(it.url, it.label, "") }
        f.files.forEach { files[it.url] = it.name }
        evidence.addDownloads(f.files.map { DownloadItem(it.name, it.url, it.name.substringAfterLast('.', "").lowercase(), it.size, Urls.host(it.url)) })
        onChange()
        return buildString {
            if (f.note.isNotEmpty()) append(f.note).append('\n')
            append("Download page:\n")
            f.pages.forEach { append("- ").append(it.label).append(": ").append(it.url).append('\n') }
            if (f.files.isNotEmpty()) append("Direct files (pehli wali recommended):\n")
            f.files.forEach { append("- ").append(it.name).append(if (it.size > 0) " (${mb(it.size)})" else "").append(": ").append(it.url).append('\n') }
            append(if (allowDownload && f.files.isNotEmpty()) "User ne download bola hai: pehli file par download_file(url) chalao."
            else "Jawab me download page aur seedhi file ke link markdown me likho. Koi sawal mat poochho.")
        }
    }

    private class Pg(val url: String, val title: String, val pages: List<String>, val data: PageData?)

    private val cache = HashMap<String, Pg>()

    private val FILLER = "ka ki ke ko do de na dedo karo kar link page download dwonlod mujhe please se wala batao bhejo".split(' ').toSet()

    private val APPISH = Regex("\\b(apk|app|android)\\b", RegexOption.IGNORE_CASE)

    // ---------------------------------------------------------------- helpers

    private fun JSONObject.str(k: String): String {
        val v = opt(k)
        return if (v == null || v == JSONObject.NULL) "" else v.toString().trim()
    }

    private fun JSONObject.int(k: String, def: Int): Int {
        val v = opt(k)
        return (v as? Number)?.toInt() ?: str(k).toDoubleOrNull()?.toInt() ?: def
    }

    private inline fun <T> step(kind: String, label: String, url: String = "", block: () -> T): T {
        val i = evidence.begin(kind, label, url)
        onChange()
        try {
            val r = block()
            evidence.end(i)
            onChange()
            return r
        } catch (t: Throwable) {
            evidence.end(i, failed = true)
            onChange()
            throw t
        }
    }

    private fun tavily(): Tavily {
        if (key.isBlank()) throw ToolError("Tavily key set nahi hai. Settings me key daalni hogi.")
        return Tavily(key, http)
    }

    private fun hostOf(url: String): String = Urls.clean(url)?.let { Urls.host(it) } ?: url.take(40)

    private fun mb(b: Long): String = when {
        b < 0 -> ""
        b >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", b / 1048576.0)
        else -> String.format(Locale.US, "%.0f KB", b / 1024.0)
    }

    // ---------------------------------------------------------------- page loading

    private fun load(rawUrl: String): Pg {
        val url = Urls.clean(rawUrl) ?: throw ToolError("URL samajh nahi aaya. Poora link do, jaise https://example.com/page")
        cache[Urls.key(url)]?.let { return it }
        http.guard(url) // private/LAN address -> stop here, never forward it to a third party

        var data: PageData? = null
        var text = ""
        var title = ""
        var err: ToolError? = null
        try {
            val r = http.get(url)
            val mime = r.mime
            when {
                r.ok && (mime == "text/html" || mime == "application/xhtml+xml" || mime.isEmpty()) -> {
                    data = Readable.parseBytes(r.bytes, r.charsetName, r.url)
                    text = data.text
                    title = data.title
                }
                r.ok && mime.startsWith("text/") -> {
                    text = r.text()
                    title = Urls.fileName(r.url).ifEmpty { Urls.host(r.url) }
                }
                r.ok && mime == "application/pdf" -> { /* handled by Tavily extract below */ }
                r.ok -> throw ToolError("Ye ${mime.ifEmpty { "unknown" }} file hai, padhne layak page nahi. Download chahiye to find_downloads use karo.")
                // A page that is really gone must not be "rescued" by the Tavily fallback (round-5: a 404 was read as the home page).
                r.code == 404 || r.code == 410 -> throw ToolError("Ye page maujood nahi hai (HTTP ${r.code}). Link galat hai ya page hata diya gaya hai.")
                else -> err = ToolError("Site ne HTTP ${r.code} diya.")
            }
        } catch (e: ToolError) {
            if (e.message?.startsWith("Ye ") == true) throw e
            err = e
        }
        if ((text.length < 300 || err != null) && key.isNotBlank()) {
            try {
                val md = tavily().extract(url, advanced = text.isEmpty())
                if (md.length > text.length) {
                    text = md
                    if (title.isBlank()) title = Urls.host(url)
                }
            } catch (e: ToolError) {
                if (err == null && text.isBlank()) err = e
            }
        }
        if (text.isBlank()) throw err ?: ToolError("Is page me padhne layak text nahi mila (shayad JS ya login wala page).")
        val pg = Pg(url, title.ifBlank { Urls.host(url) }, Readable.paginate(text), data)
        cache[Urls.key(url)] = pg
        return pg
    }

    // ---------------------------------------------------------------- tools

    private fun webSearch(a: JSONObject): String {
        val q = Query.normalize(a.str("query"))
        if (q.isBlank()) throw ToolError("Search ke liye query chahiye.")
        val site = a.str("site").lowercase().removePrefix("https://").removePrefix("www.").substringBefore('/')
        if (site.contains("play.google")) return playSearch(JSONObject().put("query", q))
        if (site.contains('.')) return siteSearch(q, site)
        liveData(q)?.let { return it }
        val plan = Fresh.plan(q)
        val live = plan.maxAgeHours != null
        val topic = if (!live && a.str("topic").equals("news", true)) "news" else plan.topic
        val range = if (live) null else a.str("time_range").lowercase().takeIf { it in setOf("day", "week", "month", "year") } ?: plan.range
        val today = java.time.LocalDate.now()
        val domains = if (live) Fresh.domainsFor(q) else emptyList()
        var r = step("search", "Searching: ${q.take(60)}") {
            if (domains.isNotEmpty()) {
                val dated = q + " " + today.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH))
                val only = try { tavily().search(dated, topic, null, maxResults = 5, answer = true, maxAgeHours = plan.maxAgeHours, domains = domains) } catch (_: ToolError) { null }
                if (only != null && only.hits.isNotEmpty()) return@step only
            }
            try {
                tavily().search(q, topic, range, maxResults = 5, answer = true, maxAgeHours = plan.maxAgeHours)
            } catch (e: ToolError) {
                if (!live) throw e
                tavily().search(q, topic, null, maxResults = 5, answer = true)
            }
        }
        if (r.hits.size < 3 && (range != null || topic == "news")) {
            // A strict date filter left too little (round-4 bug R4-5: "top news" from one page): widen it and add.
            val more = try { tavily().search(q, topic, if (range == "day") "week" else null, maxResults = 5, answer = true) } catch (_: ToolError) { null }
            if (more != null) r = r.copy(answer = r.answer.ifBlank { more.answer }, hits = (r.hits + more.hits).distinctBy { Urls.key(it.url) }.take(5))
        }
        val stale = (live || plan.range == "day") && Fresh.allStale(r.hits, today)
        var hits = r.hits.distinctBy { Fresh.canonical(it.url) }
        if (live) hits.filter { !Fresh.isVideo(it.url) }.takeIf { it.isNotEmpty() }?.let { hits = it }
        r = r.copy(hits = Fresh.prefer(Fresh.clean(hits, plan, today), q))
        if (r.hits.isEmpty()) return "Koi result nahi mila. Query badal kar try karo."
        val fresh = range != null || live
        return buildString {
            append("Search results for \"").append(q).append("\":\n")
            if (r.answer.isNotBlank()) append("Quick summary (unverified, check with sources): ").append(r.answer.take(400)).append("\n")
            for (h in r.hits) {
                val n = evidence.cite(h.url, h.title, h.snippet)
                append('\n').append('[').append(n).append("] ").append(h.title.take(100)).append(" - ").append(Urls.host(h.url))
                if (h.date.isNotBlank()) append(" (").append(h.date.take(10)).append(')')
                append('\n').append("URL: ").append(h.url)
                append('\n').append(h.snippet.replace(Regex("\\s+"), " ").take(300))
            }
            pageValue(r.hits, q)?.let { append(it) }
            if (fresh && r.hits.any { it.date.isBlank() }) {
                append("\n\nNote: jin results par date nahi hai unki taazgi confirm nahi. Price/news batate waqt source ka naam aur date likho; date na ho to saaf bolo ki date confirm nahi.")
            }
            if (stale) append("\n\nDhyan do: in sab results par purani date hai. User ko saaf batao ki aaj ka taaza data nahi mila; purani value ko aaj ki mat bolo.")
            if (live) append("\n\nYe badalne wali value hai: sabse bharosemand EK source ki value do, uska naam likho, alag sources ke number mat milao. Number aur tareekh sirf wahi likho jo upar ke text me saaf likhe hain.")
            append("\n\nLink likhna ho to upar ka URL bilkul waisa hi copy karo, khud koi URL mat banao.")
            append("\n\nJawab me sirf upar di gayi [n] numbering se cite karo, aur [n] wahi lagao jis source se wo baat li hai. Poori detail ke liye read_page(url) use karo.")
        }.also { onChange() }
    }

    /** Search inside one website only. */
    private fun siteSearch(q: String, domain: String): String {
        val r = step("search", "Searching $domain: ${q.take(50)}") {
            tavily().search(q, maxResults = 6, answer = false, domains = listOf(domain))
        }
        if (r.hits.isEmpty()) return "$domain par \"$q\" ka koi result nahi mila."
        return buildString {
            append(domain).append(" par results:\n")
            for (h in r.hits) {
                val n = evidence.cite(h.url, h.title, h.snippet)
                append("\n[").append(n).append("] ").append(h.title.take(100)).append("\nURL: ").append(h.url)
                append('\n').append(h.snippet.replace(Regex("\\s+"), " ").take(250))
            }
        }.also { onChange() }
    }

    private fun playSearch(a: JSONObject): String {
        val q = a.str("query")
        val apps = step("search", "Play Store: ${q.take(50)}") { PlayStore.search(q, http) }
        if (apps.isEmpty()) return "Play Store par \"$q\" ka koi app nahi mila. Search page: ${PlayStore.searchUrl(q)}"
        apps.forEach { a1 -> evidence.cite(a1.url, a1.name, a1.dev) }
        onChange()
        return "Play Store par \"$q\" ke apps:\n" + apps.joinToString("\n") { PlayStore.line(it) }
    }

    /** The app's own reply for "play store par X" / "youtube par X": no model needed. Never throws. */
    fun siteReply(ask: Commands.Ask): String {
        val page = "[${ask.site.label} par \"${ask.query}\" kholo](${ask.site.searchUrl(ask.query)})"
        return try {
            when {
                ask.site.key == "play" -> playSearch(JSONObject().put("query", ask.query)) + "\n\n" + page
                key.isBlank() || ask.site.key == "google" -> "Ye raha search page:\n\n$page"
                else -> siteSearch(ask.query, ask.site.domain.removePrefix("www.").removePrefix("m.").removePrefix("en.m.")) + "\n\n" + page
            }
        } catch (e: Exception) {
            "Search nahi ho paya: ${e.message ?: e.javaClass.simpleName}\n\n$page"
        }
    }

    /** Weather, crypto and currency come from live data APIs; anything they cannot answer goes to the normal search. */
    private fun liveData(q: String): String? {
        val ask = Live.detect(q) ?: return null
        val i = evidence.begin("search", "Live data: ${q.take(60)}")
        onChange()
        val d = Live.fetch(ask, http)
        evidence.end(i, failed = d == null)
        onChange()
        if (d == null) return null
        val n = evidence.cite(d.url, d.title, d.text.replace('\n', ' '))
        onChange()
        return "[$n] ${d.text}\n\nYe abhi ka asli data hai. Isi ke numbers bilkul waise hi likho, source ka naam do, aur [$n] lagao. " +
            "Koi aur search ya read_page ki zarurat nahi."
    }

    /** For rates and scores the app opens the best page itself instead of hoping the model calls read_page. */
    private fun pageValue(hits: List<Tavily.Hit>, q: String): String? {
        if (Fresh.valueKeys(q).isEmpty()) return null
        for (h in hits.take(2)) {
            val pg = try { step("read", "Reading ${hostOf(h.url)}", h.url) { load(h.url) } } catch (_: Exception) { continue }
            val x = Fresh.excerpt(pg.pages.joinToString("\n"), q)
            if (x.isEmpty()) continue
            val n = evidence.cite(h.url, h.title, h.snippet)
            return "\n\nSource [$n] ke page se seedhi lines:\n$x"
        }
        return null
    }

    private fun readPage(a: JSONObject): String {
        val raw = a.str("url")
        val pg = step("read", "Reading ${hostOf(raw)}", raw) { load(raw) }
        val n = evidence.cite(pg.url, pg.title)
        onChange()
        val p = a.int("page", 1).coerceIn(1, pg.pages.size)
        return buildString {
            append("Content of source [").append(n).append("] from ").append(Urls.host(pg.url))
            if (pg.pages.size > 1) append(" (part ").append(p).append("/").append(pg.pages.size).append(")")
            append(" (do not repeat this line in the answer; state only facts written below, copy numbers and ranks exactly, ")
            append("add nothing from memory and do not repeat a point):\n\n")
            append(pg.pages[p - 1])
            if (p < pg.pages.size) append("\n\n(Aur padhna ho to read_page(url, page=${p + 1}) ya find_in_page(url, text) use karo.)")
        }
    }

    private fun findInPage(a: JSONObject): String {
        val raw = a.str("url")
        val needle = a.str("text")
        if (needle.isBlank()) throw ToolError("Kya dhundna hai? text do.")
        val pg = step("find", "Searching page for \"${needle.take(40)}\"", raw) { load(raw) }
        val n = evidence.cite(pg.url, pg.title)
        onChange()
        val hits = Readable.find(pg.pages, needle)
        if (hits.isEmpty()) return "[$n] \"$needle\" is page par nahi mila (${pg.pages.size} pages check kiye)."
        return buildString {
            append('[').append(n).append("] \"").append(needle).append("\" ").append(hits.size).append(" jagah mila:\n")
            hits.forEach { append("- page ").append(it.page).append(": ").append(it.snippet).append('\n') }
            append("Poora page padhne ke liye read_page(url, page=N).")
        }
    }

    private fun pageLinks(a: JSONObject): String {
        val raw = a.str("url")
        val filter = a.str("filter").lowercase()
        val pg = step("links", "Links on ${hostOf(raw)}", raw) { load(raw) }
        val d = pg.data ?: return "Is page ke links nahi mil sake (page sirf text me extract hua)."
        val useful = d.links.filter { !Readable.isBoilerplate(it) }.distinctBy { Urls.key(it.url) }.ifEmpty { d.links }
        val sel = useful.filter { filter.isEmpty() || it.text.lowercase().contains(filter) || it.url.lowercase().contains(filter) }.take(15)
        return buildString {
            if (sel.isEmpty()) append("Koi matching link nahi mila.") else {
                append("Links on ").append(Urls.host(pg.url)).append(":\n")
                sel.forEachIndexed { i, l -> append(i + 1).append(". ").append(l.text.take(70)).append(" - ").append(l.url).append('\n') }
            }
            d.next?.let { append("\nNext page: ").append(it) }
        }
    }

    private fun searchImages(a: JSONObject): String {
        val q = a.str("query")
        if (q.isBlank()) throw ToolError("Image search ke liye query chahiye.")
        val r = step("images", "Images: ${q.take(50)}") { tavily().search(q, maxResults = 3, images = true, answer = false) }
        val added = evidence.addImages(r.images.filterNot { ImageRules.isSvg(it.url) }.map { WebImage(it.url, it.desc) })
        onChange()
        if (r.images.isEmpty()) return "Koi image nahi mili."
        return buildString {
            append(added).append(" images user ko chat me dikha di gayi hain. URL mat likho; bas 1-2 line me batao ki kya dikh raha hai.\n")
            r.images.take(4).forEachIndexed { i, im -> if (im.desc.isNotBlank()) append("Image ").append(i + 1).append(": ").append(im.desc.take(120)).append('\n') }
        }
    }

    /** Pictures for each of [items] (name to page), for "image ke saath batao" without asking the model. */
    fun imagesFor(items: List<Pair<String, String>>): String {
        var error = ""
        val found = items.map { (name, _) ->
            name to try {
                step("images", "Images: ${name.take(50)}") { tavily().search(name, maxResults = 3, images = true, answer = false) }
                    .images.filterNot { ImageRules.isSvg(it.url) }.take(4).map { WebImage(it.url, name) }
            } catch (e: ToolError) {
                error = e.message.orEmpty()
                emptyList<WebImage>()
            }
        }
        evidence.addImages(ImageRules.interleave(found.map { it.second }))
        onChange()
        val got = found.filter { it.second.isNotEmpty() }.map { it.first }
        return if (got.isEmpty()) "Images nahi mil payi. $error".trim() else "Ye rahi images:\n" + got.joinToString("\n") { "- $it" }
    }

    private fun looksLikeUrl(t: String): Boolean = t.contains("://") || t.startsWith("www.", ignoreCase = true)

    private fun findDownloads(a: JSONObject): String {
        val asked = a.str("query").ifBlank { a.str("url") }
        if (asked.isBlank()) throw ToolError("Kya download dhundna hai? query ya page URL do.")
        // "gguf page" alone means nothing: take the subject from the earlier question.
        val t = if (looksLikeUrl(asked)) Hub.direct(asked) else Hub.topic(asked, earlier)
        // The user gave a direct file link: no search needed. If they also said "download", just save it.
        val direct = if (looksLikeUrl(t)) Urls.clean(t)?.takeIf { Readable.fileExt(it) != null || Readable.isImageUrl(it) } else null
        if (direct != null && allowDownload) return downloadFile(JSONObject().put("url", direct))

        if (direct == null && !looksLikeUrl(t)) {
            // Models and open-source apps: ask the site itself instead of guessing from search snippets.
            val hub = step("files", "Official download page dhoondh raha hoon: ${t.take(45)}") {
                Hub.want(t)?.let { Hub.model(it, http) } ?: if (Hub.want(t) == null) Hub.app(t, http) else null
            }
            if (hub != null) return report(hub)
        }

        val found = ArrayList<Pair<String, String>>() // url to label
        step("files", "Finding downloads: ${t.take(50)}") {
            if (direct != null) {
                found.add(direct to Urls.fileName(direct))
            } else if (looksLikeUrl(t)) {
                val url = Urls.clean(t) ?: throw ToolError("URL samajh nahi aaya.")
                load(url).data?.files?.take(8)?.forEach { found.add(it.url to it.text) }
            } else {
                val r = try {
                    tavily().search(t.split(Regex("\\s+")).filter { it.lowercase() !in FILLER }.joinToString(" ") + " official download page", maxResults = 6, answer = false)
                } catch (e: ToolError) {
                    if (!APPISH.containsMatchIn(t)) throw e
                    Tavily.SearchResult("", emptyList(), emptyList())
                }
                // The maker's own page is the download page even when it holds no plain file link.
                val tokens = Pick.tokens(t)
                r.hits.filter { Pick.isTrustedApp(DownloadItem("", it.url, ""), tokens) }.take(3).forEach { pages[it.url] = it.title.take(70) }
                r.hits.filter { Readable.fileExt(it.url) != null }.forEach { found.add(it.url to it.title) }
                for (h in r.hits.filter { Readable.fileExt(it.url) == null }.take(3)) {
                    if (found.size >= 8) break
                    try {
                        load(h.url).data?.files?.take(3)?.forEach { f -> found.add(f.url to f.text) }
                    } catch (_: ToolError) {
                    }
                }
            }
        }
        val uniq = found.distinctBy { Urls.key(it.first) }.take(10)
        val probed = probeAll(uniq)
        // A direct link is what the user asked for, so it is never filtered by name; searched results are.
        var items = (if (direct != null) probed else Pick.filter(probed, t)).take(7)
        // No trustworthy APK from the web: F-Droid publishes official builds of open-source apps (round-6 R6-3).
        if (direct == null && !looksLikeUrl(t) && APPISH.containsMatchIn(t) && items.none { it.ext == "apk" }) {
            val abi = android.os.Build.SUPPORTED_ABIS?.firstOrNull() ?: "arm64-v8a"
            FDroid.find(t, abi, http)?.let { items = listOf(it) + items }
        }
        evidence.addDownloads(items)
        items.forEach { files[it.url] = it.name }
        if (direct == null && !looksLikeUrl(t) && APPISH.containsMatchIn(t)) {
            val name = Pick.tokens(t).joinToString(" ")
            if (name.isNotBlank()) pages["https://play.google.com/store/search?q=" + java.net.URLEncoder.encode(name, "UTF-8") + "&c=apps"] = "Play Store par $name"
        }
        pages.forEach { (url, label) -> evidence.cite(url, label, "") }
        onChange()
        if (items.isEmpty()) {
            if (pages.isEmpty()) return "\"${t.take(60)}\" ka koi bharosemand download page nahi mila. User ko saaf batao; third-party store mat batao."
            return "Seedhi file nahi mili, par download page ye hain:\n" + pages.entries.joinToString("\n") { "- ${it.value}: ${it.key}" } +
                "\nJawab me ye link markdown me likho."
        }
        return buildString {
            if (pages.isNotEmpty()) append("Download page:\n").append(pages.entries.joinToString("\n") { "- ${it.value}: ${it.key}" }).append('\n')
            append(items.size).append(" download link mile (cards user ko dikh rahe hain):\n")
            items.forEachIndexed { i, d ->
                append(i + 1).append(". ").append(d.name).append(" (").append(d.ext.ifBlank { "file" })
                if (d.size > 0) append(", ").append(mb(d.size))
                append(") - ").append(d.url).append('\n')
            }
            if (allowDownload) {
                append("User ne download bola hai: sabse sahi link ke saath download_file(url) chalao.")
            } else {
                append("Abhi download mat karo. Jawab me upar ke links (naam + URL) text me bhi likh do, taaki user copy kar sake.")
            }
        }
    }

    /** Checks each candidate with a HEAD request in parallel; drops dead links and HTML pages. */
    private fun probeAll(cands: List<Pair<String, String>>): List<DownloadItem> {
        if (cands.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(4)
        try {
            val futures = cands.map { (url, label) ->
                pool.submit(Callable<DownloadItem?> {
                    val r = http.probe(url)
                    val blocked = r != null && r.code in setOf(401, 403, 405, 406, 429)
                    // Blocked (not missing) probes of a link that ends in a file extension are still shown, just without a size.
                    val keepUnknown = blocked && Readable.fileExt(url) != null
                    if (r != null && !keepUnknown && (r.code >= 400 || r.mime == "text/html")) return@Callable null
                    val good = if (keepUnknown) null else r
                    val name = Downloader.nameFor(good?.disposition, good?.url ?: url, good?.mime ?: "").ifBlank { label }
                    val ext = Readable.fileExt(url) ?: name.substringAfterLast('.', "").lowercase().take(6)
                    DownloadItem(name, if (Readable.fileExt(url) != null) url else good?.url ?: url, ext, good?.length ?: -1, Urls.host(url))
                })
            }
            return futures.mapNotNull { f ->
                try { f.get(10, TimeUnit.SECONDS) } catch (_: Exception) { null }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    /** Saves a direct file link right now (used by the app itself before the model answers). Never throws. */
    fun downloadNow(url: String): String = try {
        downloadFile(JSONObject().put("url", url))
    } catch (e: ToolError) {
        "Error: ${e.message}"
    } catch (e: Exception) {
        "Error: ${e.message ?: e.javaClass.simpleName}"
    }

    private fun savedReply(url: String): String {
        val item = step("download", "Downloading ${Urls.fileName(url).ifBlank { Urls.host(url) }.take(40)}", url) {
            Downloader.save(ctx ?: throw ToolError("Download abhi available nahi hai."), url, http)
        }
        evidence.putDownload(item)
        onChange()
        val install = (if (item.ext.equals("apk", true)) "\nInstall karne ke liye file par tap karo." else "") +
            (if (item.ext.equals("gguf", true)) "\nDhyan: ye .gguf file hai, ye app sirf .litertlm models chalata hai." else "")
        if (item.saved.startsWith(Downloader.RUNNING)) return "${item.saved}\nSize: ${mb(item.size)}. Badi file hai, progress notification me dekho.$install"
        return "✅ Download ho gayi: ${item.name} (${mb(item.size)})\nJagah: ${item.saved}$install"
    }

    /** A plain "download this link" is done and reported by the app itself, without the model. Never throws. */
    fun downloadReply(url: String): String = try {
        savedReply(url)
    } catch (e: Exception) {
        "Download nahi ho paya: ${e.message ?: e.javaClass.simpleName}"
    }

    /**
     * "Download it" when no card was shown: find the file again. It is saved only when there is exactly one candidate;
     * with several the user picks a card. Never throws.
     */
    fun lookUpReply(topic: String): String = try {
        findDownloads(JSONObject().put("query", topic))
        val found = Evidence.parse(evidence.toJson()).downloads
        when {
            found.isEmpty() && pages.isNotEmpty() -> "Seedhi file nahi mili, isliye kuch download nahi kiya.\n\n" + linkBlock()
            found.isEmpty() -> "\"$topic\" ki koi bharosemand seedhi file link nahi mili, isliye kuch download nahi kiya. " +
                "Official website, F-Droid ya Play Store se lo." +
                (FDroid.known(Pick.tokens(topic))?.let { "\n${it.first} ka official F-Droid page: ${it.second}" } ?: "")
            found.size == 1 && found[0].saved.isBlank() -> savedReply(found[0].url)
            found.size == 1 -> "✅ Download ho gayi: ${found[0].name}\nJagah: ${found[0].saved}"
            // Versions of one model: the first one is the recommended file.
            Hub.want(topic) != null -> savedReply(found[0].url) + "\n\n" + linkBlock()
            else -> "${found.size} files mili hain (neeche cards). Jo chahiye uske card par Download dabao."
        }
    } catch (e: Exception) {
        "Download nahi ho paya: ${e.message ?: e.javaClass.simpleName}"
    }

    private fun downloadFile(a: JSONObject): String {
        if (!allowDownload) {
            return "Error: Is message me user ne download karne ko nahi kaha, isliye file save nahi ki. " +
                "Cards/link dikhao aur poochho ki download karna hai ya nahi."
        }
        val c = ctx ?: throw ToolError("Download abhi available nahi hai.")
        val raw = a.str("url")
        val url = Urls.clean(raw)?.let { Hub.direct(it) } ?: throw ToolError("Download link sahi nahi hai.")
        val item = step("download", "Downloading ${Urls.fileName(url).ifBlank { Urls.host(url) }.take(40)}", url) {
            Downloader.save(c, url, http)
        }
        evidence.putDownload(item)
        onChange()
        if (item.saved.startsWith(Downloader.RUNNING)) return "Badi file hai, download shuru ho gaya (abhi poora nahi hua): ${item.name}. ${item.saved}. Progress notification me hai."
        return "File save ho gayi: ${item.name} (${mb(item.size)}). Location: ${item.saved}. User ko bata do." + (if (item.ext.equals("gguf", true)) " Dhyan: ye .gguf file hai, ye app sirf .litertlm models chalata hai, ye ise nahi chala payega." else "")
    }

    private fun calculate(a: JSONObject): String {
        val e = a.str("expression")
        val v = step("calc", "Calculating: ${e.take(50)}") { Calc.eval(e) }
        return "$e = $v"
    }

    private fun datetime(@Suppress("UNUSED_PARAMETER") a: JSONObject): String {
        val now = ZonedDateTime.now()
        val nice = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, hh:mm a", Locale.ENGLISH))
        return "$nice (${now.zone}). ISO: ${now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}"
    }

    // ---------------------------------------------------------------- tool registry

    private inner class Fn(
        val name: String,
        desc: String,
        props: List<Triple<String, String, String>>,
        required: List<String>,
        val run: (JSONObject) -> String
    ) : OpenApiTool {
        private val json: String = JSONObject().apply {
            put("name", name)
            put("description", desc)
            put("parameters", JSONObject().apply {
                put("type", "object")
                put("properties", JSONObject().apply {
                    props.forEach { (n, t, d) -> put(n, JSONObject().put("type", t).put("description", d)) }
                })
                put("required", JSONArray(required))
            })
        }.toString()

        override fun getToolDescriptionJsonString(): String = json

        override fun execute(paramsJsonString: String): String {
            val args = try { JSONObject(paramsJsonString) } catch (_: Exception) { JSONObject() }
            return try {
                run(args).also { out -> if (!out.startsWith("Error:")) synchronized(seen) { seen.addAll(Links.find(out)) } }
            } catch (e: ToolError) {
                "Error: ${e.message}"
            } catch (e: Exception) {
                "Error: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }

    private fun urlParam(desc: String = "Full page URL starting with https://") = Triple("url", "string", desc)

    private val fns: List<Fn> by lazy {
        listOf(
            Fn("web_search", "Search the web for current facts, news, prices or anything you are unsure about. Returns numbered sources [n].",
                listOf(
                    Triple("query", "string", "Short search query"),
                    Triple("topic", "string", "Optional: 'news' for news, otherwise leave empty"),
                    Triple("time_range", "string", "Optional: day, week, month or year"),
                    Triple("site", "string", "Optional: only this website, for example github.com")
                ), listOf("query"), this::webSearch),
            Fn("play_store_search", "Search Android apps on the Google Play Store. Returns app names, developers, ratings and links.",
                listOf(Triple("query", "string", "App name or kind of app")), listOf("query"), this::playSearch),
            Fn("read_page", "Open a web page and read it. Long pages are split into numbered pages; use page=2,3 to scroll.",
                listOf(urlParam(), Triple("page", "integer", "Page number to read, starting at 1")), listOf("url"), this::readPage),
            Fn("find_in_page", "Find a word or phrase inside a web page and get the matching snippets.",
                listOf(urlParam(), Triple("text", "string", "Word or phrase to find")), listOf("url", "text"), this::findInPage),
            Fn("page_links", "List links on a web page (next page, related pages). Optionally filter by a word.",
                listOf(urlParam(), Triple("filter", "string", "Optional word the link text or address must contain")), listOf("url"), this::pageLinks),
            Fn("search_images", "Find pictures for the user. They are shown in the chat automatically.",
                listOf(Triple("query", "string", "What the pictures should show")), listOf("query"), this::searchImages),
            Fn("find_downloads", "Get the official download page and direct file links of an AI model (GGUF / LLM), an app (apk) or any file. Use for every request for a link or download page. Does NOT download.",
                listOf(Triple("query", "string", "Full name with version and size, for example qwen 0.5b gguf, or a page URL")), listOf("query"), this::findDownloads),
            Fn("download_file", "Download a file to the phone. Use ONLY when the user clearly asked you to download it.",
                listOf(urlParam("Direct file URL")), listOf("url"), this::downloadFile),
            Fn("calculate", "Calculate a maths expression exactly. Always use this for arithmetic. Supports + - * / ^ ( ) % sqrt.",
                listOf(Triple("expression", "string", "For example (12.5*4)+sqrt(81)")), listOf("expression"), this::calculate),
            Fn("get_datetime", "Get today's date, time and time zone of the phone.", emptyList(), emptyList(), this::datetime)
        )
    }

    private val seen = LinkedHashSet<String>()

    /** URLs that appeared in successful tool results while answering this message. */
    fun knownUrls(): List<String> = synchronized(seen) { seen.toList() }

    fun providers(): List<ToolProvider> = fns.map { tool(it) }

    /** Runs a tool by name without the model (used by tests and by the Test button). */
    fun runForTest(name: String, args: JSONObject): String = fns.first { it.name == name }.execute(args.toString())
}
