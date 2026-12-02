package com.team.digitaldetox.feature.world

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class StretchPointTest {

    @Test
    fun point_isSameFractionOfTheScreen() {
        val point = stretchPoint(Offset(0.25f, 0.5f), Size(400f, 800f))
        assertEquals(100f, point.x, 0.001f)
        assertEquals(400f, point.y, 0.001f)
    }

    @Test
    fun homeBridge_onPhoneScreen() {
        // Top-left corner of the bridge on world_land_home.webp on a 412x915 phone: nothing is cut off,
        // so it is always on screen.
        val point = stretchPoint(Offset(0.687f, 0.489f), Size(412f, 915f))
        assertEquals(283.0f, point.x, 0.1f)
        assertEquals(447.4f, point.y, 0.1f)
    }
}
