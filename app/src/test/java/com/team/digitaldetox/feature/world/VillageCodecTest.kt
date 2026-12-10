package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VillageCodecTest {

    private val start = VillageState(VillageProgress.Sample, VillageRegion.Start, characterPage = 0)

    @Test
    fun start_roundTrips() {
        assertEquals(start, VillageCodec.decode(VillageCodec.encode(start)))
    }

    @Test
    fun grownVillage_roundTripsWithStagesAndCharacter() {
        val lands = listOf(
            VillageRegion.Home,
            VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.GOOD),
            VillageRegion.newLand(2).copy(isUnlocked = true, stage = LandStage.BARREN)
        ).withNextLand()
        val state = VillageState(VillageProgress(level = 12, affinity = 40, leaves = 75), lands, characterPage = 2)
        assertEquals("1;12;40;75;2;2,0", VillageCodec.encode(state))
        assertEquals(state, VillageCodec.decode(VillageCodec.encode(state)))
    }

    @Test
    fun chosenLook_roundTripsAfterASlash() {
        val good = VillageRegion.newLand(1).copy(isUnlocked = true, stage = LandStage.GOOD).withLook(LandStage.NORMAL)!!
        val state = VillageState(VillageProgress.Sample, listOf(VillageRegion.Home, good).withNextLand(), characterPage = 0)
        assertEquals("2/1", VillageCodec.encodeLands(state.lands))
        assertEquals(state, VillageCodec.decode(VillageCodec.encode(state)))
    }

    @Test
    fun lookNotReachedYet_isIgnored() {
        assertEquals(LandStage.NORMAL, VillageCodec.decodeLands("1/2")[1].shownStage)
    }

    @Test
    fun characterOnLockedLand_fallsBackToHome() {
        assertEquals(0, VillageCodec.decode("1;5;0;0;1;")!!.characterPage)
    }

    @Test
    fun brokenOrOldText_givesNull() {
        assertNull(VillageCodec.decode(null))
        assertNull(VillageCodec.decode(""))
        assertNull(VillageCodec.decode("2;5;0;0;0;"))
        assertNull(VillageCodec.decode("1;5;0;0;0"))
        assertNull(VillageCodec.decode("1;five;0;0;0;"))
        assertNull(VillageCodec.decode("1;5;0;0;0;9"))
        assertNull(VillageCodec.decode("1;5;0;-1;0;"))
    }
}
