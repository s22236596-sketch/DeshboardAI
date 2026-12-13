package com.deshboard.ai.web

import kotlin.math.ceil

/**
 * Round 15: the model window is small (4096 tokens when the 6144 start failed, else 6144 / 5120) and the app only counted
 * characters of files. A project zip with pictures came to 11527 tokens and the engine answered
 * "Input token ids are too long ... 11527 >= 4096", which the app then showed raw. Here the window is counted for real:
 * what the files may take is worked out from what is left, and a prompt that still does not fit is cut, never sent.
 */
object Budget {
    /** Hinglish and code are about 2.5 characters per token. Rounded the safe way. */
    const val CHARS_PER_TOKEN = 2.5
    /** One picture / video frame / PDF page image costs this many tokens in the window (a safe guess). */
    const val IMAGE_TOKENS = 400
    /** Room kept for the answer. */
    const val OUT_RESERVE = 800
    const val OVERHEAD = 120

    fun tokens(chars: Int): Int = ceil(chars / CHARS_PER_TOKEN).toInt()

    data class Fit(val chars: Int, val images: Int)

    /** How much text and how many pictures the attached files may take, so that system + history + files + question + answer fit [ctx]. */
    fun forAttachments(ctx: Int, systemChars: Int, historyChars: Int, questionChars: Int, modeChars: Int, modeImages: Int, modeHistoryChars: Int): Fit {
        val free0 = ctx - OUT_RESERVE - tokens(systemChars) - tokens(questionChars) - OVERHEAD
        // Files get at most 70% of what is left; the rest stays for the chat history (which is cut first when space is short).
        val share = (free0 * 0.7).toInt().coerceAtLeast(300)
        val hist = tokens(minOf(historyChars, modeHistoryChars))
        val room = if (free0 - hist >= 300) maxOf(share, free0 - hist) else share
        val images = minOf(modeImages, room / 2 / IMAGE_TOKENS).coerceAtLeast(if (room >= IMAGE_TOKENS + 300) 1 else 0)
        val textTokens = room - images * IMAGE_TOKENS
        val chars = minOf(modeChars, (textTokens * CHARS_PER_TOKEN).toInt()).coerceAtLeast(600)
        return Fit(chars, images)
    }

    /** Keeps the start and the end (the question is at the end) and cuts the middle. */
    fun trimPrompt(prompt: String, maxChars: Int): String {
        if (prompt.length <= maxChars) return prompt
        val mark = "\n...[beech ka hissa model ki limit ke kaaran kaata gaya]...\n"
        val keep = (maxChars - mark.length).coerceAtLeast(200)
        val head = (keep * 0.65).toInt()
        return prompt.take(head) + mark + prompt.takeLast(keep - head)
    }

    private val NUMS = Regex("""(\d{3,6})\s*>=?\s*(\d{3,6})""")

    /** "... tokens allowed: 11527 >= 4096" -> (11527, 4096). */
    fun overflowNumbers(msg: String?): Pair<Int, Int>? {
        val m = NUMS.find(msg ?: return null) ?: return null
        return (m.groupValues[1].toIntOrNull() ?: return null) to (m.groupValues[2].toIntOrNull() ?: return null)
    }
}
