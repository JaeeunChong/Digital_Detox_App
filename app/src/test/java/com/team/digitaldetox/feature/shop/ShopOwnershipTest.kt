package com.team.digitaldetox.feature.shop

import com.team.digitaldetox.feature.shop.ShopOwnership.BuyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopOwnershipTest {

    private val smallHouse = ShopCatalog.villageItems(VillageKind.House)[0] // 300
    private val bigHouse = ShopCatalog.villageItems(VillageKind.House)[1]   // 500
    private val sprout = ShopCatalog.villageItems(VillageKind.Field)[0]
    private val bird = ShopCatalog.itemsFor(ShopTab.Resident)[0]
    private val green = ShopCatalog.itemsFor(ShopTab.Character)[0]
    private val red = ShopCatalog.itemsFor(ShopTab.Character)[2]

    private fun ShopOwnership.bought(region: Int, item: ShopItem, leaves: Int = 10_000) =
        (buy(region, item, leaves) as BuyResult.Bought).ownership

    @Test
    fun theOutfitInUseFollowsBuyingAndUsing() {
        assertEquals(null, ShopOwnership().outfitInUse())
        val one = ShopOwnership().bought(1, green)
        assertEquals(green.id, one.outfitInUse())
        val two = one.bought(1, red)
        assertEquals(green.id, two.outfitInUse())
        assertEquals(red.id, two.use(1, red).outfitInUse())
    }

    @Test
    fun aNormalLandHoldsOnlyTwoResidents() {
        val (b, r, sq) = ShopCatalog.itemsFor(ShopTab.Resident)
        val two = ShopOwnership().bought(1, b).bought(1, r)
        assertEquals(2, two.residentsIn(1))
        assertEquals(BuyResult.NoResidentRoom(2), two.buy(1, sq, leaves = 10_000, residentSlots = 2))
        // A good land has room for the third, and another land counts its own residents.
        assertTrue(two.buy(1, sq, leaves = 10_000, residentSlots = 3) is BuyResult.Bought)
        assertTrue(two.buy(2, sq, leaves = 10_000, residentSlots = 1) is BuyResult.Bought)
    }

    @Test
    fun theResidentLimitDoesNotStopOtherItems() {
        val result = ShopOwnership().buy(1, smallHouse, leaves = 10_000, residentSlots = 0)
        assertTrue(result is BuyResult.Bought)
    }

    @Test
    fun buyingTakesThePrice() {
        val result = ShopOwnership().buy(1, smallHouse, leaves = 1000) as BuyResult.Bought
        assertEquals(700, result.leavesLeft)
        assertTrue(result.ownership.isOwned(1, smallHouse))
    }

    @Test
    fun tooFewLeavesSaysHowManyAreMissing() {
        assertEquals(BuyResult.NotEnoughLeaves(200), ShopOwnership().buy(1, bigHouse, leaves = 300))
    }

    @Test
    fun exactlyEnoughLeavesIsEnough() {
        val result = ShopOwnership().buy(1, bigHouse, leaves = 500) as BuyResult.Bought
        assertEquals(0, result.leavesLeft)
    }

    @Test
    fun cannotBuyTheSameItemTwiceInOneRegion() {
        val owned = ShopOwnership().bought(1, smallHouse)
        assertSame(BuyResult.AlreadyOwned, owned.buy(1, smallHouse, 10_000))
    }

    @Test
    fun villageItemsBelongToOneRegion() {
        val owned = ShopOwnership().bought(1, smallHouse)
        assertFalse(owned.isOwned(2, smallHouse))
        assertTrue(owned.buy(2, smallHouse, 10_000) is BuyResult.Bought)
    }

    @Test
    fun outfitsAreSharedByEveryRegion() {
        val owned = ShopOwnership().bought(1, green)
        assertTrue(owned.isOwned(3, green))
        assertTrue(owned.isInUse(3, green))
    }

    @Test
    fun firstBuyInAGroupIsUsedAtOnce() {
        val owned = ShopOwnership().bought(1, smallHouse)
        assertTrue(owned.isInUse(1, smallHouse))
    }

    @Test
    fun secondBuyDoesNotTakeOverTheGroup() {
        val owned = ShopOwnership().bought(1, smallHouse).bought(1, bigHouse)
        assertTrue(owned.isInUse(1, smallHouse))
        assertFalse(owned.isInUse(1, bigHouse))
    }

    @Test
    fun usingOneHouseStopsTheOther() {
        val owned = ShopOwnership().bought(1, smallHouse).bought(1, bigHouse).use(1, bigHouse)
        assertTrue(owned.isInUse(1, bigHouse))
        assertFalse(owned.isInUse(1, smallHouse))
        val back = owned.use(1, smallHouse)
        assertTrue(back.isInUse(1, smallHouse))
        assertFalse(back.isInUse(1, bigHouse))
    }

    @Test
    fun housesAndFieldsAreSeparateGroups() {
        val owned = ShopOwnership().bought(1, smallHouse).bought(1, sprout)
        assertTrue(owned.isInUse(1, smallHouse))
        assertTrue(owned.isInUse(1, sprout))
    }

    @Test
    fun onlyOneOutfitIsWorn() {
        val owned = ShopOwnership().bought(1, green).bought(1, red).use(2, red)
        assertTrue(owned.isInUse(1, red))
        assertFalse(owned.isInUse(1, green))
    }

    @Test
    fun usingAnItemNotOwnedChangesNothing() {
        val owned = ShopOwnership().bought(1, smallHouse)
        assertSame(owned, owned.use(1, bigHouse))
    }

    @Test
    fun residentsHaveNoUseButton() {
        val owned = ShopOwnership().bought(1, bird)
        assertTrue(owned.isOwned(1, bird))
        assertFalse(owned.isInUse(1, bird))
        assertSame(owned, owned.use(1, bird))
    }

    @Test
    fun landShowsOnlyItemsInUseThereAndItsResidents() {
        val owned = ShopOwnership().bought(1, smallHouse).bought(1, bigHouse).use(1, bigHouse)
            .bought(1, sprout).bought(1, bird).bought(2, smallHouse).bought(1, green)
        // Both houses are owned, but only the big one is in use; the outfit is not on the land.
        assertEquals(listOf(bigHouse, sprout, bird), owned.shownIn(1))
        assertEquals(listOf(smallHouse), owned.shownIn(2))
    }

    @Test
    fun emptyLandShowsNothing() {
        assertEquals(emptyList<ShopItem>(), ShopOwnership().shownIn(1))
        assertEquals(emptyList<ShopItem>(), ShopOwnership().bought(1, smallHouse).shownIn(3))
    }

    @Test
    fun saveTextRoundTrips() {
        val owned = ShopOwnership().bought(1, smallHouse).bought(1, bigHouse).use(1, bigHouse)
            .bought(2, bird).bought(1, green)
        assertEquals(owned, ShopOwnership.decode(owned.encode()))
        assertEquals(ShopOwnership(), ShopOwnership.decode(null))
        assertEquals(ShopOwnership(), ShopOwnership.decode(ShopOwnership().encode()))
    }
}
