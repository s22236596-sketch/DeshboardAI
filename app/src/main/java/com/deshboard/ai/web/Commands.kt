package com.deshboard.ai.web

import java.net.URLEncoder

/** Short commands the app carries out itself: cancel a download, search a named site or the Play Store, open a site. */
object Commands {
    private val I = RegexOption.IGNORE_CASE
    private val WORDS = Regex("""[\p{L}\p{M}\p{N}.'-]+""")
    private val HOW = Regex("""\b(kaise|kese|how|kyun|kyu|why|kya hai|what is|matlab|meaning)\b""", I)
    private val CANCEL = Regex("""(\b(cancel\w*|cancle|cansel|rok|roko|rokdo|rok\s?do|rokk?o|ruk|ruko|rukwa\w*|stop|band|bnd|hata\s?do|hatao)\b|रोक|बंद|कैंसल)""", I)
    private val DL = Regex("""(download\w*|downlod\w*|dwonlod\w*|डाउनलोड)""", I)
    private val BARE_CANCEL = setOf(
        "cancel", "cancle", "cancel karo", "cancel kar do", "cancel kardo", "cancel it", "rok do", "roko", "ruko", "stop",
        "stop it", "band karo", "band kar do", "isko cancel karo", "isko roko", "ise roko", "ise cancel karo"
    )

    private fun norm(s: String): String = s.trim().lowercase().trimEnd('.', '!', '?', '।').trim()

    /** "download cancel karo", "download roko". A bare "cancel" counts only while something is downloading. */
    fun cancelDownload(text: String, downloading: Boolean): Boolean {
        val t = norm(text)
        if (t.isEmpty() || HOW.containsMatchIn(t) || "://" in t) return false
        if (downloading && t in BARE_CANCEL) return true
        return WORDS.findAll(t).count() <= 9 && DL.containsMatchIn(t) && CANCEL.containsMatchIn(t)
    }

    data class Site(val key: String, val label: String, val domain: String, val search: String, val names: Regex) {
        fun searchUrl(q: String): String = search.replace("%s", URLEncoder.encode(q.trim(), "UTF-8"))
        val home: String get() = "https://$domain/"
    }

    private fun s(key: String, label: String, domain: String, search: String, names: String) =
        Site(key, label, domain, search, Regex("\\b($names)\\b", I))

    val SITES: List<Site> = listOf(
        s("play", "Play Store", "play.google.com", "https://play.google.com/store/search?q=%s&c=apps", "google play store|play ?store|google play"),
        s("youtube", "YouTube", "m.youtube.com", "https://m.youtube.com/results?search_query=%s", "youtube|yt"),
        s("github", "GitHub", "github.com", "https://github.com/search?q=%s&type=repositories", "github"),
        s("hf", "Hugging Face", "huggingface.co", "https://huggingface.co/models?search=%s", "hugging ?face"),
        s("fdroid", "F-Droid", "f-droid.org", "https://search.f-droid.org/?q=%s", "f-?droid"),
        s("amazon", "Amazon", "www.amazon.in", "https://www.amazon.in/s?k=%s", "amazon"),
        s("flipkart", "Flipkart", "www.flipkart.com", "https://www.flipkart.com/search?q=%s", "flipkart"),
        s("wikipedia", "Wikipedia", "en.m.wikipedia.org", "https://en.m.wikipedia.org/w/index.php?search=%s", "wikipedia|wiki"),
        s("reddit", "Reddit", "www.reddit.com", "https://www.reddit.com/search/?q=%s", "reddit"),
        s("apkmirror", "APKMirror", "www.apkmirror.com", "https://www.apkmirror.com/?post_type=app_release&searchtype=apk&s=%s", "apk ?mirror"),
        s("google", "Google", "www.google.com", "https://www.google.com/search?q=%s", "google")
    )

    private val DOMAIN = Regex("""\b((?:[a-z0-9-]+\.)+(?:com|in|org|net|io|co|dev|app|ai|gov|edu|info|me|xyz))\b""", I)
    private val SEARCH = Regex("""(\b(search|serch|dhund\w*|dhundh\w*|dhoond\w*|khoj\w*|find|dikhao|dikha do|nikalo)\b|सर्च|खोजो|ढूंढ)""", I)
    /** "dekho / check" count as a search only when a known site is named ("PUBG dekho playstore pe"). */
    private val SOFT = Regex("""\b(dekho|dekh|dekhna|dekhiye|dekhein|check|show|look)\b""", I)
    /** "search kar sakte ho?": asking whether it can, not asking it to. */
    private val SOFT_WORDS = setOf("dekho", "dekh", "dekhna", "dekhiye", "dekhein", "check", "show", "look")
    private val CAPQ = Regex("""\b(sakte|sakta|sakti|sakoge|sakogi|paoge|paogi|pate|paate|paati|can you|could you|kya tum|kya aap|kya tu)\b""", I)
    private val CAP_WORDS = setOf(
        "sakte", "sakta", "sakti", "sakoge", "sakogi", "paoge", "paogi", "pate", "paate", "paati", "ho", "hai", "hain", "hu", "hun", "hoon",
        "kya", "tum", "aap", "tu", "you", "can", "could", "able", "to"
    )
    private val OPEN = Regex("""(\b(open|kholo|khol\s?do|khol|chalao)\b|खोलो)""", I)
    private val PLACE = Regex("""\b(par|pe|per|me|mein|main|on|in|ka|ki|ke|website|site|store)\b|में|पर""", I)
    private val FILLER = setOf(
        "search", "serch", "karo", "kar", "do", "kro", "krdo", "kardo", "karke", "dhundo", "dhundho", "dhoondo", "dhoondho",
        "khojo", "khoj", "find", "dikhao", "dikha", "nikalo", "batao", "bata", "kholo", "khol", "open", "chalao", "par", "pe",
        "per", "me", "mein", "main", "on", "in", "ka", "ki", "ke", "liye", "for", "from", "se", "please", "plz", "pls", "mujhe",
        "website", "site", "app", "apps", "wala", "wali", "naam", "jao", "और", "में", "पर", "करो", "सर्च"
    )

    data class Ask(val site: Site, val query: String)

    private fun leftover(t: String, drop: Regex, extra: Set<String> = emptySet()): String = WORDS.findAll(drop.replace(t, " ")).map { it.value.trim('.', '\'') }
        .filter { it.isNotEmpty() && it.lowercase() !in FILLER && it.lowercase() !in extra }.joinToString(" ")

    /** "Play Store par search kar sakte ho?" - a question about ability. Returns the site it names, or null. */
    fun capability(text: String): Site? {
        val t = norm(Actions.fix(text))
        if (t.isEmpty() || "://" in t || WORDS.findAll(t).count() > 12 || !CAPQ.containsMatchIn(t)) return null
        if (!SEARCH.containsMatchIn(t) && !OPEN.containsMatchIn(t) && !SOFT.containsMatchIn(t)) return null
        val known = SITES.firstOrNull { it.key != "google" && it.names.containsMatchIn(t) } ?: return null
        return if (leftover(t, known.names, CAP_WORDS).isEmpty()) known else null
    }

    /**
     * "play store par vlc search karo", "youtube pe lofi dhundo", "gsmarena.com par pixel search karo", "youtube kholo".
     * An empty query means "just open it". Download requests are left to the download flow.
     */
    fun site(text: String): Ask? {
        val t = norm(Actions.fix(text))
        if (t.isEmpty() || "://" in t || HOW.containsMatchIn(t) || DL.containsMatchIn(t) || Gate.forbidsWeb(t)) return null
        if (WORDS.findAll(t).count() > 14 || '\n' in t) return null
        val hard = SEARCH.containsMatchIn(t)
        val knownName = SITES.firstOrNull { it.key != "google" && it.names.containsMatchIn(t) }
        val soft = !hard && knownName != null && SOFT.containsMatchIn(t)
        val search = hard || soft
        val open = OPEN.containsMatchIn(t)
        if (!search && !open) return null
        val domain = DOMAIN.find(t)
        val known = SITES.firstOrNull { it.names.containsMatchIn(t) }
        val site: Site
        val drop: Regex
        if (domain != null && (known == null || known.key == "google")) {
            val d = domain.groupValues[1]
            site = Site("web", d, d, "https://www.google.com/search?q=site%3A$d+%s", DOMAIN)
            drop = DOMAIN
        } else {
            site = known ?: return null
            drop = site.names
        }
        // "github.com kholo": the site's own domain is not part of the query.
        val own = domain?.groupValues?.get(1)?.takeIf { site.key != "web" && (site.domain.endsWith(it) || it.endsWith(site.domain)) }
        // "youtube kya naya hai dhundo" must name where to look, not just mention the word.
        val cap = CAPQ.containsMatchIn(t)
        val extra = (if (cap) CAP_WORDS else emptySet()) + (if (soft) SOFT_WORDS else emptySet())
        val q = leftover(if (own != null) t.replace(own, " ") else t, drop, extra)
        // A question about ability is answered by Self; it must not search for "sakte ho".
        if (cap && q.isEmpty()) return null
        if (soft && WORDS.findAll(q).count() > 5) return null
        if (search && !open && !PLACE.containsMatchIn(t) && domain == null) return null
        if (open && !search && WORDS.findAll(q).count() > 0) return null
        return Ask(site, q)
    }
}
