package com.deshboard.ai.web

/**
 * Round 15: the app's own "why did I close" record (App.kt writes "<date> reason=N status=S rssMB=M ...") was given to the
 * model, which explained "reason=4" as "no specific reason", "status=0" as "serious" and "rssMB=0" as "no memory". The
 * numbers are Android's ApplicationExitInfo reasons: the app decodes them itself.
 */
object LogDecode {
    private val LINE = Regex("""(?m)^(.{6,48}?)\s+reason=(\d+)\s+status=(-?\d+)\s+rssMB=(\d+)[ \t]*(.*)$""")
    private val ERR = Regex("""(?m)^(?:Caused by: )?([\w.$]+(?:Exception|Error)[^\n]{0,160})""")
    private val ASK = Regex("""\b(samjhao|samjha|samajh|kya hai|kya likha|matlab|explain|batao|bataiye|dekho|padho|kaisa|summar\w*)\b""", RegexOption.IGNORE_CASE)
    private val FIX = Regex("""\b(fix|theek|thik|solve|bachu|bachne|rokna|kaise)\b""", RegexOption.IGNORE_CASE)

    data class Entry(val date: String, val reason: Int, val status: Int, val rssMb: Int, val note: String)

    fun parse(text: String): List<Entry> =
        LINE.findAll(text).map { Entry(it.groupValues[1].trim(), it.groupValues[2].toInt(), it.groupValues[3].toInt(), it.groupValues[4].toInt(), it.groupValues[5].trim()) }.toList()

    fun name(reason: Int): String = when (reason) {
        1 -> "EXIT_SELF"; 2 -> "SIGNALED"; 3 -> "LOW_MEMORY"; 4 -> "CRASH"; 5 -> "CRASH_NATIVE"; 6 -> "ANR"
        7 -> "INITIALIZATION_FAILURE"; 9 -> "EXCESSIVE_RESOURCE_USAGE"; else -> "reason $reason"
    }

    fun meaning(e: Entry): String = when (e.reason) {
        1 -> "app ne khud band kiya"
        2 -> "system ne app ko signal bheja" + (if (e.status > 0) " (signal ${e.status}" + (if (e.status == 9) ", yaani zabardasti band)" else ")") else "")
        3 -> "phone ki RAM kam padi, isliye Android ne app ko band kar diya"
        4 -> "app ke andar error (exception) aaya aur wo band ho gaya"
        5 -> "native (C / C++) code me crash hua; model engine ka crash ho sakta hai"
        6 -> "app respond nahi kar raha tha (atak gaya) aur band hua"
        7 -> "app start hi nahi ho paaya"
        9 -> "zyada CPU / RAM use karne par system ne band kiya"
        else -> "Android ka doosra kaaran (code ${e.reason})"
    }

    /** One line per record, or null when the text has no such record. */
    fun decode(text: String): String? {
        val list = parse(text)
        if (list.isEmpty()) return null
        return list.joinToString("\n") {
            "- ${it.date}: ${name(it.reason)} (reason ${it.reason}) - ${meaning(it)}; " +
                (if (it.rssMb > 0) "us waqt app ki RAM ~${it.rssMb} MB" else "RAM naapi nahi ja saki (rssMB=0 ka matlab 'pata nahi', zero nahi)")
        }
    }

    /** The whole answer, for "crash log me kya hai samjhao" with only such a record attached. Null: let the model answer with [decode]. */
    fun answer(list: List<Att>, question: String): String? {
        val texts = list.map { it.text }
        if (texts.isEmpty() || texts.any { parse(it).isEmpty() }) return null
        val q = question.trim()
        if (q.length > 70 || !ASK.containsMatchIn(q) || FIX.containsMatchIn(q)) return null
        val all = texts.flatMap { parse(it) }
        val body = all.joinToString("\n") {
            "- ${it.date}: ${name(it.reason)} - ${meaning(it)}" + (if (it.rssMb > 0) " (RAM ~${it.rssMb} MB)" else "")
        }
        val counts = all.groupingBy { it.reason }.eachCount().entries.sortedByDescending { it.value }
            .joinToString(", ") { "${it.value} baar ${name(it.key)}" }
        val sb = StringBuilder("Ye Deshboard AI app ke band hone ka record hai (Android har baar likhta hai ki app kyun band hua):\n\n")
        sb.append(body).append("\n\nKul ${all.size}: ").append(counts).append(".")
        if (all.any { it.reason == 3 }) {
            sb.append("\n\nLOW_MEMORY ka matlab app me bug nahi, phone ki RAM kam padi. Bachne ke liye: doosri bhaari apps band rakho, Low mode ya chhota model use karo, ")
                .append("aur badi file ya bahut saari photos ek saath mat bhejo.")
        }
        if (all.any { it.reason == 4 || it.reason == 5 }) {
            val err = texts.firstNotNullOfOrNull { ERR.find(it)?.groupValues?.get(1) }
            sb.append("\n\nCRASH me app ke andar error aaya. ")
            sb.append(if (err != null) "Log me pehli error line: $err" else "Error ki line is record me nahi hai; crash-*.txt (Downloads/DeshboardAI) ya stack trace bhejo to exact jagah bata dunga.")
        }
        return sb.toString()
    }
}
