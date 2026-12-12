package com.deshboard.ai.web

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment

/** Gemma .litertlm files: exact links, so the small model never has to guess them. */
object Models {
    data class M(val name: String, val file: String, val gb: String, val url: String)
    private fun m(s: String, gb: String) = M("Gemma 4 $s", "gemma-4-$s-it.litertlm", gb,
        "https://huggingface.co/litert-community/gemma-4-$s-it-litert-lm/resolve/main/gemma-4-$s-it.litertlm")
    private val E2B = m("E2B", "2.6 GB")
    private val E4B = m("E4B", "3.7 GB")

    private val I = RegexOption.IGNORE_CASE
    private val GEMMA = Regex("""\b[gj]e[nm]{1,3}a\b""", I)
    private val WANT = Regex("""\b(download|dwonlod|downlod|link|lagau\w*|lagana)\b""", I)
    private val LAGA = Regex("""\b(lagau\w*|lagana)\b""", I)
    private val OTHER = Regex("""\b(news|khabar|paper|blog)\b""", I)
    // Only the two files this app ships links for; "gemma 3 1b gguf" must be searched, not answered with Gemma 4.
    private val ANOTHER = Regex("""\b(gguf|ollama|qwen|llama|phi|mistral|deepseek|smollm)|gemma[- ]?[123](?!\s?b)\b|\b(270m|1\s?b|3\s?b|12\s?b|27\s?b|31\s?b)\b""", I)

    private fun size(t: String): List<M>? = when {
        Regex("""\be?4\s?b\b""", I).containsMatchIn(t) -> listOf(E4B)
        Regex("""\be?2\s?b\b""", I).containsMatchIn(t) -> listOf(E2B)
        else -> null
    }

    fun pick(text: String, earlier: List<String>): List<M>? {
        if (!WANT.containsMatchIn(Actions.fix(text)) || OTHER.containsMatchIn(text) || "://" in text || ANOTHER.containsMatchIn(text)) return null
        val before = earlier.lastOrNull { GEMMA.containsMatchIn(it) }
        if (!GEMMA.containsMatchIn(text) && (before == null || !(LAGA.containsMatchIn(text) || Gate.isBareCommand(text)))) return null
        return size(text) ?: before?.let { size(it) } ?: listOf(E2B, E4B)
    }

    fun reply(ctx: Context, list: List<M>, start: Boolean): String {
        val links = list.joinToString("\n") { "- [${it.name} ${if (it.file.endsWith(".apk")) "APK (official GitHub)" else "model, ${it.gb} (.litertlm)"}](${it.url})" }
        var note = "Jo chahiye uske link par tap karo, ya likho \"gemma 4b download karo\"."
        if (start && list.size == 1) note = try {
            val m = list[0]
            val dm = ctx.getSystemService(DownloadManager::class.java)
            val active = DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PAUSED
            var running = false
            dm.query(DownloadManager.Query().setFilterByStatus(active)).use { c ->
                while (c.moveToNext()) if (c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) == m.url) running = true
            }
            if (!running) dm.enqueue(
                DownloadManager.Request(Uri.parse(m.url)).setTitle(m.file)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "DeshboardAI/${m.file}")
            )
            (if (running) "Ye download pehle se chal raha hai." else "Download shuru ho gaya, notification me progress dekho.") +
                if (m.file.endsWith(".apk")) " Poora hone par notification par tap karke install karo." else " Poora hone par Modules me jaakar Download/DeshboardAI/${m.file} import karo."
        } catch (t: Throwable) {
            "Download shuru nahi ho paya (${t.message}). Link par tap karke browser se lo."
        }
        return (if (list.size == 1) "Ye lo ${list[0].name} ka official download link:" else "Ye lo download links:") + "\n\n$links\n\n$note"
    }
}

/** A tool call that came out as plain text instead of being run. */
object ToolLeak {
    private val CALL = Regex("""(?:<\|tool_call>)?(?:call:)?\b([a-z_]{3,30})\{(\w+):<\|"\|>(.*?)<\|"\|>[^}]*\}(?:<tool_call\|>)?""", RegexOption.DOT_MATCHES_ALL)
    private val PARTIAL = Regex("""(?:<\|tool_call>)?(?:call:)?\b[a-z_]{3,30}\{\w+:<\|.*$""", RegexOption.DOT_MATCHES_ALL)
    private val TOKEN = Regex("""<\|?tool_call\|?>""")

    fun parse(s: String): Triple<String, String, String>? =
        CALL.find(s)?.let { Triple(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }

    fun strip(s: String): String = s.replace(CALL, "").replace(PARTIAL, "").replace(TOKEN, "")
}
