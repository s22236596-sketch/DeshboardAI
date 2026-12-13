package com.deshboard.ai.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Round 15: the chat of 13 Dec (Pokemon seasons, "Anime ke bade me", the crash log, the project audit, "11527 >= 4096"). */
class Round15Test {
    private val today = LocalDate.of(2026, 12, 13)

    private val LOG = "Sun Dec 13 01:51:01 GMT+05:30 2026 reason=4 status=0 rssMB=0 crash\n" +
        "Sun Dec 13 01:39:57 GMT+05:30 2026 reason=3 status=0 rssMB=82 \n" +
        "Sat Dec 12 22:26:05 GMT+05:30 2026 reason=3 status=0 rssMB=80 \n"

    private fun att(name: String, text: String, kind: AttKind = AttKind.TEXT, size: Long = text.length.toLong()) =
        Att("1", name, kind, "/x/$name", size, "text/plain", text = text)

    // ---- "Pokemon ke kitne session hai" was answered with "check karna padega"
    @Test fun seasonCountIsSearched() {
        assertEquals(Need.Kind.RECENT, Need.kind("Pokemon ke kitne session hai"))
        assertEquals(Need.Kind.RECENT, Need.kind("naruto ke kitne episodes hain"))
        assertEquals(Need.Kind.RECENT, Need.kind("how many seasons does one piece have"))
        val q = Need.query("Pokemon ke kitne session hai", today)
        assertTrue(q, q.contains("how many") && q.contains("seasons") && q.contains("pokemon") && q.contains("2026"))
        assertEquals(Need.Kind.NONE, Need.kind("mere kitne paise bache hain"))
        assertEquals(Need.Kind.NONE, Need.kind("python seekhna hai kitne chapters padhne honge code ke saath"))
    }

    // ---- "Anime ke bade me" only completes the question before it
    @Test fun clarificationJoinsThePreviousQuestion() {
        val prev = listOf("Pokemon ke kitne session hai")
        assertEquals("Pokemon ke kitne session hai anime", Follow.clarify("Anime ke bade me", prev))
        assertEquals("Pokemon ke kitne session hai game", Follow.clarify("game ke baare mein", prev))
        assertEquals("Pokemon ke kitne session hai movie", Follow.clarify("aur movie ke liye", prev))
        assertNull(Follow.clarify("Anime ke bade me", emptyList()))
        assertNull(Follow.clarify("Anime ke bade me", listOf("hello")))
        assertNull(Follow.clarify("iske baare me batao", prev))
        assertNull(Follow.clarify("mere baare me", prev))
        assertNull(Follow.clarify("pokemon kya hai", prev))
        // two clarifications in a row still point at the real question
        assertEquals("Pokemon ke kitne session hai movie", Follow.clarify("movie ke baare me", listOf("Pokemon ke kitne session hai", "Anime ke bade me")))
    }

    @Test fun deflectionTriggersASearch() {
        val reply = "Pokemon ke kitne sessions hain, yeh toh aapko game mein check karna padega, dost. Kya aap kisi specific Pokemon game ke baare mein pooch rahe ho? Batao, main help kar dunga."
        assertTrue(Polish.stalls(reply))
        assertTrue(Polish.deflects("Kya aap kisi khaas anime ke baare me baat kar rahe ho?"))
        assertFalse(Polish.deflects("Aapko Settings me jaakar Wi-Fi check karna padega."))
        assertFalse(Polish.deflects("Pokemon anime ke 25 seasons hain [1]."))
    }

    // ---- "Crash log me kya hai samjhao": reason 3 / 4 explained wrongly
    @Test fun exitRecordIsDecodedByTheApp() {
        val d = LogDecode.decode(LOG)!!
        assertTrue(d, d.contains("LOW_MEMORY (reason 3)") && d.contains("phone ki RAM kam padi"))
        assertTrue(d, d.contains("CRASH (reason 4)") && d.contains("pata nahi"))
        assertTrue(d, d.contains("~82 MB"))
        assertEquals(3, LogDecode.parse(LOG).size)
        assertNull(LogDecode.decode("kuch aur likha hai"))
    }

    @Test fun crashLogQuestionIsAnsweredWithoutTheModel() {
        val a = LogDecode.answer(listOf(att("crash.txt", LOG)), "Crash log me kya hai samjhao")!!
        assertTrue(a, a.contains("Deshboard AI app ke band hone ka record"))
        assertTrue(a, a.contains("2 baar LOW_MEMORY") && a.contains("1 baar CRASH"))
        assertTrue(a, a.contains("phone ki RAM kam padi") && a.contains("Low mode"))
        assertFalse(a, a.contains("IT professional"))
        assertNull(LogDecode.answer(listOf(att("crash.txt", LOG)), "isko fix karo"))
        assertNull(LogDecode.answer(listOf(att("notes.txt", "hello world")), "samjhao"))
        assertNull(LogDecode.answer(emptyList(), "samjhao"))
        val withStack = att("crash.txt", LOG + "\njava.lang.IllegalStateException: Module load nahi hai\n\tat com.deshboard.ai.Llm.generate(Llm.kt:150)\n")
        assertTrue(LogDecode.answer(listOf(withStack), "kya hai ye")!!.contains("java.lang.IllegalStateException: Module load nahi hai"))
    }

    @Test fun logGivenToTheModelCarriesTheDecoding() {
        val p = Atts.prompt(listOf(att("crash.txt", LOG)), "isme kya error hai, fix batao", 4000, 0, false).first
        assertTrue(p, p.contains("pehle se decode kiya hai") && p.contains("LOW_MEMORY"))
    }

    // ---- the "project audit" that read one report
    private fun zipText(n: Int): String {
        val sb = StringBuilder("ZIP me $n entries. Files:\n")
        (1..n).forEach { sb.append("- f$it.py\n") }
        (1..4).forEach { sb.append("\n--- f$it.py ---\n").append("def a$it():\n    pass\n".repeat(200)) }
        return sb.toString()
    }

    @Test fun everyFileInAZipGetsAShare() {
        val fit = DocText.fitZip(zipText(8), 3000)
        assertTrue(fit.length <= 3000)
        (1..4).forEach { assertTrue("f$it.py", fit.contains("--- f$it.py ---")) }
        assertEquals("kuch nahi", DocText.fitZip("kuch nahi", 3000))
    }

    @Test fun whatWasNotReadIsSaid() {
        val zip = att("project.zip", zipText(14), AttKind.ZIP, 90_000)
        val note = Atts.coverage(listOf(zip), 3000)
        assertNotNull(note)
        assertTrue(note!!, note.contains("project.zip") && note.contains("14 files") && note.contains("sirf 4"))
        val p = Atts.prompt(listOf(zip), "audit karo bug dhundo", 3000, 0, false).first
        assertTrue(p, p.contains("Zaroori: files poori nahi hain") && p.contains("andaaza mat likho"))
        // a small file that fits whole gets no warning
        val small = att("a.txt", "hello world")
        assertNull(Atts.coverage(listOf(small), 3000))
        assertFalse(Atts.prompt(listOf(small), "kya hai", 3000, 0, false).first.contains("Zaroori: files poori nahi hain"))
        // a big text file read only in part
        val big = att("main.py", "x = 1\n".repeat(2000), size = 80_000)
        assertTrue(Atts.coverage(listOf(big), 3000)!!.contains("main.py: sirf pehle 3000 akshar"))
    }

    // ---- "Input token ids are too long ... 11527 >= 4096"
    @Test fun windowIsCountedBeforeSending() {
        val msg = "Error: Status Code: 3. Message: Input token ids are too long. Exceeding the maximum number of tokens allowed: 11527 >= 4096"
        assertTrue(Actions.isOverflow(msg))
        assertEquals(11527 to 4096, Budget.overflowNumbers(msg))
        assertNull(Budget.overflowNumbers("koi aur error"))
        for (ctx in listOf(4096, 5120, 6144)) {
            val f = Budget.forAttachments(ctx, 2000, 1500, 100, 9000, 4, 5000)
            val used = Budget.tokens(2000) + Budget.tokens(100) + Budget.OUT_RESERVE + Budget.OVERHEAD + Budget.tokens(f.chars) + f.images * Budget.IMAGE_TOKENS
            assertTrue("ctx $ctx used $used", used <= ctx)
            assertTrue(f.chars in 600..9000)
        }
        val small = Budget.forAttachments(4096, 2000, 1500, 100, 9000, 4, 5000)
        val big = Budget.forAttachments(6144, 2000, 1500, 100, 9000, 4, 5000)
        assertTrue(small.chars < big.chars || small.images < big.images)
    }

    @Test fun overlongPromptKeepsStartAndQuestion() {
        val p = "START" + "x".repeat(20_000) + "User ka sawal: kya hai ye?"
        val t = Budget.trimPrompt(p, 3000)
        assertTrue(t.length <= 3000)
        assertTrue(t.startsWith("START") && t.endsWith("kya hai ye?") && t.contains("kaata gaya"))
        assertEquals("chhota", Budget.trimPrompt("chhota", 3000))
    }
}
