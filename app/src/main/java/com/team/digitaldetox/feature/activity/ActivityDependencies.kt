
package com.team.digitaldetox.feature.activity

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.team.digitaldetox.feature.activity.data.AllowedApps
import com.team.digitaldetox.feature.activity.data.AllowedAppsSource
import com.team.digitaldetox.feature.activity.data.MissionRepository
import com.team.digitaldetox.feature.activity.data.MissionResultListener
import com.team.digitaldetox.feature.activity.data.SensorStepCounterSource
import com.team.digitaldetox.feature.activity.data.SharedPrefsMissionStore
import com.team.digitaldetox.feature.activity.data.SharedPrefsTimerStore
import com.team.digitaldetox.feature.activity.data.SleepScheduleSource
import com.team.digitaldetox.feature.activity.data.StoredMissionRepository
import com.team.digitaldetox.feature.activity.data.UsageStatsAppUsageSource
import com.team.digitaldetox.feature.activity.domain.MissionGenerator
import com.team.digitaldetox.feature.activity.domain.SleepWindow
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionType
import com.team.digitaldetox.feature.achievement.AchievementStore
import com.team.digitaldetox.feature.usage.SleepScheduleRepository
import com.team.digitaldetox.feature.world.VillageStore
import com.team.digitaldetox.feature.focus.FocusSessionGate
import java.time.LocalDate
import java.time.LocalTime

/** 미션 컨트롤러, 걸음 센서, 기록 저장소를 묶습니다. */
internal class ActivityModule(
    val controller: ActivityController,
    val stepSensor: SensorStepCounterSource,
    val repository: MissionRepository
)

/** 미션, 온보딩 설정, 마을 보상 시스템의 연결 지점입니다. */
internal object ActivityDependencies {
    @Volatile
    private var module: ActivityModule? = null

    fun get(context: Context): ActivityModule =
        module ?: synchronized(this) {
            module ?: create(context.applicationContext).also {
                module = it
            }
        }

    private fun create(appContext: Context): ActivityModule {
        val stepSensor = SensorStepCounterSource(appContext)
        val repository = StoredMissionRepository(
            SharedPrefsMissionStore(appContext)
        )

        val listener = VillageMissionResultListener(appContext, repository)
        reconcileMissionRewards(appContext, repository, listener)

        val controller = ActivityController(
            repository = repository,
            generator = MissionGenerator(),
            stepSource = stepSensor,
            clock = AndroidActivityClock,
            appUsage = UsageStatsAppUsageSource(appContext),
            ownPackage = appContext.packageName,
            timerStore = SharedPrefsTimerStore(appContext),

            sleepSchedule = SavedSleepScheduleSource(appContext),
            allowedApps = SavedAllowedAppsSource(appContext),

            // 1차에서 수정한 재화 지급 기능 유지
            resultListener = listener,
            focusSessionPolicy = FocusSessionGate(appContext)
        )

        return ActivityModule(controller, stepSensor, repository)
    }

    /**
     * 저장된 미션 완료 기록과 마을 보상 정산 상태를 재확인합니다.
     *
     * 최초 적용 시 이미 지급된 과거 보상을 다시 지급하지 않도록 기준 시각을 고정합니다.
     * 이후 완료한 미션은 지급에 실패했더라도 다음 앱 실행 때 다시 시도합니다.
     * VillageStore.grantMission()은 completionId 기준으로 중복 지급을 막습니다.
     *
     * 미션 기록과 마을 보상은 서로 다른 저장소이므로 완전한 원자적 거래는 아닙니다.
     */
    private fun reconcileMissionRewards(
        context: Context,
        repository: MissionRepository,
        listener: MissionResultListener
    ) {
        val prefs = context.getSharedPreferences(
            "offon_mission_reward_recovery",
            Context.MODE_PRIVATE
        )
        val key = "enabled_at_millis"
        var since = prefs.getLong(key, 0L)

        if (since <= 0L) {
            // 이전 버전 기록을 소급 지급하면 중복 보상이 발생할 수 있습니다.
            since = System.currentTimeMillis()
            if (!prefs.edit().putLong(key, since).commit()) {
                Log.e(TAG, "미션 보상 복구 시작 시각 저장 실패")
                return
            }
        }

        val pending = repository.completions()
            .asSequence()
            .filter { completion ->
                completion.outcome == MissionOutcome.SUCCESS &&
                        completion.completedAtMillis >= since &&
                        completion.completionId.isNotBlank()
            }
            .distinctBy { it.completionId }

        for (completion in pending) {
            try {
                // 이미 지급한 완료 ID는 VillageStore에서 처리하지 않습니다.
                listener.onMissionCompleted(completion)
            } catch (error: Exception) {
                // 복구에 실패해도 앱 진입은 허용하며 다음 실행에서 다시 시도합니다.
                Log.e(TAG, "미션 보상 복구 실패: ${completion.completionId}", error)
            }
        }
    }

    private const val TAG = "ActivityDependencies"
}

/** 온보딩 취침·기상 시간을 실제 미션 시스템에 반영합니다. */
private class SavedSleepScheduleSource(
    context: Context
) : SleepScheduleSource {

    private val repository =
        SleepScheduleRepository(context.applicationContext)

    override fun current(): SleepWindow {
        val schedule = repository.getSchedule()

        return SleepWindow(
            sleepHour = schedule.bedHour,
            sleepMinute = schedule.bedMinute,
            wakeHour = schedule.wakeHour,
            wakeMinute = schedule.wakeMinute
        )
    }
}

/** 온보딩에서 선택한 허용 앱을 미션 타이머에 반영합니다. */
private class SavedAllowedAppsSource(
    context: Context
) : AllowedAppsSource {

    private val preferences =
        context.applicationContext.getSharedPreferences(
            "offon_allowed_apps",
            Context.MODE_PRIVATE
        )

    override fun allowedKeys(): Set<String> {
        val stored = preferences.getString("selected_keys", null)
            ?: return AllowedApps.DEFAULT_KEYS

        return stored.split(",")
            .map { it.trim() }
            .filter { it in AllowedApps.labels.keys }
            .toSet()
    }
}

/** 미션 성공 보상을 마을 공통 저장소로 정산합니다. */
private class VillageMissionResultListener(
    context: Context,
    private val repository: MissionRepository
) : MissionResultListener {

    private val store = VillageStore(context.applicationContext)
    private val achievementStore = AchievementStore(context.applicationContext)

    override fun onMissionCompleted(
        completion: MissionCompletion
    ) {
        if (completion.outcome != MissionOutcome.SUCCESS) return

        store.grantMission(
            completionId = completion.completionId,
            leaves = completion.reward.coins,
            affinity = completion.reward.exp
        )
        if (completion.type != MissionType.STEPS) {
            val successes = repository.completions()
                .distinctBy { it.completionId }
                .count { it.outcome == MissionOutcome.SUCCESS && it.type != MissionType.STEPS }
            achievementStore.reportCompletedMissions(successes)
        }
    }
}

private object AndroidActivityClock : ActivityClock {
    override fun elapsedRealtimeMillis(): Long =
        SystemClock.elapsedRealtime()

    override fun currentTimeMillis(): Long =
        System.currentTimeMillis()

    override fun today(): LocalDate =
        LocalDate.now()

    override fun nowTime(): LocalTime =
        LocalTime.now()
}
