package com.team.digitaldetox.feature.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

class NicknameLimitTest {

    @Test
    fun shortName_isKept() {
        assertEquals("민채", limitNickname("민채"))
    }

    @Test
    fun exactlyTen_isKept() {
        assertEquals("가나다라마바사아자차", limitNickname("가나다라마바사아자차"))
    }

    @Test
    fun longerThanTen_isCutToTen() {
        assertEquals("가나다라마바사아자차", limitNickname("가나다라마바사아자차카타"))
    }

    @Test
    fun emoji_countsAsOneAndIsNotSplit() {
        // 9 letters + one emoji (two chars in a String) = 10, kept whole; an 11th is cut.
        val ten = "가나다라마바사아자😀"
        assertEquals(ten, limitNickname(ten))
        assertEquals(ten, limitNickname(ten + "차"))
    }
}
