package com.team.digitaldetox.feature.world

import android.content.Context

/**
 * Everything the village screen keeps when the app is closed or the phone is rotated.
 *
 * @property progress Level, affinity and leaves.
 * @property lands Every land in order, ending with one locked land (see [withNextLand]).
 * @property characterPage Index of the land the main character is on.
 */
data class VillageState(
    val progress: VillageProgress,
    val lands: List<VillageRegion>,
    val characterPage: Int
)

/**
 * Turns a [VillageState] into one line of text and back, e.g. `1;5;320;750;1;2/1,0`
 * (version; level; affinity; leaves; character page; stage of each opened new land, with the
 * chosen picture after a slash when it is an earlier stage's).
 *
 * Only the stages are stored, not the prices: lands are rebuilt with [VillageRegion.newLand],
 * so a price change in the code also applies to saved villages.
 */
object VillageCodec {
    private const val Version = "1"

    /** Text form of [state]. */
    fun encode(state: VillageState): String {
        val p = state.progress
        return listOf(Version, p.level, p.affinity, p.leaves, state.characterPage, encodeLands(state.lands)).joinToString(";")
    }

    /**
     * Stage of each opened new land, e.g. "2/1,0" (the first land is good and shows the normal
     * picture). The home land and locked lands are not written.
     */
    fun encodeLands(lands: List<VillageRegion>): String =
        lands.drop(1).filter { it.isUnlocked }.joinToString(",") { land ->
            val look = land.shownStage.takeIf { it != land.stage }
            land.stage.ordinal.toString() + (look?.let { "/${it.ordinal}" } ?: "")
        }

    /** Lands rebuilt from [encodeLands], ending with one locked land. Throws on broken text. */
    fun decodeLands(text: String): List<VillageRegion> {
        val opened = if (text.isEmpty()) emptyList() else text.split(",").map { it.split("/") }
        return (listOf(VillageRegion.Home) + opened.mapIndexed { index, parts ->
            val land = VillageRegion.newLand(index + 1).copy(isUnlocked = true, stage = LandStage.entries[parts[0].toInt()])
            parts.getOrNull(1)?.let { land.withLook(LandStage.entries[it.toInt()]) } ?: land
        }).withNextLand()
    }

    /** The state written by [encode], or null if [text] is empty, from another version, or broken. */
    fun decode(text: String?): VillageState? = runCatching {
        val parts = text?.split(";") ?: return null
        if (parts.size != 6 || parts[0] != Version) return null
        val progress = VillageProgress(level = parts[1].toInt(), affinity = parts[2].toInt(), leaves = parts[3].toInt())
        val all = decodeLands(parts[5])
        // The character can only stand on an open land.
        val page = parts[4].toInt().takeIf { it in all.indices && all[it].isUnlocked } ?: 0
        VillageState(progress, all, page)
    }.getOrNull()
}

/** Keeps the village between app launches, in the app's own preferences (like the other stores). */
class VillageStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("offon_village", Context.MODE_PRIVATE)

    /** The saved village, or null on first launch. */
    fun load(): VillageState? = VillageCodec.decode(preferences.getString(KeyState, null))

    fun save(state: VillageState) {
        preferences.edit().putString(KeyState, VillageCodec.encode(state)).apply()
    }

    private companion object {
        const val KeyState = "state"
    }
}
