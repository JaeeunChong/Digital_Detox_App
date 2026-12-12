package com.team.digitaldetox.feature.shop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SquirrelGiftTest {

    @Test
    fun firstGiftIsReadyAtOnce() {
        assertTrue(SquirrelGift.isReady(lastGiftDay = null, today = 100))
    }

    @Test
    fun nextGiftWaitsThreeDays() {
        assertFalse(SquirrelGift.isReady(lastGiftDay = 100, today = 102))
        assertTrue(SquirrelGift.isReady(lastGiftDay = 100, today = 103))
    }

    @Test
    fun rareChanceGrowsTenPercentPerRegionUpTo80() {
        assertEquals(0.2, SquirrelGift.rareChance(1), 1e-9)
        assertEquals(0.3, SquirrelGift.rareChance(2), 1e-9)
        assertEquals(0.8, SquirrelGift.rareChance(7), 1e-9)
        assertEquals(0.8, SquirrelGift.rareChance(20), 1e-9)
    }

    @Test(expected = IllegalArgumentException::class)
    fun regionZeroIsRejected() {
        SquirrelGift.rareChance(0)
    }

    @Test
    fun laterRegionsGiveMoreRareItems() {
        fun rareShare(region: Int): Double {
            val random = Random(42)
            return (1..5000).count { SquirrelGift.pick(region, random).rarity == GiftRarity.Rare } / 5000.0
        }
        assertEquals(0.2, rareShare(1), 0.03)
        assertEquals(0.8, rareShare(7), 0.03)
    }

    @Test
    fun everyItemCanComeOut() {
        val random = Random(7)
        val seen = (1..2000).map { SquirrelGift.pick(3, random) }.toSet()
        assertEquals(GiftItem.entries.toSet(), seen)
    }

    @Test
    fun boxIsStoredWithItsRegionAndDay() {
        val storage = GiftStorage().receiveSquirrelBox(today = 100, region = 2)!!
        assertEquals(listOf(2), storage.boxes)
        assertEquals(100L, storage.lastGiftDay)
    }

    @Test
    fun secondBoxWithinThreeDaysIsRefused() {
        val storage = GiftStorage().receiveSquirrelBox(today = 100, region = 1)!!
        assertNull(storage.receiveSquirrelBox(today = 101, region = 1))
    }

    @Test
    fun openingBoxRemovesItAndCountsTheItem() {
        val storage = GiftStorage(boxes = listOf(1, 3))
        val (next, item) = storage.openBox(0, Random(1))
        assertEquals(listOf(3), next.boxes)
        assertEquals(1, next.items[item])
    }

    @Test
    fun sameItemTwiceCountsTwo() {
        val start = GiftStorage(items = mapOf(GiftItem.Pebble to 1))
        val random = Random(3)
        var storage = start.copy(boxes = List(200) { 1 })
        repeat(200) { storage = storage.openBox(0, random).first }
        assertEquals(201, storage.items.values.sum())
        assertTrue(storage.items.getValue(GiftItem.Pebble) >= 2)
    }

    @Test
    fun saveTextRoundTrips() {
        val storage = GiftStorage(listOf(1, 4), mapOf(GiftItem.Clover to 2, GiftItem.Pebble to 1), 123L)
        assertEquals(storage, GiftStorage.decode(storage.encode()))
        assertEquals(GiftStorage(), GiftStorage.decode(GiftStorage().encode()))
    }

    @Test
    fun brokenSaveTextIsSkippedNotCrashing() {
        assertEquals(GiftStorage(), GiftStorage.decode(null))
        val read = GiftStorage.decode("2,x,0|Clover:2,Gone:1,Acorn:-1|abc")
        assertEquals(GiftStorage(listOf(2), mapOf(GiftItem.Clover to 2), null), read)
    }

    @Test
    fun placingTakesOneOutAndFillsTheFirstFreePlace() {
        val start = GiftStorage(items = mapOf(GiftItem.Daisy to 2, GiftItem.Clover to 1))
        val one = start.place(1, GiftItem.Daisy)!!
        assertEquals(mapOf(0 to GiftItem.Daisy), one.placedOn(1))
        assertEquals(1, one.items[GiftItem.Daisy])
        val two = one.place(1, GiftItem.Clover)!!
        assertEquals(mapOf(0 to GiftItem.Daisy, 1 to GiftItem.Clover), two.placedOn(1))
        assertNull(two.items[GiftItem.Clover])
        // Another land has its own places.
        assertEquals(emptyMap<Int, GiftItem>(), two.placedOn(0))
    }

    @Test
    fun aGiftCannotBePlacedWithoutOneOrWithoutRoom() {
        assertNull(GiftStorage().place(1, GiftItem.Daisy))
        var full = GiftStorage(items = mapOf(GiftItem.Pebble to 4))
        repeat(GiftStorage.PLACES) { full = full.place(2, GiftItem.Pebble)!! }
        assertNull(full.place(2, GiftItem.Pebble))
        assertTrue(full.place(3, GiftItem.Pebble) != null)
    }

    @Test
    fun aGiftGoesOnTheChosenPlaceOnlyIfItIsFree() {
        val start = GiftStorage(items = mapOf(GiftItem.Daisy to 1, GiftItem.Clover to 1))
        val third = start.place(1, GiftItem.Daisy, place = 2)!!
        assertEquals(mapOf(2 to GiftItem.Daisy), third.placedOn(1))
        assertNull(third.place(1, GiftItem.Clover, place = 2))
        assertNull(third.place(1, GiftItem.Clover, place = GiftStorage.PLACES))
        assertEquals(mapOf(0 to GiftItem.Clover, 2 to GiftItem.Daisy), third.place(1, GiftItem.Clover, place = 0)!!.placedOn(1))
    }

    @Test
    fun takingBackReturnsTheGiftAndFreesThePlace() {
        val placed = GiftStorage(items = mapOf(GiftItem.Mushroom to 1)).place(0, GiftItem.Mushroom)!!
        val back = placed.takeBack(0, 0)
        assertEquals(mapOf(GiftItem.Mushroom to 1), back.items)
        assertEquals(emptyMap<Int, GiftItem>(), back.placedOn(0))
        assertEquals(back, back.takeBack(0, 0))
    }

    @Test
    fun placedGiftsSurviveSavingAndBrokenPartsAreSkipped() {
        val storage = GiftStorage(items = mapOf(GiftItem.Daisy to 2)).place(0, GiftItem.Daisy)!!.place(3, GiftItem.Daisy)!!
        assertEquals(storage, GiftStorage.decode(storage.encode()))
        val read = GiftStorage.decode("|||1/0:Daisy,1/7:Daisy,x/0:Daisy,2/1:Acorn,0/2:Clover")
        assertEquals(mapOf(0 to GiftItem.Daisy), read.placedOn(1))
        assertEquals(mapOf(2 to GiftItem.Clover), read.placedOn(0))
    }

    @Test
    fun acornsKeptBeforeAreDroppedSinceAcornsAreNoLongerGiven() {
        assertEquals(mapOf(GiftItem.Clover to 1), GiftStorage.decode("|Acorn:2,Clover:1|").items)
    }
}
