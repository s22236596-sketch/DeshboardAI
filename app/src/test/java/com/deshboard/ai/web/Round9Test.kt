package com.deshboard.ai.web

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class Round9Test {
    @Test fun nameIsParsed() {
        assertEquals("Shahnawaz", Actions.name("Mera naam shahnawaz hai yaad rakhna"))
        assertEquals("Anna Lee", Actions.name("my name is anna lee and i need help"))
        assertEquals("Raj", Actions.name("mera naam hai raj"))
        assertNull(Actions.name("Mera naam kya hai"))
        assertNull(Actions.name("mera naam kya hai?"))
        assertNull(Actions.name("Termux download karo"))
    }

    @Test fun nameDoesNotBecomeAnAlarm() {
        assertNull(Actions.alarm("Mera naam shahnawaz hai yaad rakhna", 21, 50))
    }

    @Test fun overflowIsRecognised() {
        assertTrue(Actions.isOverflow("Status Code: 8. Message: Not enough space left in the context window for the input: 3250 tokens in the context + 972 input tokens >= 4096 max number of tokens."))
        assertFalse(Actions.isOverflow("Model file nahi mili"))
        assertFalse(Actions.isOverflow(null))
    }

    @Test fun shareMarketQuestions() {
        assertEquals(Live.Ask.Stock(listOf("^BSESN", "^NSEI")), Live.detect("share Market ke bade me tohra batao"))
        assertEquals(Live.Ask.Stock(listOf("^NSEI")), Live.detect("Nifty aaj kitna hai"))
        assertEquals(Live.Ask.Stock(listOf("^NSEBANK")), Live.detect("bank nifty ka haal"))
        assertEquals(Live.Ask.Stock(listOf("^BSESN", "^NSEI")), Live.detect("sensex aur nifty ka bhav"))
        assertNull(Live.detect("share market kya hota hai"))
        assertNull(Live.detect("sensex ka itihas"))
    }

    @Test fun shareMarketFormat() {
        val j = JSONObject("""{"chart":{"result":[{"meta":{"symbol":"^NSEI","regularMarketPrice":25921.8,"regularMarketChangePercent":-0.16,"regularMarketDayHigh":25953.9,"regularMarketDayLow":25549.9,"regularMarketTime":1796983861}}]}}""")
        val s = Live.formatStock(j, ZoneId.of("Asia/Kolkata"))!!
        assertTrue(s, "Nifty 50: 25,921.80" in s)
        assertTrue(s, "-0.16%" in s)
        assertTrue(s, "25,953.90" in s)
        assertNull(Live.formatStock(JSONObject("""{"chart":{"result":null}}"""), ZoneId.of("UTC")))
    }

    @Test fun shareMarketFallsBackToPreviousClose() {
        val j = JSONObject("""{"chart":{"result":[{"meta":{"symbol":"^BSESN","regularMarketPrice":110.0,"chartPreviousClose":100.0}}]}}""")
        assertTrue("+10.00%" in Live.formatStock(j, ZoneId.of("UTC"))!!)
    }
}
