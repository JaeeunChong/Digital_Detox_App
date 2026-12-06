package com.team.digitaldetox.feature.shop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopCatalogTest {

    @Test
    fun tabsAreInWindowOrder() {
        assertEquals(listOf("마을", "주민", "캐릭터", "보관함"), ShopTab.entries.map { it.label })
    }

    @Test
    fun everySellingTabHasItems() {
        ShopTab.entries.filter { it.sellsItems }.forEach { tab ->
            assertTrue("$tab has no items", ShopCatalog.itemsFor(tab).isNotEmpty())
        }
    }

    @Test
    fun storageSellsNothing() {
        assertTrue(ShopCatalog.itemsFor(ShopTab.Storage).isEmpty())
    }

    @Test
    fun residentTabSellsBirdRabbitSquirrel() {
        assertEquals(listOf("새", "토끼", "다람쥐"), ShopCatalog.itemsFor(ShopTab.Resident).map { it.name })
    }

    @Test
    fun villageKindsAreHouseFieldTree() {
        assertEquals(listOf("집", "밭", "나무"), VillageKind.entries.map { it.label })
    }

    @Test
    fun eachVillageKindShowsTwoItems() {
        VillageKind.entries.forEach { kind ->
            assertEquals("$kind", 2, ShopCatalog.villageItems(kind).size)
        }
    }

    @Test
    fun villageTabHoldsEveryKind() {
        val byKind = VillageKind.entries.flatMap { ShopCatalog.villageItems(it) }
        assertEquals(byKind, ShopCatalog.itemsFor(ShopTab.Village))
    }

    @Test
    fun residentsSayWhatTheyGiveInRegionOne() {
        val lines = ShopCatalog.itemsFor(ShopTab.Resident).map { ShopCatalog.descriptionIn(it, 1) }
        assertEquals(
            listOf(
                "매일 나뭇잎 15~25개를\n물어다 줘요",
                "매일 경험치 10~15를\n나눠 줘요",
                "3일마다 선물 상자를 줘요\n귀한 선물 확률 20%"
            ),
            lines
        )
    }

    @Test
    fun residentsGiveFiveMoreInTheNextRegion() {
        val (bird, rabbit, squirrel) = ShopCatalog.itemsFor(ShopTab.Resident)
        assertEquals("매일 나뭇잎 20~30개를\n물어다 줘요", ShopCatalog.descriptionIn(bird, 2))
        assertEquals("매일 경험치 15~20를\n나눠 줘요", ShopCatalog.descriptionIn(rabbit, 2))
        assertEquals("3일마다 선물 상자를 줘요\n귀한 선물 확률 30%", ShopCatalog.descriptionIn(squirrel, 2))
    }

    @Test
    fun otherItemsKeepTheirOwnDescription() {
        val house = ShopCatalog.villageItems(VillageKind.House)[0]
        assertEquals(house.description, ShopCatalog.descriptionIn(house, 3))
    }

    @Test
    fun itemIdsAreUniqueAcrossTabs() {
        val ids = ShopTab.entries.flatMap { ShopCatalog.itemsFor(it) }.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun housesCost300And500() {
        assertEquals(listOf(300, 500), ShopCatalog.villageItems(VillageKind.House).map { it.price })
    }

    @Test
    fun residentsCost500Each() {
        assertTrue(ShopCatalog.itemsFor(ShopTab.Resident).all { it.price == 500 })
    }

    @Test
    fun otherItemsCostBetween500And800() {
        val others = ShopCatalog.villageItems(VillageKind.Field) +
            ShopCatalog.villageItems(VillageKind.Tree) +
            ShopCatalog.itemsFor(ShopTab.Character)
        others.forEach { assertTrue("${it.id} price ${it.price}", it.price in 500..800) }
    }
}
