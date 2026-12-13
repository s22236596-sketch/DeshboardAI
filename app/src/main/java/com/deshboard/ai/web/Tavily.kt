package com.deshboard.ai.web

import org.json.JSONArray
import org.json.JSONObject

/** Tavily Search / Extract / Usage client (https://docs.tavily.com). The key is only ever sent as a Bearer header. */
class Tavily(
    private val key: String,
    private val http: Http = Http(),
    private val base: String = "https://api.tavily.com"
) {
    data class Hit(val title: String, val url: String, val snippet: String, val score: Double, val date: String)
    data class Img(val url: String, val desc: String)
    data class SearchResult(val answer: String, val hits: List<Hit>, val images: List<Img>)

    private fun fail(code: Int, body: String): Nothing {
        val detail = try {
            val j = JSONObject(body)
            val d = j.opt("detail")
            when (d) {
                is JSONObject -> d.optString("error", d.toString())
                null -> j.optString("error", "")
                else -> d.toString()
            }
        } catch (_: Exception) {
            body.take(160)
        }
        val msg = when (code) {
            401 -> "Tavily key galat ya missing hai (401). Settings me key dobara daalo."
            403 -> "Tavily ne access mana kiya (403). $detail"
            429 -> "Tavily rate limit lag gayi (429). Thodi der baad try karo."
            432, 433 -> "Tavily plan/credit limit khatam ($code). $detail"
            400, 422 -> "Tavily request galat ($code): $detail"
            else -> "Tavily error $code: $detail"
        }
        throw ToolError(msg.trim())
    }

    private fun post(path: String, body: JSONObject): JSONObject {
        val r = http.postJson("$base$path", key, body.toString())
        val text = r.text()
        if (!r.ok) fail(r.code, text)
        return try { JSONObject(text) } catch (e: Exception) { throw ToolError("Tavily ka jawab samajh nahi aaya.", e) }
    }

    fun search(
        query: String,
        topic: String = "general",
        timeRange: String? = null,
        maxResults: Int = 5,
        depth: String = "basic",
        images: Boolean = false,
        answer: Boolean = true,
        maxAgeHours: Int? = null,
        domains: List<String> = emptyList()
    ): SearchResult {
        val b = JSONObject()
        b.put("query", query.take(380))
        b.put("search_depth", if (depth == "advanced") "advanced" else "basic")
        b.put("topic", if (topic == "news") "news" else "general")
        b.put("max_results", maxResults.coerceIn(1, 10))
        b.put("include_answer", answer)
        b.put("include_images", images)
        if (images) b.put("include_image_descriptions", true)
        if (timeRange != null && timeRange in setOf("day", "week", "month", "year")) b.put("time_range", timeRange)
        if (maxAgeHours != null) b.put("max_age_hours", maxAgeHours.coerceIn(1, 720))
        if (domains.isNotEmpty()) b.put("include_domains", JSONArray(domains))
        val j = post("/search", b)
        val hits = ArrayList<Hit>()
        j.optJSONArray("results")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url")
                if (url.isBlank()) continue
                val hit = Hit(o.optString("title").ifBlank { Urls.host(url) }, url, o.optString("content"), o.optDouble("score", 0.0), o.optString("published_date"))
                if (Adult.hit(hit)) continue
                hits.add(hit)
            }
        }
        val imgs = ArrayList<Img>()
        j.optJSONArray("images")?.let { arr -> parseImages(arr, imgs) }
        return SearchResult(j.optString("answer", "").takeIf { it != "null" && !Adult.text(it) }.orEmpty(), hits, imgs)
    }

    private fun parseImages(arr: JSONArray, out: MutableList<Img>) {
        for (i in 0 until arr.length()) {
            when (val v = arr.opt(i)) {
                is String -> if (v.startsWith("http") && !Adult.text(v)) out.add(Img(v, ""))
                is JSONObject -> {
                    val u = v.optString("url")
                    if (u.startsWith("http") && !Adult.text(u) && !Adult.text(v.optString("description"))) out.add(Img(u, v.optString("description")))
                }
            }
        }
    }

    /** Readable text (markdown) of a page, fetched by Tavily. Good fallback for JS-heavy / blocked pages and PDFs. */
    fun extract(url: String, advanced: Boolean = false): String {
        val b = JSONObject()
        b.put("urls", JSONArray().put(url))
        b.put("extract_depth", if (advanced) "advanced" else "basic")
        b.put("format", "markdown")
        val j = post("/extract", b)
        val res = j.optJSONArray("results")
        if (res != null && res.length() > 0) {
            val raw = res.getJSONObject(0).optString("raw_content")
            if (raw.isNotBlank()) return raw
        }
        val failed = j.optJSONArray("failed_results")?.optJSONObject(0)?.optString("error").orEmpty()
        throw ToolError("Tavily is page ko extract nahi kar paya. $failed".trim())
    }

    /** Cheap key check (no search credits). Returns a short human summary like "Plan: Researcher · 12/1000 credits". */
    fun usage(): String {
        val r = http.getJson("$base/usage", key)
        val text = r.text()
        if (!r.ok) fail(r.code, text)
        return try {
            val j = JSONObject(text)
            val k = j.optJSONObject("key")
            val a = j.optJSONObject("account")
            val plan = a?.optString("current_plan").orEmpty()
            val used = k?.opt("usage")?.toString() ?: a?.opt("plan_usage")?.toString().orEmpty()
            val limit = k?.opt("limit")?.takeIf { it != JSONObject.NULL }?.toString() ?: a?.opt("plan_limit")?.toString().orEmpty()
            buildString {
                if (plan.isNotBlank()) append("Plan: ").append(plan)
                if (used.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append("credits used: ").append(used)
                    if (limit.isNotBlank() && limit != "null") append(" / ").append(limit)
                }
            }.ifBlank { "Key sahi hai." }
        } catch (_: Exception) {
            "Key sahi hai."
        }
    }
}
