package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageRegionTest {

    private val land = VillageRegion(
        name = "새 땅 1",
        unlock = Requirement(level = 5, leaves = 500),
        upgrades = listOf(Requirement(level = 5, leaves = 300), Requirement(level = 6, leaves = 600)),
        isUnlocked = false
    )
    private val rich = VillageProgress(level = 6, affinity = 0, leaves = 5000)

    @Test
    fun spendLeaves_enough_subtractsAndKeepsLevel() {
        val after = VillageProgress.Sample.spendLeaves(1250)!!
        assertEquals(0, after.leaves)
        assertEquals(5, after.level)
    }

    @Test
    fun spendLeaves_notEnough_returnsNull() {
        assertNull(VillageProgress.Sample.spendLeaves(1251))
    }

    @Test
    fun unlock_bothConditionsMet_paysAndOpensAsBarren() {
        val (progress, opened) = land.unlock(VillageProgress.Sample)!!
        assertEquals(750, progress.leaves)
        assertTrue(opened.isUnlocked)
        assertEquals(LandStage.BARREN, opened.stage)
    }

    @Test
    fun unlock_levelTooLow_fails() {
        val lowLevel = VillageProgress(level = 4, affinity = 0, leaves = 9999)
        assertFalse(land.canUnlock(lowLevel))
        assertNull(land.unlock(lowLevel))
    }

    @Test
    fun unlock_notEnoughLeaves_fails() {
        val poor = VillageProgress(level = 5, affinity = 0, leaves = 499)
        assertFalse(land.canUnlock(poor))
        assertNull(land.unlock(poor))
    }

    @Test
    fun unlock_alreadyOpen_fails() {
        assertNull(land.copy(isUnlocked = true).unlock(VillageProgress.Sample))
    }

    @Test
    fun home_startsGoodAndCannotBeUnlockedOrUpgraded() {
        val home = VillageRegion.Home
        assertTrue(home.isUnlocked)
        assertEquals(LandStage.GOOD, home.stage)
        assertNull(home.unlock(rich))
        assertNull(home.upgrade(rich))
    }

    @Test
    fun upgrade_goesBarrenToNormalToGood_payingEachStep() {
        val (p1, opened) = land.unlock(rich)!!
        val (p2, normal) = opened.upgrade(p1)!!
        assertEquals(LandStage.NORMAL, normal.stage)
        assertEquals(5000 - 500 - 300, p2.leaves)
        val (p3, good) = normal.upgrade(p2)!!
        assertEquals(LandStage.GOOD, good.stage)
        assertEquals(5000 - 500 - 300 - 600, p3.leaves)
        assertNull(good.nextUpgrade)
        assertNull(good.upgrade(p3))
    }

    @Test
    fun upgrade_lockedLand_fails() {
        assertNull(land.nextUpgrade)
        assertNull(land.upgrade(rich))
    }

    @Test
    fun upgrade_levelTooLowForNextStage_fails() {
        val normal = land.copy(isUnlocked = true, stage = LandStage.NORMAL)
        val level5 = VillageProgress(level = 5, affinity = 0, leaves = 9999)
        assertFalse(normal.canUpgrade(level5))
        assertNull(normal.upgrade(level5))
    }

    @Test
    fun nextLockedIndex_isFirstLockedLand() {
        val lands = listOf(VillageRegion.Home, VillageRegion.newLand(1), VillageRegion.newLand(2))
        assertEquals(1, lands.nextLockedIndex())
        val firstOpen = lands.toMutableList().also { it[1] = it[1].copy(isUnlocked = true) }
        assertEquals(2, firstOpen.nextLockedIndex())
        assertNull(lands.map { it.copy(isUnlocked = true) }.nextLockedIndex())
    }

    @Test
    fun residentSlots_areZeroLockedThenOneTwoThreeByStage() {
        assertEquals(0, land.residentSlots)
        assertEquals(1, land.copy(isUnlocked = true).residentSlots)
        assertEquals(2, land.copy(isUnlocked = true, stage = LandStage.NORMAL).residentSlots)
        assertEquals(3, land.copy(isUnlocked = true, stage = LandStage.GOOD).residentSlots)
    }

    @Test
    fun residentSlots_ofVillage_sumsOpenLands() {
        // Home (good, 3) + land 1 (normal, 2) + land 2 (locked, 0).
        val lands = listOf(
            VillageRegion.Home,
            VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.NORMAL),
            VillageRegion.newLand(2)
        )
        assertEquals(5, lands.residentSlots())
    }

    @Test
    fun canOpenNext_needsPreviousLandGoodAndThePrice() {
        val rich = VillageProgress(level = 20, affinity = 0, leaves = 99_999)
        // Land 1 after the home land (good): only the price matters.
        assertTrue(VillageRegion.Start.canOpenNext(rich))
        assertFalse(VillageRegion.Start.canOpenNext(VillageProgress(level = 4, affinity = 0, leaves = 99_999)))
        // Land 2 after land 1: barren and normal block it, good lets it open.
        for (stage in listOf(LandStage.BARREN, LandStage.NORMAL)) {
            val lands = listOf(VillageRegion.Home, VillageRegion.newLand(1).copy(isUnlocked = true, stage = stage)).withNextLand()
            assertFalse(lands.previousIsFinished())
            assertFalse(lands.canOpenNext(rich))
        }
        val finished = listOf(VillageRegion.Home, VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.GOOD)).withNextLand()
        assertTrue(finished.canOpenNext(rich))
    }

    @Test
    fun newLand_pricesGrowWithNumber() {
        assertEquals(land, VillageRegion.newLand(1))
        val second = VillageRegion.newLand(2)
        assertEquals("새 땅 2", second.name)
        assertEquals(Requirement(level = 10, leaves = 1500), second.unlock)
        assertEquals(listOf(Requirement(10, 800), Requirement(11, 1200)), second.upgrades)
        assertEquals(Requirement(level = 15, leaves = 3000), VillageRegion.newLand(3).unlock)
    }

    @Test
    fun start_isHomeAndFirstLockedLand() {
        assertEquals(listOf(VillageRegion.Home, VillageRegion.newLand(1)), VillageRegion.Start)
    }

    @Test
    fun withNextLand_addsLandOnlyWhenAllAreOpen() {
        val start = VillageRegion.Start
        assertEquals(start, start.withNextLand())
        val opened = listOf(VillageRegion.Home, VillageRegion.newLand(1).copy(isUnlocked = true)).withNextLand()
        assertEquals(3, opened.size)
        assertEquals(VillageRegion.newLand(2), opened[2])
    }

    @Test
    fun withNextLand_keepsGrowingPastAnyNumber() {
        var lands = VillageRegion.Start
        repeat(20) {
            val i = lands.nextLockedIndex()!!
            lands = lands.toMutableList().also { it[i] = it[i].copy(isUnlocked = true) }.withNextLand()
        }
        assertEquals(22, lands.size)
        assertEquals("새 땅 21", lands.last().name)
        assertFalse(lands.last().isUnlocked)
    }

    @Test
    fun bridgeAt_appearsWhenNextLandCanOpen_andStaysAfterOpening() {
        val poor = VillageProgress(level = 4, affinity = 0, leaves = 0)
        val rich = VillageProgress(level = 20, affinity = 0, leaves = 99_999)
        // Home land: no bridge until land 1 can be opened.
        assertEquals(Bridge.NONE, VillageRegion.Start.bridgeAt(0, poor))
        assertEquals(Bridge.NEW, VillageRegion.Start.bridgeAt(0, rich))
        // After land 1 opens, the home bridge stays even with no leaves left.
        val opened = listOf(VillageRegion.Home, VillageRegion.newLand(1).copy(isUnlocked = true)).withNextLand()
        assertEquals(Bridge.BUILT, opened.bridgeAt(0, poor))
        // Land 1 is barren, so land 2 cannot open and land 1 has no bridge.
        assertEquals(Bridge.NONE, opened.bridgeAt(1, rich))
        // The last land has no land after it.
        assertEquals(Bridge.NONE, opened.bridgeAt(2, rich))
    }
}
