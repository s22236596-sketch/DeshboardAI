package com.deshboard.ai.web

/** Pure rules for web images (JVM testable). */
object ImageRules {
    private val IMG = Regex("(images?|imege|photos?|foto|pics?|pictures?|tasveer\\w*)", RegexOption.IGNORE_CASE)
    private val MAKE = Regex("\\b(banao|bana|banado|generate|edit|download|save)\\b", RegexOption.IGNORE_CASE)
    private val POINTING = ("ke saath sath saat sat saare sare batao bata btao bataiye dikhao dikha dikhado dikhana dikhaiye dikhayiye show bhejo do de bhi with " +
        "inke inki inka unke unki unka iske iski uske uski in un sabki sabke sab har ek ki ka mujhe please pls ab aur unko inko me mein to na").split(' ').toSet()

    /** "Image ke saat batao": asks for pictures of what the previous reply listed, naming nothing new. */
    fun isFollowUp(text: String): Boolean {
        val words = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || words.size > 9 || MAKE.containsMatchIn(text)) return false
        return words.any { IMG.matches(it) } && words.all { IMG.matches(it) || it in POINTING }
    }

    /** Search names for the things in the previous reply: titles of the sources it cited (else the first ones). */
    fun namesFrom(reply: String, sources: List<Source>): List<Pair<String, String>> {
        val cited = Regex("\\[(\\d{1,2})]").findAll(reply).map { it.groupValues[1].toInt() }.toSet()
        return sources.filter { it.n in cited }.ifEmpty { sources }
            .map { it.title.split(Regex("\\s+[-|–—]\\s+")).first().trim().take(70) to it.url }
            .filter { it.first.length >= 3 }.distinctBy { it.first.lowercase() }.take(3)
    }

    fun isSvg(url: String): Boolean = url.substringBefore('?').substringBefore('#').endsWith(".svg", ignoreCase = true)

    /** First picture of every item first, so the visible cells of the gallery show different items. */
    fun <T> interleave(lists: List<List<T>>): List<T> =
        (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }

    /** Decode down-scale factor; also bounds very wide / tall pictures, which could crash the canvas. */
    fun sampleFor(w: Int, h: Int, maxPx: Int): Int {
        var s = 1
        while (w / (s * 2) >= maxPx && h / (s * 2) >= maxPx) s *= 2
        while ((w.toLong() / s) * (h.toLong() / s) > maxPx.toLong() * maxPx * 4 || maxOf(w, h) / s > 4096) s *= 2
        return s
    }
}
