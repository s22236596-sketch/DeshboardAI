package com.deshboard.ai.web

/**
 * Search hits that are adult content are dropped before anything is shown or given to the model. Round 14: a question
 * about "the links you gave" was searched as the word "link" and the answer talked about a "secret hookup" and an
 * explicit story. A general assistant must not surface that, whatever the search engine returns.
 */
object Adult {
    private val RE = Regex(
        "\\b(porn\\w*|xxx|nsfw|erotic\\w*|hook-?ups?|sexting|onlyfans|escorts?|sex (?:story|stories|chat|video|videos|tape|cam)|" +
            "explicit (?:story|stories|content|sex)|adult (?:site|sites|content|video|videos)|18\\+)\\b",
        RegexOption.IGNORE_CASE
    )

    fun text(s: String): Boolean = s.isNotEmpty() && RE.containsMatchIn(s)
    fun hit(h: Tavily.Hit): Boolean = text(h.title) || text(h.url) || text(h.snippet)
}
