package de.spiel1.neonhop

import kotlin.math.roundToInt

/**
 * Shop-Katalog und Spielerprofil (Münzkonto, Besitz, Ausrüstung, Extras).
 * Reines Kotlin ohne Android-Abhängigkeiten, damit die Kauflogik getestet werden kann.
 */

/** Aussehen der Spielfigur. Einmal gekauft, jederzeit wählbar. */
enum class Skin(val title: String, val price: Int) {
    NEON("Neon-Würfel", 0),
    CUP("Grüne Tasse", 60),
    EARTH("Erdwürfel", 90),
    PUMPKIN("Kürbis", 120),
    ROBOT("Roboter", 150),
    DIAMOND("Diamant", 250),
    SOCCER("Fußball", 70),
    BASKETBALL("Basketball", 70),
    PIZZA("Pizzastück", 80),
    DONUT("Donut", 80),
    CAT("Katze", 110),
    PANDA("Panda", 120),
    ALIEN("Alien", 130),
    GHOST("Gespenst", 130),
    NINJA("Ninja", 160),
    ASTRONAUT("Astronaut", 180),
    WATERMELON("Melone", 90),
    STRAWBERRY("Erdbeere", 90),
    DICE("Spielwürfel", 100),
    FROG("Frosch", 110),
    PENGUIN("Pinguin", 140),
}

/** 0 = Standard-Skin, 1 = teuerster Skin. */
val Skin.power: Float get() = price / Skin.entries.maxOf { it.price }.toFloat()
/** Teurere Skins springen höher … */
val Skin.jumpFactor: Float get() = 1f + SKIN_MAX_JUMP_BONUS * power
/** … und laufen schneller. */
val Skin.speedFactor: Float get() = 1f + SKIN_MAX_SPEED_BONUS * power
/** Für den Shop: wie viel höher (Sprunghöhe) und schneller der Skin ist. */
fun Skin.statsText(): String {
    if (price == 0) return "Standard"
    val jump = ((jumpFactor * jumpFactor - 1f) * 100f).roundToInt()
    val speed = ((speedFactor - 1f) * 100f).roundToInt()
    return "Sprung +$jump % · Tempo +$speed %"
}
const val SKIN_MAX_JUMP_BONUS = 0.08f
const val SKIN_MAX_SPEED_BONUS = 0.06f

/** Schweif hinter der Spielfigur. Einmal gekauft, jederzeit wählbar. */
enum class Trail(val title: String, val price: Int) {
    NEON("Neon-Schatten", 0),
    BLUE("Blau", 50),
    STARS("Sterne", 80),
    FIRE("Feuer", 100),
    HEARTS("Herzen", 120),
    RAINBOW("Alle Farben", 180),
    GOLD("Goldstaub", 90),
    BUBBLES("Seifenblasen", 70),
    LIGHTNING("Blitz", 140),
    SNOW("Schnee", 60),
    LEAVES("Herbstlaub", 70),
    NOTES("Musiknoten", 110),
    PIXELS("Pixel", 80),
    SMOKE("Rauch", 50),
    CONFETTI("Konfetti", 120),
    LASER("Laser", 130),
    PURPLE_FLAME("Lila Flamme", 120),
    ICE("Eiskristalle", 100),
    DOTS("Punkte", 40),
    SPARKS("Funken", 150),
    RED_WHITE("Rot-Weiß", 90),
}

/** Extras: gelten für die nächsten [Profile.GAMES_PER_EXTRA] Spiele. Nochmal kaufen verlängert. */
enum class Extra(val title: String, val description: String, val price: Int) {
    TURBO("Schnelligkeit", "15 % schneller laufen", 30),
    SMALL("Mini", "Kleiner – gleiche Sprungkraft", 40),
    EXTRA_LIVES("+2 Leben", "Mit 7 statt 5 Leben starten", 40),
    START_GOODIE("Start-Goodie", "Mit einem Goodie starten", 35),
    DOUBLE_COINS("Doppelte Münzen", "Jede Münze zählt doppelt aufs Konto", 50),
    TRIPLE_JUMP("Dreifachsprung", "Ein dritter Sprung in der Luft", 60),
    START_SHIELD("Startschild", "8 s unverwundbar beim Start und nach jedem Neustart", 45),
    LUCKY("Glücksklee", "10er-Münzen kommen 3× so oft", 40),
}

/** Unveränderliches Profil: jede Aktion liefert ein neues Profil (oder null, wenn sie nicht geht). */
data class Profile(
    val coins: Int = 0,
    val ownedSkins: Set<Skin> = setOf(Skin.NEON),
    val ownedTrails: Set<Trail> = setOf(Trail.NEON),
    val skin: Skin = Skin.NEON,
    val trail: Trail = Trail.NEON,
    /** Restliche Spiele je Extra. */
    val extraGames: Map<Extra, Int> = emptyMap(),
) {
    fun earn(n: Int) = copy(coins = coins + n)

    fun canAfford(price: Int) = coins >= price

    /** Kaufen und gleich ausrüsten. null = schon im Besitz oder zu wenig Münzen. */
    fun buySkin(s: Skin): Profile? =
        if (s in ownedSkins || !canAfford(s.price)) null
        else copy(coins = coins - s.price, ownedSkins = ownedSkins + s, skin = s)

    fun equipSkin(s: Skin): Profile? = if (s in ownedSkins) copy(skin = s) else null

    fun buyTrail(t: Trail): Profile? =
        if (t in ownedTrails || !canAfford(t.price)) null
        else copy(coins = coins - t.price, ownedTrails = ownedTrails + t, trail = t)

    fun equipTrail(t: Trail): Profile? = if (t in ownedTrails) copy(trail = t) else null

    /** Extra kaufen: +[GAMES_PER_EXTRA] Spiele. */
    fun buyExtra(e: Extra): Profile? =
        if (!canAfford(e.price)) null
        else copy(coins = coins - e.price, extraGames = extraGames + (e to gamesLeft(e) + GAMES_PER_EXTRA))

    fun gamesLeft(e: Extra) = extraGames[e] ?: 0

    /** Extras, die im nächsten neuen Spiel wirken. */
    fun activeExtras(): Set<Extra> = extraGames.filterValues { it > 0 }.keys

    /** Ein neues Spiel hat begonnen: jedes aktive Extra verbraucht ein Spiel. */
    fun consumeGame(): Profile = copy(extraGames = extraGames.mapValues { (_, n) -> (n - 1).coerceAtLeast(0) }.filterValues { it > 0 })

    /** In einfache Schlüssel/Wert-Paare (für SharedPreferences). */
    fun encode(): Map<String, String> = mapOf(
        "wallet" to coins.toString(),
        "skins_owned" to ownedSkins.joinToString(",") { it.name },
        "trails_owned" to ownedTrails.joinToString(",") { it.name },
        "skin" to skin.name,
        "trail" to trail.name,
        "extras" to extraGames.entries.joinToString(",") { "${it.key.name}:${it.value}" },
    )

    companion object {
        const val GAMES_PER_EXTRA = 4

        /** Liest ein Profil; unbekannte oder kaputte Einträge werden ignoriert. */
        fun decode(get: (String) -> String?): Profile {
            fun <E : Enum<E>> names(raw: String?, all: Array<E>): Set<E> =
                raw.orEmpty().split(',').mapNotNull { n -> all.firstOrNull { it.name == n.trim() } }.toSet()
            val skins = names(get("skins_owned"), Skin.entries.toTypedArray()) + Skin.NEON
            val trails = names(get("trails_owned"), Trail.entries.toTypedArray()) + Trail.NEON
            val skin = Skin.entries.firstOrNull { it.name == get("skin") }?.takeIf { it in skins } ?: Skin.NEON
            val trail = Trail.entries.firstOrNull { it.name == get("trail") }?.takeIf { it in trails } ?: Trail.NEON
            val extras = get("extras").orEmpty().split(',').mapNotNull { part ->
                val (n, c) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val e = Extra.entries.firstOrNull { it.name == n } ?: return@mapNotNull null
                val count = c.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                e to count
            }.toMap()
            return Profile(
                coins = get("wallet")?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                ownedSkins = skins, ownedTrails = trails, skin = skin, trail = trail, extraGames = extras,
            )
        }
    }
}
