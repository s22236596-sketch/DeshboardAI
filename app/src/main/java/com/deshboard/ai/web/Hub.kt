package com.deshboard.ai.web

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Finds the download page and the direct file links of any AI model (Hugging Face, Ollama) or open-source app
 * (GitHub releases). There is no fixed answer per name: every link comes from the site's own public API at the
 * time of asking, so the small on-device model never has to invent a URL.
 */
object Hub {
    data class FileLink(val name: String, val url: String, val size: Long)
    data class Page(val label: String, val url: String)
    data class Found(val title: String, val pages: List<Page>, val files: List<FileLink>, val note: String = "")
    data class Want(val family: String, val version: String, val size: String, val litert: Boolean, val asked: Set<String>)

    private val FAMILY = Regex(
        "(?<![a-z])(tinyllama|codellama|codegemma|qwen|llama|gemma|phi|ministral|mistral|mixtral|deepseek|smollm|granite|lfm|" +
            "stablelm|falcon|olmo|exaone|minicpm|starcoder|nemotron|glm|gpt-oss|hermes|openchat|zephyr|vicuna)(?![a-z])"
    )
    private val MODEL_WORD = Regex("\\b(llm|gguf|litertlm|litert|ollama|ai model|language model)\\b")
    private val NOT_A_MODEL = Regex("\\b(llama|whisper)[ .-]?cpp\\b")
    private val SIZE = Regex("(?<![\\d.a-z])e?\\d+(\\.\\d+)?[bm](?![a-z0-9])")
    private val VERSION_AFTER = Regex("^[\\s_-]*v?(\\d+(?:\\.\\d+)?)(?![\\d.]*[bm](?![a-z]))(?!\\d)")
    private val VARIANTS = setOf("coder", "code", "vl", "vision", "math", "audio", "embed", "embedding", "uncensored", "abliterated", "base", "guard", "ocr")
    private val EXCLUDE = VARIANTS + setOf("omni", "rerank", "reranker", "heretic", "draft", "eagle", "speculative", "tts", "asr", "ultravox")

    /** Words that never name the thing itself ("gguf ke download page ka link do"). */
    private val GENERIC = ("llm gguf litert litertlm model models ollama language download downloads link links page jaga jagah haa haan karo dedo wala " +
        "vala wali seedha direct bhejo kisi koi bhi sabse accha acha achha chota chhota bada offline phone mobile liye kaunsa konsa batao chahiye " +
        "dono dusri dusra aur milega mil file files yrr yaar bhai only sirf official site website url sahi wahi same iska uska isko usko " +
        "dijiye kijiye please pls mujhe mere meri hai hain").split(' ').toSet()

    fun normalize(text: String): String = Actions.fix(text).lowercase()
        .replace(Regex("\\s*\\bbillion\\b"), "b").replace(Regex("\\s*\\bmillion\\b"), "m")
        .replace(Regex("(\\d)\\s*[,.]\\s*(\\d+)\\s*([bm])(?![a-z])"), "$1.$2$3")
        .replace(Regex("(\\d)\\s+([bm])(?![a-z])"), "$1$2")

    /** Which model is being asked for, or null when the text is not about an AI model. */
    fun want(text: String): Want? {
        val t = normalize(text)
        if (NOT_A_MODEL.containsMatchIn(t)) return null
        val fam = FAMILY.find(t)
        if (fam == null && !MODEL_WORD.containsMatchIn(t)) return null
        val family = fam?.value ?: names(t).firstOrNull { it.length >= 4 } ?: return null
        val version = fam?.let { VERSION_AFTER.find(t.substring(it.range.last + 1))?.groupValues?.get(1) }.orEmpty()
        val words = Regex("[a-z]+").findAll(t).map { it.value }.toSet()
        return Want(family, version, SIZE.find(t)?.value.orEmpty(), "litert" in t || "tflite" in t, words.intersect(VARIANTS))
    }

    private fun names(t: String) = Pick.tokens(t).filter { it !in GENERIC && !SIZE.matches(it) }

    /** True when the message names nothing by itself ("gguf ke download page ka link do", "do jagah se"). */
    fun isVague(text: String): Boolean {
        val t = normalize(text)
        return !FAMILY.containsMatchIn(t) && !NOT_A_MODEL.containsMatchIn(t) && names(t).isEmpty()
    }

    /** Adds the subject from an earlier user message to a message that only points back at it. */
    fun topic(text: String, earlier: List<String>): String {
        if (!isVague(text)) return text
        val prev = earlier.asReversed().firstOrNull { it != text && !isVague(it) } ?: return text
        return "$prev $text"
    }

    // ---------------------------------------------------------------- Hugging Face

    data class Repo(val id: String, val downloads: Long) {
        val owner get() = id.substringBefore('/').lowercase()
        val name get() = id.substringAfter('/').lowercase()
    }

    private val OFFICIAL = setOf(
        "qwen", "google", "meta-llama", "microsoft", "mistralai", "deepseek-ai", "huggingfacetb", "ibm-granite", "liquidai",
        "allenai", "litert-community", "tinyllama", "stabilityai", "tiiuae", "nvidia", "zai-org", "openai", "openbmb", "lgai-exaone"
    )
    private val TRUSTED_QUANT = setOf("ggml-org", "bartowski", "unsloth", "lmstudio-community")
    private val KNOWN_QUANT = setOf("thebloke", "mradermacher", "quantfactory", "maziyarpanahi", "second-state")

    private fun trust(owner: String) = when (owner) {
        in OFFICIAL -> 3
        in TRUSTED_QUANT -> 2
        in KNOWN_QUANT -> 1
        else -> 0
    }

    private fun versionOf(name: String, family: String): Double =
        Regex(Regex.escape(family) + "[-_ .]?v?(\\d+(?:\\.\\d+)?)(?![\\d.]*[bm](?![a-z]))").find(name)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    fun fits(r: Repo, w: Want, withSize: Boolean): Boolean {
        val n = r.name
        if (w.litert) { if (r.owner != "litert-community" && "litert" !in n) return false }
        else if ("gguf" !in n) return false
        if (!Regex("(?<![a-z])" + Regex.escape(w.family)).containsMatchIn(n)) return false
        if (w.version.isNotEmpty() && !Regex("(?<![a-z])" + Regex.escape(w.family) + "[-_ .]?v?" + Regex.escape(w.version) + "(?!\\d)").containsMatchIn(n)) return false
        if (withSize && w.size.isNotEmpty() && !Regex("(?<![\\d.])" + Regex.escape(w.size) + "(?![a-z0-9])").containsMatchIn(n)) return false
        return n.split('-', '_').none { it in EXCLUDE && it !in w.asked }
    }

    fun rank(repos: Collection<Repo>, family: String): List<Repo> = repos.sortedWith(
        compareByDescending<Repo> { trust(it.owner) }
            .thenByDescending { r -> r.name.split('-', '_').any { it == "instruct" || it == "chat" || it == "it" } }
            .thenByDescending { versionOf(it.name, family) }
            .thenByDescending { it.downloads }
    )

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun json(http: Http, url: String): String? = try {
        val r = http.getJson(url, null, 15_000)
        if (r.ok) r.text() else null
    } catch (_: ToolError) {
        null
    }

    private fun search(q: String, http: Http): List<Repo> {
        val txt = json(http, "https://huggingface.co/api/models?search=${enc(q)}&sort=downloads&direction=-1&limit=40") ?: return emptyList()
        val a = runCatching { JSONArray(txt) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            o.optString("id").takeIf { '/' in it }?.let { Repo(it, o.optLong("downloads")) }
        }
    }

    /** The recommended file first, then the smallest and the 8-bit one. */
    fun pickFiles(repo: String, treeJson: String, ext: String): List<FileLink> {
        val a = runCatching { JSONArray(treeJson) }.getOrNull() ?: return emptyList()
        val all = (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val p = o.optString("path")
            val l = p.lowercase()
            if (o.optString("type") != "file" || !l.endsWith(".$ext") || "mmproj" in l || "imatrix" in l || Regex("(^|[-_.])iq\\d").containsMatchIn(l) || Regex("-\\d{5}-of-\\d{5}").containsMatchIn(l)) null
            else FileLink(p.substringAfterLast('/'), "https://huggingface.co/$repo/resolve/main/" + p.replace(" ", "%20"), o.optLong("size", -1))
        }.sortedBy { it.size }
        if (all.isEmpty()) return emptyList()
        fun has(vararg k: String) = all.firstOrNull { f -> k.any { it in f.name.lowercase() } }
        val best = has("q4_k_m") ?: has("q4_0", "q4_", "-q4") ?: has("q8") ?: all.first()
        return listOfNotNull(best, all.first(), has("q8_0", "q8")).distinct()
    }

    private fun tree(id: String) = "https://huggingface.co/$id/tree/main"

    private fun ollamaPage(repoName: String, w: Want, http: Http): Page? {
        if (w.size.isEmpty() || w.litert) return null
        val base = repoName.substringBefore("-" + w.size, "").replace(Regex("-(?=\\d)"), "")
        if (base.isEmpty()) return null
        val url = "https://ollama.com/library/$base:${w.size}"
        return if (http.probe(url)?.code == 200) Page("Ollama page (command: ollama run $base:${w.size})", url) else null
    }

    fun model(w: Want, http: Http): Found? {
        val fmt = if (w.litert) "litert" else "gguf"
        val queries = listOf(listOf(w.family, w.version, w.size, fmt), listOf(w.family, w.size, fmt), listOf(w.family, fmt))
            .map { q -> q.filter { it.isNotEmpty() }.joinToString(" ") }.distinct()
        val all = LinkedHashMap<String, Repo>()
        var matches = emptyList<Repo>()
        for (q in queries) {
            search(q, http).forEach { all[it.id] = it }
            matches = all.values.filter { fits(it, w, true) }
            if (matches.size >= 3) break
        }
        var exact = true
        if (matches.isEmpty() && w.size.isNotEmpty()) {
            matches = all.values.filter { fits(it, w, false) }
            exact = false
        }
        val ranked = rank(matches, w.family)
        for (r in ranked.take(5)) {
            val files = pickFiles(r.id, json(http, "https://huggingface.co/api/models/${r.id}/tree/main") ?: continue, if (w.litert) "litertlm" else "gguf")
            if (files.isEmpty()) continue
            // Gated or removed files cannot be downloaded without a login: try the next repository.
            if ((http.probe(files.first().url)?.code ?: 200) in setOf(401, 403, 404)) continue
            val pages = arrayListOf(Page("${r.id} - download page (Hugging Face)", tree(r.id)))
            ranked.firstOrNull { it.owner != r.owner && trust(it.owner) > 0 && versionOf(it.name, w.family) == versionOf(r.name, w.family) }
                ?.let { pages.add(Page("${it.id} - dusri jagah (mirror)", tree(it.id))) }
            if (exact) ollamaPage(r.name, w, http)?.let { pages.add(it) }
            val note = if (exact) "" else "Exact ${w.size} size nahi mila; ye sabse milta hua model hai."
            return Found(r.id, pages, files, note)
        }
        return null
    }

    // ---------------------------------------------------------------- GitHub releases

    private val APP_NOISE = setOf("windows", "linux", "macos", "mac", "github", "release", "releases", "arm64", "exe", "msi", "phone", "mobile", "wala", "vala", "desktop")

    fun platform(text: String): String {
        val t = text.lowercase()
        return when {
            Regex("\\b(windows|pc|exe|msi|laptop)\\b").containsMatchIn(t) -> "windows"
            Regex("\\blinux\\b").containsMatchIn(t) -> "linux"
            Regex("\\b(mac|macos)\\b").containsMatchIn(t) -> "mac"
            else -> "android"
        }
    }

    /** 0 = not for this platform; bigger is better. */
    fun assetScore(name: String, platform: String): Int {
        val n = name.lowercase()
        return when (platform) {
            "windows" -> if (n.endsWith(".exe") || n.endsWith(".msi")) 2 else if ("win" in n && n.endsWith(".zip")) 1 else 0
            "linux" -> if (n.endsWith(".appimage") || n.endsWith(".deb")) 2 else if ("linux" in n && ".tar" in n) 1 else 0
            "mac" -> if (n.endsWith(".dmg")) 2 else 0
            else -> when {
                !n.endsWith(".apk") -> 0
                "arm64" in n || "aarch64" in n -> 4
                "universal" in n -> 3
                "x86" in n || "armeabi" in n || "armv7" in n -> 0
                else -> 2
            }
        }
    }

    private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** The repository must BE the asked app, not only contain the word. */
    fun sameApp(repo: String, owner: String, asked: String): Boolean {
        val n = norm(repo)
        return n == asked || norm(owner) + n == asked || listOf("app", "android", "client").any { n == asked + it }
    }

    fun app(query: String, http: Http): Found? {
        val t = normalize(query)
        val tokens = Pick.tokens(t).filter { it !in APP_NOISE && it !in GENERIC }
        if (tokens.isEmpty() || tokens.size > 3) return null
        val txt = json(http, "https://api.github.com/search/repositories?q=${enc(tokens.joinToString(" ") + " in:name")}&sort=stars&order=desc&per_page=8") ?: return null
        val items = runCatching { JSONObject(txt).optJSONArray("items") }.getOrNull() ?: return null
        val asked = norm(tokens.joinToString(""))
        val repo = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.firstOrNull {
            it.optInt("stargazers_count") >= 1000 && sameApp(it.optString("name"), it.optJSONObject("owner")?.optString("login").orEmpty(), asked)
        } ?: return null
        val full = repo.optString("full_name")
        val rel = runCatching { JSONObject(json(http, "https://api.github.com/repos/$full/releases/latest") ?: return null) }.getOrNull() ?: return null
        val plat = platform(t)
        val assets = rel.optJSONArray("assets") ?: JSONArray()
        val files = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
            .map { it to assetScore(it.optString("name"), plat) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(2)
            .map { (o, _) -> FileLink(o.optString("name"), o.optString("browser_download_url"), o.optLong("size", -1)) }
        if (files.isEmpty() && "github" !in t) return null
        val page = rel.optString("html_url").ifBlank { "https://github.com/$full/releases/latest" }
        return Found(full, listOf(Page("$full - official release page (GitHub)", page)), files)
    }

    // ---------------------------------------------------------------- link repair

    private val HF_BLOB = Regex("^(https?://huggingface\\.co/[^/]+/[^/]+)/blob/", RegexOption.IGNORE_CASE)
    private val GH_BLOB = Regex("^(https?://github\\.com/[^/]+/[^/]+)/blob/", RegexOption.IGNORE_CASE)
    private val MODEL_BLOB = Regex("(https://huggingface\\.co/[^\\s()\\[\\]]+?)/blob/(?=[^\\s()\\[\\]]+\\.(gguf|litertlm|safetensors|bin)\\b)")

    /** A "blob" address opens a viewer page, not the file. */
    fun direct(url: String): String = url.replace(HF_BLOB, "$1/resolve/").replace(GH_BLOB, "$1/raw/")

    fun fixAnswer(text: String): String = MODEL_BLOB.replace(text, "$1/resolve/")
}
