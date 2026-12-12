package com.team.digitaldetox.feature.world

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterTalkTest {
    @Test
    fun characterHasFiveLines() {
        assertEquals(5, CharacterTalks.size)
        assertEquals(5, CharacterTalks.toSet().size)
    }

    @Test
    fun nextLine_isNeverTheSameAsThePreviousOne() {
        val random = Random(7)
        var line: String? = null
        repeat(50) {
            val next = nextCharacterTalk(line, random)
            assertTrue(next in CharacterTalks)
            assertNotEquals(line, next)
            line = next
        }
    }
}
