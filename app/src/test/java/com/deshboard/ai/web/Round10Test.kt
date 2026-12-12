package com.deshboard.ai.web

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The chat of 13 Dec: "Qwen 0.5b link do" -> "Haa" -> "Karo" -> "Dwonlod page ka do na" -> ... and its relatives. */
class Round10Test {
    private val q = "Qwen ka 0.5b ka llm dwonlod link do"
    private val asked = "Seedhi file link mil jaye to... Kya tum chahte ho ki main Qwen 0.5B LLM ke liye download links search karun?"

    @Test fun yesCarriesTheQuestion() {
        assertEquals(q, Gate.pending("Haa", asked, listOf(q)))
        assertEquals(q, Gate.pending("Karo", "Theek hai Shahnawaz, main check karta hoon.", listOf(q, "Haa")))
        assertEquals(q, Gate.pending("ok kar do", asked, listOf(q)))
        assertNull(Gate.pending("ok", "Delhi me aaj 20 degree hai.", listOf("mausam")))
        assertNull(Gate.pending("thanks", asked, listOf(q)))
    }

    @Test fun permissionAndPromiseAreStalls() {
        assertTrue(Polish.stalls(asked))
        assertTrue(Polish.stalls("Theek hai Shahnawaz, main check karta hoon."))
        assertTrue(Polish.stalls("Kya tum Hugging Face se download karna chahte ho, ya kisi aur platform se?"))
        assertFalse(Polish.stalls("Delhi me aaj 20 degree hai."))
    }

    @Test fun typosAndLinkRequests() {
        for (m in listOf(q, "Gguf ke dwonlod page ka link do", "Do jaga se dwonlod ho", "Dwonlod page ka do na"))
            assertTrue(m, Gate.wantsLink(m, Hub.topic(m, listOf(q))))
        assertTrue(Gate.allowDownload("isko dwonlod karo"))
        assertFalse(Gate.allowDownload("Dwonlod page ka do na"))
        assertFalse(Gate.wantsLink("python me file download karne ka code do"))
    }

    @Test fun modelRequestsAreUnderstood() {
        assertEquals(Hub.Want("qwen", "", "0.5b", false, emptySet()), Hub.want(q))
        assertEquals("2.5", Hub.want("qwen 2.5 0.5 b gguf")!!.version)
        assertEquals("3.2", Hub.want("llama 3.2 1b download")!!.version)
        assertEquals("e2b", Hub.want("gemma 4 e2b litertlm")!!.size)
        assertEquals("qwen", Hub.want(Hub.topic("Gguf ke dwonlod page ka link do", listOf(q)))!!.family)
        assertEquals("0.5b", Hub.want(Hub.topic("Do jaga se dwonlod ho", listOf(q, "Haa", "Karo")))!!.size)
        assertNull(Hub.want("VLC ka link do"))
        assertNull(Hub.want("llama.cpp download"))
        assertEquals("VLC ka link do", Hub.topic("VLC ka link do", listOf(q)))
    }

    @Test fun otherShortcutsDoNotStealModels() {
        assertNull(Actions.appToGet("qwen download karo"))
        assertNull(Models.pick("gemma 3 1b gguf link do", emptyList()))
        assertNull(Models.pick("Gguf ke download page ka link do", listOf("gemma 4b download karo")))
        assertNotNull(Models.pick("gemma 4b download karo", emptyList()))
        assertEquals("qwen 0.5b llm download karo", Gate.downloadTopic(listOf("qwen 0.5b llm download karo")))
    }

    @Test fun fileTypesAndBlobLinks() {
        assertEquals("gguf", Readable.fileExt("https://x.com/a/model.gguf"))
        assertEquals("litertlm", Readable.fileExt("https://x.com/a/model.litertlm"))
        val blob = "https://huggingface.co/bartowski/A-GGUF/blob/main/a.gguf"
        val good = "https://huggingface.co/bartowski/A-GGUF/resolve/main/a.gguf"
        assertEquals(good, Hub.direct(blob))
        assertEquals("yeh [a]($good) lo", Hub.fixAnswer("yeh [a]($blob) lo"))
    }

    @Test fun onlyTheRightRepositoryFits() {
        val w = Hub.want(q)!!
        fun fits(id: String) = Hub.fits(Hub.Repo(id, 1), w, true)
        assertTrue(fits("Qwen/Qwen2.5-0.5B-Instruct-GGUF"))
        assertFalse(fits("Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF"))
        assertFalse(fits("Qwen/Qwen2.5-1.5B-Instruct-GGUF"))
        assertFalse(fits("Qwen/Qwen2.5-0.5B-Instruct"))
        val order = Hub.rank(listOf(Hub.Repo("someone/Replete-Qwen-0.5b-GGUF", 9_000_000), Hub.Repo("Qwen/Qwen1.5-0.5B-Chat-GGUF", 5),
            Hub.Repo("Qwen/Qwen2.5-0.5B-Instruct-GGUF", 1)), "qwen")
        assertEquals("Qwen/Qwen2.5-0.5B-Instruct-GGUF", order.first().id)
    }

    // ---- real network (DSH_LIVE=1): every link given to the user must open

    private val http = Http()
    private fun live() = assumeTrue(System.getenv("DSH_LIVE") == "1")

    private fun check(label: String, f: Hub.Found?) {
        assertNotNull(label, f)
        println("== $label -> ${f!!.title} ${f.note}")
        (f.pages.map { it.url } + f.files.map { it.url }).forEach { u ->
            val code = http.probe(u, 20_000)?.code
            println("   $code $u")
            assertTrue("$label $u -> $code", code == 200 || code == 206)
        }
    }

    @Test fun liveModels() {
        live()
        for (m in listOf(q, "llama 1b gguf link", "smollm 360m download link", "gemma 3 1b gguf", "phi 3.5 mini gguf link",
            "deepseek 1.5b gguf", "tinyllama gguf download", "qwen 1.5b litertlm")) {
            val f = Hub.model(Hub.want(m)!!, http)
            check(m, f)
            assertTrue(m, f!!.files.isNotEmpty())
        }
    }

    @Test fun liveApps() {
        live()
        for (a in listOf("termux apk", "newpipe apk download")) {
            val f = Hub.app(a, http)
            check(a, f)
            assertTrue(a, f!!.files.first().name.endsWith(".apk"))
        }
        assertNull(Hub.app("whatsapp apk download", http))
    }
}
