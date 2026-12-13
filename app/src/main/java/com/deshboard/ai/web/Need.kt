package com.deshboard.ai.web

import java.time.LocalDate

/**
 * Which questions must never be answered from the model's own memory.
 *
 * Round 12: "40k me achha phone" got Nothing Phone (2a) / Galaxy M34 / Nord CE 4 in December 2026, because the decision to
 * search was left to a 2B model whose training stops around 2024. The app now decides this in code (the model only
 * writes the answer from the search results), checks the model's own draft for model-name lists, and says so when no
 * search could be made. Searching too often only costs a few seconds; answering old facts as new costs trust.
 */
object Need {
    enum class Kind { NONE, RECOMMEND, MONEY, RECENT, MODEL, OFFICE, LIVE }

    private val I = RegexOption.IGNORE_CASE
    private fun words(list: String) = Regex("\\b($list)\\b", I)

    /** Things that are bought, installed, watched or invested in: their "best" list changes every few months. */
    private val CATEGORY = words(
        "phones?|mobiles?|smartphones?|laptops?|notebooks?|tablets?|tvs?|television|fridge|refrigerator|ac|washing machines?|" +
            "earbuds?|earphones?|headphones?|headsets?|speakers?|soundbars?|watch|watches|smartwatch(?:es)?|cameras?|cars?|bikes?|" +
            "scooters?|scooty|evs?|gpus?|graphics cards?|processors?|cpus?|chipsets?|ssds?|routers?|printers?|monitors?|keyboards?|" +
            "mouse|chargers?|power ?banks?|consoles?|games?|apps?|softwares?|ai models?|llms?|chatbots?|courses?|books?|movies?|" +
            "films?|web series|songs?|restaurants?|hotels?|colleges?|universit(?:y|ies)|brands?|stocks?|shares?|mutual funds?|" +
            "recharge|sim|broadband|credit cards?|loans?|insurance|apk|plugins?|extensions?|tools?|websites?"
    )
    private val SUPER = words(
        "best|top|better|cheapest|sasta|sasti|mehenga|behtar|behtareen|badhiya|badiya|achha|achhi|achhe|accha|acchi|acche|acha|" +
            "achchha|sabse|number 1|recommend\\w*|suggest\\w*|compare|comparison|vs|versus|worth|buy|kharid\\w*|review\\w*|rating|" +
            "kaun ?sa|kaun ?si|kaun ?se|konsa|konsi|konse|kon ?sa|which|options?|alternatives?"
    )
    private val MONEY_WORD = words("price|prices|pricing|kimat|keemat|qeemat|daam|cost|costs|kitne ka|kitne mein|kitne me|rate|rates|bhav|bhaav|budget|emi|discount|sale")
    private val AMOUNT = Regex("(?:₹|\\brs\\.?\\s?|\\binr\\s?|[$])\\s?\\d|\\b\\d+(?:\\.\\d+)?\\s?(?:k|hazar|hajar|thousand|lakh|lac|crore)\\b", I)
    private val UNDER = words("under|below|within|ke andar|tak|upto|up to|me|mein")
    private val POST = words(
        "prime minister|chief minister|pradhan ?mantri|mukhyamantri|president|ceo|cto|cfo|chairman|governor|captain|coach|" +
            "champion|winner|richest|topper|minister|mp|mla"
    )
    private val PM = Regex("(?<![\\d:]\\s?)\\bpm\\b", I)
    private val WHO = words("kaun|kon|who|current\\w*|abhi ka|abhi ke")
    private val LIVE = words(
        "weather|mausam|temperature|ipl|cricket|football|news|khabar|headlines|sensex|nifty|bitcoin|btc|" +
            "ethereum|crypto|gold|sona|chandi|silver|petrol|diesel|dollar|usd|exchange rate|election|points table|box office"
    )
    /** These also appear in programming questions (\"regex match\", \"result of this code\"): live only when it is not a how-to. */
    private val LIVE_WEAK = words("scores?|match(?:es)?|results?")
    /** Hardware and AI-model families that get a new number every year. Software versions are left out on purpose. */
    private val HARDWARE = Regex(
        "\\b(iphone|ipad|galaxy|pixel|oneplus|redmi|poco|realme|vivo|oppo|iqoo|moto|motorola|nothing phone|macbook|thinkpad|rtx|gtx|" +
            "ryzen|snapdragon|dimensity|exynos|ps|xbox|gpt|chatgpt|gemini|claude|llama|qwen|gemma|deepseek|mistral|grok|android|ios)" +
            "\\s*-?\\s*[a-z]{0,3}\\s*\\d{1,4}", I
    )
    /** "Pokemon ke kitne seasons / sessions hai": a count that grows with every new season, so it is searched. */
    private val COUNT = Regex("""\b(kitne|kitni|how many)\s+(?:\w+\s+){0,2}?(seasons?|sessions?|episodes?|parts?|chapters?|volumes?|movies?|films?|games?|series|books?|novels?)\b""", I)
    private val HOWTO = words("kaise|kese|how to|how do|error|fix|install\\w*|setup|steps|code|script|command|syntax|tutorial|seekhna|sikhna|learn")
    private val STRONG = Regex("\\b(latest|newest|naya|nayi|naye|upcoming|launch\\w*|release\\w*|trending|recent\\w*|20(?:2[5-9])|this year|is saal)\\b", I)
    private val WEAK = words("new|abhi|aaj|today|now|kal|yesterday|current\\w*")
    private val YEAR = Regex("\\b(19|20)\\d{2}\\b")

    fun kind(text: String): Kind {
        val t = text.trim()
        if (t.length < 6 || t.length > 400) return Kind.NONE
        val cat = CATEGORY.containsMatchIn(t)
        val sup = SUPER.containsMatchIn(t)
        val amount = AMOUNT.containsMatchIn(t) && (cat || sup || UNDER.containsMatchIn(t))
        val money = MONEY_WORD.containsMatchIn(t) || amount
        return when {
            (POST.containsMatchIn(t) || PM.containsMatchIn(t)) && WHO.containsMatchIn(t) -> Kind.OFFICE
            LIVE.containsMatchIn(t) || (LIVE_WEAK.containsMatchIn(t) && !HOWTO.containsMatchIn(t)) -> Kind.LIVE
            sup && (cat || money) -> Kind.RECOMMEND
            money && !HOWTO.containsMatchIn(t) -> Kind.MONEY
            HARDWARE.containsMatchIn(t) && !HOWTO.containsMatchIn(t) -> Kind.MODEL
            COUNT.containsMatchIn(t) && !HOWTO.containsMatchIn(t) -> Kind.RECENT
            STRONG.containsMatchIn(t) -> Kind.RECENT
            WEAK.containsMatchIn(t) && cat -> Kind.RECENT
            else -> Kind.NONE
        }
    }

    /** True when the app itself must run the search first (unless the user said not to search). */
    fun mustSearch(text: String): Boolean = kind(text) != Kind.NONE && !Gate.forbidsWeb(text)

    /** \"kaise / install / code ...\": a how-to is answered from knowledge that does not go stale. */
    fun howTo(text: String): Boolean = HOWTO.containsMatchIn(text)

    // ---------------------------------------------------------------- the search query

    /** Live data (weather, rates, scores) and office holders keep the user's own words; the rest is cut down to keywords. */
    fun searchQuery(kind: Kind, text: String, today: LocalDate): String =
        when (kind) {
            Kind.LIVE -> text.trim().take(200)
            Kind.OFFICE -> text.trim().take(200).let { if (YEAR.containsMatchIn(it)) it else "$it ${today.year}" }
            else -> query(text, today).ifBlank { text.trim().take(200) }
        }

    private val FILLER = (
        "dekho dekhna mujhe mera meri mere hume hamein ek koi jo har chiz chize cheez cheezein me mein se ko ka ki ke hai hain ho hu hun " +
            "kitne kitni tha the thi aur ya par lekin kya kaun kaunsa kaunsi kaunse konsa konsi konse kyu kyun kaise kab kahan batao bata batana btao " +
            "bataiye do de dena dedo karo kar kr kro karna chahiye chahie chaiye please pls plz yaar bhai bro sir dundo dhundo dhoondo " +
            "dhoondh search find show dikhao dikha suggest sabse sabhi sab bahut thoda zara na naa nahi to toh bhi hi wala wali wale wo " +
            "woh ye yeh iska iski uska uski is us in un abhi ab aaj usme isme pura puri the a an is are of for on and or my i you your " +
            "can could would should tell give need want looking lun loon lu tak"
        ).split(' ').toSet()
    private val BEST = setOf("achha", "achhi", "achhe", "accha", "acchi", "acche", "acha", "achchha", "behtar", "behtareen", "badhiya", "badiya")
    private val NUM = Regex("(?:₹|\\brs\\.?\\s?|\\binr\\s?)?(\\d+(?:\\.\\d+)?)\\s?(k|hazar|hajar|thousand|lakh|lac|crore|cr)?(?![\\p{L}\\d])", I)
    private val TOKEN = Regex("[\\p{L}\\p{N}]+")

    private fun expand(n: String, unit: String?): String {
        val v = n.toDoubleOrNull() ?: return n
        val m = when (unit?.lowercase()) {
            "k", "hazar", "hajar", "thousand" -> 1_000.0
            "lakh", "lac" -> 100_000.0
            "crore", "cr" -> 10_000_000.0
            else -> 1.0
        }
        return (v * m).toLong().toString()
    }

    /** A short search query from a chatty Hinglish message: "40k me achha phone" -> "best phone under 40000 India 2026". */
    fun query(text: String, today: LocalDate): String {
        var budget: String? = null
        val count = COUNT.containsMatchIn(text)
        // "session" is how "season" is often typed.
        val src = if (count) text.replace(Regex("\\bsessions?\\b", I), "seasons") else text
        val body = NUM.replace(src.lowercase()) { m ->
            val unit = m.groupValues[2].ifEmpty { null }
            val v = expand(m.groupValues[1], unit)
            val year = unit == null && v.length == 4 && (v.startsWith("19") || v.startsWith("20"))
            when {
                year -> " $v "
                budget == null && (unit != null || v.length >= 4) -> { budget = v; " " }
                else -> m.value
            }
        }
        val out = LinkedHashSet<String>()
        for (w in TOKEN.findAll(body).map { it.value }) {
            val x = if (w in BEST) "best" else w
            if (x !in FILLER) out.add(x)
        }
        val b = budget
        if (b != null) out.add("under $b")
        val rupee = Regex("(₹|\\brs\\b|\\binr\\b|\\brupa\\w*|\\brupee\\w*|\\bindia\\w*)", I).containsMatchIn(text)
        if ((b != null || rupee) && out.none { it.equals("india", true) || it.equals("indian", true) }) out.add("India")
        return withYear((if (count) "how many " else "") + out.joinToString(" "), today)
    }

    /** Recommendation / new-model searches get the year, or the engine returns the most linked page from 2022. */
    fun withYear(q: String, today: LocalDate): String {
        if (YEAR.containsMatchIn(q)) return q
        return when (kind(q)) {
            Kind.RECOMMEND, Kind.MODEL, Kind.RECENT -> "$q ${today.year}"
            else -> q
        }
    }

    // ---------------------------------------------------------------- the model's own draft

    private val FENCE = Regex("```[\\s\\S]*?```")
    private val MODEL_TOKEN = Regex(
        "\\b(?!(?:January|February|March|April|May|June|July|August|September|October|November|December|Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec|" +
            "Step|Option|Point|Day|Chapter|Phase|Round|Part|Section|Page|Number|Item|Level|Week|Month|Year|Class|Grade|Type|Rule|Case|Test|Task|" +
            "Line|Row|Column|Table|Figure|Example|Tip|Method|Stage|Plan|Rank|Top|Category|Question|Answer)\\b)" +
            "[A-Z][A-Za-z]{2,}\\s+(?:[A-Z]{1,3}\\s?)?\\(?\\d{1,4}[a-zA-Z]?\\)?"
    )

    /** An answer that lists three or more product models ("Galaxy M34", "Nord CE 4", "Phone (2a)") came from memory. */
    fun looksFromMemory(answer: String): Boolean =
        MODEL_TOKEN.findAll(FENCE.replace(answer, " ")).map { it.value.lowercase().replace(Regex("\\s+"), " ") }.toSet().size >= 3

    // ---------------------------------------------------------------- texts

    const val PROMPT = " Your own knowledge is old (it stops around 2024). Never present phone, laptop or car models, prices, 'best' lists, " +
        "latest versions, office holders, scores or news from memory as if they were current. If no search result was given for such a " +
        "question, say clearly that your information may be outdated."

    const val NOTE = "\n\n⚠️ Taaza jaankari ke liye internet search chahiye tha, wo nahi hua. Ye jawab meri purani yaaddasht (2024-25 tak) se hai, " +
        "naye models / prices / news alag ho sakte hain."
    const val NOTE_FAILED = "\n\n⚠️ Internet search fail ho gaya, isliye ye taaza jaankari nahi hai. Network aur Tavily key check karke dobara pucho."

    /** The question plus the search result; the model may only write from the result. */
    fun answerPrompt(prompt: String, topic: String, found: String, kind: Kind): String {
        if (found.startsWith("Error:")) {
            return prompt + "\n\n(Sawal: " + topic.take(300) + ". Internet search fail hua: " + found.take(200) +
                ". User ko saaf batao ki abhi taaza jaankari nahi mil paayi aur network ya Tavily key check kare. Apni yaad se koi product, " +
                "model, price, version ya naam mat batao. Koi tool call mat karo.)"
        }
        val extra = if (kind == Kind.RECOMMEND) {
            "3 se 5 options do; har option ke saath results me jo price ya khaas baat likhi ho wo likho, aur ek line me batao kis kaam ke liye kaunsa theek hai. " +
                "Jo product results me purana ya band dikhe use mat do. "
        } else ""
        return prompt + "\n\n(Sawal: " + topic.take(300) + ". Internet search ho chuka hai. Sirf neeche ke results se jawab do: jo results me likha nahi, " +
            "wo apni yaad se mat jodo (koi product, model, price, version, naam ya tareekh nahi). " + extra +
            "Har baat ke saath uska [n] source lagao. Koi sawal mat poochho, koi tool call mat karo:\n" + found.take(3500) + ")"
    }
}
