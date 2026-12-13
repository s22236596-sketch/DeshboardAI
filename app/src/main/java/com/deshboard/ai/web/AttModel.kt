package com.deshboard.ai.web

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class AttKind { IMAGE, VIDEO, PDF, ZIP, DOC, TEXT, OTHER }

/** One attached file. [frames] are the pictures a vision model can look at; [text] is what was read out of the file. */
data class Att(
    val id: String,
    val name: String,
    val kind: AttKind,
    val path: String,
    val size: Long,
    val mime: String,
    val thumb: String = "",
    val frames: List<String> = emptyList(),
    val text: String = "",
    val durationMs: Long = 0,
    val pages: Int = 0
)

object Atts {
    fun toJson(list: List<Att>): String {
        if (list.isEmpty()) return ""
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject().put("id", it.id).put("name", it.name).put("kind", it.kind.name).put("path", it.path)
                    .put("size", it.size).put("mime", it.mime).put("thumb", it.thumb).put("frames", JSONArray(it.frames))
                    .put("text", it.text).put("dur", it.durationMs).put("pages", it.pages)
            )
        }
        return a.toString()
    }

    fun parse(json: String): List<Att> {
        if (json.isBlank()) return emptyList()
        return try {
            val a = JSONArray(json)
            (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
                val f = o.optJSONArray("frames")
                Att(
                    o.getString("id"), o.getString("name"),
                    AttKind.entries.firstOrNull { it.name == o.optString("kind") } ?: AttKind.OTHER,
                    o.optString("path"), o.optLong("size"), o.optString("mime"), o.optString("thumb"),
                    if (f == null) emptyList() else (0 until f.length()).map { f.getString(it) },
                    o.optString("text"), o.optLong("dur"), o.optInt("pages")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun size(b: Long): String = when {
        b >= 1_000_000L -> String.format(Locale.US, "%.1f MB", b / 1e6)
        else -> String.format(Locale.US, "%.0f KB", b / 1e3)
    }

    fun duration(ms: Long): String = String.format(Locale.US, "%d:%02d", ms / 60000, (ms / 1000) % 60)

    fun defaultQuestion(list: List<Att>): String = when {
        list.size > 1 -> "In sab files ko dekho aur batao inme kya hai."
        list.firstOrNull()?.kind == AttKind.IMAGE -> "Is photo me kya hai? Samjhao."
        list.firstOrNull()?.kind == AttKind.VIDEO -> "Is video me kya dikh raha hai?"
        else -> "Is file ko summarize karo."
    }

    private val REFERS = Regex(
        """(\b(photo|image|img|pic|picture|tasveer|video|file|pdf|zip|doc|document|attachment|isme|ismein|usme|isko|usko|iska|uska|is me|ye wali|upar wali)\b|फोटो|तस्वीर|इसमें)""",
        RegexOption.IGNORE_CASE
    )

    /** A follow-up question that points back at the files sent just before. */
    fun refersBack(question: String): Boolean = REFERS.containsMatchIn(question)

    /** Round-robin so every file gets a picture before any file gets a second one. */
    fun pickImages(list: List<Att>, max: Int): List<Pair<Att, String>> {
        val out = ArrayList<Pair<Att, String>>()
        var round = 0
        while (out.size < max) {
            var added = false
            for (a in list) {
                val f = a.frames.getOrNull(round) ?: continue
                if (out.size >= max) break
                out.add(a to f)
                added = true
            }
            if (!added) break
            round++
        }
        return out
    }

    /** The text the model gets, and the picture files that go with it. [canSee] = the loaded model reads pictures. */
    fun prompt(list: List<Att>, question: String, budget: Int, maxImages: Int, canSee: Boolean): Pair<String, List<String>> {
        if (list.isEmpty()) return question to emptyList()
        val picked = if (canSee) pickImages(list, maxImages) else emptyList()
        val withText = list.count { it.text.isNotBlank() }.coerceAtLeast(1)
        val each = budget / withText
        val s = StringBuilder("User ne ye files attach ki hain:\n")
        list.forEachIndexed { i, a ->
            val sent = picked.count { it.first.id == a.id }
            s.append('\n').append(i + 1).append(". ").append(a.name).append(" (").append(a.kind.name.lowercase()).append(", ").append(size(a.size))
            if (a.durationMs > 0) s.append(", ").append(duration(a.durationMs))
            if (a.pages > 0) s.append(", ").append(a.pages).append(" pages")
            s.append(")")
            when {
                a.frames.isNotEmpty() && !canSee -> s.append(" - ye model photo nahi dekh sakta, isliye tasveer nahi mili; andaaza mat lagao")
                a.frames.isNotEmpty() && sent == 0 -> s.append(" - photo limit ke kaaran ye is baar nahi bheji gayi")
                a.kind == AttKind.VIDEO -> s.append(" - video ke ").append(sent).append(" frames neeche images me hain; awaaz nahi sun sakte")
                a.kind == AttKind.PDF -> s.append(" - pehle ").append(sent).append(" page neeche images me hain")
                a.kind == AttKind.IMAGE -> s.append(" - neeche image me")
                a.text.isBlank() -> s.append(" - is file ka andar ka content padha nahi ja sakta; sirf naam aur size pata hai")
            }
            if (a.text.isNotBlank()) s.append("\n```\n").append(a.text.take(each)).append("\n```")
        }
        s.append("\n\nUser ka sawal: ").append(question)
        return s.toString() to picked.map { it.second }
    }
}
