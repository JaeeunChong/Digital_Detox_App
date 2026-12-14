package com.team.digitaldetox.debug

import android.content.Context
import android.content.pm.ApplicationInfo
import com.team.digitaldetox.feature.achievement.AchievementCatalog
import java.time.LocalDate

/**
 * Test-only counters. NEVER writes to actual mission history, mission rewards or achievement unlocks.
 * On a non-debuggable installation every getter returns null and setters are inert.
 */
class DebugMissionOverrides(context: Context) {
    private val enabled = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    private val prefs = context.applicationContext.getSharedPreferences(
        "offon_debug_mission_overrides", Context.MODE_PRIVATE
    )

    fun todayOverride(): Int? {
        if (!enabled || !prefs.contains(KEY_TODAY)) return null
        if (prefs.getLong(KEY_DAY, Long.MIN_VALUE) != LocalDate.now().toEpochDay()) return null
        return prefs.getInt(KEY_TODAY, 0).coerceAtLeast(0)
    }

    fun totalOverride(): Int? =
        if (enabled && prefs.contains(KEY_TOTAL)) prefs.getInt(KEY_TOTAL, 0).coerceAtLeast(0) else null

    fun setToday(value: Int) {
        if (!enabled) return
        prefs.edit().putLong(KEY_DAY, LocalDate.now().toEpochDay())
            .putInt(KEY_TODAY, value.coerceIn(0, MAX_TEST_COUNT)).commit()
    }

    fun setTotal(value: Int) {
        if (!enabled) return
        prefs.edit().putInt(KEY_TOTAL, value.coerceIn(0, MAX_TEST_COUNT)).commit()
    }

    fun resetToday() {
        if (!enabled) return
        prefs.edit().remove(KEY_TODAY).remove(KEY_DAY).commit()
    }

    fun resetTotal() {
        if (!enabled) return
        val editor = prefs.edit().remove(KEY_TOTAL)
        AchievementCatalog.missionAchievements.forEach { editor.remove("claimed_${it.id}") }
        editor.commit()
    }

    /** Test overrides are deliberately separate from real mission history and rewards. */
    fun isTestClaimed(id: String): Boolean =
        enabled && prefs.getBoolean("claimed_$id", false)

    fun claimTestAchievement(id: String): Boolean {
        val achievement = AchievementCatalog.missionAchievements.firstOrNull { it.id == id }
            ?: return false
        val total = totalOverride() ?: return false
        if (total < achievement.target || isTestClaimed(id)) return false
        return prefs.edit().putBoolean("claimed_$id", true).commit()
    }

    fun hasUnseenMissionAchievement(): Boolean {
        val total = totalOverride() ?: return false
        return AchievementCatalog.missionAchievements.any {
            total >= it.target && !isTestClaimed(it.id)
        }
    }

    // Visiting the book must NOT dismiss a claimable-achievement badge.
    fun markMissionAchievementsSeen() = Unit

    companion object {
        const val MAX_TEST_COUNT = 1_000_000
        private const val KEY_DAY = "today_epoch_day"
        private const val KEY_TODAY = "today_override"
        private const val KEY_TOTAL = "total_override"
    }
}
