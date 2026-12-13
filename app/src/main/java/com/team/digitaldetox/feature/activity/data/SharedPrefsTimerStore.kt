package com.team.digitaldetox.feature.activity.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.team.digitaldetox.feature.activity.ActivityPage
import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionType
import com.team.digitaldetox.feature.focus.FocusSessionGate

/**
 * 미션 타이머 복구 저장소.
 *
 * 같은 부팅에서는 elapsedRealtime()으로 흐른 시간을 복구합니다.
 * 재부팅은 기존 진행 시간을 유지하되 자동으로 시간을 더하지 않고 일시정지 상태로 복구합니다.
 * 손상된 활성 세션은 진단용으로 백업하고 활성 잠금을 해제합니다.
 * UI 및 미션 보상 규칙은 변경하지 않습니다.
 */
class SharedPrefsTimerStore(context: Context) : TimerStore {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): ActivityPage.Running? = synchronized(FocusSessionGate.LOCK) {
        val active = try {
            prefs.getBoolean(KEY_ACTIVE, false)
        } catch (_: ClassCastException) {
            quarantineInvalidSession()
            return@synchronized null
        }
        if (!active) return@synchronized null

        try {
            val id = requireNotNull(prefs.getString(KEY_ID, null))
            val title = requireNotNull(prefs.getString(KEY_TITLE, null))
            require(id.isNotBlank() && title.isNotBlank())

            val category = ActivityCategory.valueOf(requireNotNull(prefs.getString(KEY_CATEGORY, null)))
            val type = MissionType.valueOf(requireNotNull(prefs.getString(KEY_TYPE, null)))
            val target = prefs.getInt(KEY_TARGET, 0)
            require(target in 1..MAX_RECOVERABLE_TARGET_MINUTES)

            val accumulated = prefs.getLong(KEY_ACCUMULATED, -1L)
            require(accumulated in 0L..MAX_RECOVERABLE_ELAPSED_MILLIS)

            val nowElapsed = SystemClock.elapsedRealtime()
            val originalResumed = prefs.getLong(KEY_RESUMED_ELAPSED, -1L).takeIf { it >= 0L }
            val savedBoot = prefs.getInt(KEY_BOOT, -1)
            val currentBoot = bootCount()
            val savedElapsedClock = prefs.getLong(KEY_SAVED_ELAPSED, -1L)

            // 부팅 횟수가 확인되는 기기는 횟수로 검증합니다.
            // 횟수를 읽을 수 없다면 저장 당시 monotonic 시간과 비교합니다.
            val rebooted =
                (savedBoot >= 0 && currentBoot >= 0 && savedBoot != currentBoot) ||
                        (savedElapsedClock >= 0 && nowElapsed < savedElapsedClock) ||
                        (originalResumed != null && originalResumed > nowElapsed)

            val running = ActivityPage.Running(
                mission = Mission(
                    id = id,
                    title = title,
                    category = category,
                    type = type,
                    targetMinutes = target
                ),
                accumulatedMillis = accumulated,
                resumedAtElapsedMillis = if (rebooted) null else originalResumed,
                appCheckedUntilMillis = if (rebooted) null else
                    prefs.getLong(KEY_APP_CHECKED, -1L)
                        .takeIf { it in 0L..System.currentTimeMillis() }
            )

            if (rebooted) {
                // 재부팅 이후 시간을 시계 기반으로 추정하여 성공시키지 않습니다.
                // 복구한 타이머는 사용자가 직접 '계속'을 눌러야 다시 흐릅니다.
                save(running)
            }
            running
        } catch (_: IllegalArgumentException) {
            quarantineInvalidSession()
            null
        } catch (_: ClassCastException) {
            quarantineInvalidSession()
            null
        } catch (_: NullPointerException) {
            quarantineInvalidSession()
            null
        }
    }

    override fun save(running: ActivityPage.Running?) = synchronized(FocusSessionGate.LOCK) {
        if (running == null) {
            check(prefs.edit().clear().commit()) { "미션 타이머 종료 저장에 실패했습니다." }
            return@synchronized
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val resumedAt = running.resumedAtElapsedMillis
        val resumedWall = resumedAt?.let { System.currentTimeMillis() - (nowElapsed - it) }

        val saved = prefs.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putString(KEY_ID, running.mission.id)
            .putString(KEY_TITLE, running.mission.title)
            .putString(KEY_CATEGORY, running.mission.category.name)
            .putString(KEY_TYPE, running.mission.type.name)
            .putInt(KEY_TARGET, running.mission.targetMinutes)
            .putLong(KEY_ACCUMULATED, running.accumulatedMillis)
            .putLong(KEY_RESUMED_ELAPSED, resumedAt ?: -1L)
            .putLong(KEY_RESUMED_WALL, resumedWall ?: -1L)
            .putLong(KEY_APP_CHECKED, running.appCheckedUntilMillis ?: -1L)
            .putInt(KEY_BOOT, bootCount())
            .putLong(KEY_SAVED_ELAPSED, nowElapsed)
            .commit()
        check(saved) { "미션 타이머 진행 상태 저장에 실패했습니다." }
    }

    private fun quarantineInvalidSession() {
        // 기존 사용자 기록은 훼손하지 않고 손상된 타이머 레코드만 백업합니다.
        val backup = appContext.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE)
        val snapshot = prefs.all.toString()
        check(backup.edit()
            .putString("last_invalid_session", snapshot)
            .putLong("last_invalid_at", System.currentTimeMillis())
            .commit()
        ) { "손상된 타이머 백업에 실패했습니다." }
        check(prefs.edit().clear().commit()) { "손상된 타이머 잠금 해제에 실패했습니다." }
    }

    private fun bootCount(): Int =
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private companion object {
        const val PREFS = "offon_activity_timer"
        const val BACKUP_PREFS = "offon_activity_timer_recovery"
        const val KEY_ACTIVE = "active"
        const val KEY_ID = "mission_id"
        const val KEY_TITLE = "mission_title"
        const val KEY_CATEGORY = "mission_category"
        const val KEY_TYPE = "mission_type"
        const val KEY_TARGET = "mission_target"
        const val KEY_ACCUMULATED = "accumulated"
        const val KEY_RESUMED_ELAPSED = "resumed_elapsed"
        const val KEY_RESUMED_WALL = "resumed_wall"
        const val KEY_APP_CHECKED = "app_checked_until"
        const val KEY_BOOT = "boot_count"
        const val KEY_SAVED_ELAPSED = "saved_elapsed_clock"
        const val MAX_RECOVERABLE_TARGET_MINUTES = 24 * 60
        const val MAX_RECOVERABLE_ELAPSED_MILLIS = 30L * 24L * 60L * 60L * 1000L
    }
}
