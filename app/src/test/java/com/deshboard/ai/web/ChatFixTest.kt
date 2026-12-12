package com.deshboard.ai.web

import org.junit.Assert.*
import org.junit.Test

class ChatFixTest {
    private val first = "Genmma ka 4b jo phone pe chal sakte usko download karo"

    @Test fun gemmaChat() {
        assertEquals("Gemma 4 E4B", Models.pick(first, emptyList())!!.single().name)
        assertNotNull(Models.pick("Are jo temrux me chalta hai vo wala apk hai mera usme lagaunga", listOf(first)))
        assertNotNull(Models.pick("Link do", listOf(first)))
        assertNull(Models.pick("VLC ka link do", listOf(first)))
    }
    @Test fun leakedCall() {
        val s = "web_search{query:<|\"|>Gemma 4 link<|\"|>}<tool_call|>"
        assertEquals("Gemma 4 link", ToolLeak.parse(s)!!.third)
        assertEquals("", ToolLeak.strip(s))
    }
}
