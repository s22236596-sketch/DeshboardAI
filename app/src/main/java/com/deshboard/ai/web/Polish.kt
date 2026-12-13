package com.deshboard.ai.web

/**
 * Last clean-up of a finished web-tool reply (round-6 R6-3, R6-5, R6-7). A 2B model opens with "Main kar sakta hoon",
 * ends with "main read kar raha hoon, thoda time do" (nothing runs after the reply ends) and claims it cannot download.
 * Used only for replies where web tools were on, so stories and ordinary chat are never edited.
 */
object Polish {
    private val OPENER = Regex(
        "^\\s*(?:(?:hello|hi|oh no|ji|haan|zaroor|bilkul|theek hai|okay|ok)[!,.]+\\s*)?(?:main|mai)\\b([^.!?\\n]{0,110}?)" +
            "\\b(?:sakta|sakti|deta|deti) (?:hoon|hun|hu)\\b\\s*[.!:]+\\s*",
        RegexOption.IGNORE_CASE
    )
    private val NEGATION = Regex("\\b(nahi|nahin|nhi|not|na)\\b", RegexOption.IGNORE_CASE)

    private val WAIT = Regex("\\b(thoda (sa )?(time|intezaar|intezar|wait|samay) (do|dein|dijiye|karo|karein|kijiye)|ek (second|minute) (do|dein|dijiye)|please wait)\\b", RegexOption.IGNORE_CASE)
    private val PROMISE = Regex(
        "\\b(search|read|check|padh|dhoondh|dhundh|dhund|open)\\b[^.!?\\n]*\\b(raha hoon|rahi hoon|karunga|karungi|karta hoon|karti hoon|" +
            "karke dekhta hoon|kar ke dekhta hoon|karke dekhti hoon|karke batata hoon|karke batati hoon)\\s*[.!:…]*\\s*$",
        RegexOption.IGNORE_CASE
    )
    private val CANT_DOWNLOAD = Regex(
        "(\\b(main|mai)\\b[^.!?\\n]*\\bdownload\\b[^.!?\\n]*\\b(nahi|nahin|nhi)\\b[^.!?\\n]{0,20}\\b(sakt|paa?t)|\\b(main|mai)\\b[^.!?\\n]*\\bdownload (nahi|nahin|nhi) kar (sakt|paa?t|paung)|\\bI (can(no|')t|am (not able|unable) to) (directly )?download)",
        RegexOption.IGNORE_CASE
    )
    private val ASKS = Regex(
        "kya (tum|aap)\\b[^?\\n]*\\b(search|dhoond\\w*|dhund\\w*|check|khol\\w*)[^?\\n]*\\?|" +
            "\\b(search|dhoondh?|check) (karun|karoon|karu|kar du|kar doon)\\b|\\b(kaunsa|kaunse|kis) (platform|tarika|tarike|jagah)\\b|" +
            "\\bdownload karna chahte\\b|\\b(check|search) (karta|karti) (hoon|hu)\\b",
        RegexOption.IGNORE_CASE
    )

    /** The model asked for permission or only promised, instead of doing the job. */
    fun stalls(text: String): Boolean = ASKS.containsMatchIn(text) || (text.length < 250 && PROMISE.containsMatchIn(text.trim())) || deflects(text)

    private val DEFLECT = Regex(
        "(\\b(aapko|aap ko|tumhe|tum ko)\\b[^.!?\\n]{0,50}\\b(check|dekh\\w*|search|dhoond\\w*|dhundh\\w*)\\b[^.!?\\n]{0,25}\\b(padega|padegi|hoga|hogi)\\b|" +
            "\\bkya (aap|tum) (kisi|kis) (khaas|specific|particular)\\b)",
        RegexOption.IGNORE_CASE
    )
    private val HOW_TO_STEP = Regex("\\b(settings?|menu|option|button|app me|phone me|screen)\\b", RegexOption.IGNORE_CASE)

    /** Round 15: "yeh toh aapko game mein check karna padega ... Kya aap kisi specific game ke baare mein pooch rahe ho?" instead of an answer. */
    fun deflects(text: String): Boolean = !text.contains("```") && DEFLECT.containsMatchIn(text.take(300)) && !HOW_TO_STEP.containsMatchIn(text.take(300))

    private val CANT_WEB = Regex(
        "((search|internet|browse)[^.!?\\n]*\\b(nahi|nahin|nhi) (kar (sakt|paa?t|paung)|sakt)|\\bI (can(no|')t|am (not able|unable) to) (directly )?(browse|search|access the internet))",
        RegexOption.IGNORE_CASE
    )

    /** The model claims it cannot go online although web tools are on: the app then searches by itself. */
    fun webRefusal(text: String): Boolean = CANT_WEB.containsMatchIn(text)

    const val NOTHING = "Ye jaankari abhi nahi mil payi. Sawal thoda saaf karke dobara poochho."

    /** Splits after ., ! or ? followed by a space, and at line breaks; joining the pieces gives the text back. */
    private fun sentences(s: String): List<String> = s.split(Regex("(?<=[.!?…]\\s)|(?<=\\n)"))

    private fun stripOpener(text: String): String {
        var out = text
        repeat(2) {
            val m = OPENER.find(out) ?: return out
            if (NEGATION.containsMatchIn(m.value)) return out
            val rest = out.substring(m.range.last + 1)
            if (rest.isBlank()) return out
            out = rest
        }
        return out
    }

    private fun fixSentences(part: String): String {
        return sentences(part).joinToString("") { s ->
            val tail = s.takeLastWhile { it.isWhitespace() }
            val body = s.dropLast(tail.length)
            when {
                body.isBlank() -> s
                CANT_DOWNLOAD.containsMatchIn(body) -> ""
                WAIT.containsMatchIn(body) || PROMISE.containsMatchIn(body) -> if ('\n' in tail) tail else ""
                else -> s
            }
        }
    }

    fun reply(text: String): String {
        if (text.isBlank()) return text
        // Code blocks are never touched.
        val cleaned = stripOpener(text).split("```").mapIndexed { i, p -> if (i % 2 == 1) p else fixSentences(p) }.joinToString("```")
        val out = cleaned.replace(Regex("\\n{3,}"), "\n\n").trim()
        return out.ifBlank { NOTHING }
    }
}
