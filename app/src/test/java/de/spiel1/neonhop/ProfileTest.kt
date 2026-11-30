package de.spiel1.neonhop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTest {
    private val rich = Profile(coins = 1000)

    @Test fun startsWithFreeDefaultsAndEmptyWallet() {
        val p = Profile()
        assertEquals(0, p.coins)
        assertEquals(Skin.NEON, p.skin)
        assertEquals(Trail.NEON, p.trail)
        assertTrue(p.activeExtras().isEmpty())
    }

    @Test fun buyingSkinCostsCoinsAndEquipsIt() {
        val p = rich.buySkin(Skin.CUP)!!
        assertEquals(1000 - Skin.CUP.price, p.coins)
        assertEquals(Skin.CUP, p.skin)
        assertTrue(Skin.CUP in p.ownedSkins)
        assertNull("nicht zweimal kaufen", p.buySkin(Skin.CUP))
    }

    @Test fun cannotBuyWithoutEnoughCoins() {
        assertNull(Profile(coins = Skin.EARTH.price - 1).buySkin(Skin.EARTH))
        assertNull(Profile(coins = 0).buyTrail(Trail.STARS))
        assertNull(Profile(coins = 0).buyExtra(Extra.TURBO))
        assertEquals(0, Profile(coins = Skin.EARTH.price).buySkin(Skin.EARTH)!!.coins)
    }

    @Test fun equipOnlyOwnedItems() {
        assertNull(rich.equipSkin(Skin.ROBOT))
        val p = rich.buySkin(Skin.ROBOT)!!.equipSkin(Skin.NEON)!!
        assertEquals(Skin.NEON, p.skin)
        assertEquals(Skin.ROBOT, p.equipSkin(Skin.ROBOT)!!.skin)
        val t = rich.buyTrail(Trail.RAINBOW)!!
        assertEquals(Trail.RAINBOW, t.trail)
        assertEquals(Trail.NEON, t.equipTrail(Trail.NEON)!!.trail)
    }

    @Test fun extrasLastFourGamesAndStack() {
        var p = rich.buyExtra(Extra.TURBO)!!
        assertEquals(4, p.gamesLeft(Extra.TURBO))
        p = p.buyExtra(Extra.TURBO)!!
        assertEquals("nochmal kaufen verlängert", 8, p.gamesLeft(Extra.TURBO))
        p = rich.buyExtra(Extra.SMALL)!!
        repeat(3) { p = p.consumeGame() }
        assertEquals(setOf(Extra.SMALL), p.activeExtras())
        p = p.consumeGame()
        assertTrue("nach 4 Spielen vorbei", p.activeExtras().isEmpty())
    }

    @Test fun earningAddsToWallet() {
        assertEquals(7, Profile().earn(5).earn(2).coins)
    }

    @Test fun encodeDecodeRoundTrip() {
        val p = rich.buySkin(Skin.EARTH)!!.buyTrail(Trail.STARS)!!.buyExtra(Extra.DOUBLE_COINS)!!.buyExtra(Extra.SMALL)!!.consumeGame()
        val map = p.encode()
        assertEquals(p, Profile.decode { map[it] })
    }

    @Test fun brokenDataFallsBackSafely() {
        val bad = mapOf("wallet" to "abc", "skins_owned" to "FOO,CUP", "skin" to "ROBOT", "trail" to "NOPE", "extras" to "TURBO:x,SMALL:2,XX:3")
        val p = Profile.decode { bad[it] }
        assertEquals(0, p.coins)
        assertEquals(setOf(Skin.NEON, Skin.CUP), p.ownedSkins)
        assertEquals("nicht gekaufter Skin wird nicht getragen", Skin.NEON, p.skin)
        assertEquals(Trail.NEON, p.trail)
        assertEquals(mapOf(Extra.SMALL to 2), p.extraGames)
    }
}
