package com.deshboard.ai.web

import org.junit.Assert.*
import org.junit.Test

class Round8Test {
    @Test fun webRefusalFound() {
        assertTrue(Polish.webRefusal("Lekin, main direct internet search nahi kar sakti."))
        assertFalse(Polish.webRefusal("Internet search se ye mila: aaj baarish hogi."))
    }
    @Test fun imageCommandIsBare() {
        assertTrue(Gate.isBareCommand("is image ko download karo https://a.org/x.png"))
    }
}
