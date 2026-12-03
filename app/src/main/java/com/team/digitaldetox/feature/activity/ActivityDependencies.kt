package com.team.digitaldetox.feature.activity

import android.content.Context
import android.os.SystemClock
import com.team.digitaldetox.feature.activity.data.InMemoryMissionRepository
import com.team.digitaldetox.feature.activity.data.SensorStepCounterSource
import com.team.digitaldetox.feature.activity.domain.MissionGenerator
import java.time.LocalDate
import java.time.LocalTime

/** B 기능에 필요한 객체 묶음 */
internal class ActivityModule(
    val controller: ActivityController,
    val stepSensor: SensorStepCounterSource
)

/**
 * B 기능의 객체 연결 지점 (B 안에서만 완결).
 * 앱이 켜져 있는 동안 하나만 유지되므로, 홈에 다녀오거나 화면을 회전해도 진행 중인 타이머와 기록이 남습니다.
 * (앱을 완전히 종료하면 미션 기록은 사라짐 — 영구 저장은 팀에서 정한 뒤)
 */
internal object ActivityDependencies {
    @Volatile
    private var module: ActivityModule? = null

    fun get(context: Context): ActivityModule =
        module ?: synchronized(this) {
            module ?: create(context.applicationContext).also { module = it }
        }

    private fun create(appContext: Context): ActivityModule {
        val stepSensor = SensorStepCounterSource(appContext)
        val controller = ActivityController(
            repository = InMemoryMissionRepository(),
            generator = MissionGenerator(),
            stepSource = stepSensor,
            clock = AndroidActivityClock
        )
        return ActivityModule(controller, stepSensor)
    }
}

private object AndroidActivityClock : ActivityClock {
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun today(): LocalDate = LocalDate.now()
    override fun nowTime(): LocalTime = LocalTime.now()
}