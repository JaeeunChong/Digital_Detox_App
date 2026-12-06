package com.team.digitaldetox.feature.activity.data

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.team.digitaldetox.feature.activity.ActivityPage
import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionType

/**
 * 진행 중인 타이머를 B 전용 저장소(SharedPreferences "offon_activity_timer")에 저장합니다.
 *
 * 타이머는 '시작한 시각'만 기억하고 경과 시간은 계산하므로, 앱이 백그라운드에 있거나
 * 시스템이 앱을 종료해도 시간은 계속 흐른 것으로 계산됩니다. 다시 열면 이어지고,
 * 그사이 목표 시간이 지났다면 바로 결과가 나옵니다.
 * 휴대폰을 재부팅한 경우에는 시계(currentTimeMillis)로 흐른 시간을 이어 붙입니다.
 */
class SharedPrefsTimerStore(context: Context) : TimerStore {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): ActivityPage.Running? {
        if (!prefs.getBoolean(KEY_ACTIVE, false)) return null
        return try {
            val mission = Mission(
                id = prefs.getString(KEY_ID, null) ?: return null,
                title = prefs.getString(KEY_TITLE, null) ?: return null,
                category = ActivityCategory.valueOf(prefs.getString(KEY_CATEGORY, null) ?: return null),
                type = MissionType.valueOf(prefs.getString(KEY_TYPE, null) ?: return null),
                targetMinutes = prefs.getInt(KEY_TARGET, 0)
            )
            var resumedAt = prefs.getLong(KEY_RESUMED_ELAPSED, -1L).takeIf { it >= 0 }
            if (resumedAt != null && prefs.getInt(KEY_BOOT, -1) != bootCount()) {
                // 재부팅: elapsedRealtime 이 0부터 다시 시작하므로, 시계로 흐른 시간만큼 앞당겨 계산
                val wallStart = prefs.getLong(KEY_RESUMED_WALL, System.currentTimeMillis())
                resumedAt = SystemClock.elapsedRealtime() - (System.currentTimeMillis() - wallStart).coerceAtLeast(0L)
            }
            ActivityPage.Running(
                mission = mission,
                accumulatedMillis = prefs.getLong(KEY_ACCUMULATED, 0L),
                resumedAtElapsedMillis = resumedAt,
                appCheckedUntilMillis = prefs.getLong(KEY_APP_CHECKED, -1L).takeIf { it >= 0 }
            )
        } catch (e: IllegalArgumentException) {
            null // 저장 형식이 바뀌어 읽을 수 없으면 타이머 없이 시작
        }
    }

    override fun save(running: ActivityPage.Running?) {
        if (running == null) {
            prefs.edit().clear().apply()
            return
        }
        val resumedAt = running.resumedAtElapsedMillis
        val resumedWall = resumedAt?.let { System.currentTimeMillis() - (SystemClock.elapsedRealtime() - it) }
        prefs.edit()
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
            .apply()
    }

    private fun bootCount(): Int =
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)

    private companion object {
        const val PREFS = "offon_activity_timer"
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
    }
}