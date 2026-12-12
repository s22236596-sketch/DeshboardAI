package com.deshboard.ai.web

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Round12Test {
    private val today = LocalDate.of(2026, 12, 13)
    private val now = ZonedDateTime.of(2026, 12, 13, 3, 50, 0, 0, ZoneId.of("Asia/Kolkata"))

    @Test fun staleTopicsAreSearched() {
        for (q in listOf(
            "40k me achha phone batao", "best laptop under 60000", "iphone 17 kitne ka hai", "india ka pm kaun hai",
            "aaj ka sona ka bhav", "latest gemma model konsa hai", "bitcoin price", "kal ka mausam delhi", "ipl score kya hai",
            "sasta tv kaunsa lun", "best earbuds under 2000"
        )) assertNotEquals(q, Need.Kind.NONE, Need.kind(q))
    }

    @Test fun knowledgeQuestionsAreNot() {
        for (q in listOf(
            "python me list kaise sort karte hain", "regex match kaise karte hain", "is code ka result kya aayega",
            "api rate limit kaise handle kare", "mujhe ek kahani sunao", "hello kaise ho", "2+2 kya hota hai",
            "kotlin me class kya hota hai", "git commit kaise undo kare", "photosynthesis samjhao"
        )) assertEquals(q, Need.Kind.NONE, Need.kind(q))
    }

    @Test fun userCanForbidSearch() {
        assertTrue(Need.mustSearch("40k me achha phone batao"))
        assertFalse(Need.mustSearch("40k me achha phone batao, search mat karo"))
    }

    @Test fun queryIsShortAndDated() {
        assertEquals("best phone under 40000 India 2026", Need.query("40k me achha phone batao", today))
        assertEquals("Aaj delhi ka mausam", Need.searchQuery(Need.Kind.LIVE, "Aaj delhi ka mausam", today))
        assertEquals("india ka pm kaun hai 2026", Need.searchQuery(Need.Kind.OFFICE, "india ka pm kaun hai", today))
    }

    @Test fun modelListFromMemoryIsCaught() {
        assertTrue(Need.looksFromMemory("Options: Nothing Phone (2a), Galaxy M34, Nord CE 4 aur Redmi Note 13"))
        assertFalse(Need.looksFromMemory("Step 1 pehle, Step 2 phir, Step 3 aakhir me, Chapter 4 bhi dekho"))
        assertFalse(Need.looksFromMemory("```\nGalaxy S24 Pixel 8 Nord CE 4\n```\nye code hai"))
        assertFalse(Need.looksFromMemory("Python 3 me ye chalta hai"))
    }

    @Test fun answerPromptsKeepTheModelToTheResults() {
        val ok = Need.answerPrompt("best phone", "best phone under 40000", "[1] Moto G - Rs 14,999", Need.Kind.RECOMMEND)
        assertTrue("[1] Moto G" in ok && "tool call mat karo" in ok && "3 se 5 options" in ok)
        val bad = Need.answerPrompt("best phone", "best phone", "Error: Tavily 401", Need.Kind.RECOMMEND)
        assertTrue("Tavily 401" in bad && "Koi tool call mat karo" in bad)
    }

    @Test fun clockIsExact() {
        assertTrue(Self.reply("time batao", now)!!.contains("03:50 AM"))
        assertTrue(Self.reply("aaj kya din hai", now)!!.contains("Sunday, 13 December 2026"))
        assertNull(Self.reply("kal ka din", now))
        assertNull(Self.reply("10 baje yaad dilana", now))
        assertNull(Self.reply("time table kaise banate hain", now))
    }

    @Test fun abilitiesAreFixedText() {
        assertEquals(Self.CAN_TEXT, Self.reply("tum kya kya kar sakte ho", now))
        assertEquals(Self.CONTROL_TEXT, Self.reply("kya tum termux control kar sakte ho", now))
        assertEquals(Self.NOT_SUPPORTED, Self.reply("ek pdf bana do", now))
        assertNull(Self.reply("python me file read kaise karte hain", now))
        assertNull(Self.reply("pdf download karo", now))
    }
}
