package com.team.digitaldetox.feature.world

import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopOwnership
import com.team.digitaldetox.feature.shop.ShopTab
import org.junit.Assert.assertEquals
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
    fun theFirstVisitGivesEveryResidentOneGift() {
        val stock = ResidentStock().visit(today = 100)
        ResidentKind.entries.forEach { assertEquals(1, stock.count(it)) }
        assertEquals(stock, stock.visit(today = 100))
    }

    @Test
    fun giftsPileUpOnlyOnVisitedDays() {
        // Day 101 and 102 the app stays closed: day 103 adds one gift, not three.
        val stock = ResidentStock().visit(100).taken(ResidentKind.Bird).visit(103)
        assertEquals(1, stock.count(ResidentKind.Bird))
        assertEquals(2, stock.count(ResidentKind.Rabbit))
    }

    @Test
    fun theSquirrelGivesABoxEveryThirdVisit() {
        var stock = ResidentStock().visit(100).taken(ResidentKind.Squirrel)
        stock = stock.visit(101).visit(102)
        assertEquals(0, stock.count(ResidentKind.Squirrel))
        assertEquals(1, stock.visit(110).count(ResidentKind.Squirrel))
    }

    @Test
    fun eachResidentKeepsAtMostThreeGifts() {
        val stock = (100L..110L).fold(ResidentStock()) { s, day -> s.visit(day) }
        assertEquals(ResidentStock.MAX_READY, stock.count(ResidentKind.Bird))
        assertEquals(0, stock.taken(ResidentKind.Bird).count(ResidentKind.Bird))
    }

    @Test
    fun anEarlierClockDayAddsNothing() {
        val stock = ResidentStock().visit(100)
        assertEquals(stock, stock.visit(99))
    }

    @Test
    fun stockSurvivesSavingAndBadTextIsSkipped() {
        val stock = ResidentStock().visit(5).visit(6).taken(ResidentKind.Squirrel)
        assertEquals(stock, ResidentStock.decode(stock.encode()))
        assertEquals(ResidentStock(), ResidentStock.decode(null))
        assertEquals(ResidentStock(), ResidentStock.decode("Bird:5"))
        assertEquals(
            ResidentStock(7, 2, mapOf(ResidentKind.Bird to 2)),
            ResidentStock.decode("7|2|Bird:2,Cat:1,Rabbit:x,Squirrel:9,junk")
        )
    }

    @Test
    fun everyResidentHasThreeTalksAboutItsGift() {
        ResidentKind.entries.forEach { kind ->
            assertEquals(3, kind.talks.size)
            assertTrue(kind.talks.all { it.isNotBlank() })
        }
        assertTrue(ResidentKind.Bird.talks.all { "나뭇잎" in it })
        assertTrue(ResidentKind.Rabbit.talks.all { "경험치" in it })
        assertTrue(ResidentKind.Squirrel.talks.all { "상자" in it })
    }
}
