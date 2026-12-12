package com.team.digitaldetox.feature.world

import com.team.digitaldetox.feature.shop.GiftStorage
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LandDecorTest {

    @Test
    fun everyVillageItemAndResidentHasASpotOnTheLand() {
        val drawn = ShopCatalog.itemsFor(ShopTab.Village) + ShopCatalog.itemsFor(ShopTab.Resident)
        drawn.forEach { item ->
            val spot = decorSpot(item)
            assertNotNull(item.id, spot)
            spot!!
            assertTrue(item.id, spot.bottomCenter.y in 0f..1f && spot.width > 0f)
            // The whole item stays inside the picture from left to right.
            assertTrue(item.id, spot.bottomCenter.x - spot.width / 2 >= 0f)
            assertTrue(item.id, spot.bottomCenter.x + spot.width / 2 <= 1f)
        }
    }

    @Test
    fun outfitsAreNotDrawnOnTheLand() {
        ShopCatalog.itemsFor(ShopTab.Character).forEach { assertNull(it.id, decorSpot(it)) }
    }

    @Test
    fun everyResidentHasASpotOnTheHomeLandInsideThePicture() {
        ShopCatalog.itemsFor(ShopTab.Resident).forEach { item ->
            val spot = homeResidentSpot(item.id)
            assertNotNull(item.id, spot)
            spot!!
            assertTrue(item.id, spot.bottomCenter.y in 0f..1f)
            assertTrue(item.id, spot.bottomCenter.x - spot.width / 2 >= 0f && spot.bottomCenter.x + spot.width / 2 <= 1f)
        }
        assertNull(homeResidentSpot("house_small"))
    }

    @Test
    fun everyLandHasThreeGiftPlacesInsideThePicture() {
        listOf(false, true).forEach { isHome ->
            repeat(GiftStorage.PLACES) { i ->
                val spot = giftSpot(i, isHome)
                assertNotNull("$isHome $i", spot)
                spot!!
                assertTrue(spot.bottomCenter.y in 0f..1f)
                assertTrue(spot.bottomCenter.x - spot.width / 2 >= 0f && spot.bottomCenter.x + spot.width / 2 <= 1f)
            }
            assertNull(giftSpot(GiftStorage.PLACES, isHome))
        }
    }

    @Test
    fun homeLandShowsAllThreeResidentsAndNothingElse() {
        val ids = homeResidents().map { it.id }.toSet()
        assertEquals(setOf("resident_bird", "resident_rabbit", "resident_squirrel"), ids)
    }
}
