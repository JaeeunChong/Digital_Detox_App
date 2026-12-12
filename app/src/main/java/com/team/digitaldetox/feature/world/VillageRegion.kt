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
    NORMAL("들판", 2),
    GOOD("꽃밭", 3);

    /** The stage before this one; the first stage has none and gives itself. */
    fun previous(): LandStage = entries[(ordinal - 1).coerceAtLeast(0)]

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
 * @property stage Current stage of the land: how many residents it can hold.
 * @property look Picture the user chose from a stage already reached, or null to show [stage].
 */
data class VillageRegion(
    val name: String,
    val unlock: Requirement?,
    val upgrades: List<Requirement>,
    val isUnlocked: Boolean,
    val stage: LandStage = LandStage.BARREN,
    val look: LandStage? = null
) {
    /** Stage whose picture is shown: the chosen [look] if it has been reached, otherwise [stage]. */
    val shownStage: LandStage
        get() = look?.takeIf { isUnlocked && it <= stage } ?: stage

    /** Stages whose picture the user can pick: every stage reached so far. Empty while locked. */
    val looks: List<LandStage>
        get() = if (isUnlocked) LandStage.entries.filter { it <= stage } else emptyList()

    /**
     * The land showing the picture of [look] (its stage and residents stay the same), or null if
     * [look] has not been reached yet.
     */
    fun withLook(look: LandStage): VillageRegion? =
        if (look in looks) copy(look = look.takeIf { it != stage }) else null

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
        // A new stage shows its own new picture.
        return paid to copy(stage = nextStage, look = null)
    }

    companion object {
        /** The first land, open from the start and already good. */
        val Home = VillageRegion(
            name = "숲속 마을", unlock = null, upgrades = emptyList(),
            isUnlocked = true, stage = LandStage.GOOD
        )

        /**
         * The [number]-th new land (1, 2, 3, ...). There is no last land: each one is made from
         * its number when the one before it opens.
         *
         * Land n opens at Lv. 5n for 500 × (1 + 2 + … + n) leaves, becomes normal at Lv. 5n for
         * 300 + 500 × (n - 1), and good at Lv. 5n + 1 for 600 × n. Opening the first land at
         * Lv. 5 was agreed in the meeting; the other numbers are placeholders until issue #4.
         *
         * @throws IllegalArgumentException If [number] is less than 1.
         */
        fun newLand(number: Int): VillageRegion {
            require(number >= 1) { "number must be at least 1" }
            val level = 5 * number
            return VillageRegion(
                name = "새 땅 $number",
                unlock = Requirement(level = level, leaves = 500 * number * (number + 1) / 2),
                upgrades = listOf(
                    Requirement(level = level, leaves = 300 + 500 * (number - 1)),
                    Requirement(level = level + 1, leaves = 600 * number)
                ),
                isUnlocked = false
            )
        }

        /** Lands at the start: the home land and the first new land, still locked. */
        val Start = listOf(Home, newLand(1))
    }
}

/**
 * Index of the land that can be opened next: the first locked land, as lands open in order.
 * Null if every land is open.
 */
fun List<VillageRegion>.nextLockedIndex(): Int? = indexOfFirst { !it.isUnlocked }.takeIf { it >= 0 }

/**
 * True if the land just before the next locked land is open and fully upgraded (good).
 * A new land can only be opened after the one before it is finished.
 */
fun List<VillageRegion>.previousIsFinished(): Boolean {
    val next = nextLockedIndex() ?: return false
    val previous = getOrNull(next - 1) ?: return false
    return previous.isUnlocked && previous.stage == LandStage.GOOD
}

/** True if the next land can be opened now: the land before it is finished and [progress] meets its price. */
fun List<VillageRegion>.canOpenNext(progress: VillageProgress): Boolean =
    previousIsFinished() && nextLockedIndex()?.let { this[it].canUnlock(progress) } == true

/** Residents that can be placed in the whole village: the sum over every open land. */
fun List<VillageRegion>.residentSlots(): Int = sumOf { it.residentSlots }

/**
 * This list with one locked land at the end, adding the next new land if every land is open.
 * Call it after opening a land so the village keeps growing without end.
 */
fun List<VillageRegion>.withNextLand(): List<VillageRegion> =
    if (nextLockedIndex() != null) this else this + VillageRegion.newLand(number = size)

/** The bridge from a land to the land after it. */
enum class Bridge {
    /** No bridge yet: the next land cannot be opened. */
    NONE,

    /** The bridge has just appeared: the next land can be opened now, but is not open yet. */
    NEW,

    /** The next land is open, so the bridge stays. */
    BUILT
}

/**
 * The bridge on the land at [page]. It appears only once the next land can be opened with
 * [progress] ([Bridge.NEW]), and stays after that land opens ([Bridge.BUILT]).
 */
fun List<VillageRegion>.bridgeAt(page: Int, progress: VillageProgress): Bridge {
    val next = getOrNull(page + 1) ?: return Bridge.NONE
    return when {
        next.isUnlocked -> Bridge.BUILT
        page + 1 == nextLockedIndex() && canOpenNext(progress) -> Bridge.NEW
        else -> Bridge.NONE
    }
}
