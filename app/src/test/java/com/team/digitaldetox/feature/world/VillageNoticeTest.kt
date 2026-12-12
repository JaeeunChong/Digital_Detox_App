package com.team.digitaldetox.feature.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageNoticeTest {

    private val lands = listOf(VillageRegion.Home, VillageRegion.newLand(1), VillageRegion.newLand(2))

    private val canOpen = VillageNotice.NextLandLines
    private fun at(level: Int, leaves: Int) = VillageProgress(level = level, affinity = 0, leaves = leaves)

    @Test
    fun levelUp_toLevel5_withEnoughLeaves_pointsToBridgeWithoutName() {
        // Land 1 comes after the home land, which is already good.
        val notice = VillageNotice.levelUp(oldLevel = 4, after = at(5, 500), lands = lands)
        assertEquals("레벨 5가 되었습니다!", notice.title)
        assertEquals(NoticeKind.LevelUp, notice.kind)
        assertEquals(canOpen, notice.lines)
    }

    @Test
    fun levelUp_notEnoughLeaves_saysNothingAboutNextLand() {
        assertEquals(emptyList<String>(), VillageNotice.levelUp(oldLevel = 4, after = at(5, 499), lands = lands).lines)
    }

    @Test
    fun levelUp_previousLandNotFinished_saysNothingAboutNextLand() {
        // Land 1 is open but still normal, so land 2 cannot open even at Lv. 10 with leaves.
        val normal = lands.toMutableList().also { it[1] = it[1].copy(isUnlocked = true, stage = LandStage.NORMAL) }
        val lines = VillageNotice.levelUp(oldLevel = 9, after = at(10, 99_999), lands = normal).lines
        assertEquals(emptyList<String>(), lines)
    }

    @Test
    fun levelUp_previousLandFinished_pointsToBridge() {
        val good = lands.toMutableList().also { it[1] = it[1].copy(isUnlocked = true, stage = LandStage.GOOD) }
        assertEquals(canOpen, VillageNotice.levelUp(oldLevel = 9, after = at(10, 1500), lands = good).lines)
    }

    @Test
    fun levelUp_neverNamesTheLockedLand() {
        val lines = VillageNotice.levelUp(oldLevel = 1, after = at(30, 99_999), lands = lands).lines
        assertTrue(lines.none { "새 땅" in it })
    }

    @Test
    fun levelUp_toLevel6_namesOpenedLandThatCanBeUpgraded() {
        val normal = lands.toMutableList().also { it[1] = it[1].copy(isUnlocked = true, stage = LandStage.NORMAL) }
        assertEquals(listOf("새 땅 1 강화 가능!"), VillageNotice.levelUp(oldLevel = 5, after = at(6, 0), lands = normal).lines)
    }

    @Test
    fun levelUp_nothingNew_hasNoLines() {
        assertEquals(emptyList<String>(), VillageNotice.levelUp(oldLevel = 6, after = at(7, 0), lands = lands).lines)
    }

    @Test
    fun opened_saysOneResidentCanLiveThere() {
        val opened = lands[1].copy(isUnlocked = true)
        assertEquals(VillageNotice("새 땅이 열렸습니다", listOf("주민 1명 배치 가능!"), NoticeKind.Opened), VillageNotice.opened(opened))
    }

    @Test
    fun upgraded_saysNewStageAndResidentLimit() {
        val normal = lands[1].copy(isUnlocked = true, stage = LandStage.NORMAL)
        assertEquals(
            VillageNotice("땅 강화 완료!", listOf("황폐한 땅 → 들판", "주민 수 증가! 최대 2명"), NoticeKind.Upgraded),
            VillageNotice.upgraded(normal)
        )
        val good = normal.copy(stage = LandStage.GOOD)
        assertEquals(listOf("들판 → 꽃밭", "주민 수 증가! 최대 3명"), VillageNotice.upgraded(good).lines)
    }

    @Test
    fun upgraded_toGoodWhenNextLandCanOpen_pointsToBridge() {
        val good = lands[1].copy(isUnlocked = true, stage = LandStage.GOOD)
        assertEquals(canOpen, VillageNotice.upgraded(good, opensNext = true).lines.drop(2))
    }

    @Test
    fun levelReached_particleFollowsHowTheNumberIsRead() {
        assertEquals("레벨 6이 되었습니다!", VillageNotice.levelReached(6))
        assertEquals("레벨 2가 되었습니다!", VillageNotice.levelReached(2))
        assertEquals("레벨 9가 되었습니다!", VillageNotice.levelReached(9))
        assertEquals("레벨 10이 되었습니다!", VillageNotice.levelReached(10))
        assertEquals("레벨 14가 되었습니다!", VillageNotice.levelReached(14))
        assertEquals("레벨 21이 되었습니다!", VillageNotice.levelReached(21))
    }

    @Test
    fun gift_isACardWithTheGiftsIcon() {
        val notice = VillageNotice.gift(ResidentKind.Bird, "새가 선물을 줬어요", listOf("나뭇잎 +20"))
        assertEquals(NoticeKind.Gift, notice.kind)
        assertEquals(ResidentKind.Bird.iconRes, notice.imageRes)
        assertEquals(listOf("나뭇잎 +20"), notice.lines)
    }
}
