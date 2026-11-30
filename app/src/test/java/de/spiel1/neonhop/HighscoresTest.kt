package de.spiel1.neonhop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HighscoresTest {
    private fun e(score: Int, date: String = "01.12.26") = ScoreEntry(score, 0, 3, date)

    @Test fun sortedDescendingWithRank() {
        var h = Highscores()
        listOf(500, 1200, 800).forEach { h = h.add(e(it)).first }
        assertEquals(listOf(1200, 800, 500), h.entries.map { it.score })
        val (h2, rank) = h.add(e(900))
        assertEquals(1, rank)
        assertEquals(listOf(1200, 900, 800, 500), h2.entries.map { it.score })
        assertEquals(1200, h2.best)
    }

    @Test fun keepsOnlyTopTen() {
        var h = Highscores()
        (1..10).forEach { h = h.add(e(it * 100)).first }
        val (same, rank) = h.add(e(50))
        assertNull("zu schlecht für die Tabelle", rank)
        assertEquals(h, same)
        val (h2, r2) = h.add(e(150))
        assertEquals(9, r2)
        assertEquals(10, h2.entries.size)
        assertEquals(150, h2.entries.last().score)
    }

    @Test fun zeroScoreIsNotRecorded() {
        assertNull(Highscores().add(e(0)).second)
    }

    @Test fun tieKeepsOlderEntryFirst() {
        val h = Highscores().add(e(700, "old")).first.add(e(700, "new")).first
        assertEquals(listOf("old", "new"), h.entries.map { it.date })
    }

    @Test fun encodeDecodeRoundTripAndBrokenData() {
        val h = Highscores().add(ScoreEntry(4220, 4, 10, "30.11.26", won = true)).first.add(e(300)).first
        assertEquals(h, Highscores.decode(h.encode()))
        assertEquals(Highscores(), Highscores.decode("kaputt;;1|2"))
        assertEquals(Highscores(), Highscores.decode(null))
    }
}
