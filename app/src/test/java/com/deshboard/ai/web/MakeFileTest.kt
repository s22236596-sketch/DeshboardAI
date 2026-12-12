package com.deshboard.ai.web

import org.junit.Assert.*
import org.junit.Test

class MakeFileTest {
    @Test fun intent() {
        assertTrue(MakeFile.wants("ek calculator ki html file banao aur download do", false))
        assertTrue(MakeFile.wants("isko download karo", true))
        assertFalse(MakeFile.wants("VLC apk download link do", false))
        assertFalse(MakeFile.wants("file mat banao", false))
    }
    @Test fun blockAndName() {
        val b = MakeFile.extract("Lo:\n```python\nprint(1)\n```")!!
        assertEquals("print(1)", b.body)
        assertEquals("a.py", MakeFile.name("a.py file banao", b.lang))
    }
}
