package com.deshboard.ai.web

import org.json.JSONArray
import org.json.JSONObject

data class Source(val n: Int, val title: String, val url: String, val snippet: String = "") {
    val host: String get() = Urls.host(url)
}

data class WebImage(val url: String, val desc: String, val page: String = "")

data class DownloadItem(
    val name: String,
    val url: String,
    val ext: String,
    val size: Long = -1,
    val from: String = "",
    val saved: String = ""
)

/** One line of "what the AI is doing" (searching, reading, ...). [kind] is search | read | find | links | images | files | download | calc | time. */
data class Step(val kind: String, val label: String, val url: String = "", val done: Boolean = false, val failed: Boolean = false)

/**
 * Everything the web tools produced while answering one message. Tools run on a native thread, the UI on the main
 * thread, so every access is synchronized; the UI only ever sees [toJson] snapshots.
 */
class Evidence {
    private val sources = ArrayList<Source>()
    private val images = ArrayList<WebImage>()
    private val downloads = ArrayList<DownloadItem>()
    private val steps = ArrayList<Step>()

    @Synchronized fun sourceCount(): Int = sources.size

    @Synchronized fun ranTools(): Boolean = steps.isNotEmpty()

    @Synchronized fun urls(): List<String> = sources.map { it.url } + downloads.map { it.url } + images.map { it.url }

    @Synchronized fun isEmpty(): Boolean = sources.isEmpty() && images.isEmpty() && downloads.isEmpty() && steps.isEmpty()

    /** Registers a page as a numbered source and returns its [n] (re-uses the number when the url is already known). */
    @Synchronized
    fun cite(url: String, title: String, snippet: String = ""): Int {
        val key = Urls.key(url)
        val at = sources.indexOfFirst { Urls.key(it.url) == key }
        if (at >= 0) {
            val old = sources[at]
            if ((old.title.isBlank() || old.title == old.host) && title.isNotBlank() || (old.snippet.isBlank() && snippet.isNotBlank())) {
                sources[at] = old.copy(title = title.ifBlank { old.title }, snippet = snippet.ifBlank { old.snippet })
            }
            return old.n
        }
        if (sources.size >= MAX_SOURCES) return sources.size
        val n = sources.size + 1
        sources.add(Source(n, title.trim().take(140).ifBlank { Urls.host(url) }, url, snippet.trim().take(240)))
        return n
    }

    @Synchronized
    fun addImages(list: List<WebImage>): Int {
        var added = 0
        for (i in list) {
            if (images.size >= MAX_IMAGES) break
            if (images.any { it.url == i.url }) continue
            images.add(i.copy(desc = i.desc.trim().take(160)))
            added++
        }
        return added
    }

    @Synchronized
    fun addDownloads(list: List<DownloadItem>): Int {
        var added = 0
        for (d in list) {
            if (downloads.size >= MAX_DOWNLOADS) break
            if (downloads.any { Urls.key(it.url) == Urls.key(d.url) }) continue
            downloads.add(d)
            added++
        }
        return added
    }

    /** Adds a download card, or replaces the card with the same url (e.g. after it was saved). */
    @Synchronized
    fun putDownload(d: DownloadItem) {
        val at = downloads.indexOfFirst { Urls.key(it.url) == Urls.key(d.url) }
        if (at >= 0) downloads[at] = d else if (downloads.size < MAX_DOWNLOADS) downloads.add(d)
    }

    @Synchronized
    fun begin(kind: String, label: String, url: String = ""): Int {
        steps.add(Step(kind, label.take(120), url))
        return steps.size - 1
    }

    @Synchronized
    fun end(index: Int, failed: Boolean = false, label: String? = null) {
        if (index !in steps.indices) return
        val s = steps[index]
        steps[index] = s.copy(done = true, failed = failed, label = label ?: s.label)
    }

    /** Called when generation stops for any reason, so no spinner is left running forever. */
    @Synchronized
    fun finishAll() {
        for (i in steps.indices) if (!steps[i].done) steps[i] = steps[i].copy(done = true, failed = true)
    }

    @Synchronized
    fun toJson(): String {
        if (isEmpty()) return ""
        val o = JSONObject()
        o.put("s", JSONArray().also { a ->
            sources.forEach { a.put(JSONObject().put("n", it.n).put("t", it.title).put("u", it.url).put("c", it.snippet)) }
        })
        o.put("i", JSONArray().also { a ->
            images.forEach { a.put(JSONObject().put("u", it.url).put("d", it.desc).put("p", it.page)) }
        })
        o.put("d", JSONArray().also { a ->
            downloads.forEach {
                a.put(JSONObject().put("n", it.name).put("u", it.url).put("e", it.ext).put("z", it.size).put("f", it.from).put("v", it.saved))
            }
        })
        o.put("st", JSONArray().also { a ->
            steps.forEach { a.put(JSONObject().put("k", it.kind).put("l", it.label).put("u", it.url).put("x", it.done).put("e", it.failed)) }
        })
        return o.toString()
    }

    /** Immutable, UI-side view of [toJson]. */
    class View(
        val sources: List<Source>,
        val images: List<WebImage>,
        val downloads: List<DownloadItem>,
        val steps: List<Step>
    ) {
        val isEmpty: Boolean get() = sources.isEmpty() && images.isEmpty() && downloads.isEmpty() && steps.isEmpty()
    }

    companion object {
        const val MAX_SOURCES = 12
        const val MAX_IMAGES = 12
        const val MAX_DOWNLOADS = 6
        val EMPTY = View(emptyList(), emptyList(), emptyList(), emptyList())

        fun parse(json: String): View {
            if (json.isBlank()) return EMPTY
            return try {
                val o = JSONObject(json)
                fun <T> arr(key: String, f: (JSONObject) -> T): List<T> {
                    val a = o.optJSONArray(key) ?: return emptyList()
                    return (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let(f) }
                }
                View(
                    arr("s") { Source(it.optInt("n"), it.optString("t"), it.optString("u"), it.optString("c")) },
                    arr("i") { WebImage(it.optString("u"), it.optString("d"), it.optString("p")) },
                    arr("d") { DownloadItem(it.optString("n"), it.optString("u"), it.optString("e"), it.optLong("z", -1), it.optString("f"), it.optString("v")) },
                    arr("st") { Step(it.optString("k"), it.optString("l"), it.optString("u"), it.optBoolean("x"), it.optBoolean("e")) }
                )
            } catch (_: Exception) {
                EMPTY
            }
        }

        /** Merge a finished download's "saved" name back into the stored json (used by the download card). */
        fun markSaved(json: String, url: String, savedName: String): String = try {
            val o = JSONObject(json)
            val a = o.optJSONArray("d")
            if (a != null) {
                for (i in 0 until a.length()) {
                    val d = a.optJSONObject(i) ?: continue
                    if (Urls.key(d.optString("u")) == Urls.key(url)) d.put("v", savedName)
                }
            }
            o.toString()
        } catch (_: Exception) {
            json
        }
    }
}

/** Keeps the model honest about [n] citations: markers that do not point at a real source are removed. */
object Cite {
    private val re = Regex("""\s?\[(\d{1,2})]""")
    private val multi = Regex("""\[(\d{1,2}(?:\s*[,;]\s*\d{1,2})+)]""")
    private val toolName = Regex("""\s?\[[a-z]+(?:_[a-z]+)+]""")

    /** "[1, 2]" -> "[1][2]" so every number can be checked on its own. */
    private fun split(p: String): String = multi.replace(p) { m ->
        m.groupValues[1].split(Regex("\\s*[,;]\\s*")).joinToString("") { "[$it]" }
    }

    fun clean(text: String, sourceCount: Int): String {
        if (text.indexOf('[') < 0) return text
        // Never touch code blocks.
        val parts = text.split("```")
        val sb = StringBuilder()
        for ((i, p) in parts.withIndex()) {
            if (i > 0) sb.append("```")
            if (i % 2 == 1) sb.append(p)
            else sb.append(re.replace(toolName.replace(split(p), "")) { m ->
                val n = m.groupValues[1].toIntOrNull() ?: 0
                if (n in 1..sourceCount) m.value else ""
            })
        }
        return sb.toString()
    }
}
