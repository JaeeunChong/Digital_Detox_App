package com.team.digitaldetox.feature.world

import androidx.annotation.DrawableRes

/**
 * How a [VillageNotice] looks. A level-up, a land opening or upgrade and a resident's gift each
 * get a card; the rest is plain text.
 */
enum class NoticeKind { Plain, LevelUp, Opened, Upgraded, Gift }

/**
 * Short message that pops up on the village screen.
 *
 * @property title First line, e.g. "새 땅이 열렸습니다". For [NoticeKind.LevelUp] it is the new
 *   level in a sentence, e.g. "레벨 6이 되었습니다!", shown under the "Level up" picture.
 * @property lines What the event gave the user, one per line. May be empty.
 * @property kind Which card shows it. A plain notice, the level-up card and a gift card hide by
 *   themselves; the opening and upgrade cards stay until tapped.
 * @property imageRes Picture shown on the card above the lines, e.g. the gift's icon.
 */
data class VillageNotice(
    val title: String,
    val lines: List<String> = emptyList(),
    val kind: NoticeKind = NoticeKind.Plain,
    @DrawableRes val imageRes: Int? = null
) {

    companion object {
        /**
         * Card for a gift from [resident]: [title] (e.g. "새가 선물을 줬어요") on the plate, the
         * gift's picture ([ResidentKind.iconRes]), and [lines] saying what it gave.
         */
        fun gift(resident: ResidentKind, title: String, lines: List<String>): VillageNotice =
            VillageNotice(title, lines, NoticeKind.Gift, resident.iconRes)

        /** Lines shown when the bridge to the next land has just appeared. */
        val NextLandLines = listOf("다음 땅을 열 수 있어요!", "다리를 눌러 보세요")

        /**
         * Notice for reaching [after]'s level from [oldLevel]. Lists what the new level makes
         * possible, i.e. whose level condition was not met before and is met now:
         *
         * - Upgrades of opened lands, by name (the user has seen those lands).
         * - The next land, without its name (the user may not have seen it), only when it
         *   can really open now: the land before it is finished and the leaves are enough.
         *   Then the bridge appears, and the notice points to it.
         */
        fun levelUp(oldLevel: Int, after: VillageProgress, lands: List<VillageRegion>): VillageNotice {
            val reached = (oldLevel + 1)..after.level
            val upgrades = lands.filter { it.nextUpgrade?.level in reached }.map { "${it.name} 강화 가능!" }
            val nextLevel = lands.nextLockedIndex()?.let { lands[it].unlock?.level }
            val nextLand = if (nextLevel in reached && lands.canOpenNext(after)) NextLandLines else emptyList()
            return VillageNotice(levelReached(after.level), upgrades + nextLand, NoticeKind.LevelUp)
        }

        /**
         * "레벨 6이 되었습니다!": the particle follows how the number is read. 2 (이), 4 (사),
         * 5 (오) and 9 (구) end in a vowel and take 가; the rest, 10 and 100 included, take 이.
         */
        fun levelReached(level: Int): String =
            "레벨 $level${if (level % 10 in setOf(2, 4, 5, 9)) "가" else "이"} 되었습니다!"

        /** Notice for opening [land] (already opened): it can now hold its first resident. */
        fun opened(land: VillageRegion): VillageNotice =
            VillageNotice("새 땅이 열렸습니다", listOf("주민 ${land.residentSlots}명 배치 가능!"), NoticeKind.Opened)

        /**
         * Notice for raising [land] (already upgraded) one stage, as "황폐한 땅 → 들판": it can hold
         * one more resident.
         * If that finished the land and the next land can now open ([opensNext]), says so too.
         */
        fun upgraded(land: VillageRegion, opensNext: Boolean = false): VillageNotice = VillageNotice(
            "땅 강화 완료!",
            listOf("${land.stage.previous().label} → ${land.stage.label}", "주민 수 증가! 최대 ${land.residentSlots}명") +
                if (opensNext) NextLandLines else emptyList(),
            NoticeKind.Upgraded
        )
    }
}
