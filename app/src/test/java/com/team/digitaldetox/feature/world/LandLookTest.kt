package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LandLookTest {
    private val good = VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.GOOD)

    @Test
    fun looks_areTheStagesReachedSoFar() {
        assertEquals(LandStage.entries, good.looks)
        assertEquals(listOf(LandStage.BARREN), good.copy(stage = LandStage.BARREN).looks)
        assertEquals(emptyList<LandStage>(), VillageRegion.newLand(1).looks)
    }

    @Test
    fun withLook_changesOnlyThePicture() {
        val barrenLook = good.withLook(LandStage.BARREN)!!
        assertEquals(LandStage.BARREN, barrenLook.shownStage)
        assertEquals(LandStage.GOOD, barrenLook.stage)
        assertEquals(3, barrenLook.residentSlots)
        assertEquals(LandStage.GOOD, barrenLook.withLook(LandStage.GOOD)!!.shownStage)
    }

    @Test
    fun withLook_refusesAStageNotReached() {
        assertNull(good.copy(stage = LandStage.NORMAL).withLook(LandStage.GOOD))
    }

    @Test
    fun upgrade_showsTheNewStagesPicture() {
        val normal = VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.NORMAL).withLook(LandStage.BARREN)!!
        val rich = VillageProgress(level = 50, affinity = 0, leaves = 100_000)
        assertEquals(LandStage.GOOD, normal.upgrade(rich)!!.second.shownStage)
    }
}
