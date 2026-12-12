package com.deshboard.ai.web

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LiveDetectTest {
    @Test fun weather() {
        assertEquals(Live.Ask.Weather("delhi"), Live.detect("Delhi ka aaj aur kal ka mausam"))
        assertEquals(Live.Ask.Weather("new york"), Live.detect("weather in New York tomorrow"))
        assertEquals(Live.Ask.Weather("mumbai"), Live.detect("tell me the weather in Mumbai"))
        assertEquals(Live.Ask.Weather("delhi"), Live.detect("Delhi me barish hogi kya"))
        assertNull(Live.detect("aaj ka mausam"))
        assertNull(Live.detect("mausam vibhag ki news"))
    }

    @Test fun cryptoAndCurrency() {
        assertEquals(Live.Ask.Crypto(listOf("bitcoin")), Live.detect("Bitcoin ka aaj ka price"))
        assertNull(Live.detect("Bitcoin kya hai"))
        assertNull(Live.detect("bitcoin news today"))
        assertEquals(Live.Ask.Fx("USD", "INR"), Live.detect("1 dollar ko rupaye mein badlo INR Indian rupee"))
        assertEquals(Live.Ask.Fx("CAD", "INR"), Live.detect("canadian dollar to rupees"))
        assertEquals(Live.Ask.Fx("EUR", "USD"), Live.detect("euro to dollar rate"))
        assertNull(Live.detect("gold price in dollar"))
        assertNull(Live.detect("Delhi me aaj sone ka bhav"))
        assertNull(Live.detect("best phone under 15000 rs"))
    }

    @Test fun formats() {
        assertEquals("44,26,134", Live.lakh(4426134))
        assertEquals("999", Live.lakh(999))
        val zone = ZoneId.of("Asia/Kolkata")
        val c = Live.formatCrypto(
            JSONObject("""{"bitcoin":{"usd":47918,"usd_24h_change":3.26,"inr":4426134,"last_updated_at":1797084412}}"""),
            listOf("bitcoin"), zone
        )!!
        assertTrue(c.text, c.text.contains("$47,918") && c.text.contains("₹44,26,134") && c.text.contains("+3.26%"))
        val f = Live.formatFx(JSONObject("""{"rates":{"INR":92.65},"time_last_update_unix":1797033752}"""), "USD", "INR", zone)!!
        assertTrue(f.text, f.text.contains("1 USD = 92.65 INR"))
        assertNull(Live.formatFx(JSONObject("""{"rates":{}}"""), "USD", "INR", zone))
        val w = Live.formatWeather(
            "Delhi, India",
            JSONObject(
                """{"current":{"time":"2026-12-12T19:30","temperature_2m":17.0,"relative_humidity_2m":67,"weather_code":0,"wind_speed_10m":7.2},
                "daily":{"time":["2026-12-12","2026-12-13"],"weather_code":[53,0],"temperature_2m_max":[21.8,19.6],
                "temperature_2m_min":[13.6,11.3],"precipitation_probability_max":[88,null]}}"""
            )
        )
        assertTrue(w.text, w.text.contains("Kal (13 December): min 11.3°C, max 19.6°C"))
        assertTrue(w.text.contains("barish ka chance 88%"))
    }

    @Test fun indianCityWinsOverForeignNamesake() {
        val geo = JSONObject(
            """{"results":[{"name":"Delhi","country_code":"US","population":3157,"latitude":42.2,"longitude":-74.9},
            {"name":"Delhi","country_code":"IN","population":11034555,"latitude":28.6,"longitude":77.2,"country":"India"}]}"""
        )
        assertEquals("Delhi, India", Live.pickPlace(geo)!!.name)
        assertNull(Live.pickPlace(JSONObject("{}")))
    }
}

class PolishTest {
    @Test fun openerIsRemoved() {
        assertEquals("Aaj ka rate 92.65 hai.", Polish.reply("Hello! Main aapki help kar sakta hoon.\n\nAaj ka rate 92.65 hai."))
        assertEquals("Gold ka rate ye hai.", Polish.reply("Main search kar deta hoon.\n\nGold ka rate ye hai."))
        assertEquals("Maine page padh liya hai.", Polish.reply("Main kar sakta hoon! Maine page padh liya hai."))
    }

    @Test fun realAnswersStay() {
        for (t in listOf("Haan, main kar sakta hoon.", "Main ye nahi kar sakta hoon. Wajah ye hai.", "Delhi me 17°C hai. Kya kal ka bhi chahiye?",
            "Ye file download nahi kar sakta kyunki link toot gaya.")) assertEquals(t, Polish.reply(t))
    }

    @Test fun emptyPromisesAreRemoved() {
        val out = Polish.reply("Result purani date ka hai. Main is link ko check kar raha hoon.\n\nMain is link ko read kar raha hoon. Thoda time do.")
        assertEquals("Result purani date ka hai.", out)
        assertEquals("Ye page nahi mil raha.", Polish.reply("Ye page nahi mil raha. Main isse aur search karke dekhta hoon."))
        assertEquals(Polish.NOTHING, Polish.reply("Main is link ko read kar raha hoon. Thoda time do."))
    }

    @Test fun falseRefusalIsReplaced() {
        val out = Polish.reply("Main seedha link nahi de sakta kyunki main koi file download nahi kar sakta. VLC ki site dekho.")
        assertFalse(out, out.contains("download nahi kar sakta"))
        assertTrue(out, out.contains(Polish.CAN_DOWNLOAD) && out.contains("VLC ki site dekho."))
    }

    @Test fun codeBlocksStay() {
        val t = "Dekho:\n```\n// main read kar raha hoon. thoda time do\n```"
        assertEquals(t, Polish.reply(t))
    }
}

class FollowUpTest {
    private val card = "https://example.com/vlc.apk"

    @Test fun onlyBarePointingCommandsReuseTheCard() {
        assertEquals(card, Gate.followUpDownload("haan ab isko download karo", card))
        assertEquals(card, Gate.followUpDownload("ye wali file download kar do", card))
        assertNull(Gate.followUpDownload("ab WhatsApp download karo", card))
        assertNull(Gate.followUpDownload("abhi ek python pdf download karo", card))
    }

    @Test fun topicComesFromTheEarlierQuestion() {
        val earlier = listOf("hello", "VLC media player apk download link do")
        assertTrue(Gate.isFollowUpDownload("haan ab isko download karo"))
        assertEquals("vlc media player apk", Gate.downloadTopic(earlier))
        assertEquals("vlc media player apk", Gate.downloadTopic(earlier + "ab isko download karo"))
        assertNull(Gate.downloadTopic(listOf("Delhi ka mausam")))
    }
}

class Round6FreshTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test fun ordinaryWordsAreNotMonths() {
        for (t in listOf("Gold rate 22 market update", "top 5 jankari", "3 decisions", "market 22")) assertNull(t, Fresh.mentionedDate(t, today))
        assertEquals(LocalDate.of(2026, 4, 29), Fresh.mentionedDate("mausam 29 April", today))
        assertEquals(LocalDate.of(2026, 3, 5), Fresh.mentionedDate("March 5, 2026", today))
        assertEquals(LocalDate.of(2026, 9, 7), Fresh.mentionedDate("7 Sept 2026", today))
    }

    @Test fun liteCopiesAreOneArticle() {
        val a = "https://www.jansatta.com/rajya/mausam/4507001/"
        assertEquals(Fresh.canonical(a), Fresh.canonical("https://www.jansatta.com/rajya/mausam/4507001/lite"))
        assertEquals(Fresh.canonical(a), Fresh.canonical("https://m.jansatta.com/rajya/mausam/4507001?amp"))
    }

    @Test fun excerptKeepsValueLines() {
        val page = "Home\nGold price today in Delhi\n24 carat gold 10 gram: ₹1,31,230\nSubscribe to 5 newsletters\n22K gold ₹1,20,300"
        val x = Fresh.excerpt(page, "Delhi sone ka bhav")
        assertTrue(x, x.contains("₹1,31,230") && x.contains("₹1,20,300") && !x.contains("newsletters"))
        assertEquals("", Fresh.excerpt(page, "iphone price"))
        assertTrue(Fresh.domainsFor("aaj sona ka bhav").contains("goodreturns.in"))
        assertTrue(Fresh.domainsFor("iphone price").isEmpty())
    }
}

class FDroidTest {
    private fun v(code: Int, abi: String) =
        """<li class="package-version"><b>Version 3.7.2</b> <code>$abi</code> <a href="https://f-droid.org/repo/org.videolan.vlc_$code.apk">Download APK</a></li>"""

    @Test fun picksTheBuildForThisPhone() {
        val html = "<ul>" + v(8, "x86_64") + v(7, "x86") + v(6, "arm64-v8a") + v(5, "armeabi-v7a") + "</ul>"
        assertEquals("https://f-droid.org/repo/org.videolan.vlc_6.apk", FDroid.pickApk(html, "arm64-v8a"))
        assertNull(FDroid.pickApk("<ul>" + v(8, "x86_64") + "</ul>", "arm64-v8a"))
    }

    @Test fun popularAppsNeedNoSearch() {
        assertTrue(FDroid.known(Pick.tokens("vlc media player apk"))!!.second.endsWith("org.videolan.vlc/"))
        assertTrue(FDroid.known(Pick.tokens("termux official apk"))!!.second.endsWith("com.termux/"))
        assertNull(FDroid.known(Pick.tokens("termux api apk")))
        assertNull(FDroid.known(Pick.tokens("whatsapp apk")))
    }

    @Test fun namesMustMatchTheQuery() {
        val t = Pick.tokens("vlc media player apk")
        assertTrue(FDroid.matches("VLC", t))
        assertFalse(FDroid.matches("Player", t))
        assertFalse(FDroid.matches("VlcFreemote", t))
    }
}

/** Real network. Runs only with DSH_LIVE=1. (WebTools itself needs Android's Java level, so the data layer is called.) */
class LiveNetTest {
    @Test fun liveData() {
        assumeTrue(System.getenv("DSH_LIVE") == "1")
        for (q in listOf("Delhi ka aaj aur kal ka mausam", "Bitcoin ka aaj ka price", "1 dollar ko rupaye mein badlo")) {
            val a = Live.fetch(Live.detect(q)!!, Http())
            println("LIVE> $q\n${a?.text}\n")
            assertTrue(q, a != null)
        }
    }

    @Test fun goldPageExcerpt() {
        assumeTrue(System.getenv("DSH_LIVE") == "1")
        val r = Http().get("https://www.goodreturns.in/gold-rates/delhi.html")
        val x = Fresh.excerpt(Readable.parseBytes(r.bytes, r.charsetName, r.url).text, "Delhi me aaj sone ka bhav")
        println("LIVE> gold ${r.code}\n$x")
        assertTrue(x, x.contains("₹"))
    }

    @Test fun vlcFromFDroid() {
        assumeTrue(System.getenv("DSH_LIVE") == "1")
        val d = FDroid.find("vlc media player apk", "arm64-v8a", Http())
        println("LIVE> vlc ${d?.url}")
        assertTrue(d?.url.orEmpty(), d != null && d.url.startsWith("https://f-droid.org/repo/org.videolan.vlc_"))
        val head = Http().probe(d!!.url)
        println("LIVE> vlc HEAD ${head?.code} ${head?.length} ${head?.mime}")
        assertEquals(200, head?.code)
    }
}

class SoneTest {
    @Test fun soneIsGold() {
        val q = "Delhi me aaj sone ka bhav kya hai"
        assertTrue(Fresh.isFinance(q))
        assertTrue(Fresh.domainsFor(q).contains("goodreturns.in"))
        assertNull(Live.detect(q))
    }
}
