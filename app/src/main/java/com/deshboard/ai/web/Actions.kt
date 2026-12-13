package com.deshboard.ai.web

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock

/** Phone jobs the app does itself, because a small model only talks about them. */
object Actions {
    data class Alarm(val hour: Int, val minute: Int, val note: String)
    data class FromReply(val save: String?, val open: String?)

    private val I = RegexOption.IGNORE_CASE
    private fun re(p: String) = Regex(p, I)

    fun fix(t: String) = t.replace(re("""\b(dwonlod|dwonload|downlod|downlode|donwload|donwlod|dwnload|dwnlod|dawnload|dawnlod|donload|donlod|dowload|dowlod|downlaod|doanload)\b"""), "download").replace(re("""\bksro\b"""), "karo")

    fun alarm(t: String, nowH: Int, nowM: Int): Alarm? {
        if (!re("""yaad (rakh|dila)|remind|alarm""").containsMatchIn(t)) return null
        val m = re("""\b(\d{1,2})(?:[:.](\d{2}))?\s*(baje|bje|am|pm)\b""").find(t) ?: return null
        var h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toIntOrNull() ?: 0
        if (h > 23 || min > 59) return null
        val s = m.groupValues[3].lowercase()
        val night = re("""\braat\b""").containsMatchIn(t)
        val am = s == "am" || re("""\b(subah|savere)\b""").containsMatchIn(t) || (night && h in 1..4)
        val pm = !am && (s == "pm" || night || re("""\b(shaam|sham|dopahar)\b""").containsMatchIn(t))
        if (h in 1..12) h = when {
            am -> h % 12
            pm -> h % 12 + 12
            else -> listOf(h % 12, h % 12 + 12).minByOrNull { (it * 60 + min - nowH * 60 - nowM + 1439) % 1440 }!!
        }
        val note = t.replace(m.value, "").replace(re("""\b(mujhe|yaad|rakhna|rakh|dilana|dila|dena|alarm|laga|do|remind me)\b"""), "").replace(re("""\s+"""), " ").trim()
        return Alarm(h, min, note.ifBlank { "Reminder" })
    }


    private val NAME_STOP = setOf("hai", "h", "he", "hain", "hu", "hoon", "yaad", "rakhna", "rakho", "rakh", "aur", "or", "and", "please", "plz", "pls", "save", "kar", "karo", "kr", "mujhe", "main", "mai", "i")
    private val NAME_BAD = setOf("kya", "kaun", "kon", "what", "whats", "who", "batao", "bolo", "bata", "yaad", "kaise", "kab")

    /** "Mera naam Shahnawaz hai yaad rakhna": the app keeps the name itself, so nobody promises memory that does not exist. */
    fun name(t: String): String? {
        if ("?" in t) return null
        val m = re("""\b(?:mera|mara|my)\s+(?:naam|nam|name)\b(.*)""").find(t) ?: return null
        val take = ArrayList<String>()
        for (w in re("""\p{L}+""").findAll(m.groupValues[1]).map { it.value }) {
            val l = w.lowercase()
            if (take.isEmpty() && l in setOf("is", "h", "hai", "he")) continue
            if (l in NAME_STOP || take.size >= 2) break
            if (take.isEmpty() && l in NAME_BAD) return null
            take.add(l.replaceFirstChar { it.uppercase() })
        }
        return take.joinToString(" ").takeIf { it.length in 2..30 }
    }

    /** The model's window was already full before it could answer ("Not enough space left in the context window"). */
    fun isOverflow(msg: String?): Boolean = msg != null && re("""context window|not enough space left|token ids are too long|maximum number of tokens""").containsMatchIn(msg)

    private val URL = re("""https?://(?:[^\s()<>\[\]"*`]|\([^\s()]*\))+""")

    /** "3 no line file me save karo", "GitHub link pe le jao": both work on the previous reply. */
    fun fromReply(t: String, text: String, full: String): FromReply? {
        if ("://" in t) return null
        val n = re("""\b(\d{1,2})\s*(no|number|nambar|wali|vali|rd|th|nd|st)\b""").find(t)?.groupValues?.get(1)?.toInt()
        val wantSave = re("""\b(save|likh do)\b""").containsMatchIn(t) && re("""\b(file|fill)\b""").containsMatchIn(t) &&
            !re("""\b(banao|bana|create|generate|mat|nahi)\b""").containsMatchIn(t) &&
            (n != null || re("""\b(ye|yeh|isko|ise|is|upar|line|link)\b""").containsMatchIn(t))
        val wantOpen = re("""\b(le jao|le chalo|khol\w*|open)\b""").containsMatchIn(t) && re("""\b(link|line|github|site|page)\b""").containsMatchIn(t)
        if (!wantSave && !wantOpen) return null
        val urls = URL.findAll(full).map { it.value.trimEnd('.', ',') }.distinct().toList()
        val lines = text.lines().filter { it.isNotBlank() }
        val save = if (!wantSave) null else when {
            n != null -> lines.firstOrNull { it.trimStart().startsWith("$n.") } ?: lines.getOrNull(n - 1)
            re("""\blink\b""").containsMatchIn(t) && urls.isNotEmpty() -> urls.joinToString("\n")
            else -> text
        }
        val words = t.lowercase().split(' ').filter { it.length > 3 && it !in listOf("link", "line", "page", "site", "kholo", "open", "save", "file", "fill") }
        val open = if (!wantOpen) null else urls.firstOrNull { u -> words.any { it in u.lowercase() } } ?: urls.firstOrNull()
        return if (save == null && open == null) null else FromReply(save, open)
    }

    fun appToGet(t: String): String? {
        if ("://" in t || !Gate.allowDownload(t) || Hub.want(t) != null) return null
        val w = re("[a-z0-9]+").findAll(t.lowercase()).map { it.value }.toList()
        val name = w - "download karo kar kr kardo krdo do de dena please plz mujhe apk app ka ko latest bhai yaar ek mere liye".split(' ').toSet()
        val no = "isko ise ye yeh wo woh usko file pdf link image photo video song gana gemma it this that ab haan page model".split(' ')
        return if (w.size <= 8 && name.size in 1..2 && name.none { it in no }) name.joinToString(" ") else null
    }

    private fun termux(): Models.M = try {
        val c = java.net.URL("https://api.github.com/repos/termux/termux-app/releases/latest").openConnection()
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        val url = Regex("""https://github\.com/termux/termux-app/releases/download/[^"]+arm64-v8a\.apk""")
            .find(c.getInputStream().bufferedReader().readText())!!.value
        Models.M("Termux", url.substringAfterLast('/'), "", url)
    } catch (_: Exception) {
        val f = "termux-app_v0.118.3+github-debug_arm64-v8a.apk"
        Models.M("Termux", f, "", "https://github.com/termux/termux-app/releases/download/v0.118.3/$f")
    }

    private fun show(ctx: Context, i: Intent) = ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun run(ctx: Context, a: Alarm?, r: FromReply?): String = try {
        when {
            a != null -> {
                show(ctx, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, a.hour).putExtra(AlarmClock.EXTRA_MINUTES, a.minute)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, a.note).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                "⏰ %02d:%02d ka alarm Clock app ko bhej diya: %s. Ek baar Clock app me check kar lo.".format(a.hour, a.minute, a.note)
            }
            r != null -> listOfNotNull(
                r.save?.let { Downloader.saveReply(ctx, "note.txt", MakeFile.Block("text", it, true)) },
                r.open?.let { show(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(it))); "Browser me khol diya: $it" }
            ).joinToString("\n\n")
            else -> Models.reply(ctx, listOf(termux()), true)
        }
    } catch (t: Exception) {
        "Ye kaam nahi ho paya: ${t.message}"
    }
}
