package de.spiel1.neonhop

/** Ein Eintrag der Highscore-Tabelle. [world] ist 0-basiert, [won] = alle Welten geschafft. */
data class ScoreEntry(
    val score: Int,
    val world: Int,
    val level: Int,
    val date: String,
    val won: Boolean = false,
)

/** Die besten [MAX] Spiele, absteigend sortiert. Unveränderlich, reines Kotlin (testbar). */
data class Highscores(val entries: List<ScoreEntry> = emptyList()) {

    /**
     * Trägt ein Spiel ein. Liefert die neue Tabelle und den Platz (0-basiert) – oder null,
     * wenn das Ergebnis nicht unter die besten [MAX] kommt.
     */
    fun add(e: ScoreEntry): Pair<Highscores, Int?> {
        if (e.score <= 0) return this to null
        // Bei Gleichstand steht der ältere Eintrag vorne
        val index = entries.indexOfFirst { it.score < e.score }.let { if (it < 0) entries.size else it }
        if (index >= MAX) return this to null
        val list = (entries.take(index) + e + entries.drop(index)).take(MAX)
        return Highscores(list) to index
    }

    val best: Int get() = entries.firstOrNull()?.score ?: 0

    fun encode(): String = entries.joinToString(";") { "${it.score}|${it.world}|${it.level}|${it.date}|${if (it.won) 1 else 0}" }

    companion object {
        const val MAX = 10

        fun decode(raw: String?): Highscores {
            val list = raw.orEmpty().split(';').mapNotNull { row ->
                val f = row.split('|')
                if (f.size != 5) return@mapNotNull null
                val score = f[0].toIntOrNull() ?: return@mapNotNull null
                ScoreEntry(score, f[1].toIntOrNull() ?: 0, f[2].toIntOrNull() ?: 1, f[3], f[4] == "1")
            }
            return Highscores(list.sortedByDescending { it.score }.take(MAX))
        }
    }
}
