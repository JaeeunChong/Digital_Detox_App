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
    fun residentSlots_areZeroLockedThenOneTwoThreeByStage() {
        assertEquals(0, land.residentSlots)
        assertEquals(1, land.copy(isUnlocked = true).residentSlots)
        assertEquals(2, land.copy(isUnlocked = true, stage = LandStage.NORMAL).residentSlots)
        assertEquals(3, land.copy(isUnlocked = true, stage = LandStage.GOOD).residentSlots)
    }
}
