package com.example.planarm

import com.example.planarm.data.lyrics.LyricLine
import com.example.planarm.data.lyrics.LyricsParser
import com.example.planarm.data.lyrics.LyricsTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

    private fun body(vararg events: String) = """{"wireMagic":"pb3","events":[${events.joinToString(",")}]}"""

    private fun event(start: Long, duration: Long?, text: String): String {
        val durationPart = if (duration != null) ""","dDurationMs":$duration""" else ""
        return """{"tStartMs":$start$durationPart,"segs":[{"utf8":"$text"}]}"""
    }

    @Test
    fun baris_terbacaDenganWaktuMulaiDanSelesai() {
        val lines = LyricsParser.parseJson3(
            body(event(1000, 2500, "Hello world"), event(4000, 3000, "Second line"))
        )

        assertEquals(
            listOf(LyricLine(1000, 3500, "Hello world"), LyricLine(4000, 7000, "Second line")),
            lines
        )
    }

    @Test
    fun segmenDalamSatuEvent_digabungDanSpasiTakPutusDirapikan() {
        val json = """{"events":[{"tStartMs":0,"dDurationMs":1000,"segs":[{"utf8":"Aku"},{"utf8":"\u00a0  cinta"},{"utf8":" kamu"}]}]}"""

        assertEquals("Aku cinta kamu", LyricsParser.parseJson3(json).single().text)
    }

    @Test
    fun barisBaruDalamSatuEvent_dipertahankanSebagaiDuaBaris() {
        val json = """{"events":[{"tStartMs":0,"dDurationMs":1000,"segs":[{"utf8":"Baris satu\nBaris dua"}]}]}"""

        assertEquals("Baris satu\nBaris dua", LyricsParser.parseJson3(json).single().text)
    }

    @Test
    fun keteranganBunyiDanNotMusik_dibuang() {
        val lines = LyricsParser.parseJson3(
            body(
                event(0, 1000, "[Musik]"),
                event(1000, 1000, "♪"),
                event(2000, 1000, "(oh oh oh)"),
                event(3000, 1000, "Lirik asli")
            )
        )

        assertEquals(listOf("(oh oh oh)", "Lirik asli"), lines.map { it.text })
    }

    @Test
    fun eventTanpaTeksAtauHanyaBarisBaru_dilewati() {
        val json = """{"events":[{"tStartMs":0,"dDurationMs":500},{"tStartMs":500,"segs":[{"utf8":"\n"}]},{"tStartMs":900,"dDurationMs":500,"segs":[{"utf8":"Ada"}]}]}"""

        assertEquals(listOf("Ada"), LyricsParser.parseJson3(json).map { it.text })
    }

    @Test
    fun barisSamaBerturut_digabungMenjadiSatu() {
        val lines = LyricsParser.parseJson3(
            body(event(0, 2000, "Sama"), event(1500, 2000, "Sama"), event(4000, 1000, "Beda"))
        )

        assertEquals(2, lines.size)
        assertEquals(LyricLine(0, 3500, "Sama"), lines[0])
    }

    @Test
    fun urutanDiperbaikiMenurutWaktuMulai() {
        val lines = LyricsParser.parseJson3(body(event(5000, 1000, "Kedua"), event(1000, 1000, "Pertama")))

        assertEquals(listOf("Pertama", "Kedua"), lines.map { it.text })
    }

    @Test
    fun tanpaDurasi_berakhirDiMulaiBarisBerikutnya() {
        val lines = LyricsParser.parseJson3(body(event(1000, null, "A"), event(3000, null, "B")))

        assertEquals(3000L, lines[0].endMs)
        assertEquals(3000L, lines[1].endMs)
    }

    @Test
    fun jsonTanpaEvents_kosong() {
        assertTrue(LyricsParser.parseJson3("""{"wireMagic":"pb3"}""").isEmpty())
    }

    @Test
    fun bukanJson_melemparIllegalArgument() {
        assertThrows(IllegalArgumentException::class.java) {
            LyricsParser.parseJson3("<html>error</html>")
        }
    }

    @Test
    fun urlSubtitle_formatDiganti_json3() {
        assertEquals(
            "https://www.youtube.com/api/timedtext?v=abc&lang=id&fmt=json3",
            LyricsParser.withJson3Format("https://www.youtube.com/api/timedtext?v=abc&lang=id&fmt=ttml")
        )
        assertEquals(
            "https://www.youtube.com/api/timedtext?v=abc&fmt=json3",
            LyricsParser.withJson3Format("https://www.youtube.com/api/timedtext?fmt=srv3&v=abc")
        )
        assertEquals(
            "https://x.test/t?fmt=json3",
            LyricsParser.withJson3Format("https://x.test/t")
        )
    }

    @Test
    fun barisSaatIni_menurutPosisiPutar() {
        val lines = listOf(LyricLine(1000, 2000, "A"), LyricLine(3000, 4000, "B"), LyricLine(5000, 6000, "C"))

        assertEquals(-1, LyricsTimeline.currentIndex(lines, 500))
        assertEquals(0, LyricsTimeline.currentIndex(lines, 1000))
        assertEquals(0, LyricsTimeline.currentIndex(lines, 2999))
        assertEquals(1, LyricsTimeline.currentIndex(lines, 3000))
        assertEquals(2, LyricsTimeline.currentIndex(lines, 99_000))
        assertEquals(-1, LyricsTimeline.currentIndex(emptyList(), 1000))
    }
}
