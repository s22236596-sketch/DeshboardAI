package com.deshboard.ai.web

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class Round13Test {
    private fun zipOf(vararg files: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            for ((n, b) in files) {
                z.putNextEntry(ZipEntry(n))
                z.write(b)
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test fun cancelDownloadCommands() {
        listOf("download cancel karo", "Download roko", "ye download band karo", "cancel the download", "डाउनलोड रोक दो")
            .forEach { assertTrue(it, Commands.cancelDownload(it, false)) }
        assertTrue(Commands.cancelDownload("cancel karo", true))
        assertFalse(Commands.cancelDownload("cancel karo", false))
        listOf("download karo", "download cancel kaise kare", "meri flight cancel ho gayi", "vlc download karo", "band ka gana dhundo")
            .forEach { assertFalse(it, Commands.cancelDownload(it, true)) }
    }

    @Test fun siteCommands() {
        assertEquals("vlc", Commands.site("play store par vlc search karo")!!.query)
        assertEquals("play", Commands.site("Playstore me whatsapp dhundo")!!.site.key)
        assertEquals("lofi songs", Commands.site("youtube pe lofi songs search karo")!!.query)
        assertEquals("gsmarena.com", Commands.site("gsmarena.com par pixel 10 search karo")!!.site.domain)
        assertEquals("", Commands.site("youtube kholo")!!.query)
        assertEquals("github.com", Commands.site("github.com kholo")!!.site.domain)
        assertNull(Commands.site("play store se vlc download karo"))
        assertNull(Commands.site("play store par app kaise publish kare"))
        assertNull(Commands.site("aaj ki news search karo"))
        assertNull(Commands.site("youtube kya hai"))
    }

    @Test fun playStoreParse() {
        val html = """<a href="/store/apps/details?id=org.videolan.vlc"><div><span>VLC for Android</span></div><span>Videolabs</span><span>4.4</span></a>
            <a href="/store/apps/details?id=org.videolan.vlc"><span>dup</span></a>
            <a href="/store/apps/details?id=com.x.y"><span>X &amp; Y</span><span>3.1</span></a>"""
        val apps = PlayStore.parse(html)
        assertEquals(2, apps.size)
        assertEquals("VLC for Android", apps[0].name)
        assertEquals("Videolabs", apps[0].dev)
        assertEquals("4.4", apps[0].rating)
        assertEquals("X & Y", apps[1].name)
        assertEquals("", apps[1].dev)
    }

    @Test fun modes() {
        assertEquals(Mode.MEDIUM, Mode.of(null))
        assertEquals(Mode.MAX, Mode.of("max"))
        assertTrue(Mode.MAX.thinking)
        assertTrue(Mode.LOW.historyChars < Mode.MEDIUM.historyChars)
    }

    @Test fun zipText() {
        val z = zipOf("a/readme.md" to "hello zebra".toByteArray(), "b.png" to byteArrayOf(1, 0, 2))
        val t = DocText.zip(ByteArrayInputStream(z), 4000)
        assertTrue(t.contains("2 entries"))
        assertTrue(t.contains("hello zebra"))
        assertTrue(t.contains("b.png"))
        val big = zipOf("big.txt" to ByteArray(500_000) { 'a'.code.toByte() })
        assertTrue(DocText.zip(ByteArrayInputStream(big), 3000).length <= 3000)
    }

    @Test fun officeText() {
        val xml = "<w:document><w:p><w:r><w:t>Namaste</w:t></w:r></w:p><w:p><w:r><w:t>A &amp; B</w:t></w:r></w:p></w:document>"
        val d = zipOf("word/document.xml" to xml.toByteArray())
        assertEquals("Namaste\nA & B", DocText.office(ByteArrayInputStream(d), "docx", 1000))
    }

    @Test fun cancelledTransferLeavesList() {
        val t = Transfers.begin("https://example.com/a.zip", "a.zip")
        assertEquals(1, Transfers.active().size)
        assertEquals(listOf("a.zip"), Transfers.cancelAll())
        assertTrue(t.cancelled)
        assertTrue(Transfers.active().isEmpty())
        Transfers.end(t)
    }

    /** A running copy must stop and report the cancel, not a network error. */
    @Test fun binaryCheck() {
        assertTrue(DocText.looksText("abc\nxyz".toByteArray()))
        assertFalse(DocText.looksText(byteArrayOf(80, 75, 0, 4)))
    }
}
