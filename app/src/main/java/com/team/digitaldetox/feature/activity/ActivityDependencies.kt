package com.team.digitaldetox.feature.activity

import android.content.Context
import android.os.SystemClock
import com.team.digitaldetox.feature.activity.data.DefaultAllowedApps
import com.team.digitaldetox.feature.activity.data.DefaultSleepSchedule
import com.team.digitaldetox.feature.activity.data.MissionRepository
import com.team.digitaldetox.feature.activity.data.NoOpMissionResultListener
import com.team.digitaldetox.feature.activity.data.SensorStepCounterSource
import com.team.digitaldetox.feature.activity.data.SharedPrefsMissionStore
import com.team.digitaldetox.feature.activity.data.SharedPrefsTimerStore
import com.team.digitaldetox.feature.activity.data.StoredMissionRepository
import com.team.digitaldetox.feature.activity.data.UsageStatsAppUsageSource
import com.team.digitaldetox.feature.activity.domain.MissionGenerator
import java.time.LocalDate
import java.time.LocalTime

/**
 * B 기능에 필요한 객체 묶음.
 * 병합 담당은 ActivityDependencies.get(context) 로 꺼내서 다른 화면에서 읽을 수 있습니다.
 * - repository.completions(): 미션 완료 기록 (기록·업적 화면용)
 * - stepSensor.todaySteps(): 오늘 걸음 수 (만보기·기록 화면용)
 */
internal class ActivityModule(
    val controller: ActivityController,
    val stepSensor: SensorStepCounterSource,
    val repository: MissionRepository
)

/**
 * B 기능의 객체 연결 지점.
 * 앱이 켜져 있는 동안 하나만 유지되므로, 홈에 다녀오거나 화면을 회전해도 진행 중인 타이머와 기록이 남습니다.
 * 진행 중인 타이머는 B 전용 저장소에도 저장되어, 앱이 종료돼도 다시 열면 이어집니다.
 * 내가 만든 미션과 미션 기록도 B 전용 저장소("offon_activity_missions")에 저장되어, 앱을 껐다 켜도 남습니다.
 *
 * ▼ 병합 담당: 다른 파트와 연결할 때는 아래 '연결 자리' 세 줄의 기본값만 바꾸면 됩니다.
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
        val repository = StoredMissionRepository(SharedPrefsMissionStore(appContext))
        val controller = ActivityController(
            repository = repository,
            generator = MissionGenerator(),
            stepSource = stepSensor,
            clock = AndroidActivityClock,
            appUsage = UsageStatsAppUsageSource(appContext),
            ownPackage = appContext.packageName,
            timerStore = SharedPrefsTimerStore(appContext),
            // ---- 연결 자리 (지금은 B 기본값) ----
            sleepSchedule = DefaultSleepSchedule,          // 온보딩 취침·기상 시간
            allowedApps = DefaultAllowedApps,              // 온보딩 '계속 사용할 앱' 선택
            resultListener = NoOpMissionResultListener     // 미션 결과 → 마을 경험치·재화, 업적, 기록
        )
        return ActivityModule(controller, stepSensor, repository)
    }
}

private object AndroidActivityClock : ActivityClock {
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun today(): LocalDate = LocalDate.now()
    override fun nowTime(): LocalTime = LocalTime.now()
}