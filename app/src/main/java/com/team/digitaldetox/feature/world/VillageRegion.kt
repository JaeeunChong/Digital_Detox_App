package com.team.digitaldetox.feature.world

/**
 * Look of a land. A new land starts as [BARREN] and is improved one step at a time.
 * Each step lets one more resident live on the land.
 *
 * @property label Name shown on the screen.
 * @property residentSlots How many residents can be placed on an open land of this stage.
 */
enum class LandStage(val label: String, val residentSlots: Int) {
    BARREN("황폐한 땅", 1),
    NORMAL("일반 땅", 2),
    GOOD("좋은 땅", 3);

    /** The next stage, or null if this is already the best one. */
    val next: LandStage?
        get() = entries.getOrNull(ordinal + 1)
}

/**
 * What the user needs to do something: reach [level] and pay [leaves].
 */
data class Requirement(val level: Int, val leaves: Int) {
    init {
        require(level >= 1) { "level must be at least 1" }
        require(leaves >= 0) { "leaves cannot be negative" }
    }

    /** True if [progress] has the level and enough leaves. */
    fun isMetBy(progress: VillageProgress): Boolean =
        progress.level >= level && progress.leaves >= leaves
}

/**
 * One land of the village, shown as one page the user swipes to (proposal 3 in issue #4).
 *
 * The home land is open from the start and is already [LandStage.GOOD]. A new land opens
 * with [unlock] and starts as [LandStage.BARREN]; each [upgrades] entry raises it one stage
 * (barren → normal → good).
 *
 * @property name Name shown on the page.
 * @property unlock Level and leaves needed to open this land. Null for the home land.
 * @property upgrades Requirements for each next stage, in order. Empty for the home land.
 * @property isUnlocked Whether the land is open.
 * @property stage Current look of the land.
 */
data class VillageRegion(
    val name: String,
    val unlock: Requirement?,
    val upgrades: List<Requirement>,
    val isUnlocked: Boolean,
    val stage: LandStage = LandStage.BARREN
) {
    /** Residents that can be placed on this land: 0 while locked, then 1, 2, 3 by stage. */
    val residentSlots: Int
        get() = if (isUnlocked) stage.residentSlots else 0

    /** Requirement for the next stage, or null if the land is locked or already at its best. */
    val nextUpgrade: Requirement?
        get() = if (isUnlocked) upgrades.getOrNull(stage.ordinal) else null

    /** True if the land is still locked and [progress] meets [unlock]. */
    fun canUnlock(progress: VillageProgress): Boolean =
        !isUnlocked && unlock?.isMetBy(progress) == true

    /**
     * Opens the land and pays its price. Returns the new progress and land,
     * or null if [canUnlock] is false.
     */
    fun unlock(progress: VillageProgress): Pair<VillageProgress, VillageRegion>? {
        val cost = unlock ?: return null
        if (!canUnlock(progress)) return null
        val paid = progress.spendLeaves(cost.leaves) ?: return null
        return paid to copy(isUnlocked = true, stage = LandStage.BARREN)
    }

    /** True if the land is open, not at its best yet, and [progress] meets [nextUpgrade]. */
    fun canUpgrade(progress: VillageProgress): Boolean = nextUpgrade?.isMetBy(progress) == true

    /**
     * Raises the land one stage and pays the price. Returns the new progress and land,
     * or null if [canUpgrade] is false.
     */
    fun upgrade(progress: VillageProgress): Pair<VillageProgress, VillageRegion>? {
        val cost = nextUpgrade ?: return null
        val nextStage = stage.next ?: return null
        if (!cost.isMetBy(progress)) return null
        val paid = progress.spendLeaves(cost.leaves) ?: return null
        return paid to copy(stage = nextStage)
    }
}
