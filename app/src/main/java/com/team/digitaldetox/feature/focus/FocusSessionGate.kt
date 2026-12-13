package com.team.digitaldetox.feature.focus

import android.content.Context
import com.team.digitaldetox.feature.activity.FocusSessionPolicy

/**
 * 미션, 집 디톡스, 별도 디톡스의 동시 실행을 제한합니다.
 *
 * 미션/집 디톡스는 기존 SharedPreferences에 저장된 활성 상태를 읽습니다.
 * 별도 디톡스는 화면이 관리하는 세션이므로 프로세스 내 공통 예약 상태를 씁니다.
 * 모든 검사와 예약은 동일한 잠금 아래 수행합니다.
 */
class FocusSessionGate(context: Context) : FocusSessionPolicy {

    private val app = context.applicationContext

    private val house = app.getSharedPreferences(
        "offon_village_house_timer",
        Context.MODE_PRIVATE
    )

    private val mission = app.getSharedPreferences(
        "offon_activity_timer",
        Context.MODE_PRIVATE
    )

    override fun houseActive(): Boolean = synchronized(LOCK) {
        house.getBoolean(
            "active",
            house.getBoolean("running", false) || house.getBoolean("paused", false)
        )
    }

    fun missionActive(): Boolean = synchronized(LOCK) {
        mission.getBoolean("active", false)
    }

    override fun tryStartMission(action: () -> Unit): Boolean = synchronized(LOCK) {
        if (houseActive() || legacyActive()) {
            false
        } else {
            action()
            true
        }
    }

    fun tryStartHouse(action: () -> Unit): Boolean = synchronized(LOCK) {
        if (missionActive() || legacyActive()) {
            false
        } else {
            action()
            true
        }
    }

    fun legacyActive(): Boolean = synchronized(LOCK) {
        usageTimerActive
    }

    /**
     * 별도 디톡스 시작/재개. 이미 예약 중인 동일 세션에서 재개하는 것도 허용합니다.
     * 액션이 실패하면 신규 예약만 해제하고 기존 세션의 예약은 유지합니다.
     */
    fun tryStartLegacy(action: () -> Unit): Boolean = synchronized(LOCK) {
        if (missionActive() || houseActive()) {
            false
        } else {
            val wasActive = usageTimerActive
            usageTimerActive = true
            try {
                action()
                true
            } catch (error: Throwable) {
                usageTimerActive = wasActive
                throw error
            }
        }
    }

    /**
     * 별도 디톡스 세션이 실제로 끝나거나 취소됐을 때만 호출해야 합니다.
     * 화면이 단순히 사라질 때 호출하면 실행 중인 세션의 잠금이 풀립니다.
     */
    fun finishLegacy() = synchronized(LOCK) {
        usageTimerActive = false
    }

    companion object {
        internal val LOCK = Any()
        private var usageTimerActive = false
    }
}
