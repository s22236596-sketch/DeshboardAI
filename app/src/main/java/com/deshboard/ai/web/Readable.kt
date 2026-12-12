package com.deshboard.ai.web

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.io.ByteArrayInputStream
import java.net.URL

data class Link(val text: String, val url: String)

data class PageData(
    val url: String,
    val title: String,
    val text: String,
    val links: List<Link>,
    val files: List<Link>,
    val next: String?,
    val ogImage: String?
)

/** Turns HTML into compact, readable plain text (what a person would read), plus links / file links / next-page link. */
object Readable {
    private val FILE_EXT = setOf(
        "pdf", "zip", "rar", "7z", "tar", "gz", "tgz", "apk", "xapk", "apks", "aab", "exe", "msi", "dmg", "deb", "rpm", "iso", "jar",
        "mp3", "wav", "flac", "aac", "m4a", "ogg", "mp4", "mkv", "webm", "avi", "mov", "3gp",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "csv", "epub", "mobi", "azw3",
        "gguf", "litertlm", "tflite", "onnx", "safetensors", "task", "bin", "appimage", "xz", "bz2", "zst", "whl", "ttf", "otf", "srt"
    )

    private val BLOCK = setOf(
        "p", "div", "section", "article", "main", "ul", "ol", "table", "thead", "tbody", "tfoot", "tr", "blockquote",
        "figure", "figcaption", "dl", "dt", "dd", "details", "summary", "address", "fieldset", "header", "hgroup"
    )

    private val NEXT_RE = Regex("^((next( page)?|older( posts?)?|show more|load more|agla( page)?|aage|अगला)( .*)?|[›»>]+)$", RegexOption.IGNORE_CASE)

    private val IMAGE_EXT = setOf("png", "jpg", "jpeg", "webp", "gif")

    /** Picture links count only when the user gave the link himself (not for scanning pages: every page is full of images). */
    fun isImageUrl(url: String): Boolean {
        val path = try { URL(url).path } catch (_: Exception) { return false }
        return path.substringAfterLast('/').substringAfterLast('.', "").lowercase() in IMAGE_EXT
    }

    private val BOILER_URL = Regex(
        "(Special:|[?&]action=(edit|history|raw)|returnto=|donate\\.|Wikipedia:(About|General_disclaimer|Contact)|/Help:|/Portal:|/Talk:|mailto:|javascript:|/(login|signin|signup|register|createaccount|cart|privacy|terms|cookies?)(/|\\?|$))",
        RegexOption.IGNORE_CASE
    )
    private val BOILER_TEXT = Regex(
        "^(main page|random|nearby|log in|login|sign in|sign up|create account|donate|about|contact( us)?|privacy( policy)?|terms( of use| of service)?|disclaimers?|settings|menu|skip to .*|home|search|talk|edit|history|mobile view|desktop|cookie.*)$",
        RegexOption.IGNORE_CASE
    )

    /** Menu / account / legal links that every page has (round-5: \"links dikhao\" listed Main page, Random, Log in ...). */
    fun isBoilerplate(l: Link): Boolean = BOILER_TEXT.matches(l.text.trim()) || BOILER_URL.containsMatchIn(l.url)

    fun fileExt(url: String): String? {
        val path = try { URL(url).path } catch (_: Exception) { return null }
        val name = path.substringAfterLast('/').substringBefore(';')
        val ext = name.substringAfterLast('.', "").lowercase()
        return if (ext in FILE_EXT) ext else null
    }

    fun parseBytes(bytes: ByteArray, charset: String?, baseUrl: String): PageData =
        parse(Jsoup.parse(ByteArrayInputStream(bytes), charset, baseUrl), baseUrl)

    fun parseHtml(html: String, baseUrl: String): PageData = parse(Jsoup.parse(html, baseUrl), baseUrl)

    private fun label(a: Element, abs: String): String {
        var t = a.text().trim()
        if (t.isEmpty()) t = a.attr("aria-label").trim()
        if (t.isEmpty()) t = a.attr("title").trim()
        if (t.isEmpty()) t = a.selectFirst("img[alt]")?.attr("alt")?.trim().orEmpty()
        if (t.isEmpty()) t = Urls.fileName(abs).ifEmpty { Urls.host(abs) }
        return t.replace(Regex("\\s+"), " ").take(90)
    }

    private fun parse(doc: Document, baseUrl: String): PageData {
        val title = doc.title().trim().ifEmpty { doc.selectFirst("h1")?.text()?.trim().orEmpty() }.replace(Regex("\\s+"), " ")
        val og = doc.selectFirst("meta[property=og:image]")?.absUrl("content")?.takeIf { it.startsWith("http") }

        // Links are collected before navigation/footers are stripped out of the text.
        val links = LinkedHashMap<String, Link>()
        val files = LinkedHashMap<String, Link>()
        var next: String? = doc.selectFirst("link[rel=next]")?.absUrl("href")?.takeIf { it.startsWith("http") }
        for (a in doc.select("a[href]")) {
            val abs = a.absUrl("href")
            if (!abs.startsWith("http", ignoreCase = true)) continue
            val noFrag = abs.substringBefore('#')
            if (noFrag.isEmpty()) continue
            val lab = label(a, abs)
            if (fileExt(abs) != null || a.hasAttr("download")) files.putIfAbsent(abs, Link(lab, abs))
            if (!links.containsKey(noFrag)) links[noFrag] = Link(lab, noFrag)
            if (next == null && (a.attr("rel").contains("next", ignoreCase = true) || NEXT_RE.matches(lab.trim()))) next = abs
        }

        doc.select(
            "script,style,noscript,svg,iframe,canvas,template,nav,footer,aside,form,button,select,input,textarea," +
                "[hidden],[aria-hidden=true],[role=navigation],[role=search],[role=banner]"
        ).forEach { if (it.tagName() != "body" && it.tagName() != "html") it.remove() }

        val body = doc.body() ?: doc
        val bodyLen = body.text().length
        val candidates = listOfNotNull(
            doc.select("article").maxByOrNull { it.text().length },
            doc.selectFirst("main"),
            doc.selectFirst("[role=main]")
        )
        val root = candidates.firstOrNull { it.text().length >= maxOf(200, (bodyLen * 0.3).toInt()) } ?: body

        val sb = StringBuilder()
        render(root, sb)
        val text = tidy(sb.toString())
        return PageData(baseUrl, title, text, links.values.toList(), files.values.toList(), next, og)
    }

    private fun nl(sb: StringBuilder, count: Int) {
        if (sb.isEmpty()) return
        while (sb.isNotEmpty() && (sb.last() == ' ' || sb.last() == '\t')) sb.setLength(sb.length - 1)
        var have = 0
        var i = sb.length - 1
        while (i >= 0 && sb[i] == '\n') { have++; i-- }
        repeat(count - have) { sb.append('\n') }
    }

    private fun render(n: Node, sb: StringBuilder) {
        when (n) {
            is TextNode -> {
                val t = n.text()
                if (t.isNotEmpty()) {
                    if (t.isBlank()) {
                        if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n') sb.append(' ')
                    } else {
                        if (sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '\n' && t.first().isWhitespace()) sb.append(' ')
                        sb.append(t.trim())
                        if (t.last().isWhitespace()) sb.append(' ')
                    }
                }
            }
            is Element -> {
                val tag = n.tagName().lowercase()
                when {
                    tag == "br" -> sb.append('\n')
                    tag == "hr" -> nl(sb, 2)
                    tag == "img" -> {}
                    tag == "pre" -> {
                        nl(sb, 2)
                        sb.append("```\n").append(n.wholeText().trim('\n')).append("\n```")
                        nl(sb, 2)
                    }
                    tag.length == 2 && tag[0] == 'h' && tag[1] in '1'..'6' -> {
                        nl(sb, 2)
                        sb.append("#".repeat(minOf(tag[1] - '0', 4))).append(' ')
                        n.childNodes().forEach { render(it, sb) }
                        nl(sb, 2)
                    }
                    tag == "li" -> {
                        nl(sb, 1)
                        sb.append("- ")
                        n.childNodes().forEach { render(it, sb) }
                        nl(sb, 1)
                    }
                    tag == "td" || tag == "th" -> {
                        n.childNodes().forEach { render(it, sb) }
                        sb.append(" | ")
                    }
                    tag == "p" || tag == "blockquote" || tag == "ul" || tag == "ol" || tag == "table" -> {
                        nl(sb, 2)
                        n.childNodes().forEach { render(it, sb) }
                        nl(sb, 2)
                    }
                    tag in BLOCK -> {
                        nl(sb, 1)
                        n.childNodes().forEach { render(it, sb) }
                        nl(sb, 1)
                    }
                    else -> n.childNodes().forEach { render(it, sb) }
                }
            }
            else -> {}
        }
    }

    private fun tidy(raw: String): String {
        val lines = raw.replace('\u00a0', ' ').replace("\r", "").split('\n').map { line ->
            var l = line.replace(Regex("[ \t]+"), " ").trim()
            if (l.contains(" | ")) l = l.trimEnd().removeSuffix("|").trimEnd()
            else if (l == "|") l = ""
            l
        }
        return lines.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** Splits text into "pages" (what the AI scrolls through), breaking at paragraph / sentence boundaries. */
    fun paginate(text: String, size: Int = 2800): List<String> {
        if (text.length <= size) return listOf(text)
        val out = ArrayList<String>()
        var i = 0
        while (i < text.length) {
            if (text.length - i <= size) {
                out.add(text.substring(i).trim())
                break
            }
            val window = text.substring(i, i + size)
            val minCut = size / 2
            var cut = window.lastIndexOf("\n\n")
            if (cut < minCut) cut = window.lastIndexOf('\n')
            if (cut < minCut) cut = window.lastIndexOf(". ").let { if (it >= 0) it + 1 else it }
            if (cut < minCut) cut = window.lastIndexOf(' ')
            if (cut < minCut) cut = size
            val piece = text.substring(i, i + cut).trim()
            if (piece.isNotEmpty()) out.add(piece)
            i += cut
            while (i < text.length && text[i].isWhitespace()) i++
        }
        return out.ifEmpty { listOf("") }
    }

    data class Match(val page: Int, val snippet: String)

    /** Case-insensitive search across the pages; returns up to [max] snippets with the page they are on. */
    fun find(pages: List<String>, needle: String, max: Int = 6): List<Match> {
        val n = needle.trim()
        if (n.isEmpty()) return emptyList()
        val out = ArrayList<Match>()
        for ((idx, p) in pages.withIndex()) {
            var from = 0
            while (out.size < max) {
                val at = p.indexOf(n, from, ignoreCase = true)
                if (at < 0) break
                val s = maxOf(0, at - 110)
                val e = minOf(p.length, at + n.length + 160)
                out.add(Match(idx + 1, (if (s > 0) "…" else "") + p.substring(s, e).replace('\n', ' ').trim() + (if (e < p.length) "…" else "")))
                from = at + n.length + 160
            }
            if (out.size >= max) break
        }
        return out
    }
}
