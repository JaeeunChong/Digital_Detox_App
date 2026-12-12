package com.team.digitaldetox.feature.world

import java.util.Locale

/**
 * Growth numbers shown on the village screen.
 *
 * Residents give affinity every day. Each resident's daily affinity resets every day
 * and decides that day's coins; the same amount also piles up here as cumulative
 * affinity, which raises the village level. Daily affinity and coin payouts are not
 * implemented yet (they need D's residents and the team's coin rule). A new village
 * starts from [Start]; leaves come from missions and residents.
 *
 * @property level Current village level. Starts at 1.
 * @property affinity Cumulative affinity inside the current level, from 0 to [affinityToNextLevel] - 1.
 * @property leaves Currency the user owns (shown with the leaf icon). Cannot be negative.
 */
data class VillageProgress(
    val level: Int,
    val affinity: Int,
    val leaves: Int
) {
    init {
        require(level >= 1) { "level must be at least 1" }
        require(affinity in 0 until affinityNeededForLevel(level)) {
            "affinity must be from 0 to affinityToNextLevel - 1"
        }
        require(leaves >= 0) { "leaves cannot be negative" }
    }

    /** Cumulative affinity needed to go from [level] to the next level. */
    val affinityToNextLevel: Int
        get() = affinityNeededForLevel(level)

    /** Filled share of the level bar, from 0.0 up to (not including) 1.0. */
    val affinityFraction: Float
        get() = affinity.toFloat() / affinityToNextLevel

    /**
     * Returns the progress after residents give [amount] affinity.
     * Leftover affinity carries into the next level, and one large amount can raise several levels.
     *
     * @throws IllegalArgumentException If [amount] is negative.
     */
    fun addAffinity(amount: Int): VillageProgress {
        require(amount >= 0) { "amount cannot be negative" }
        var newLevel = level
        var newAffinity = affinity.toLong() + amount
        while (newAffinity >= affinityNeededForLevel(newLevel)) {
            newAffinity -= affinityNeededForLevel(newLevel)
            newLevel++
        }
        return copy(level = newLevel, affinity = newAffinity.toInt())
    }

    /**
     * Returns the progress after spending [amount] leaves, or null if there are not enough.
     * Spending never changes the level: the level only comes from affinity.
     *
     * @throws IllegalArgumentException If [amount] is negative.
     */
    fun spendLeaves(amount: Int): VillageProgress? {
        require(amount >= 0) { "amount cannot be negative" }
        return if (amount <= leaves) copy(leaves = leaves - amount) else null
    }

    companion object {
        /** A new village right after install: Lv. 1, 0 / 100, no leaves. */
        val Start = VillageProgress(level = 1, affinity = 0, leaves = 0)

        /** Example values for tests and a demo: Lv. 5, 700 / 1100, 1,250 leaves. */
        val Sample = VillageProgress(level = 5, affinity = 700, leaves = 1250)
    }
}

/**
 * Cumulative affinity needed to finish [level]: 100, 200, 400, 700, 1100, ...
 * Each level needs 100 more than the step before it (the growth curve agreed in the team meeting).
 */
internal fun affinityNeededForLevel(level: Int): Int = 100 + 50 * level * (level - 1)

/** Formats a currency amount with thousands separators, e.g. 1250 -> "1,250". */
internal fun formatLeaves(leaves: Int): String = String.format(Locale.KOREA, "%,d", leaves)
