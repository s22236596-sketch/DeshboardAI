package com.deshboard.ai.web

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The clock and "what can you do" are answered by the app. A 2B model does not know what this app can do (it once promised
 * to "execute commands" in Termux and to make PDFs) and may invent the time, so these answers are fixed text from code.
 */
object Self {
    private val I = RegexOption.IGNORE_CASE
    private val WORD = Regex("[\\p{L}\\p{N}']+")
    private fun words(s: String) = WORD.findAll(s.lowercase()).map { it.value }.toList()

    // ---------------------------------------------------------------- clock

    private val CLOCK_KEY = setOf("time", "date", "tarikh", "tareekh", "taareekh", "baje", "bajey", "din", "day", "samay", "waqt", "wakt")
    private val CLOCK_FILL = (
        "abhi aaj ka ki ke kya hai ho raha rha rahi hain batao bata do de dena please pls plz mujhe tell me what is the todays today's " +
            "today now current kitne kitna hue hua hoga tum aap yaar bhai ji sir"
        ).split(' ').toSet()

    /** Only a short message made of clock words: "time batao", "aaj kya din hai". "kal ka din" or "time table" go to the model. */
    fun clock(text: String, now: ZonedDateTime): String? {
        val w = words(text)
        if (w.isEmpty() || w.size > 7 || w.none { it in CLOCK_KEY } || !w.all { it in CLOCK_KEY || it in CLOCK_FILL }) return null
        val date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
        val time = now.format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH))
        return "Abhi $time ho raha hai, $date (${now.zone.id}). Ye aapke phone ki ghadi ka time hai."
    }

    // ---------------------------------------------------------------- abilities

    const val CAN_LIST = "- Internet par search karna aur web page padhna (news, price, mausam, products, links)\n" +
        "- Play Store, YouTube, GitHub, F-Droid, Amazon jaisi site par search karna (\"play store par VLC search karo\") aur site app ke browser me kholna\n" +
        "- Images dhoondhna aur chat me dikhana\n" +
        "- Kisi app ya AI model ka download page dhoondhna, file phone ke Downloads/DeshboardAI me save karna, aur chal rahe download ko cancel karna\n" +
        "- Photo, video (kuch frames), PDF, zip, docx / xlsx / pptx aur text file attach karke unke baare me poochna (photo / video dekhne ke liye vision wala model, jaise Gemma, chahiye)\n" +
        "- Text ya code ki file banakar save karna (txt, md, html, css, js, py, kt, java, json, csv, xml, sh, cpp, c, sql)\n" +
        "- Calculation, abhi ka time / date batana, alarm lagana\n" +
        "- Code likhna, samjhana, sawalon ke jawab dena"

    const val CANNOT = "Ye nahi kar sakta: Termux ya phone ka control (commands khud chalana), purani file ya project edit karna, " +
        "PDF / PNG / DOCX / APK / video jaisi file banana, call / SMS, app install ya settings badalna. " +
        "Copyrighted episode / movie ya cracked / mod / leaked file ki piracy wali download bhi nahi dunga (legal jagah batata hoon)."

    const val TERMUX_NOTE = "Termux ke liye main commands likh kar de sakta hoon, jo aap khud chalaoge. Agar chahiye ki AI khud Termux chalaye, " +
        "to uske liye alag tool (jaise MCP ya SSH) jodna padega, jo is app me abhi nahi hai."

    val CAN_TEXT = "Is app me main ye kar sakta hoon:\n$CAN_LIST\n\n$CANNOT\n$TERMUX_NOTE"
    val CONTROL_TEXT = "Seedha jawab: is app me Termux ya phone ka control nahi hai, isliye main khud commands nahi chala sakta.\n\n" +
        "Jo kar sakta hoon:\n$CAN_LIST\n\n$CANNOT\n$TERMUX_NOTE"
    val NOT_SUPPORTED = "PDF, PNG / JPG image, DOCX / Excel, video / audio, APK / ZIP jaisi file banana ya badalna is app me abhi nahi hota.\n\n" +
        "Main text ya code ki file bana kar Downloads/DeshboardAI me save kar sakta hoon (txt, md, html, css, js, py, kt, java, json, csv, xml, sh, cpp, c, sql). " +
        "Jaise HTML file bana doon, jise browser me khol kar PDF ya print kar sakte ho."

    /** Short truth for the model's system prompt, so even a free answer cannot promise what the app does not have. */
    const val PROMPT = " You are NOT connected to Termux, a shell, or the phone's files and settings. You cannot run commands, edit existing files, " +
        "create PDF, PNG, DOCX or APK files, call, text, install apps or change settings; never say or imply that you can or will 'execute' something. " +
        "What you can do (only through the tools you are given): search the web and read pages, search sites like the Play Store, find and show pictures, " +
        "find download pages and save files, save text or code files, read attached photos / videos / PDFs / zips (a vision model is needed for pictures), " +
        "calculate, tell the time, set alarms. You never download pirated episodes, movies or cracked files. If asked about your abilities, list only these."

    private val YOU = Regex("\\b(tum|tu|aap|tumhe|tumko|tumhari|tumhare|aapki|aapke|you|your)\\b", I)
    private val WHAT = Regex(
        "(kya\\s*kya|kitne\\s+(?:kaam|tarah|tarike)|what\\s+(?:all\\s+)?can\\s+you|what\\s+do\\s+you\\s+do|(?:tum|aap|tu)\\s+kya\\s+(?:kar|kr)|capabilit\\w*|abilities|khasiyat|features)", I
    )
    private val FEATURE = Regex("(capabilit\\w*|abilities|khasiyat|features)", I)
    private val CAN = Regex("(?:kar|kr)\\s*(?:sakt\\w*|pa\\w*|lo\\w*)|sakt[aei]\\s+h\\w*|can\\s+you|kaam", I)
    private val SHELL = Regex("\\b(termux|shell|terminal|ssh|adb|root access|mcp)\\b", I)
    private val CTL_VERB = Regex("\\b(control|use|access|chala\\w*|run|execute|connect|operate|manage)\\w*", I)
    private val GIVE = Regex("(dunga|doonga|doon|dedu|milega|doge|dega|loge|logey|lega|paoge|sakoge|karoge|kar\\s*sakt\\w*|kar\\s*pa\\w*)", I)
    private val BIN = Regex("\\b(pdf|png|jpg|jpeg|gif|webp|svg|docx?|excel|xlsx?|pptx?|powerpoint|mp3|mp4|video|audio|apk|exe|zip|rar|image|photo|picture|logo|poster)\\b", I)
    private val CREATE = Regex("\\b(bana\\w*|bna\\w*|create|make|generate|design|draw|edit|convert|fill|modify)\\b", I)
    private val NOT_CREATE = Regex("(download|link|url|search|dhundo|dhoondo|dikhao|dikha|show|find|padho|read|summar|extract|nikalo|https?:)", I)

    private fun control(t: String) = SHELL.containsMatchIn(t) && CTL_VERB.containsMatchIn(t) && (YOU.containsMatchIn(t) || GIVE.containsMatchIn(t)) &&
        !Regex("download|apk|install", I).containsMatchIn(t)
    private fun unsupported(t: String) = words(t).size <= 25 && BIN.containsMatchIn(t) && CREATE.containsMatchIn(t) && !NOT_CREATE.containsMatchIn(t)
    private fun whatCanYouDo(t: String) = FEATURE.containsMatchIn(t) || (WHAT.containsMatchIn(t) && (CAN.containsMatchIn(t) || YOU.containsMatchIn(t)))

    /** A fixed answer for the clock and for questions about what this app can do, or null when the model should answer. */
    fun reply(text: String, now: ZonedDateTime): String? {
        clock(text, now)?.let { return it }
        val t = Actions.fix(text)
        return when {
            control(t) -> CONTROL_TEXT
            unsupported(t) -> NOT_SUPPORTED
            Commands.capability(t) != null -> {
                val site = Commands.capability(t)!!
                "Haan, main ${site.label} par search kar sakta hoon. Bas naam bolo, jaise \"${site.label.lowercase()} par VLC search karo\": result yahin chat me link ke saath aayega. " +
                    "\"${site.label} kholo\" bologe to site app ke browser me khulegi. Iske liye Web search On hona chahiye."
            }
            whatCanYouDo(t) -> CAN_TEXT
            else -> null
        }
    }
}
