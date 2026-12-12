package com.deshboard.ai.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Round11Test {
    @Test fun imageFollowUp() {
        assertTrue(ImageRules.isFollowUp("Image ke saat batao"))
        assertTrue(ImageRules.isFollowUp("inki photo bhi dikhao"))
        assertFalse(ImageRules.isFollowUp("Taj Mahal ki image dikhao"))
        assertFalse(ImageRules.isFollowUp("image banao"))
        assertFalse(ImageRules.isFollowUp("batao"))
    }

    @Test fun namesComeFromCitedSources() {
        val s = listOf(Source(1, "Urban X: The Beginning - Apps on Google Play", "https://a.com"), Source(2, "ALT CITY | Store", "https://b.com"), Source(3, "Other", "https://c.com"))
        assertEquals(listOf("Urban X: The Beginning", "ALT CITY"), ImageRules.namesFrom("x [1] y [2]", s).map { it.first })
    }

    @Test fun hugePicturesAreBounded() {
        for ((w, h) in listOf(1000 to 20000, 20000 to 900, 4000 to 3000, 300 to 200)) {
            val n = ImageRules.sampleFor(w, h, 640)
            assertTrue((w / n).toLong() * (h / n) <= 640L * 640 * 4)
            assertTrue(maxOf(w, h) / n <= 4096)
        }
        assertEquals(1, ImageRules.sampleFor(300, 200, 640))
    }

    @Test fun interleaveAndSvg() {
        assertEquals(listOf(1, 3, 2), ImageRules.interleave(listOf(listOf(1, 2), listOf(3))))
        assertTrue(ImageRules.isSvg("https://a.com/x.SVG?v=1"))
    }
}
