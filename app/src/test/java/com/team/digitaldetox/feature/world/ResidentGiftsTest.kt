package com.team.digitaldetox.feature.world

import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopOwnership
import com.team.digitaldetox.feature.shop.ShopTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ResidentGiftsTest {

    private val bird = ShopCatalog.itemsFor(ShopTab.Resident).first { it.id == "resident_bird" }

    private fun ShopOwnership.bought(region: Int) =
        (buy(region, bird, 10_000) as ShopOwnership.BuyResult.Bought).ownership

    @Test
    fun everyResidentItemHasAKind() {
        ShopCatalog.itemsFor(ShopTab.Resident).forEach { assertEquals(it.id, ResidentKind.of(it.id)?.id) }
        assertNull(ResidentKind.of("house_small"))
    }

    @Test
    fun theHomeResidentGivesUntilOneIsBought() {
        assertEquals(0, ResidentGifts.activeRegion(ResidentKind.Bird, ShopOwnership(), regions = 4))
    }

    @Test
    fun buyingInANewRegionMovesTheGiftsThere() {
        val once = ShopOwnership().bought(1)
        assertEquals(1, ResidentGifts.activeRegion(ResidentKind.Bird, once, regions = 4))
        val twice = once.bought(3)
        assertEquals(3, ResidentGifts.activeRegion(ResidentKind.Bird, twice, regions = 4))
        // Other kinds were not bought, so theirs still live on the home land.
        assertEquals(0, ResidentGifts.activeRegion(ResidentKind.Rabbit, twice, regions = 4))
    }

    @Test
    fun giftsGrowByFiveForEachRegion() {
        assertEquals(10..20, ResidentGifts.amountRange(ResidentKind.Bird, 0))
        assertEquals(15..25, ResidentGifts.amountRange(ResidentKind.Bird, 1))
        assertEquals(20..30, ResidentGifts.amountRange(ResidentKind.Bird, 2))
        assertEquals(10..15, ResidentGifts.amountRange(ResidentKind.Rabbit, 1))
        assertNull(ResidentGifts.amountRange(ResidentKind.Squirrel, 1))
    }

    @Test
    fun pickedAmountStaysInTheRange() {
        val random = Random(7)
        repeat(200) {
            val n = ResidentGifts.pickAmount(ResidentKind.Rabbit, 2, random)!!
            assertTrue(n in 15..20)
        }
    }

    @Test
    fun aHomeSquirrelBoxCountsAsRegionOne() {
        assertEquals(1, ResidentGifts.boxRegion(0))
        assertEquals(3, ResidentGifts.boxRegion(3))
    }

    @Test
    fun aGiftIsReadyOncePerDay() {
        val gifts = DailyGifts()
        assertTrue(gifts.isReady(ResidentKind.Bird, today = 100))
        val taken = gifts.taken(ResidentKind.Bird, today = 100)
        assertFalse(taken.isReady(ResidentKind.Bird, today = 100))
        assertTrue(taken.isReady(ResidentKind.Rabbit, today = 100))
        assertTrue(taken.isReady(ResidentKind.Bird, today = 101))
    }

    @Test
    fun daysSurviveSavingAndBadTextIsSkipped() {
        val gifts = DailyGifts().taken(ResidentKind.Bird, 5).taken(ResidentKind.Rabbit, 6)
        assertEquals(gifts, DailyGifts.decode(gifts.encode()))
        assertEquals(DailyGifts(), DailyGifts.decode(null))
        assertEquals(DailyGifts(mapOf(ResidentKind.Bird to 5L)), DailyGifts.decode("Bird:5,Cat:3,Rabbit:x,junk"))
    }
}
