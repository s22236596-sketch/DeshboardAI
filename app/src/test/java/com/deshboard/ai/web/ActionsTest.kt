package com.deshboard.ai.web

import org.junit.Assert.*
import org.junit.Test

class ActionsTest {
    @Test fun alarmTime() {
        val a = Actions.alarm("Mujhe 10 baje khana khana hai yaad rakhna", 21, 50)!!
        assertEquals(22, a.hour)
    }
    @Test fun appName() {
        assertEquals("termux", Actions.appToGet(Actions.fix("Termux dwonlod ksro")))
    }
    @Test fun lineAndLink() {
        val text = "1. a\n2. b\n3. GitHub Releases"
        val r = Actions.fromReply("3 no line save kar do fill me or GitHub line pe le jao", text, "$text\nhttps://github.com/termux/termux-app/releases")!!
        assertEquals("3. GitHub Releases", r.save)
        assertTrue("github" in r.open!!)
    }
}
