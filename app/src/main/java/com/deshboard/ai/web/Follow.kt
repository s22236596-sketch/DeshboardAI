package com.deshboard.ai.web

/**
 * Round 14: after a list of links the user asked "Are jo link diye ho uski baat kya hai" and "Ye kya hai". The word "link"
 * started a brand new web search, and the answer was about "sneaky link" slang. A message that points at the previous
 * reply is answered from that reply (and the sources it had), with no new search.
 */
object Follow {
    private val I = RegexOption.IGNORE_CASE
    private val WORD = Regex("""[\p{L}\p{M}\p{N}']+""")
    private val REF_NOUN = Regex(
        """\b(jo|ye|yeh|is|in|un|upar|ooper|pichle|pehle|abhi)\s+(?:\w+\s+)?(links?|urls?|results?|websites?|sites?|pages?|jawab|answer|reply|list|sources?)\b""", I
    )
    private val REF_THIS = Regex(
        """^(?:(?:are|arre|arey|oye|bhai|yaar|to|toh|aur|ab|achha|accha|acha|matlab|mtlb)\s+)*(?:ye|yeh|ise|isko|iska|iski|iske|isme|ispe)\b""", I
    )
    private val QUESTION = Regex("""\b(kya|kyu|kyun|kaise|kaun|kon|matlab|mtlb|baat|samjhao|samjha|explain|meaning|bata|batao|bolo)\b""", I)
    private val REQUEST = Regex("""\b(do|dedo|de|dena|bhejo|chahiye|chahie|dijiye|kholo|open|download|save|search|dhundo|dhoondo|dhundh\w*)\b""", I)

    /** [hasPrev]: there is an earlier reply of the assistant in this chat. */
    fun aboutPrevious(text: String, hasPrev: Boolean): Boolean {
        val t = Actions.fix(text).trim().trimEnd('.', '!', '?', '।')
        if (!hasPrev || t.isEmpty() || "://" in t || WORD.findAll(t).count() > 14) return false
        if (REQUEST.containsMatchIn(t)) return false
        return REF_NOUN.containsMatchIn(t) || (REF_THIS.containsMatchIn(t) && QUESTION.containsMatchIn(t))
    }

    fun prompt(question: String, prevReply: String, sources: List<Source>): String {
        val list = sources.take(6).joinToString("\n") {
            "[${it.n}] ${it.title.take(80)} - ${it.url}" + (if (it.snippet.isNotBlank()) " - " + it.snippet.replace('\n', ' ').take(140) else "")
        }
        return question + "\n\n(User tumhare pichle jawab ke baare me pooch raha hai, kisi naye topic ke baare me nahi. " +
            "Naya internet search ya tool mat chalao. Pichla jawab:\n" + prevReply.take(700) +
            (if (list.isNotEmpty()) "\n\nUs jawab ke links:\n$list" else "") +
            "\n\nSirf isi ke aadhaar par 2-4 chhote lines me samjhao: har link kis baare me hai (naam se), aur agar ye sawal ke kaam ke nahi hain " +
            "to saaf bolo. Koi naya link ya fact mat banao.)"
    }

    private val PRONOUN = setOf("mere", "mera", "meri", "tere", "tera", "teri", "uske", "iske", "unke", "inke", "aapke", "aapka", "tumhare", "tumhara", "kiske", "hamare", "sabke")
    private val CLAR = Regex(
        """^(?:(?:aur|to|toh|ab|are|arre|matlab)\s+)*(\p{L}+)\s+(?:ke|ka|ki)\s+(?:bade|bare|baare|baray|liye|lie)(?:\s+(?:me|mein))?$""", I
    )
    private val QWORD = Regex("""\b(kya|kaun|kon|kab|kitne|kitni|kaise|kyu|kyun|kahan|kaunsa|how|what|which|when|who)\b|\?""", I)

    /**
     * Round 15: "Pokemon ke kitne session hai" then "Anime ke bade me". The second message only says which kind of Pokemon;
     * alone it is answered with a question back. Joined to the question before it, it can be searched.
     */
    fun clarify(text: String, earlier: List<String>): String? {
        val t = Actions.fix(text).trim().trimEnd('.', '!', '?', '।')
        if ("://" in t || WORD.findAll(t).count() > 7) return null
        val noun = CLAR.find(t)?.groupValues?.get(1) ?: return null
        if (noun.lowercase() in PRONOUN) return null
        val prev = earlier.lastOrNull { e -> WORD.findAll(e).count() >= 3 && CLAR.find(Actions.fix(e).trim().trimEnd('.', '!', '?', '।')) == null } ?: return null
        if (!QWORD.containsMatchIn(prev)) return null
        return if (prev.contains(noun, ignoreCase = true)) prev else "$prev ${noun.lowercase()}"
    }

    private val URL = Regex("""https?://\S+""", I)
    private val CITE = Regex("""\[\d{1,2}]""")

    /** True when the reply is only links and [n] marks (a small model pasting search results without a word). */
    fun bareLinks(text: String): Boolean {
        val t = text.trim()
        if (!URL.containsMatchIn(t)) return false
        val rest = CITE.replace(URL.replace(t, " "), " ").replace(Regex("""[\s\-–—•*:;,.()]+"""), " ").trim()
        return rest.count { it.isLetter() } < 14
    }

    /** The reply the app writes itself when the model gave only bare links: each page by name, with its own link. */
    fun sourceList(sources: List<Source>): String =
        "Ye pages mile:\n" + sources.take(6).joinToString("\n") {
            "- [" + it.title.take(70).replace("[", "(").replace("]", ")") + "](" + it.url + ")" +
                (if (it.snippet.isNotBlank()) " - " + it.snippet.replace('\n', ' ').take(90) else "")
        } + "\n\nInme se kisi ke baare me poochna ho to bolo. Seedhi file chahiye to batao kya download karna hai, main download page dhoondhunga."
}
