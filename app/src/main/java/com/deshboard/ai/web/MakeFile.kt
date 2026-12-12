package com.deshboard.ai.web

/** "file banao aur download do": the model writes the content, the app saves it as a real file. */
object MakeFile {
    data class Block(val lang: String, val body: String, val complete: Boolean)

    const val HINT = "\n\n(Ye app file bana kar Downloads me save karta hai. Poora file content ek hi ``` code block me likho, upar bas ek chhota vakya. Mana mat karo, link mat banao.)"

    private const val EXT = "txt|md|html|css|js|py|kt|java|json|csv|xml|sh|cpp|c|sql"
    private val I = RegexOption.IGNORE_CASE
    private val NAME = Regex("""[A-Za-z0-9_-]+\.($EXT)\b""", I)
    private val MAKE = Regex("""\b(bana\w*|bna\w*|create|make|generate|likh\w*)\b""", I)
    private val FILE = Regex("""\b(file|fill)\b""", I)
    private val SAVE = Regex("""\b(download|dwonlod|downlod|save)\b""", I)
    private val BACK = Regex("""\b(isko|ise|iski|is code|ye code|yeh|upar|this|it)\b""", I)
    private val NO = Regex("""\b(mat|nahi|nahin|dont|don't)\b""", I)
    private val BINARY = Regex("""\b(apk|zip|exe|mp3|mp4|video|photo|image|pdf|docx)\b""", I)
    private val LANG = Regex("""\b(html|python|csv|json|javascript|kotlin|java|markdown|text|css)\b""", I)

    fun refersBack(t: String) = BACK.containsMatchIn(t)

    fun wants(t: String, prevHasCode: Boolean): Boolean {
        if ("://" in t || NO.containsMatchIn(t) || BINARY.containsMatchIn(t)) return false
        val file = FILE.containsMatchIn(t) || NAME.containsMatchIn(t)
        if (file && MAKE.containsMatchIn(t)) return true
        return prevHasCode && refersBack(t) && (file || SAVE.containsMatchIn(t))
    }

    private fun extOf(lang: String): String = when (val l = lang.lowercase()) {
        "python" -> "py"
        "kotlin" -> "kt"
        "javascript" -> "js"
        "bash", "shell" -> "sh"
        "markdown" -> "md"
        "c++" -> "cpp"
        else -> if (l.matches(Regex(EXT))) l else "txt"
    }

    private fun asked(request: String): String? =
        NAME.find(request)?.groupValues?.get(1)?.lowercase() ?: LANG.find(request)?.value?.let { extOf(it) }

    /** Largest code block of the asked type, else the largest one. */
    fun extract(reply: String, request: String = ""): Block? {
        val parts = reply.split("```")
        val blocks = (1 until parts.size step 2).map { i ->
            Block(parts[i].substringBefore('\n', "").trim(), parts[i].substringAfter('\n').trimEnd(), i < parts.size - 1)
        }.filter { it.body.isNotBlank() }
        val want = asked(request)
        return blocks.filter { want != null && extOf(it.lang) == want }.maxByOrNull { it.body.length }
            ?: blocks.maxByOrNull { it.body.length }
    }

    fun name(request: String, lang: String): String =
        NAME.find(request)?.value ?: "file_${System.currentTimeMillis() / 1000}.${asked(request) ?: extOf(lang)}"
}
