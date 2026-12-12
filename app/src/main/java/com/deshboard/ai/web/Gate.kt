package com.deshboard.ai.web

/**
 * Deterministic gates that sit in front of the model. A 2B model must not be the only thing deciding
 * whether files get downloaded, so "download mat karo" / "don't download" is handled here in code.
 */
object Gate {
    private val NEG = setOf(
        "mat", "na", "naa", "nahi", "nahin", "nhi", "nahii", "no", "not", "dont", "don't", "don’t", "do not", "never", "without",
        "bina", "binaa", "mana", "manaa", "band", "stop", "cancel", "ruk", "ruko", "avoid", "skip", "nope", "zarurat", "jarurat",
        "नहीं", "मत", "बिना", "मना"
    )

    private val DL = Regex("(download|downlod|dawnload|dwnload|downloade|डाउनलोड|डाउन्लोड)", RegexOption.IGNORE_CASE)
    private val CLAUSE_SPLIT = Regex("[.!?;,\\n]+|\\b(lekin|par|magar|but|however|phir|then|aur fir)\\b", RegexOption.IGNORE_CASE)
    private val WORD = Regex("[\\p{L}\\p{N}'’]+")

    private val HOWTO = Regex(
        "(kaise|kese|kaisey|how to|how do|how can|kya hai|kya hota|what is|meaning|matlab|kyun|kyu|why|kahan se|where to|steps|tarika)",
        RegexOption.IGNORE_CASE
    )
    private val DO_VERB = Regex(
        "\\b(kar|karo|kro|kardo|krdo|karde|kardena|karke|krke|karna|krna|kijiye|kijie|karwa|karva|kare)\\b|" +
            "\\b(please download|pls download|can you download|could you download|you download|go download|just download|now download|download (it|this|that|the|these|those|file|files|apk|pdf|zip|my|me)\\b)|" +
            "^\\s*(please\\s+)?download\\b(?!\\s+(link|links|url|urls|page|kaise|how|kya))|" +
            "(chahiye|chahie|chaiye|lena hai|le aao|save kar)",
        RegexOption.IGNORE_CASE
    )
    private val LINKISH = Regex("\\b(link|links|url|urls|page|website|site|source|batao|bata|dikhao|dikha|show|find|dhundo|dhoondo|search|list)\\b", RegexOption.IGNORE_CASE)
    private val EXPLICIT_SAVE = Regex("(download kar|download kr|downloads? (it|this|that|the|file|apk|pdf)|karke do|kar ke do|save kar)", RegexOption.IGNORE_CASE)

    private fun words(s: String): List<String> = WORD.findAll(s.lowercase()).map { it.value }.toList()

    /** True when a negation word sits close to [target] inside [clause] (before or after it). */
    private fun negatedNear(clause: String, target: Regex): Boolean {
        val w = words(clause)
        val idx = w.indices.filter { target.containsMatchIn(w[it]) }
        if (idx.isEmpty()) return false
        for (i in idx) {
            val from = maxOf(0, i - 4)
            val to = minOf(w.size - 1, i + 5)
            for (j in from..to) if (j != i && w[j] in NEG) return true
        }
        return false
    }

    private fun clauses(text: String): List<String> = text.split(CLAUSE_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }

    /**
     * True only for a clear, positive request to save a file ("ye apk download karo", "please download it").
     * False for negations, how-to questions and "just give me the download link".
     */
    fun allowDownload(text: String): Boolean {
        if (!DL.containsMatchIn(text)) return false
        for (c in clauses(text)) {
            if (!DL.containsMatchIn(c)) continue
            if (negatedNear(c, DL)) continue
            if (HOWTO.containsMatchIn(c) && !EXPLICIT_SAVE.containsMatchIn(c)) continue
            val strong = EXPLICIT_SAVE.containsMatchIn(c)
            if (!strong && LINKISH.containsMatchIn(c) && !DO_VERB.containsMatchIn(c)) continue
            if (DO_VERB.containsMatchIn(c)) return true
        }
        return false
    }

    /** True when the user told us not to use the internet / not to search ("search mat karo", "bina internet ke"). */
    fun forbidsWeb(text: String): Boolean {
        val key = Regex("(search|internet|web|google|online|net)", RegexOption.IGNORE_CASE)
        if (!key.containsMatchIn(text)) return false
        return clauses(text).any { c -> key.containsMatchIn(c) && negatedNear(c, key) }
    }

    private val SMALL_TALK = Regex(
        "^(hi+|hello+|hey+|hii+|helo|salam|assalam.*|namaste|namaskar|thanks?|thank you|shukriya|dhanyavaad|ok(ay)?|theek hai|thik hai|acha|accha|bye|good (morning|night|evening|afternoon)|gm|gn|kya haal.*|kaise ho.*|how are you.*|sup|yo)[!. ?]*$",
        RegexOption.IGNORE_CASE
    )

    /** Greetings and tiny messages never need tools; skipping them avoids loading tool prompts (slow on a phone). */
    fun wantsTools(text: String, hasAttachment: Boolean): Boolean {
        val t = text.trim()
        if (hasAttachment) return false
        if (t.length < 4) return false
        if (SMALL_TALK.matches(t)) return false
        if (forbidsWeb(t)) return false
        return true
    }

    private val URL_IN_TEXT = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    /**
     * When the user clearly says "download" and gives a direct file link (pdf, apk, zip ...), returns that link so the app can
     * save it itself instead of hoping a 2B model picks the right tool (round-2 bug R2-1).
     */
    fun directFileUrl(text: String): String? {
        if (!allowDownload(text)) return null
        for (m in URL_IN_TEXT.findAll(text)) {
            val u = Urls.clean(m.value) ?: continue
            if (Readable.fileExt(u) != null || Readable.isImageUrl(u)) return u
        }
        return null
    }

    private val REF = Regex("\\b(isko|ise|isse|usko|use|yeh|ye|wo|woh|it|this|that|pehla|pehli|first|wahi|same|haan|han|yes|ab|abhi|now)\\b", RegexOption.IGNORE_CASE)

    /**
     * "ab isko download karo" with no link of its own means the file card of the previous reply (round-5: the model refused with
     * a made-up \"security\" reason). Only short messages that point back (isko / ye / ab) count, never \"WhatsApp download karo\".
     */
    fun followUpDownload(text: String, lastCardUrl: String?): String? {
        if (lastCardUrl == null || URL_IN_TEXT.containsMatchIn(text)) return null
        if (words(text).size > 8 || !REF.containsMatchIn(text)) return null
        return if (allowDownload(text)) lastCardUrl else null
    }

    private val NEEDS_WEB = Regex(
        "(https?://|www\\.|\\b(news|khabar|latest|aaj|today|abhi|price|bhav|bhaav|score|weather|mausam|internet|google|search|download|link|live|current)\\b)",
        RegexOption.IGNORE_CASE
    )

    /** Message looks like it needs the internet (used to hint that web search is off / has no key). */
    fun needsWeb(text: String): Boolean = NEEDS_WEB.containsMatchIn(text)
}
