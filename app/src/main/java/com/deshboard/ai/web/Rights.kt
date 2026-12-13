package com.deshboard.ai.web

import java.net.URLEncoder

/**
 * Round 14: "Naruto ka ek episode download karo" sent the model to article sites about pirate downloads and it dumped five
 * bare links. Episodes, movies and series, and cracked / mod / leaked files, are copyrighted: the app does not go looking
 * for unofficial copies. It says so in one short answer and points to where the title can be watched legally instead.
 * Public-domain / Creative-Commons titles, apps, PDFs and files the user owns are never blocked.
 */
object Rights {
    private val I = RegexOption.IGNORE_CASE
    private val WORD = Regex("""[\p{L}\p{M}\p{N}.'-]+""")
    private val DL = Regex("""(\bdownload\w*|\btorrent\w*|डाउनलोड)""", I)
    private val NEG = Regex("""\b(mat|nahi|nahin|nhi|na|dont|don't|not|never)\b""", I)
    private val MEDIA = Regex(
        """\b(episodes?|ep\.? ?\d+|seasons?|web ?series|series|movies?|films?|full movie|bluray|blu-ray|dvdrip|webrip|hdrip|480p|720p|1080p|dubbed|dual audio|torrents?)\b""", I
    )
    private val PIRACY = Regex("""\b(cracked?|crack|mod apk|premium apk|pro apk|unlocked apk|pirated|keygen|leaked)\b""", I)
    /** Words that show the thing is a program or a document, not a video. */
    private val NOT_VIDEO = Regex(
        """\b(player|maker|editor|converter|downloader|software|launcher|app|apps|apk|pdf|notes|book|ebook|wallpapers?|posters?|images?|photos?|fonts?|themes?|ppt|slides|paper|papers|ringtones?|songs?|lyrics|tutorials?)\b""", I
    )
    private val ALLOW = Regex(
        """\b(public domain|creative commons|cc0|open movie|blender foundation|big buck bunny|sintel|tears of steel|sample video|test video|dummy|own|meri|mera|apni|apna)\b""", I
    )
    private val FILL = setOf(
        "download", "downloads", "karo", "kar", "do", "kro", "krdo", "kardo", "dekho", "dekh", "website", "site", "pe", "par", "per", "me", "mein",
        "ka", "ki", "ke", "ek", "one", "please", "plz", "pls", "mujhe", "chahiye", "de", "dena", "dedo", "anime", "hindi", "english", "hd", "free",
        "full", "online", "se", "wala", "wali", "aur", "and", "the", "a", "ko", "hai", "mera", "meri", "episode", "movie", "film", "series"
    )

    data class Block(val kind: String, val title: String)

    fun check(text: String): Block? {
        val t = Actions.fix(text).trim()
        if (t.isEmpty() || "://" in t || WORD.findAll(t).count() > 22) return null
        if (!DL.containsMatchIn(t) || ALLOW.containsMatchIn(t) || NEG.containsMatchIn(t)) return null
        val piracy = PIRACY.containsMatchIn(t)
        val media = MEDIA.containsMatchIn(t) && !NOT_VIDEO.containsMatchIn(t)
        if (!piracy && !media) return null
        return Block(if (piracy) "piracy" else "media", title(t))
    }

    private fun title(t: String): String =
        WORD.findAll(MEDIA.replace(PIRACY.replace(t, " "), " ")).map { it.value.trim('.', '\'', '-') }
            .filter { it.isNotEmpty() && it.lowercase() !in FILL && !it.all { c -> c.isDigit() } }.joinToString(" ").take(60)

    fun reply(b: Block): String {
        if (b.kind == "piracy") {
            return "Cracked, mod ya leaked (piracy wali) file main download nahi karunga: ye copyright ke khilaf hai aur aksar isme malware bhi hota hai. " +
                "Asli app Play Store ya developer ki official site se milti hai. Bolo \"Play Store par <app ka naam> search karo\" aur main asli result la dunga."
        }
        val name = b.title.ifBlank { null }
        val head = (if (name != null) "\"$name\"" else "Ye video") +
            " ke episode / movie unofficial sites se download karne me copyright (piracy) ka masla hota hai, isliye main aisi download nahi dunga."
        val legal = "Legal tareeka: official streaming app ya site par dekho; kai par subscription ke saath offline download bhi milta hai."
        val link = if (name != null) {
            "\n\nKahan legally dekh sakte ho, ye yahan dikhta hai: [JustWatch par \"$name\"](https://www.justwatch.com/in/search?q=" +
                URLEncoder.encode(name, "UTF-8") + ")"
        } else ""
        return "$head\n\n$legal$link"
    }
}
