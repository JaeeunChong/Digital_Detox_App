package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Test

class SlicedImageTest {

    @Test
    fun bandEdges_fixedBandsKeepScaledSize_stretchFillsRest() {
        // Corners of 100 px at 0.5 per px: 50 on each side, the middle takes the rest.
        assertEquals(listOf(0f, 50f, 250f, 300f), bandEdges(listOf(0, 100, 200, 300), listOf(false, true, false), 300f, 0.5f))
    }

    @Test
    fun bandEdges_twoStretchBands_shareEqually_soTheMiddleBandStaysCentered() {
        // Like the speech bubble: the tail band (20 px) stays in the middle whatever the source sizes.
        val edges = bandEdges(listOf(0, 10, 40, 60, 65, 75), listOf(false, true, false, true, false), 100f, 1f)
        assertEquals(listOf(0f, 10f, 40f, 60f, 90f, 100f), edges)
    }

    @Test
    fun bandEdges_tooSmall_stretchBandsShrinkToZero() {
        assertEquals(listOf(0f, 50f, 50f, 100f), bandEdges(listOf(0, 100, 200, 300), listOf(false, true, false), 80f, 0.5f))
    }
}
