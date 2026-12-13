package com.team.digitaldetox.feature.usage

import android.content.Context
import com.team.digitaldetox.feature.achievement.AchievementStore
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 디톡스 세션의 실제 인정 시간을 보관합니다.
 *
 * 기존 누적 시간/세션 수 키는 유지하고 날짜별 인정 시간을 추가로 저장합니다.
 * 날짜별 기록은 이 버전부터 생성됩니다. 과거 누적 시간만으로 과거 날짜를 추정하지 않습니다.
 *
 * 현재 별도의 '하루 디톡스 목표' 설정이 없으므로, 하루 인정 집중 시간
 * 합계가 10분 이상인 날을 연속 달성일로 계산합니다.
 */
class DetoxRewardStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun totalEligibleMillis(): Long =
        preferences.getLong(KEY_TOTAL, 0L).coerceAtLeast(0L)

    fun completedSessions(): Int =
        preferences.getInt(KEY_SESSIONS, 0).coerceAtLeast(0)

    /** 날짜별 인정 집중 시간. 기존 데이터에는 날짜 정보가 없으므로 소급 생성하지 않습니다. */
    fun eligibleMillisOn(date: LocalDate): Long =
        preferences.getLong("$DAY_PREFIX$date", 0L).coerceAtLeast(0L)

    /** 지금까지 저장된 날짜 중 하루 인정 시간이 10분 이상인 날의 최장 연속 일수. */
    fun bestConsecutiveDays(): Int = synchronized(LOCK) {
        val eligibleDates = preferences.all.keys.asSequence()
            .filter { it.startsWith(DAY_PREFIX) }
            .mapNotNull { key ->
                val date = runCatching {
                    LocalDate.parse(key.removePrefix(DAY_PREFIX))
                }.getOrNull() ?: return@mapNotNull null
                if (preferences.getLong(key, 0L) >= DAILY_GOAL_MILLIS) date else null
            }
            .distinct()
            .sorted()
            .toList()

        var best = 0
        var current = 0
        var previous: LocalDate? = null
        for (date in eligibleDates) {
            current = if (previous != null && previous.plusDays(1) == date) {
                current + 1
            } else {
                1
            }
            if (current > best) best = current
            previous = date
        }
        best
    }

    /**
     * 디톡스에서 인정된 시간을 저장하고 연속 달성 업적을 갱신합니다.
     * 기존 호출 코드를 그대로 사용할 수 있도록 완료 시각 인자는 선택 사항입니다.
     * 호출자는 종료된 세션에 대해 정확히 한 번 호출해야 합니다.
     */
    fun recordEligibleTime(
        eligibleMillis: Long,
        completedAtMillis: Long = System.currentTimeMillis(),
        sessionId: String? = null
    ): Boolean {
        if (eligibleMillis <= 0L) return true
        val day = Instant.ofEpochMilli(completedAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val key = "$DAY_PREFIX$day"

        return synchronized(LOCK) {
            val marker = sessionId?.takeIf { it.isNotBlank() }?.let { "recorded_session_$it" }
            if (marker != null && preferences.getBoolean(marker, false)) {
                AchievementStore(appContext).reportBestDetoxStreak(bestConsecutiveDays())
                return@synchronized true
            }
            val currentTotal = totalEligibleMillis()
            val currentDay = eligibleMillisOn(day)
            val currentSessions = completedSessions()
            val editor = preferences.edit()
                .putLong(KEY_TOTAL, saturatingAdd(currentTotal, eligibleMillis))
                .putLong(key, saturatingAdd(currentDay, eligibleMillis))
                .putInt(KEY_SESSIONS, if (currentSessions == Int.MAX_VALUE) Int.MAX_VALUE else currentSessions + 1)
            if (marker != null) editor.putBoolean(marker, true)
            val saved = editor.commit()

            // 보상 실적 저장이 실패한 경우 업적을 먼저 갱신하지 않습니다.
            if (saved) AchievementStore(appContext).reportBestDetoxStreak(bestConsecutiveDays())
            saved
        }
    }

    private fun saturatingAdd(left: Long, right: Long): Long =
        if (right > Long.MAX_VALUE - left) Long.MAX_VALUE else left + right

    private companion object {
        private const val PREFS = "offon_detox_reward_time"
        private const val KEY_TOTAL = "total_eligible_millis"
        private const val KEY_SESSIONS = "recorded_sessions"
        private const val DAY_PREFIX = "eligible_day_"
        private const val DAILY_GOAL_MILLIS = 10 * 60 * 1000L
        private val LOCK = Any()
    }
}
