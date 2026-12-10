package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Test

class KeepWordsTest {
    @Test
    fun joinsLettersInsideWordsOnly() {
        assertEquals("기\u2060지\u2060개\u2060를 켜", keepWords("기지개를 켜"))
    }

    @Test
    fun readsTheSameWithTheJoinersRemoved() {
        val line = "잠깐 휴대폰을 내려놓고 기지개를 켜 볼까요?\n다음 줄"
        assertEquals(line, keepWords(line).replace("\u2060", ""))
    }

    @Test
    fun emptyAndOneLetterStayAsTheyAre() {
        assertEquals("", keepWords(""))
        assertEquals("짹", keepWords("짹"))
    }
}
