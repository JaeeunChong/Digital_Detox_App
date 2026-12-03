package com.team.digitaldetox.feature.activity

import com.team.digitaldetox.feature.activity.data.MissionRepository
import com.team.digitaldetox.feature.activity.data.StepCounterSource
import com.team.digitaldetox.feature.activity.data.StepSensorStatus
import com.team.digitaldetox.feature.activity.domain.FocusTimerJudge
import com.team.digitaldetox.feature.activity.domain.MissionGenerator
import com.team.digitaldetox.feature.activity.domain.RewardCalculator
import com.team.digitaldetox.feature.activity.domain.RewardPolicy
import com.team.digitaldetox.feature.activity.domain.SleepWindow
import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionReward
import com.team.digitaldetox.feature.activity.model.MissionType
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlin.random.Random

/** B 화면 안의 창. 공통 Navigation(AppNavGraph)을 건드리지 않기 위해 내부 상태로 전환합니다. */
sealed interface ActivityPage {
    /** 미션 창 */
    data object MissionList : ActivityPage

    /**
     * 타이머 창. 처음에는 멈춘 상태로 열리고 '시작'을 눌러야 시간이 흐릅니다.
     * @param accumulatedMillis 일시정지 전까지 쌓인 진행 시간
     * @param resumedAtElapsedMillis 마지막으로 시작(계속)한 시각. null 이면 멈춘 상태
     */
    data class Running(
        val mission: Mission,
        val accumulatedMillis: Long = 0L,
        val resumedAtElapsedMillis: Long? = null
    ) : ActivityPage {
        val isTicking: Boolean get() = resumedAtElapsedMillis != null
    }

    /** 결과 창 (미션 결과 또는 걸음 보상) */
    data class Result(val completion: MissionCompletion) : ActivityPage
}

data class ActivityUiState(
    val page: ActivityPage,
    val dailyMissions: List<Mission>,
    val randomMission: Mission?,
    val customMissions: List<Mission>,
    /** 오늘 성공한 미션 id (오늘의/랜덤 미션 '오늘 완료' 표시용) */
    val completedTodayIds: Set<String>,
    /** 오늘 끝낸 기록, 최신순 ('달성 미션' 탭) */
    val todayCompletions: List<MissionCompletion>,
    /** 오늘 받은 경험치·재화 합계 */
    val todayReward: MissionReward,
    val todaySuccessCount: Int,
    val todaySteps: Int,
    val stepGoal: Int,
    val stepStatus: StepSensorStatus,
    val stepRewardClaimed: Boolean,
    /** 걸음 목표를 채웠고 아직 보상을 안 받았으면 true → '보상 받기' 버튼 활성화 */
    val canClaimStepReward: Boolean,
    val sleepWindow: SleepWindow,
    val isSleepTimeNow: Boolean,
    /** 이번 취침 시간 동안 잠금을 풀었는지 */
    val sleepUnlocked: Boolean,
    /** 지금 미션을 시작할 수 있는지 (취침 잠금 반영) */
    val canStartTimer: Boolean,
    /** 수면 시간과 겹치는 미션을 시작하려 할 때, 확인 창을 띄울 미션 */
    val pendingSleepOverlap: Mission?,
    /** 한 번 보여줄 안내 문구 */
    val notice: String?
)

/** 테스트에서 시간을 바꿀 수 있도록 시계를 주입받습니다. */
interface ActivityClock {
    /** 타이머 경과 시간 측정용 (Android: SystemClock.elapsedRealtime) */
    fun elapsedRealtimeMillis(): Long
    fun currentTimeMillis(): Long
    fun today(): LocalDate
    fun nowTime(): LocalTime
}

/**
 * B(현실 활동·미션) 화면의 상태와 동작.
 * Android/Compose 에 의존하지 않는 순수 Kotlin 이라 JVM 단위 테스트가 가능합니다.
 * 모든 동작은 새 [ActivityUiState] 를 돌려주며, 화면은 그 값을 그대로 그립니다.
 */
class ActivityController(
    private val repository: MissionRepository,
    private val generator: MissionGenerator,
    private val stepSource: StepCounterSource,
    private val clock: ActivityClock,
    /** 취침 구간 (B 내부 기본값 23:00~07:00) */
    private val sleepWindow: SleepWindow = SleepWindow.DEFAULT,
    val policy: RewardPolicy = RewardPolicy.DEFAULT,
    random: Random = Random.Default
) {
    private val calculator = RewardCalculator(policy, random)

    private var page: ActivityPage = ActivityPage.MissionList
    private var randomMission: Mission? = null
    private var sleepUnlocked = false
    private var pendingSleepOverlap: Mission? = null

    val isRunning: Boolean get() = page is ActivityPage.Running

    fun state(notice: String? = null): ActivityUiState {
        val today = clock.today()
        val todays = repository.completionsOn(today)
        val sleepingNow = sleepWindow.contains(clock.nowTime())
        if (!sleepingNow) sleepUnlocked = false // 취침 시간이 끝나면 잠금 해제도 끝
        val steps = stepSource.todaySteps()
        val claimed = repository.stepRewardClaimedOn(today)
        return ActivityUiState(
            page = page,
            dailyMissions = generator.dailyMissions(today),
            randomMission = randomMission,
            customMissions = repository.customMissions(),
            completedTodayIds = todays
                .filter { it.outcome == MissionOutcome.SUCCESS }
                .map { it.missionId }
                .toSet(),
            todayCompletions = todays.sortedByDescending { it.completedAtMillis },
            todayReward = repository.rewardsOn(today),
            todaySuccessCount = todays.count {
                it.outcome == MissionOutcome.SUCCESS && it.type != MissionType.STEPS
            },
            todaySteps = steps,
            stepGoal = policy.stepGoal,
            stepStatus = stepSource.status,
            stepRewardClaimed = claimed,
            canClaimStepReward = steps >= policy.stepGoal && !claimed,
            sleepWindow = sleepWindow,
            isSleepTimeNow = sleepingNow,
            sleepUnlocked = sleepUnlocked,
            canStartTimer = !(policy.blockTimerDuringSleep && sleepingNow && !sleepUnlocked),
            pendingSleepOverlap = pendingSleepOverlap,
            notice = notice
        )
    }

    // ---------- 취침 시간 ----------

    /** '잠금 풀기': 이번 취침 시간 동안 미션 잠금을 풉니다. */
    fun unlockSleep(): ActivityUiState {
        if (!sleepWindow.contains(clock.nowTime())) return state()
        sleepUnlocked = true
        return state(notice = "이번 취침 시간 동안 미션 잠금을 풀었어요.")
    }

    // ---------- 미션 목록 ----------

    fun drawRandomMission(): ActivityUiState {
        val limit = if (sleepUnlocked) null else sleepWindow
        val mission = generator.randomMission(clock.nowTime(), limit)
        return if (mission == null) {
            state(notice = "취침 시간에는 랜덤 미션이 나오지 않아요. 필요하면 '잠금 풀기'를 눌러 주세요.")
        } else {
            randomMission = mission
            state()
        }
    }

    fun addCustomMission(title: String, category: ActivityCategory, targetMinutes: Int): ActivityUiState {
        if (title.isBlank()) return state(notice = "미션 이름을 입력해 주세요.")
        if (title.trim().length > MAX_TITLE_LENGTH) {
            return state(notice = "미션 이름은 ${MAX_TITLE_LENGTH}자 이하로 입력해 주세요.")
        }
        if (targetMinutes !in policy.customMinMinutes..policy.customMaxMinutes) {
            return state(notice = "목표 시간은 ${policy.customMinMinutes}~${policy.customMaxMinutes}분 사이로 정해 주세요.")
        }
        repository.addCustomMission(title, category, targetMinutes)
        return state()
    }

    fun removeCustomMission(id: String): ActivityUiState {
        repository.removeCustomMission(id)
        return state()
    }

    // ---------- 걸음 보상 ----------

    /** 걸음 목표를 채웠으면 경험치·재화를 받고 결과 창을 보여줍니다. 하루 한 번. */
    fun claimStepReward(): ActivityUiState {
        val today = clock.today()
        if (repository.stepRewardClaimedOn(today)) return state(notice = "오늘 걸음 보상은 이미 받았어요.")
        if (stepSource.todaySteps() < policy.stepGoal) {
            return state(notice = "${policy.stepGoal}걸음을 채우면 보상을 받을 수 있어요.")
        }
        val completion = MissionCompletion(
            completionId = UUID.randomUUID().toString(),
            missionId = "steps-$today",
            missionTitle = "걸음 ${"%,d".format(policy.stepGoal)}보 달성",
            category = ActivityCategory.WALK,
            type = MissionType.STEPS,
            outcome = MissionOutcome.SUCCESS,
            elapsedMinutes = 0,
            reward = calculator.rollSuccessReward(),
            completedAtMillis = clock.currentTimeMillis()
        )
        repository.addCompletion(completion)
        page = ActivityPage.Result(completion)
        return state()
    }

    /** 걸음 센서가 없는 기기(에뮬레이터)에서 보상 테스트용 */
    fun addTestSteps(steps: Int): ActivityUiState {
        stepSource.addTestSteps(steps)
        return state()
    }

    // ---------- 타이머 ----------

    /**
     * 타이머 창을 엽니다. 시간은 '시작'([resumeTimer])을 눌러야 흐릅니다.
     * 미션이 수면 시간과 겹치면 바로 열지 않고 확인 창([ActivityUiState.pendingSleepOverlap])을 띄웁니다.
     */
    fun startMission(mission: Mission, ignoreSleepOverlap: Boolean = false): ActivityUiState {
        if (isRunning) return state(notice = "이미 진행 중인 미션이 있어요.")
        val now = clock.nowTime()
        val sleepingNow = sleepWindow.contains(now)
        if (policy.blockTimerDuringSleep && sleepingNow && !sleepUnlocked) {
            return state(notice = "취침 시간에는 미션이 잠겨 있어요. '잠금 풀기'를 눌러 주세요.")
        }
        if (!ignoreSleepOverlap && !sleepUnlocked && sleepWindow.overlaps(now, mission.targetMinutes)) {
            pendingSleepOverlap = mission
            return state()
        }
        pendingSleepOverlap = null
        page = ActivityPage.Running(mission)
        return state()
    }

    /** 수면 시간 겹침 확인 창에서 '이번만 무시하고 시작' */
    fun confirmSleepOverlap(): ActivityUiState {
        val mission = pendingSleepOverlap ?: return state()
        pendingSleepOverlap = null
        return startMission(mission, ignoreSleepOverlap = true)
    }

    /** 수면 시간 겹침 확인 창에서 '취소' */
    fun cancelSleepOverlap(): ActivityUiState {
        pendingSleepOverlap = null
        return state()
    }

    /** 시작 / 계속 */
    fun resumeTimer(): ActivityUiState {
        val running = page as? ActivityPage.Running ?: return state()
        if (!running.isTicking) {
            page = running.copy(resumedAtElapsedMillis = clock.elapsedRealtimeMillis())
        }
        return state()
    }

    /** 일시정지: 지금까지 흐른 시간을 쌓아 두고 멈춥니다. 멈춘 동안은 진행 시간에 들어가지 않습니다. */
    fun pauseTimer(): ActivityUiState {
        val running = page as? ActivityPage.Running ?: return state()
        val resumedAt = running.resumedAtElapsedMillis ?: return state()
        page = running.copy(
            accumulatedMillis = running.accumulatedMillis +
                    (clock.elapsedRealtimeMillis() - resumedAt).coerceAtLeast(0L),
            resumedAtElapsedMillis = null
        )
        return state()
    }

    /** 초기화: 진행 시간을 0으로 되돌리고 멈춥니다. 기록은 남기지 않습니다. */
    fun resetTimer(): ActivityUiState {
        val running = page as? ActivityPage.Running ?: return state()
        page = running.copy(accumulatedMillis = 0L, resumedAtElapsedMillis = null)
        return state()
    }

    /** 진행 시간이 0이면 기록 없이 타이머를 닫습니다. 진행 시간이 있으면 화면이 '그만둘까요?' 창을 띄웁니다. */
    fun closeTimerIfNotStarted(): ActivityUiState {
        if (page is ActivityPage.Running && elapsedMillis() == 0L) page = ActivityPage.MissionList
        return state()
    }

    /** 진행 중인 타이머의 경과 시간(ms). 일시정지한 시간은 빠집니다. 타이머 창이 아니면 0 */
    fun elapsedMillis(): Long {
        val running = page as? ActivityPage.Running ?: return 0L
        val ticking = running.resumedAtElapsedMillis
            ?.let { (clock.elapsedRealtimeMillis() - it).coerceAtLeast(0L) } ?: 0L
        return running.accumulatedMillis + ticking
    }

    /** 목표 시간 도달 여부. 화면이 주기적으로 확인해 자동 종료합니다. */
    fun isTargetReached(): Boolean {
        val running = page as? ActivityPage.Running ?: return false
        return elapsedMillis() >= running.mission.targetMinutes * FocusTimerJudge.MILLIS_PER_MINUTE
    }

    /** 타이머 종료 (목표 도달 또는 그만두기). 성공이면 경험치·재화를 랜덤으로 정해 기록합니다. */
    fun finishMission(): ActivityUiState {
        val running = page as? ActivityPage.Running ?: return state()
        val mission = running.mission
        val elapsed = elapsedMillis()
        val outcome = FocusTimerJudge.judge(elapsed, mission.targetMinutes)
        val completion = MissionCompletion(
            completionId = UUID.randomUUID().toString(),
            missionId = mission.id,
            missionTitle = mission.title,
            category = mission.category,
            type = mission.type,
            outcome = outcome,
            elapsedMinutes = FocusTimerJudge.creditedMinutes(elapsed, mission.targetMinutes),
            reward = calculator.rewardFor(outcome),
            completedAtMillis = clock.currentTimeMillis()
        )
        repository.addCompletion(completion)
        if (outcome == MissionOutcome.SUCCESS && randomMission?.id == mission.id) {
            randomMission = null
        }
        page = ActivityPage.Result(completion)
        return state()
    }

    fun backToList(): ActivityUiState {
        if (page is ActivityPage.Result) page = ActivityPage.MissionList
        return state()
    }

    companion object {
        const val MAX_TITLE_LENGTH = 20
    }
}