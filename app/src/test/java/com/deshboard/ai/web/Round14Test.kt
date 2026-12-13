package com.deshboard.ai.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime

/** Round 14: the chat that went wrong on 13 Dec (Play Store "sakte ho", PUBG links, Naruto episode, "jo link diye"). */
class Round14Test {
    // ---- "Playstore pe search kar sakte ho" searched the Play Store for "sakte ho"
    @Test fun abilityQuestionIsNotASearch() {
        listOf("Playstore pe search kar sakte ho", "play store par search kar sakte ho?", "kya tum youtube par search kar sakte ho", "can you search on github")
            .forEach { assertNull(it, Commands.site(it)) }
        assertEquals("play", Commands.capability("Playstore pe search kar sakte ho")!!.key)
        val ans = Self.reply("Playstore pe search kar sakte ho", ZonedDateTime.now())
        assertNotNull(ans)
        assertTrue(ans!!.contains("Play Store") && ans.contains("search kar sakta hoon"))
    }

    @Test fun abilityWithANameIsStillARequest() {
        assertEquals("pubg", Commands.site("playstore par pubg search kar sakte ho")!!.query)
        assertNull(Commands.capability("playstore par pubg search kar sakte ho"))
    }

    // ---- "PUBG dekho playstore pe" was answered by the model with made-up links (BGMI / WeChat's id)
    @Test fun dekhoOnANamedSiteSearches() {
        val a = Commands.site("PUBG dekho playstore pe")!!
        assertEquals("play", a.site.key)
        assertEquals("pubg", a.query)
        assertNull("a bare 'youtube dekho' is not a clear command", Commands.site("youtube dekho"))
        assertEquals("lofi", Commands.site("lofi check karo youtube par")!!.query)
    }

    @Test fun dekhoWithoutASiteIsLeftAlone() {
        listOf("mera phone dekho", "aaj ka mausam dekho", "ye code dekho", "dekho kya likha hai", "youtube me kya chal raha hai dekho yaar ye sab kuch")
            .forEach { assertNull(it, Commands.site(it)) }
    }

    @Test fun madeUpStoreLinksAreRemoved() {
        val text = "- [PUBG Mobile](https://play.google.com/store/apps/details?id=com.tencent.mm) - Tencent\n" +
            "- [VLC](https://play.google.com/store/apps/details?id=org.videolan.vlc) - VideoLAN\n" +
            "Link: https://play.google.com/store/apps/details?id=com.gamersclub.bgmi"
        val known = listOf("https://play.google.com/store/apps/details?id=org.videolan.vlc")
        val out = Links.cleanStore(text, known)
        assertFalse(out, out.contains("com.tencent.mm"))
        assertFalse(out, out.contains("com.gamersclub.bgmi"))
        assertTrue(out, out.contains("PUBG Mobile (link confirm nahi hua)"))
        assertTrue(out, out.contains("id=org.videolan.vlc"))
        assertEquals("kuch nahi", Links.cleanStore("kuch nahi", known))
    }

    // ---- "Naruto ka ek episode dwonlod karo": no hunt for unofficial copies
    @Test fun episodeDownloadIsNotSearchedFor() {
        val b = Rights.check("Anime dekho website pe dekho Naruto ka ek episode dwonlod karo")!!
        assertEquals("media", b.kind)
        assertEquals("Naruto", b.title)
        val r = Rights.reply(b)
        assertTrue(r, r.contains("justwatch.com/in/search?q=Naruto"))
        assertTrue(r, r.contains("download nahi dunga"))
        assertEquals("piracy", Rights.check("WhatsApp mod apk download karo")!!.kind)
        assertEquals("media", Rights.check("Avengers full movie 1080p download karo")!!.kind)
    }

    @Test fun ordinaryDownloadsAreNotBlocked() {
        listOf(
            "vlc download karo", "python tutorial pdf download karo", "big buck bunny movie download karo", "movie maker app download karo",
            "download cancel karo", "naruto episode download mat karo", "Fourier series notes pdf download karo", "https://example.com/a.mp4 download karo",
            "qwen 0.5b download link do", "movie wallpapers download karo", "mera video download karna hai"
        ).forEach { assertNull(it, Rights.check(it)) }
    }

    // ---- "Ye kya hai" / "jo link diye uski baat kya hai" started a new web search for the word "link"
    @Test fun followUpAboutThePreviousReply() {
        listOf("Are jo link diye ho uski baat kya hai", "Ye kya hai", "yeh kya hai?", "jo link diye wo khulte nahi", "iska matlab kya hai", "ye sab links kis baare me hain")
            .forEach { assertTrue(it, Follow.aboutPrevious(it, true)) }
        assertFalse(Follow.aboutPrevious("Ye kya hai", false))
    }

    @Test fun otherMessagesAreNotFollowUps() {
        listOf("ye link download karo", "ek aur link do", "in dino kya chal raha hai", "python kya hai", "ye link kholo", "iphone ka link bhejo", "mausam kaisa hai")
            .forEach { assertFalse(it, Follow.aboutPrevious(it, true)) }
    }

    @Test fun followUpPromptCarriesTheSources() {
        val p = Follow.prompt("Ye kya hai", "Pehle ke links", listOf(Source(1, "Naruto episodes guide", "https://a.example/x", "how to download")))
        assertTrue(p, p.contains("Naruto episodes guide") && p.contains("https://a.example/x"))
        assertTrue(p, p.contains("Naya internet search"))
    }

    // ---- the reply that was only "[1] url [2] url ..."
    @Test fun bareLinkDumpIsReplacedByANamedList() {
        val dump = "[1] https://www.ifunia.com/resource/download-naruto.html\n[2] https://cisdem.com/resource/download-naruto-episodes-english-dub.html\n[3] https://www.allavsoft.com/how-to/x.html"
        assertTrue(Follow.bareLinks(dump))
        assertFalse(Follow.bareLinks("Ye rahi official site: https://www.python.org, wahan se Windows ka installer milega."))
        assertFalse(Follow.bareLinks("Koi link nahi mila."))
        val list = Follow.sourceList(listOf(Source(1, "iFunia guide", "https://www.ifunia.com/a", "Download Naruto"), Source(2, "Cisdem [guide]", "https://cisdem.com/b")))
        assertTrue(list, list.startsWith("Ye pages mile:"))
        assertTrue(list, list.contains("[iFunia guide](https://www.ifunia.com/a)"))
        assertTrue(list, list.contains("[Cisdem (guide)](https://cisdem.com/b)"))
    }

    // ---- the search result with a "secret hookup" and an explicit story
    @Test fun adultSearchHitsAreDropped() {
        assertTrue(Adult.text("Link slang: a sneaky link means a secret hookup"))
        assertTrue(Adult.text("A very personal and explicit story"))
        assertTrue(Adult.hit(Tavily.Hit("Sexy chat", "https://x.example/porn/1", "", 0.5, "")))
        assertFalse(Adult.text("Link building, backlinks and SEO"))
        assertFalse(Adult.text("Seen with the naked eye through a telescope"))
        assertFalse(Adult.text("Sex education for teenagers: a school guide"))
    }

    // ---- "kya kar sakte ho" lists the new abilities
    @Test fun abilityListHasTheNewFeatures() {
        val t = Self.CAN_TEXT
        assertTrue(t.contains("Play Store") && t.contains("browser") && t.contains("cancel") && t.contains("PDF"))
        assertTrue(Self.CANNOT.contains("piracy"))
    }
}
