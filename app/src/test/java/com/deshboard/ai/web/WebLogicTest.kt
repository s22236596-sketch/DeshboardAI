package com.deshboard.ai.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class GateTest {
    @Test fun positiveDownloadRequests() {
        assertTrue(Gate.allowDownload("ye apk download karo"))
        assertTrue(Gate.allowDownload("please download it"))
        assertTrue(Gate.allowDownload("download kar do ye file"))
    }

    @Test fun negationBlocksDownload() {
        assertFalse(Gate.allowDownload("download mat karo"))
        assertFalse(Gate.allowDownload("don't download anything"))
        assertFalse(Gate.allowDownload("bina download kiye link batao"))
        assertFalse(Gate.allowDownload("download nahi karna, sirf link dikhao"))
    }

    @Test fun howToAndLinkOnlyAreNotDownloads() {
        assertFalse(Gate.allowDownload("download kaise karte hain"))
        assertFalse(Gate.allowDownload("how to download apps"))
        assertFalse(Gate.allowDownload("mujhe kuch nahi chahiye"))
    }

    @Test fun smallTalkSkipsTools() {
        assertFalse(Gate.wantsTools("hi", false))
        assertFalse(Gate.wantsTools("Thanks!", false))
        assertFalse(Gate.wantsTools("kaise ho", false))
        assertTrue(Gate.wantsTools("aaj ka sona ka bhav kya hai", false))
        assertFalse(Gate.wantsTools("aaj ki news batao", true))
    }

    @Test fun forbidsWeb() {
        assertTrue(Gate.forbidsWeb("search mat karo, seedha batao"))
        assertTrue(Gate.forbidsWeb("don't search the internet"))
        assertFalse(Gate.forbidsWeb("latest iphone price search karo"))
        assertFalse(Gate.wantsTools("internet mat use karo, 2+2 kya hai", false))
    }
}

class CalcTest {
    @Test fun basics() {
        assertEquals("14", Calc.eval("2 + 3 * 4"))
        assertEquals("20", Calc.eval("(2 + 3) * 4"))
        assertEquals("1024", Calc.eval("2^10"))
        assertEquals("0.5", Calc.eval("1/2"))
    }

    @Test fun percentAndFormatting() {
        assertEquals("100", Calc.eval("20% of 500"))
        assertEquals("3000", Calc.eval("1,000 x 3"))
        assertEquals("12", Calc.eval("sqrt(144)"))
    }

    @Test fun badInputIsRejected() {
        listOf("", "1/0", "2 +", "system('ls')", "(".repeat(100) + "1" + ")".repeat(100), "1+".repeat(150)).forEach {
            try {
                Calc.eval(it)
                throw AssertionError("expected ToolError for: ${it.take(30)}")
            } catch (_: ToolError) {
            }
        }
    }
}

class UrlsTest {
    @Test fun cleansTrailingWords() {
        assertEquals("https://example.com/a", Urls.clean("https://example.com/a ye page padho"))
        assertEquals("https://example.com/a", Urls.clean("[link](https://example.com/a)."))
    }

    @Test fun addsMissingScheme() {
        assertEquals("https://example.com/x", Urls.clean("example.com/x"))
        assertEquals("https://example.com", Urls.clean("//example.com"))
    }

    @Test fun rejectsGarbage() {
        assertNull(Urls.clean(""))
        assertNull(Urls.clean(null))
        assertNull(Urls.clean("ye page padho"))
        assertNull(Urls.clean("ftp://example.com/file"))
        assertNull(Urls.clean("javascript:alert(1)"))
    }

    @Test fun hostAndFileName() {
        assertEquals("example.com", Urls.host("https://www.example.com/a"))
        assertEquals("my file.pdf", Urls.fileName("https://example.com/dl/my%20file.pdf?x=1"))
    }
}

class NetGuardTest {
    private fun ip(s: String) = InetAddress.getByName(s)

    @Test fun privateAddressesBlocked() {
        listOf("127.0.0.1", "10.0.0.5", "192.168.1.1", "172.16.0.1", "169.254.1.1", "100.64.0.1", "0.0.0.0", "::1", "fc00::1")
            .forEach { assertFalse("$it should be blocked", Net.isPublic(ip(it))) }
    }

    @Test fun publicAddressesAllowed() {
        listOf("8.8.8.8", "1.1.1.1", "93.184.216.34").forEach { assertTrue(Net.isPublic(ip(it))) }
    }
}

class CiteTest {
    @Test fun removesFakeMarkers() {
        assertEquals("Delhi hai.", Cite.clean("Delhi hai. [1]", 0))
        assertEquals("A [1] B", Cite.clean("A [1] B [3]", 2))
    }

    @Test fun leavesCodeBlocksAlone() {
        val t = "x\n```\na[5]\n```\ny [9]"
        assertEquals("x\n```\na[5]\n```\ny", Cite.clean(t, 0))
    }
}

class EvidenceTest {
    @Test fun citeDedupesAndRoundTrips() {
        val ev = Evidence()
        val a = ev.cite("https://example.com/a", "A")
        val b = ev.cite("https://example.com/a/", "A again")
        val c = ev.cite("https://example.org/", "B")
        assertEquals(a, b)
        assertEquals(2, ev.sourceCount())
        assertTrue(c > a)
        val v = Evidence.parse(ev.toJson())
        assertEquals(2, v.sources.size)
        assertEquals("https://example.com/a", v.sources[0].url)
    }

    @Test fun parseOfGarbageIsEmpty() {
        val v = Evidence.parse("not json")
        assertTrue(v.sources.isEmpty() && v.images.isEmpty() && v.downloads.isEmpty())
    }
}

class CiteExtraTest {
    @Test fun commaMarkersAreSplitAndChecked() {
        assertEquals("A [1][2]", Cite.clean("A [1, 2]", 3))
        assertEquals("A [1]", Cite.clean("A [1, 4]", 3))
        assertEquals("A", Cite.clean("A [1, 2]", 0))
    }

    @Test fun toolNamesInBracketsAreRemoved() {
        assertEquals("Dekho.", Cite.clean("Dekho. [search_images]", 2))
        assertEquals("a [x] b", Cite.clean("a [x] b", 2))
    }
}

class PickTest {
    private fun item(name: String, url: String = "https://x.org/$name") = DownloadItem(name, url, name.substringAfterLast('.'), -1, "x.org")

    @Test fun storeInstallersAreDropped() {
        val list = listOf(item("APKPure_1.01.5806_apkpure.com.apk"), item("vlc-3.0.apk", "https://get.videolan.org/vlc-3.0.apk"), item("uptodown-installer.apk"))
        val out = Pick.filter(list, "VLC apk")
        assertEquals(listOf("vlc-3.0.apk"), out.map { it.name })
    }

    @Test fun appFilesOnlyFromTrustedHosts() {
        val clone = item("vlc-clone.apk", "https://random-site.xyz/vlc-clone.apk")
        val doc = item("vlc-guide.pdf", "https://random-site.xyz/vlc-guide.pdf")
        assertEquals(listOf("vlc-guide.pdf"), Pick.filter(listOf(clone, doc), "VLC").map { it.name })
        // "termuxcommands.com" is not Termux: the site name must BE the asked name
        assertFalse(Pick.isTrustedApp(item("termux-apk-2026.apk", "https://termuxcommands.com/termux-apk-2026.apk"), listOf("termux", "apk")))
        assertTrue(Pick.isTrustedApp(item("termux.apk", "https://github.com/termux/termux-app/releases/download/v1/termux.apk"), listOf("termux")))
    }

    @Test fun userAskingForAStoreStillGetsIt() {
        assertFalse(Pick.isStoreInstaller("APKPure_3.20.apk", "apkpure app download"))
        assertTrue(Pick.isStoreInstaller("APKPure_3.20.apk", "vlc apk"))
    }

    @Test fun nothingMatchingMeansNothingShown() {
        val out = Pick.filter(listOf(item("something-else.apk")), "vlc apk")
        assertTrue(out.isEmpty())
    }

    @Test fun genericQueryKeepsEverythingExceptInstallers() {
        val out = Pick.filter(listOf(item("a.pdf"), item("b.pdf")), "download pdf file")
        assertEquals(2, out.size)
    }
}

class FreshTest {
    @Test fun livePagesUseMaxAgeNotDateFilter() {
        for (q in listOf("bitcoin price", "aaj sone ka bhav", "delhi weather today")) {
            assertEquals(null, Fresh.plan(q).range)
            assert(Fresh.plan(q).maxAgeHours != null)
        }
    }

    @Test fun scoresUseNewsTopic() {
        val p = Fresh.plan("India cricket team latest match score")
        assertEquals("news", p.topic)
        assertEquals("week", p.range)
    }

    @Test fun newsUsesNewsTopic() {
        val p = Fresh.plan("india tech news")
        assertEquals("news", p.topic)
        assertEquals("week", p.range)
        assertEquals("day", Fresh.plan("aaj ki news").range)
    }

    @Test fun plainQuestionsHaveNoDateFilter() {
        assertEquals(null, Fresh.plan("taj mahal history").range)
        assertEquals("year", Fresh.plan("latest iphone specs").range) // round 5: \"latest\" must not return last year's model
    }
}

class JoinTest {
    @Test fun glueIsFixed() {
        assertEquals("taaki tum samajh jaao aur aage", Join.merge("taaki tum samajh jaao", "aur aage"))
    }

    @Test fun sorryReplyIsNotAppended() {
        val base = "Fibonacci ka code ye hai, taaki tum fully samajh jaao"
        assertEquals(base, Join.merge(base, "Sorry yaar! Main tumhare request ko process karne mein thodi error ho gayi."))
    }

    @Test fun leadingApologyIsStrippedFromRealContinuation() {
        val more = "Ab agla step: " + "x".repeat(250)
        val out = Join.merge("Pehla hissa.", "Sorry! $more")
        assertTrue(out.endsWith(more))
        assertFalse(out.contains("Sorry"))
    }

    @Test fun repeatedTailIsNotDuplicated() {
        val out = Join.merge("Python me loop likhne ke liye for use karo", "likhne ke liye for use karo aur while bhi.")
        assertEquals("Python me loop likhne ke liye for use karo aur while bhi.", out)
    }

    @Test fun listAndPunctuationJoin() {
        assertEquals("Ye hai.\n- agla", Join.merge("Ye hai.", "- agla"))
        assertEquals("kaam hua.", Join.merge("kaam hua", "."))
    }
}

class DirectUrlTest {
    @Test fun directFileWithDownloadWord() {
        val u = "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf"
        assertEquals(u, Gate.directFileUrl("Https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf ye file download kar do"))
        assertEquals(u, Gate.directFileUrl("is link se file Download folder me save karo $u"))
    }

    @Test fun noDownloadWordOrNegationMeansNoAutoDownload() {
        val u = "https://example.com/a.pdf"
        assertNull(Gate.directFileUrl("is link ko samjhao $u"))
        assertNull(Gate.directFileUrl("$u download mat karo"))
        assertNull(Gate.directFileUrl("download kar do https://example.com/page.html"))
    }

    @Test fun needsWebHint() {
        assertTrue(Gate.needsWeb("aaj ki news batao"))
        assertTrue(Gate.needsWeb("https://example.com padho"))
        assertFalse(Gate.needsWeb("python me list kaise banate hain"))
    }
}

class LinksTest {
    private val known = listOf("https://hindi.goodreturns.in/gold-rates/delhi.html", "https://en.wikipedia.org/wiki/A_(b)")

    @Test fun realLinksStay() {
        val t = "dekho https://hindi.goodreturns.in/gold-rates/delhi.html. aur https://en.wikipedia.org/wiki/A_(b)"
        assertEquals(t, Links.clean(t, known))
    }

    @Test fun inventedPageBecomesRealPageOfSameSite() {
        assertEquals(
            "https://hindi.goodreturns.in/gold-rates/delhi.html",
            Links.clean("https://goodreturns.in/gold-price-in-delhi-today", known)
        )
    }

    @Test fun unknownSiteIsRemoved() {
        assertEquals("yahan (link confirm nahi hua).", Links.clean("yahan https://fake-site.com/x.", known))
    }

    @Test fun codeBlocksAreNotTouched() {
        val t = "```\ncurl https://fake-site.com/x\n```"
        assertEquals(t, Links.clean(t, known))
    }
}

class TrustedAppTest {
    private fun apk(url: String) = DownloadItem("termux.apk", url, "apk")

    @Test fun lookalikeSiteIsDropped() {
        val out = Pick.filter(
            listOf(apk("https://www.termuxcommands.com/Termux_apk/termux.apk"), apk("https://github.com/termux/termux-app/releases/download/v1/termux.apk")),
            "Termux official apk download"
        )
        assertEquals(1, out.size)
        assertEquals("github.com", java.net.URL(out[0].url).host)
    }

    @Test fun directImageLinkIsSaved() {
        assertEquals("https://x.org/a.png", Gate.directFileUrl("is image ko download karo https://x.org/a.png"))
    }
}

class Round5Test {
    private val today = java.time.LocalDate.of(2026, 12, 12)
    private fun hit(title: String, url: String, snip: String = "", date: String = "") = Tavily.Hit(title, url, snip, 0.5, date)

    @Test fun rupeeMeansInr() {
        assertEquals("1 dollar to rupaye INR Indian rupee", Query.normalize("1 dollar to rupaye"))
        assertEquals("usd to rupiah", Query.normalize("usd to rupiah"))
        assertEquals("bitcoin price", Query.normalize("bitcoin price"))
        assertEquals("dollar to inr rupee", Query.normalize("dollar to inr rupee"))
    }

    @Test fun datesInTitlesAndUrls() {
        assertEquals(java.time.LocalDate.of(2026, 2, 25), Fresh.mentionedDate("Delhi weather 25 Feb", today))
        assertEquals(java.time.LocalDate.of(2026, 10, 20), Fresh.mentionedDate("Bitcoin Price Today: \$81,516.2 (October 20, 2026)", today))
        assertEquals(java.time.LocalDate.of(2026, 10, 12), Fresh.mentionedDate("daily tech news top 60 october 12 2026", today))
        assertEquals(java.time.LocalDate.of(2026, 12, 4), Fresh.mentionedDate("rates 2026-12-04", today))
        assertNull(Fresh.mentionedDate("no date here at all", today))
    }

    @Test fun staleAndListingResultsAreDropped() {
        val plan = Fresh.plan("aaj ka mausam")
        val old = hit("Delhi weather 25 Feb", "https://www.abplive.com/delhi-weather-25-feb")
        val ok = hit("Delhi weather today", "https://www.ndtv.com/weather/delhi")
        val list = hit("aaj ka mausam", "https://m.economictimes.com/topic/aaj-ka-mausam")
        val out = Fresh.clean(listOf(old, ok, list), plan, today)
        assertEquals(listOf(ok), out)
        // nothing fresh at all: keep what exists, never return an empty list
        assertEquals(listOf(old), Fresh.clean(listOf(old), plan, today))
        assertTrue(Fresh.allStale(listOf(old), today))
        assertFalse(Fresh.allStale(listOf(old, ok), today))
    }

    @Test fun listingAndJunk() {
        assertTrue(Fresh.isListing("https://www.timesbull.com/tag/aaj-ka-mausam/page/29"))
        assertFalse(Fresh.isListing("https://www.ndtv.com/weather/delhi"))
        assertTrue(Fresh.isJunk("https://webhook.site/abc"))
        assertTrue(Fresh.isJunk("https://www.facebook.com/x/posts/1"))
        assertFalse(Fresh.isJunk("https://www.ndtv.com/"))
    }

    @Test fun moneyQueriesKeepTrustedSitesOnly() {
        val hits = listOf(
            hit("a", "https://convextrade.com/btc"), hit("b", "https://crypto.com/price/bitcoin"),
            hit("c", "https://coincoverage.org/btc"), hit("d", "https://www.coindesk.com/price/bitcoin")
        )
        assertEquals(listOf("https://crypto.com/price/bitcoin", "https://www.coindesk.com/price/bitcoin"), Fresh.prefer(hits, "Bitcoin price today").map { it.url })
        assertEquals(hits, Fresh.prefer(hits, "best phone under 15000"))
    }

    @Test fun latestGetsAYearWindow() {
        assertEquals("year", Fresh.plan("iPhone aur Pixel ke latest models compare karo").range)
        assertEquals("news", Fresh.plan("aaj ki latest news").topic)
    }

    @Test fun boilerplateLinks() {
        assertTrue(Readable.isBoilerplate(Link("Main page", "https://en.wikipedia.org/wiki/Main_Page")))
        assertTrue(Readable.isBoilerplate(Link("Log in", "https://en.wikipedia.org/w/index.php?title=Special:UserLogin&returnto=India")))
        assertTrue(Readable.isBoilerplate(Link("Donate", "https://donate.wikimedia.org/?x=1")))
        assertFalse(Readable.isBoilerplate(Link("South Asia", "https://en.wikipedia.org/wiki/South_Asia")))
        assertFalse(Readable.isBoilerplate(Link("List of countries by area", "https://en.wikipedia.org/wiki/List_of_countries_and_dependencies_by_area")))
    }

    @Test fun chatTitles() {
        assertEquals("Naya Chat", Title.make(null))
        assertEquals("Delhi ka mausam", Title.make("Delhi ka mausam"))
        assertTrue(Title.make("https://thisdomaindoesnotexist98765.com padho").contains("thisdomaindoesnotexist98765.com"))
        assertTrue(Title.make("https://example.com").contains("example.com"))
        assertTrue(Title.make("https://www.wikipedia.org/wiki/India ye page padho aur 5 points batao").startsWith("ye page padho"))
    }

    @Test fun followUpDownloadUsesLastCard() {
        val card = "https://example.com/vlc.apk"
        assertEquals(card, Gate.followUpDownload("Haan ab isko download karo", card))
        assertNull(Gate.followUpDownload("WhatsApp download karo", card))
        assertNull(Gate.followUpDownload("isko download mat karo", card))
        assertNull(Gate.followUpDownload("ab download karo https://y.com/b.pdf", card))
        assertNull(Gate.followUpDownload("isko download karo", null))
    }
}
