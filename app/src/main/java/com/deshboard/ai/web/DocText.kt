package com.deshboard.ai.web

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Readable text out of attached files (plain text, zip, docx, xlsx, pptx). Every read is bounded (zip bombs). */
object DocText {
    val TEXT_EXT = setOf(
        "txt", "md", "csv", "tsv", "json", "log", "kt", "kts", "py", "java", "js", "ts", "jsx", "tsx", "html", "htm", "css",
        "xml", "yml", "yaml", "sh", "c", "h", "cpp", "hpp", "cs", "go", "rs", "rb", "php", "sql", "toml", "ini", "cfg",
        "conf", "properties", "gradle", "pro", "swift", "dart", "lua", "r", "srt", "vtt", "env", "gitignore", "bat", "ps1"
    )

    private const val ENTRY_BYTES = 200_000
    private const val TOTAL_BYTES = 30L * 1024 * 1024
    private const val MAX_ENTRIES = 2000

    fun ext(name: String): String = name.substringAfterLast('.', "").lowercase()

    /** True when the bytes look like text (no NUL, few control characters). */
    fun looksText(b: ByteArray, n: Int = b.size): Boolean {
        if (n == 0) return true
        var odd = 0
        for (i in 0 until minOf(n, 4000)) {
            val c = b[i].toInt() and 0xff
            if (c == 0) return false
            if (c < 9 || (c in 14..31 && c != 27)) odd++
        }
        return odd * 50 < minOf(n, 4000)
    }

    fun readUpTo(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < max) {
            val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** File list plus the text of the text files inside, at most [budget] characters. */
    fun zip(input: InputStream, budget: Int): String {
        val names = ArrayList<String>()
        val bodies = StringBuilder()
        var count = 0
        var total = 0L
        var cut = false
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (++count > MAX_ENTRIES || total > TOTAL_BYTES) { cut = true; break }
                if (e.isDirectory) continue
                if (names.size < 80) names.add(e.name)
                val buf = ByteArray(16 * 1024)
                val head = ByteArrayOutputStream()
                val wanted = ext(e.name) in TEXT_EXT && bodies.length < budget
                while (true) {
                    val n = z.read(buf)
                    if (n < 0) break
                    total += n
                    if (wanted && head.size() < ENTRY_BYTES) head.write(buf, 0, minOf(n, ENTRY_BYTES - head.size()))
                    if (total > TOTAL_BYTES) break
                }
                if (wanted) {
                    val b = head.toByteArray()
                    if (looksText(b) && b.isNotEmpty()) {
                        val room = budget - bodies.length
                        bodies.append("\n--- ").append(e.name).append(" ---\n").append(String(b, Charsets.UTF_8).take(minOf(room, maxOf(budget / 6, 1500))))
                    }
                }
            }
        }
        val list = "ZIP me " + (if (cut) "$count+" else count.toString()) + " entries. Files:\n" +
            names.joinToString("\n") { "- $it" } + (if (count > names.size) "\n- ..." else "")
        return (list.take(budget / 2) + bodies).take(budget)
    }

    private val SECTION = Regex("\n--- (.+?) ---\n")

    /**
     * Round 15: the zip text was cut from the front, so the first file ate the whole budget and the model "audited" a project
     * after reading one report. Here every file in the text gets an equal first part.
     */
    fun fitZip(text: String, budget: Int): String {
        val heads = SECTION.findAll(text).toList()
        if (heads.isEmpty()) return text.take(budget)
        val list = text.substring(0, heads[0].range.first).take(budget / 4)
        val bodies = heads.mapIndexed { i, m ->
            m.groupValues[1] to text.substring(m.range.last + 1, if (i + 1 < heads.size) heads[i + 1].range.first else text.length)
        }
        val room = budget - list.length
        val k = (room / 400).coerceIn(1, bodies.size)
        val per = (room / k - 50).coerceAtLeast(100)
        val sb = StringBuilder(list)
        bodies.take(k).forEach { (n, b) ->
            sb.append("\n--- ").append(n).append(" ---\n").append(b.take(per))
            if (b.length > per) sb.append("\n[...baaki kata]")
        }
        return sb.toString().take(budget)
    }

    private fun xmlText(xml: String): String = xml
        .replace(Regex("</(w:p|a:p|row|si)>"), "\n")
        .replace(Regex("<(w:tab|w:br)[^>]*/>"), " ")
        .replace(Regex("</c>"), " ")
        .replace(Regex("<[^>]+>"), "")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
        .replace(Regex("[ \t]+\n"), "\n").replace(Regex("\n{3,}"), "\n\n").trim()

    /** docx / xlsx / pptx are zips of XML. */
    fun office(input: InputStream, kind: String, budget: Int): String {
        val want = when (kind) {
            "docx" -> Regex("word/document\\.xml")
            "xlsx" -> Regex("xl/sharedStrings\\.xml|xl/worksheets/sheet\\d+\\.xml")
            "pptx" -> Regex("ppt/slides/slide\\d+\\.xml")
            else -> return ""
        }
        val parts = ArrayList<Pair<String, String>>()
        var count = 0
        ZipInputStream(input).use { z ->
            while (count++ < MAX_ENTRIES) {
                val e = z.nextEntry ?: break
                if (!want.matches(e.name)) continue
                // Sheet XML holds numbers and indexes only; shared strings carry the words.
                parts.add(e.name to xmlText(String(readUpTo(z, 1_500_000), Charsets.UTF_8)))
                if (parts.size >= 40) break
            }
        }
        val sorted = parts.sortedBy { p -> Regex("\\d+").find(p.first.substringAfterLast('/'))?.value?.toIntOrNull() ?: 0 }
        return sorted.joinToString("\n\n") { it.second }.take(budget)
    }
}
