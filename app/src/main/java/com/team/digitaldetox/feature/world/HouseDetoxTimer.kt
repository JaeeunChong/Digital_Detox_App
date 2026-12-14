package com.team.digitaldetox.feature.world

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.focus.FocusSessionGate
import com.team.digitaldetox.feature.activity.data.AllowedApps
import com.team.digitaldetox.feature.activity.data.UsageStatsAppUsageSource
import com.team.digitaldetox.feature.usage.DetoxRewardStore
import com.team.digitaldetox.feature.usage.SleepScheduleRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TimerInk = Color(0xFF502810)
private val TimerPaper = Color(0xFFFFEBD0)
private val TimerGreen = Color(0xFF62852E)
private val TimerGreenButton = Color(0xFFD2EB84)
private val TimerRedButton = Color(0xFFFF8C89)
private const val DefaultDurationMillis = 0L
private const val MaxRewardLeaves = 200
private const val DailyRewardLimit = 600
private const val MinimumDurationMillis = 30 * 60 * 1000L
private const val DurationStepMillis = 1 * 60 * 1000L
private const val MinimumFocusedMillis = 10 * 60 * 1000L
private const val MaximumDurationMillis = 24 * 60 * 60 * 1000L

/** 30분 이상, 최대 24시간, 1분 단위로 타이머를 설정할 수 있습니다. */
internal fun isValidHouseTimerDuration(durationMillis: Long): Boolean =
    durationMillis in MinimumDurationMillis..MaximumDurationMillis &&
            durationMillis % DurationStepMillis == 0L

/** 완료한 시각의 기기 현지 날짜를 기준으로 하루 보상 한도를 집계합니다. */
private fun timerRewardDay(atMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.KOREA).format(Date(atMillis))

/** 기존 앱에서 정산 전인 보상도 보존하고, 날짜별로 중복 없이 지급하기 위한 정보. */
private data class PendingHouseReward(val id: Long, val leaves: Int, val day: String)
/** Persisted with session completion before the secondary reward-time store is updated. */
private data class PendingEligibleCredit(val id: Long, val focused: Long, val endedAt: Long)

internal fun cappedHouseTimerReward(requested: Int, alreadyPaidToday: Int): Int =
    minOf(requested.coerceAtLeast(0), (DailyRewardLimit - alreadyPaidToday).coerceAtLeast(0))

/**
 * 마을 집의 디톡스 타이머. 팝업을 닫거나 앱이 잠시 종료되어도 종료 시각을 저장하므로
 * 실제 시간 기준으로 카운트다운을 복구한다.
 */
/**
 * 설정은 30분 이상/1분 단위이며 실제 집중을 최소 10분 유지해야 보상을 받습니다.
 * 자격을 충족하면 설정 시간에 대한 성공률에 따라 0~200개를 계산합니다.
 * 일시정지 시간은 실제 집중 시간으로 인정하지 않습니다.
 */
internal fun houseTimerRewardLeaves(durationMillis: Long, focusedMillis: Long): Int {
    if (!isValidHouseTimerDuration(durationMillis)) return 0
    val focused = focusedMillis.coerceIn(0L, durationMillis)
    if (focused < MinimumFocusedMillis) return 0
    // 반올림. 50% = 100, 100% = 200이며 설정 시간의 길이는 무관합니다.
    return ((focused * MaxRewardLeaves + durationMillis / 2L) / durationMillis)
        .toInt().coerceIn(0, MaxRewardLeaves)
}

/**
 * 마을의 집에서 사용하는 디톡스 타이머.
 * 카운트다운 및 일시정지 종료 시각을 저장하고, 종료 시 정산 보상을 1회 대기시킵니다.
 * 마을 재화에 실제 지급하는 동작은 claimRewardToVillage()에서 수행합니다.
 */
class HouseDetoxTimerState(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        "offon_village_house_timer", Context.MODE_PRIVATE
    )
    private val villagePreferences = appContext.getSharedPreferences(
        "offon_village", Context.MODE_PRIVATE
    )
    private val focusGate = FocusSessionGate(appContext)
    private val rewardStore = DetoxRewardStore(appContext)
    private val scheduleRepository = SleepScheduleRepository(appContext)
    private val usageSource = UsageStatsAppUsageSource(appContext)

    /** Usage Access is essential: without it OFFON cannot detect unapproved apps. */
    val canMonitorApps: Boolean get() = usageSource.canCheck
    private val allowedAppsPreferences = appContext.getSharedPreferences(
        "offon_allowed_apps", Context.MODE_PRIVATE
    )
    // Latest time checked against UsageStats. Persisted across process death.
    private var checkedAppsUntilMillis = preferences.getLong("checked_apps_until_v1", 0L)
    var completionSerial by mutableIntStateOf(0)
        private set
    var lastFinishWasSuccess by mutableStateOf(false)
        private set
    var lastFinishWasBlocked by mutableStateOf(false)
        private set
    // The payout from the latest ended session, before any older pending reward is settled.
    var lastSessionCalculatedLeaves by mutableIntStateOf(0)
        private set
    private var lastFinishedRewardId: Long = 0L
    var lastClaimedRewardWasLatest by mutableStateOf(false)
        private set

    companion object {
        @Volatile private var sharedInstance: HouseDetoxTimerState? = null

        /** One timer object shared by the village UI and the local debug dashboard. */
        fun shared(context: Context): HouseDetoxTimerState =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: HouseDetoxTimerState(context.applicationContext).also {
                    sharedInstance = it
                }
            }

        const val MaxPauseMillis = 10 * 60 * 1000L
        private const val VillageLastClaimedKey = "house_timer_last_reward_id"
    }

    var selectedMillis by mutableLongStateOf(
        preferences.getLong("selected", DefaultDurationMillis)
            .coerceIn(0L, MaximumDurationMillis)
    )
        private set

    var remainingMillis by mutableLongStateOf(
        preferences.getLong("remaining", selectedMillis)
            .coerceIn(0L, MaximumDurationMillis)
    )
        private set

    private var finishAtMillis = preferences.getLong("finish_at", 0L)
    private var bedtimeAtMillis = preferences.getLong("bedtime_at", Long.MAX_VALUE)
    // A one-session exception: never change the user's saved sleep schedule or mission lock.
    private var sleepExceptionForThisSession = preferences.getBoolean("sleep_exception_session_v1", false)
    private var pauseStartedAtMillis = preferences.getLong("pause_started_at", 0L)
    private var accumulatedPauseMillis = preferences.getLong("pause_accumulated", 0L)
        .coerceIn(0L, MaxPauseMillis)

    // elapsedRealtime does not follow manual clock changes. Persist anchors across process death.
    private var runningAnchorElapsed = preferences.getLong("running_anchor_elapsed_v1", -1L)
    private var runningAnchorWall = preferences.getLong("running_anchor_wall_v1", 0L)
    private var runningAnchorRemaining = preferences.getLong("running_anchor_remaining_v1", 0L)
    private var pauseAnchorElapsed = preferences.getLong("pause_anchor_elapsed_v1", -1L)
    private var pauseAnchorWall = preferences.getLong("pause_anchor_wall_v1", 0L)
    private var sessionBootCount = preferences.getInt("session_boot_count_v1", -1)

    private fun bootCount(): Int = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun bootChanged(nowElapsed: Long): Boolean =
        (sessionBootCount >= 0 && bootCount() >= 0 && sessionBootCount != bootCount()) ||
                (isRunning && runningAnchorElapsed >= 0 && nowElapsed < runningAnchorElapsed) ||
                (isPaused && pauseAnchorElapsed >= 0 && nowElapsed < pauseAnchorElapsed)

    private fun clearTimeAnchors() {
        runningAnchorElapsed = -1L
        runningAnchorWall = 0L
        runningAnchorRemaining = 0L
        pauseAnchorElapsed = -1L
        pauseAnchorWall = 0L
        sessionBootCount = -1
    }

    var isRunning by mutableStateOf(preferences.getBoolean("running", false))
        private set
    var isPaused by mutableStateOf(preferences.getBoolean("paused", false))
        private set
    var sessionActive by mutableStateOf(
        preferences.getBoolean("active", isRunning || isPaused)
    )
        private set

    // A house timer is global, but its status badge belongs only to its starting land.
    // Old active sessions have no origin key, so use the home land as a safe display default.
    var originLandIndex by mutableIntStateOf(preferences.getInt("origin_land_index_v1", 0).coerceAtLeast(0))
        private set
    private var requestedLandIndex = 0

    /** Called when a house is tapped. Does not change the origin of an active session. */
    fun prepareForLand(index: Int) {
        if (!sessionActive) requestedLandIndex = index.coerceAtLeast(0)
    }

    var pauseRemainingMillis by mutableLongStateOf(MaxPauseMillis)
        private set
    var info by mutableStateOf("")
        private set

    // A one-time interruption notice survives process death and is acknowledged explicitly.
    // Keep it separate from timer 'info', which may be overwritten when a reward is claimed.
    var pendingBlockedNotice by mutableStateOf(
        preferences.getString("pending_blocked_notice_v1", null)
    )
        private set

    fun acknowledgeBlockedNotice() {
        if (pendingBlockedNotice == null) return
        // Clear the durable marker before hiding the popup, so it does not reappear on restart.
        if (preferences.edit().remove("pending_blocked_notice_v1").commit()) {
            pendingBlockedNotice = null
        }
    }

    var lastRewardLeaves by mutableIntStateOf(preferences.getInt("last_reward_leaves", 0))
        private set
    var lastSuccessPercent by mutableIntStateOf(preferences.getInt("last_success_percent", 0))
        private set

    // 구버전 미수령 보상이 있으면 한 번만 새 형식으로 가져옵니다.
    private var rewardSerial = preferences.getLong("reward_serial", 0L)
    private val pendingRewards: MutableList<PendingHouseReward> = run {
        val encoded = preferences.getString("pending_reward_queue_v2", null)
        if (encoded != null) {
            encoded.split(';').mapNotNull { token ->
                val fields = token.split('|')
                if (fields.size != 3) return@mapNotNull null
                val id = fields[0].toLongOrNull() ?: return@mapNotNull null
                val leaves = fields[1].toIntOrNull() ?: return@mapNotNull null
                val day = fields[2]
                if (id <= 0L || leaves <= 0 || !day.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                    null
                } else PendingHouseReward(id, leaves, day)
            }.toMutableList()
        } else {
            val oldId = preferences.getLong("pending_reward_id", 0L)
            val oldLeaves = preferences.getInt("pending_reward_leaves", 0)
            if (oldId > 0L && oldLeaves > 0) {
                mutableListOf(PendingHouseReward(oldId, oldLeaves, timerRewardDay(System.currentTimeMillis())))
            } else mutableListOf()
        }
    }

    private val pendingEligibleCredits: MutableList<PendingEligibleCredit> =
        preferences.getString("pending_eligible_credits_v1", "").orEmpty()
            .split(';').mapNotNull { entry ->
                val parts = entry.split('|')
                if (parts.size != 3) return@mapNotNull null
                val id = parts[0].toLongOrNull() ?: return@mapNotNull null
                val focused = parts[1].toLongOrNull() ?: return@mapNotNull null
                val endedAt = parts[2].toLongOrNull() ?: return@mapNotNull null
                if (id > 0L && focused > 0L && endedAt > 0L)
                    PendingEligibleCredit(id, focused, endedAt) else null
            }.toMutableList()

    init {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (sessionActive && bootChanged(nowElapsed)) {
            // After reboot the monotonic timeline is unavailable; never award unseen time.
            finishSession("기기 재시작으로 타이머가 종료됐어요. 확인된 집중 시간만 정산했어요.")
        } else if (sessionActive && isRunning && runningAnchorElapsed < 0L) {
            // Legacy running session: preserve last known remaining time, don't invent elapsed time.
            runningAnchorElapsed = nowElapsed
            runningAnchorWall = System.currentTimeMillis()
            runningAnchorRemaining = remainingMillis
            sessionBootCount = bootCount()
            persist(synchronous = true)
        } else if (sessionActive && isPaused && pauseAnchorElapsed < 0L) {
            // Legacy paused session: preserve the already accumulated pause duration.
            pauseAnchorElapsed = nowElapsed
            pauseAnchorWall = System.currentTimeMillis()
            pauseStartedAtMillis = pauseAnchorWall
            sessionBootCount = bootCount()
            persist(synchronous = true)
        }
        tick()
        flushEligibleCredits()
        // 이전 버전에서 저장했던 30분 미만/1분 미만 단위 설정은 비활성 상태라면 지웁니다.
        if (!sessionActive && selectedMillis != 0L && !isValidHouseTimerDuration(selectedMillis)) {
            selectedMillis = 0L
            remainingMillis = 0L
            info = "30분 이상, 1분 단위로 다시 설정해 주세요."
            persist()
        } else if (!sessionActive && selectedMillis == 0L && remainingMillis != 0L) {
            remainingMillis = 0L
            persist()
        }
    }

    private fun persist(synchronous: Boolean = false) {
        val editor = preferences.edit()
            .putLong("selected", selectedMillis)
            .putLong("remaining", remainingMillis)
            .putLong("finish_at", finishAtMillis)
            .putLong("bedtime_at", bedtimeAtMillis)
            .putBoolean("sleep_exception_session_v1", sleepExceptionForThisSession)
            .putLong("checked_apps_until_v1", checkedAppsUntilMillis)
            .apply {
                if (pendingBlockedNotice == null) remove("pending_blocked_notice_v1")
                else putString("pending_blocked_notice_v1", pendingBlockedNotice)
            }
            .putLong("pause_started_at", pauseStartedAtMillis)
            .putLong("pause_accumulated", accumulatedPauseMillis)
            .putLong("running_anchor_elapsed_v1", runningAnchorElapsed)
            .putLong("running_anchor_wall_v1", runningAnchorWall)
            .putLong("running_anchor_remaining_v1", runningAnchorRemaining)
            .putLong("pause_anchor_elapsed_v1", pauseAnchorElapsed)
            .putLong("pause_anchor_wall_v1", pauseAnchorWall)
            .putInt("session_boot_count_v1", sessionBootCount)
            .putBoolean("running", isRunning)
            .putBoolean("paused", isPaused)
            .putBoolean("active", sessionActive)
            .putInt("origin_land_index_v1", originLandIndex)
            .putLong("reward_serial", rewardSerial)
            .putString("pending_eligible_credits_v1", pendingEligibleCredits.joinToString(";") {
                "${it.id}|${it.focused}|${it.endedAt}"
            })
            .putString("pending_reward_queue_v2", pendingRewards.joinToString(";") {
                "${it.id}|${it.leaves}|${it.day}"
            })
            .remove("pending_reward_id")
            .remove("pending_reward_leaves")
            .putInt("last_reward_leaves", lastRewardLeaves)
            .putInt("last_success_percent", lastSuccessPercent)
        if (synchronous) editor.commit() else editor.apply()
    }

    /** 종료 후에는 0으로 돌아가고, 새로운 시간을 입력하면 그 시간만 표시합니다. */
    fun setDuration(durationMillis: Long) {
        tick()
        if (!isValidHouseTimerDuration(durationMillis)) {
            info = "30분 이상, 최대 24시간까지 1분 단위로 설정해 주세요."
            return
        }
        if (sessionActive) {
            info = "진행 중에는 시간을 변경할 수 없어요. 먼저 종료해 주세요."
            return
        }
        selectedMillis = durationMillis
        remainingMillis = durationMillis
        isRunning = false
        isPaused = false
        pauseRemainingMillis = MaxPauseMillis
        clearTimeAnchors()
        info = "시간을 설정했어요."
        persist()
    }

    /** Show a one-time choice before starting/resuming a house timer during sleep. */
    fun needsSleepException(): Boolean {
        if (isRunning || sleepExceptionForThisSession) return false
        if (!sessionActive && !isValidHouseTimerDuration(selectedMillis)) return false
        val now = System.currentTimeMillis()
        val schedule = scheduleRepository.getSchedule()
        if (schedule.bedHour == schedule.wakeHour && schedule.bedMinute == schedule.wakeMinute) return false
        if (schedule.isSleeping(now)) return true
        val duration = if (sessionActive) remainingMillis else selectedMillis
        // Long addition stays safe here: the maximum allowed duration is only 24 hours.
        return schedule.nextBedtimeAfter(now) <= now + duration
    }

    fun start(allowSleepException: Boolean = false) {
        synchronized(FocusSessionGate.LOCK) {
            tick()
            if (isRunning) return
            if (!usageSource.canCheck) {
                info = "앱 사용을 감지하려면 '사용 정보 접근' 권한이 필요해요. 안내를 눌러 설정해 주세요."
                return
            }
            if (focusGate.missionActive() || focusGate.legacyActive()) {
                info = "다른 집중 타이머가 진행 중이에요. 종료한 뒤 디톡스를 시작해 주세요."
                return
            }
            if (!sessionActive && !isValidHouseTimerDuration(selectedMillis)) {
                info = "먼저 30분 이상, 1분 단위로 \n 시간을 설정해 주세요."
                return
            }
            val now = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val schedule = scheduleRepository.getSchedule()
            if (needsSleepException() && !allowSleepException) {
                info = "취침시간과 겹쳐요. 이번 디톡스만 허용할지 선택해 주세요."
                return
            }
            // Consent is for this house session only; it does NOT unlock missions.
            if (allowSleepException && needsSleepException()) sleepExceptionForThisSession = true
            if (isPaused) {
                val added = (nowElapsed - pauseAnchorElapsed).coerceAtLeast(0L)
                accumulatedPauseMillis = (accumulatedPauseMillis + added).coerceAtMost(MaxPauseMillis)
                if (accumulatedPauseMillis >= MaxPauseMillis) {
                    finishSession("일시정지 누적 10분으로 종료됐어요.")
                    return
                }
            } else {
                // Capture the starting house once. Resuming a paused session never moves it.
                originLandIndex = requestedLandIndex
                remainingMillis = selectedMillis
                accumulatedPauseMillis = 0L
            }
            isPaused = false
            pauseStartedAtMillis = 0L
            pauseRemainingMillis = (MaxPauseMillis - accumulatedPauseMillis).coerceAtLeast(0L)
            isRunning = true
            sessionActive = true
            checkedAppsUntilMillis = now
            runningAnchorElapsed = nowElapsed
            runningAnchorWall = now
            runningAnchorRemaining = remainingMillis
            pauseAnchorElapsed = -1L
            pauseAnchorWall = 0L
            sessionBootCount = bootCount()
            finishAtMillis = now + remainingMillis
            bedtimeAtMillis = if (sleepExceptionForThisSession || (
                schedule.bedHour == schedule.wakeHour &&
                schedule.bedMinute == schedule.wakeMinute
            )) Long.MAX_VALUE else schedule.nextBedtimeAfter(now)
            info = "디지털 디톡스 진행 중"
            persist()
        }
    }

    fun pause() {
        tick() // 정지하기 직전까지 실제 경과 시간을 계산합니다.
        if (!isRunning) return
        isRunning = false
        isPaused = true
        pauseStartedAtMillis = System.currentTimeMillis()
        pauseAnchorWall = pauseStartedAtMillis
        pauseAnchorElapsed = SystemClock.elapsedRealtime()
        pauseRemainingMillis = (MaxPauseMillis - accumulatedPauseMillis).coerceAtLeast(0L)
        info = "일시정지 중 · 누적 10분이면 종료돼요."
        persist()
    }

    /** 수동 종료에도 현재까지의 실제 집중 비율을 지급합니다. */
    fun stop() {
        tick()
        if (!sessionActive) {
            // 타이머를 시작하지 않은 상태에서 종료해도 시간은 00:00:00으로 초기화합니다.
            selectedMillis = 0L
            remainingMillis = 0L
            info = "타이머를 초기화했어요."
            persist()
            return
        }
        finishSession("사용자가 타이머를 종료했어요.")
    }

    private fun finishSession(
        message: String,
        endedAtMillis: Long = System.currentTimeMillis(),
        rewardAllowed: Boolean = true
    ) {
        val wasActive = sessionActive
        val duration = selectedMillis
        val focused = if (wasActive) (duration - remainingMillis).coerceIn(0L, duration) else 0L
        // A forbidden-app interruption never awards time or currency.
        val payout = if (rewardAllowed && focused >= MinimumFocusedMillis) {
            houseTimerRewardLeaves(duration, focused)
        } else 0
        if (wasActive) {
            lastSessionCalculatedLeaves = payout
            lastFinishedRewardId = 0L
        }
        val percent = if (duration > 0L && wasActive) {
            ((focused * 100L + duration / 2L) / duration).toInt().coerceIn(0, 100)
        } else 0

        // 세션 상태와 미수령 보상을 함께 저장합니다.
        if (wasActive) {
            lastRewardLeaves = payout
            lastSuccessPercent = percent
            if (payout > 0) {
                rewardSerial += 1L
                lastFinishedRewardId = rewardSerial
                pendingRewards.add(
                    PendingHouseReward(rewardSerial, payout, timerRewardDay(endedAtMillis))
                )
                // Persist a retryable credit with the same stable session ID.
                pendingEligibleCredits.add(PendingEligibleCredit(rewardSerial, focused, endedAtMillis))
            }
        }

        isRunning = false
        isPaused = false
        sessionActive = false
        sleepExceptionForThisSession = false
        originLandIndex = 0
        requestedLandIndex = 0
        checkedAppsUntilMillis = 0L
        selectedMillis = 0L
        remainingMillis = 0L
        finishAtMillis = 0L
        bedtimeAtMillis = Long.MAX_VALUE
        pauseStartedAtMillis = 0L
        accumulatedPauseMillis = 0L
        pauseRemainingMillis = MaxPauseMillis
        clearTimeAnchors()
        // Interrupted sessions do not grant rewards. Keep the reason until the user
        // acknowledges it on returning to the village, even after process restart.
        if (wasActive && !rewardAllowed) pendingBlockedNotice = message
        info = if (!wasActive || !rewardAllowed) message else if (focused < MinimumFocusedMillis) {
            "$message 실제 집중 10분 미만 · 보상 0개"
        } else {
            "$message 성공률 $percent% · 일일 한도 적용 전 +$payout"
        }
        persist(synchronous = true)
        if (wasActive) {
            lastFinishWasSuccess = rewardAllowed && message.startsWith("디톡스를 완료")
            lastFinishWasBlocked = !rewardAllowed
            completionSerial += 1
        }
        flushEligibleCredits()
    }

    /** Incomplete secondary writes are retried after restart; the session marker prevents double credit. */
    private fun flushEligibleCredits() {
        while (pendingEligibleCredits.isNotEmpty()) {
            val credit = pendingEligibleCredits.first()
            val saved = rewardStore.recordEligibleTime(
                credit.focused,
                completedAtMillis = credit.endedAt,
                sessionId = "house_${credit.id}"
            )
            if (!saved) return
            pendingEligibleCredits.removeAt(0)
            persist(synchronous = true)
        }
    }

    /**
     * 종료 당시 현지 날짜에 해당하는 하루 600개 한도를 적용합니다.
     * 마을 상태·날짜별 지급액·마지막 지급 ID를 한 번의 commit()으로 기록하므로
     * 앱을 껐다 켜거나 매 프레임 확인해도 동일 보상이 중복 지급되지 않습니다.
     * 600개에 도달하면 실제 지급액 0으로 정산하고 타이머 자체는 계속 사용할 수 있습니다.
     */
    fun claimRewardToVillage(state: VillageState): Pair<VillageState, Int>? {
        val reward = pendingRewards.firstOrNull() ?: return null
        // Ignore the composable's potentially stale 'state'. Always read the latest
        // village balance under the same transaction lock as mission and shop writes.
        val result = VillageStore(appContext).grantHouseReward(
            id = reward.id,
            requested = reward.leaves.coerceIn(0, MaxRewardLeaves),
            day = reward.day,
            dailyLimit = DailyRewardLimit
        )
        // A null result can mean the reward was already claimed or the commit failed.
        // Never delete a pending reward on a failed commit.
        if (result == null) {
            if (villagePreferences.getLong(VillageLastClaimedKey, 0L) >= reward.id) {
                pendingRewards.removeAt(0)
                persist(synchronous = true)
            }
            return null
        }
        val (updated, actualGranted) = result
        lastClaimedRewardWasLatest = reward.id == lastFinishedRewardId && lastFinishedRewardId > 0L
        pendingRewards.removeAt(0)
        lastRewardLeaves = actualGranted
        info = if (actualGranted == 0) {
            "오늘의 디톡스 재화 보상 한도(600개)에 도달했어요."
        } else if (actualGranted < reward.leaves) {
            "일일 한도 적용: 나뭇잎 +${actualGranted}개"
        } else {
            "디톡스 보상: 나뭇잎 +${actualGranted}개"
        }
        persist(synchronous = true)
        return updated to actualGranted
    }

    /** Apply the same allowed-app policy as the mission timer on resume or foreground ticks. */
    private fun stopIfBlockedApp(force: Boolean): Boolean {
        if (!isRunning) return false
        if (!usageSource.canCheck) {
            finishSession("사용 정보 접근 권한이 해제되어 디톡스가 종료됐어요. 보상 0개", rewardAllowed = false)
            return true
        }
        val now = System.currentTimeMillis()
        val since = checkedAppsUntilMillis
        if (since <= 0L) {
            checkedAppsUntilMillis = now
            persist()
            return false
        }
        if (now <= since || (!force && now - since < 3_000L)) return false
        val selected = allowedAppsPreferences.getString("selected_keys", null)
        val keys = selected?.split(",")?.map { it.trim() }
            ?.filter { it in AllowedApps.labels.keys }?.toSet()
            ?: AllowedApps.DEFAULT_KEYS
        val forbidden = runCatching {
            usageSource.foregroundPackagesBetween(since, now)
                .firstOrNull { !AllowedApps.isAllowed(it, keys, appContext.packageName) }
        }.getOrNull()
        if (forbidden != null) {
            finishSession("허용되지 않은 앱을 사용해 디톡스가 종료됐어요. 보상 0개", rewardAllowed = false)
            return true
        }
        checkedAppsUntilMillis = (now - 2_000L).coerceAtLeast(since)
        persist()
        return false
    }

    /** Debug-build-only virtual time advance. Never changes the phone clock. */
    fun debugAdvanceMinutes(minutes: Int): Boolean {
        if ((appContext.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) == 0) return false
        if (minutes !in 1..1440) return false
        tick(forceAppCheck = true)
        if (!sessionActive) return false
        val delta = minutes.toLong() * 60_000L
        if (isPaused) {
            accumulatedPauseMillis = (accumulatedPauseMillis + delta).coerceAtMost(MaxPauseMillis)
            pauseAnchorElapsed = SystemClock.elapsedRealtime()
            pauseAnchorWall = System.currentTimeMillis()
            pauseStartedAtMillis = pauseAnchorWall
            pauseRemainingMillis = (MaxPauseMillis - accumulatedPauseMillis).coerceAtLeast(0L)
            if (pauseRemainingMillis == 0L) {
                finishSession("일시정지 누적 10분으로 종료됐어요.")
            } else persist(synchronous = true)
            return true
        }
        if (!isRunning) return false
        val advanced = minOf(delta, remainingMillis)
        remainingMillis -= advanced
        runningAnchorElapsed = SystemClock.elapsedRealtime()
        runningAnchorWall = System.currentTimeMillis()
        runningAnchorRemaining = remainingMillis
        finishAtMillis = runningAnchorWall + remainingMillis
        if (remainingMillis == 0L) {
            finishSession("디톡스를 완료했어요!", endedAtMillis = runningAnchorWall)
        } else persist(synchronous = true)
        return true
    }

    fun tick(forceAppCheck: Boolean = false) {
        if (!sessionActive) return
        if (stopIfBlockedApp(forceAppCheck)) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (bootChanged(nowElapsed)) {
            // A restarted phone has a new elapsedRealtime origin. No unverified time is credited.
            finishSession("기기 재시작으로 타이머가 종료됐어요. 확인된 집중 시간만 정산했어요.")
            return
        }
        if (isPaused) {
            if (pauseAnchorElapsed < 0L) {
                pauseAnchorElapsed = nowElapsed
                pauseAnchorWall = System.currentTimeMillis()
                persist(synchronous = true)
            }
            val usedPause = accumulatedPauseMillis +
                    (nowElapsed - pauseAnchorElapsed).coerceAtLeast(0L)
            pauseRemainingMillis = (MaxPauseMillis - usedPause).coerceAtLeast(0L)
            if (usedPause >= MaxPauseMillis) {
                finishSession(
                    "일시정지 누적 10분으로 종료됐어요.",
                    endedAtMillis = pauseAnchorWall +
                            (MaxPauseMillis - accumulatedPauseMillis).coerceAtLeast(0L)
                )
            }
            return
        }
        if (!isRunning) {
            finishSession("진행 상태를 복구할 수 없어 종료됐어요.")
            return
        }
        if (runningAnchorElapsed < 0L) {
            runningAnchorElapsed = nowElapsed
            runningAnchorWall = System.currentTimeMillis()
            runningAnchorRemaining = remainingMillis
            sessionBootCount = bootCount()
            persist(synchronous = true)
        }
        val elapsed = (nowElapsed - runningAnchorElapsed).coerceAtLeast(0L)
        // This time estimate is based on a monotonic clock, not the editable device clock.
        val estimatedWall = runningAnchorWall + elapsed
        val boundedWall = minOf(estimatedWall, bedtimeAtMillis)
        val creditedElapsed = (boundedWall - runningAnchorWall).coerceAtLeast(0L)
        remainingMillis = (runningAnchorRemaining - creditedElapsed).coerceAtLeast(0L)
        if (remainingMillis == 0L) {
            finishSession(
                "디톡스를 완료했어요!",
                endedAtMillis = runningAnchorWall + runningAnchorRemaining
            )
            return
        }
        if (estimatedWall >= bedtimeAtMillis) {
            isRunning = false
            isPaused = true
            pauseStartedAtMillis = bedtimeAtMillis
            pauseAnchorWall = bedtimeAtMillis
            pauseAnchorElapsed = runningAnchorElapsed +
                    (bedtimeAtMillis - runningAnchorWall).coerceAtLeast(0L)
            pauseRemainingMillis = (MaxPauseMillis - accumulatedPauseMillis -
                    (nowElapsed - pauseAnchorElapsed).coerceAtLeast(0L)).coerceAtLeast(0L)
            info = "취침 시간 자동 일시정지 · 10분 뒤 종료"
            persist(synchronous = true)
            if (pauseRemainingMillis == 0L) {
                finishSession(
                    "취침 중 일시정지 누적 10분으로 종료됐어요.",
                    endedAtMillis = bedtimeAtMillis +
                            (MaxPauseMillis - accumulatedPauseMillis).coerceAtLeast(0L)
                )
            }
        }
    }

    fun hasStartedOrPaused(): Boolean = sessionActive

    fun displayTime(): String {
        val totalSeconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d:%02d".format(hours, minutes, seconds)
    }

    fun displayPauseRemaining(): String {
        val totalSeconds = (pauseRemainingMillis + 999L) / 1000L
        return "%02d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
    }
}

@Composable
private fun TimerSprite(
    @DrawableRes id: Int,
    modifier: Modifier,
    description: String? = null
) {
    val bitmap = ImageBitmap.imageResource(id)
    Image(
        painter = BitmapPainter(bitmap, filterQuality = FilterQuality.None),
        contentDescription = description,
        modifier = modifier,
        contentScale = ContentScale.FillBounds
    )
}

/** 사용자 제공 픽셀아트 PNG로 조합한 디톡스 팝업. */
@Composable
fun HouseDetoxTimerPopup(state: HouseDetoxTimerState, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showTimeEditor by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var previouslyActive by remember { mutableStateOf(state.sessionActive) }
    var showSleepExceptionConfirm by remember { mutableStateOf(false) }

    // 정상 종료, 수동 종료, 일시정지 10분 만료 시 팝업도 함께 닫습니다.
    LaunchedEffect(state.sessionActive) {
        if (previouslyActive && !state.sessionActive) onClose()
        if (state.sessionActive) previouslyActive = true
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        val panelWidth = minOf(maxWidth - 36.dp, 348.dp)
        val panelHeight = panelWidth * (507f / 760f)

        Box(
            Modifier.width(panelWidth).height(panelHeight)
                .offset(y = (-18).dp)
        ) {
            TimerSprite(R.drawable.house_timer_window, Modifier.fillMaxSize())

            // 제목은 배경창의 상단 테두리 위에 포개어 상점과 같은 구성을 만듭니다.
            TimerSprite(
                R.drawable.house_timer_title,
                Modifier.align(Alignment.TopCenter)
                    .offset(y = (-28).dp)
                    .size(width = 152.dp, height = 52.dp),
                "타이머"
            )
            TimerSprite(
                R.drawable.house_timer_sprout,
                Modifier.align(Alignment.TopEnd)
                    .offset(x = (-20).dp, y = (-11).dp)
                    .size(width = 30.dp, height = 23.dp)
            )

            Box(
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(top = 20.dp, end = 16.dp)
                    .size(26.dp)
                    .background(TimerPaper, RoundedCornerShape(7.dp))
                    .border(2.dp, TimerInk, RoundedCornerShape(7.dp))
                    // Once a session starts, it must stay on screen until End or completion.
                    .alpha(if (state.isRunning) 0.42f else 1f)
                    .clickable(enabled = !state.isRunning, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Text("×", color = TimerInk, fontSize = 19.sp, fontWeight = FontWeight.Black)
            }

            // 시계 스티커와 시간 바의 중심을 같은 높이로 맞춥니다.
            // 안내 문구는 Row 밖에 배치해 정렬 기준에 영향을 주지 않게 합니다.
            Column(
                modifier = Modifier.align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .offset(y = (-17).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TimerSprite(
                        R.drawable.house_timer_clock,
                        Modifier.size(width = 68.dp, height = 82.dp)
                            .offset(y = (-6).dp),
                        "알람시계"
                    )
                    Box(
                        modifier = Modifier.weight(1f)
                            .height(55.dp)
                            .clickable(enabled = !state.sessionActive, onClick = { showTimeEditor = true }),
                        contentAlignment = Alignment.Center
                    ) {
                        TimerSprite(R.drawable.house_timer_time_pill, Modifier.fillMaxSize())
                        Text(
                            text = state.displayTime(),
                            color = TimerInk,
                            fontSize = if (state.displayTime().length > 5) 24.sp else 30.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Text(
                    text = when {
                        state.isPaused -> "일시정지 제한 남은 시간 ${state.displayPauseRemaining()}"
                        !state.canMonitorApps -> "사용 정보 접근 권한 필요 · 여기를 눌러 설정"
                        state.isRunning -> "디톡스 진행 중"
                        state.info.isNotBlank() -> state.info
                        else -> "시간을 눌러 직접 설정하세요"
                    },
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = 72.dp, top = 0.dp)
                        .offset(y = (-3).dp)
                        .clickable(enabled = !state.canMonitorApps) {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                )
                            }
                        },
                    color = if (!state.canMonitorApps) Color(0xFF9F483C) else TimerInk,
                    // 시간 미설정 안내만 기존 13sp에서 15sp로 확대합니다.
                    fontSize = if (state.info.startsWith("먼저 30분 이상")) 15.sp else 13.sp,
                    lineHeight = if (state.info.startsWith("먼저 30분 이상")) 17.sp else 13.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }

            // 시작 · 일시정지 · 종료. 이미지에 글자가 포함되어 있으므로 별도 Text는 쓰지 않습니다.
            Row(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, bottom = 29.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimerSprite(
                    R.drawable.house_timer_btn_start,
                    Modifier.weight(1f).height(34.dp)
                        .clickable(enabled = !state.isRunning) {
                            if (state.needsSleepException()) showSleepExceptionConfirm = true
                            else state.start()
                        },
                    "시작 또는 이어하기"
                )
                TimerSprite(
                    R.drawable.house_timer_btn_pause,
                    Modifier.weight(1f).height(34.dp)
                        .clickable(enabled = state.isRunning) { state.pause() },
                    "일시정지"
                )
                TimerSprite(
                    R.drawable.house_timer_btn_end,
                    Modifier.weight(1f).height(34.dp)
                        .clickable { showStopConfirm = true },
                    "종료"
                )
            }
        }
    }

    if (showTimeEditor) {
        HouseTimerTimeEditor(
            initialDurationMillis = state.selectedMillis,
            currentlyRunning = state.sessionActive,
            onDismiss = { showTimeEditor = false },
            onApply = { millis ->
                state.setDuration(millis)
                showTimeEditor = false
            }
        )
    }
    if (showSleepExceptionConfirm) {
        HouseTimerPixelDialog(
            title = "취침시간 예외",
            onDismiss = { showSleepExceptionConfirm = false }
        ) {
            // Equal flexible space above and below the explanation keeps the content
            // centered in the existing pixel panel without changing other dialogs.
            Spacer(Modifier.weight(1f))
            Text(
                "취침시간과 겹칩니다.\n이번 디톡스에 한해 잠금을 허용할까요?",
                color = TimerInk, fontSize = 15.sp, lineHeight = 20.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimerPixelButton("취소", TimerPaper, Modifier.weight(1f)) {
                    showSleepExceptionConfirm = false
                }
                TimerPixelButton("이번만 허용", TimerGreenButton, Modifier.weight(1f)) {
                    showSleepExceptionConfirm = false
                    state.start(allowSleepException = true)
                }
            }
        }
    }
    if (showStopConfirm) {
        HouseTimerStopConfirm(
            onDismiss = { showStopConfirm = false },
            onStop = {
                state.stop()
                showStopConfirm = false
            }
        )
    }
}

/** 시·분·초를 직접 입력하는 픽셀아트 시간 설정창. */
@Composable
private fun HouseTimerTimeEditor(
    initialDurationMillis: Long,
    currentlyRunning: Boolean,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit
) {
    // 신규 입력창은 권장 최소 30분으로 시작하며, 초 단위는 00으로 고정합니다.
    val totalMinutes = if (initialDurationMillis == 0L) 30L
    else initialDurationMillis / 60_000L
    var hours by remember { mutableStateOf((totalMinutes / 60L).toString()) }
    var minutes by remember { mutableStateOf((totalMinutes % 60L).toString()) }

    val h = hours.toIntOrNull() ?: -1
    val m = minutes.toIntOrNull() ?: -1
    val enteredMinutes = h * 60L + m
    val valid = h in 0..24 && m in 0..59 &&
            isValidHouseTimerDuration(enteredMinutes * 60_000L)

    HouseTimerPixelDialog(title = "시간 설정", onDismiss = onDismiss) {
        Text(
            "집중할 시간을 직접 입력하세요.",
            color = TimerInk, fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimerNumberField("시", hours, { hours = it }, Modifier.weight(1f))
            TimerNumberField("분", minutes, { minutes = it }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (currentlyRunning) "진행 중에는 시간을 변경할 수 없어요. 먼저 종료해 주세요."
            else "30분~24시간 · 1분 단위 (초 00)",
            color = if (currentlyRunning) Color(0xFFB65B36) else TimerGreen,
            fontSize = 12.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TimerPixelButton(
                label = "취소",
                fill = TimerPaper,
                modifier = Modifier.weight(1f),
                onClick = onDismiss
            )
            TimerPixelButton(
                label = "설정",
                fill = TimerGreenButton,
                modifier = Modifier.weight(1f),
                enabled = valid && !currentlyRunning,
                onClick = { onApply(enteredMinutes * 60_000L) }
            )
        }
    }
}

@Composable
private fun TimerNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = TimerInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier.fillMaxWidth().height(42.dp)
                .background(Color(0xFFFFF4DE), RoundedCornerShape(7.dp))
                .border(2.dp, TimerInk, RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) onValueChange(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = TextStyle(
                    color = TimerInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                ),
                decorationBox = { innerTextField ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) Text("00", fontSize = 17.sp, color = TimerInk.copy(alpha = 0.3f))
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun HouseTimerStopConfirm(onDismiss: () -> Unit, onStop: () -> Unit) {
    HouseTimerPixelDialog(title = "종료 확인", onDismiss = onDismiss) {
        Spacer(Modifier.height(4.dp))
        Text(
            "진행 중인 디톡스를 종료할까요?",
            color = TimerInk,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "10분 이상 집중했다면 성공률에 따라 \n 최대 200개를 받아요. (하루 최대 600개)",
            color = TimerInk,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimerPixelButton("취소", TimerPaper, Modifier.weight(1f), onClick = onDismiss)
            TimerPixelButton("종료", TimerRedButton, Modifier.weight(1f), onClick = onStop)
        }
    }
}

/** 타이머 본창과 같은 PNG, 색상, 여백을 쓰는 입력·확인 팝업. */
@Composable
private fun HouseTimerPixelDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val panelWidth = minOf(maxWidth, 348.dp)
            val panelHeight = panelWidth * (507f / 760f)
            Box(Modifier.width(panelWidth).height(panelHeight)) {
                TimerSprite(R.drawable.house_timer_window, Modifier.fillMaxSize())
                Box(
                    modifier = Modifier.align(Alignment.TopCenter)
                        .offset(y = (-18).dp)
                        .size(width = 168.dp, height = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TimerSprite(R.drawable.house_timer_time_pill, Modifier.fillMaxSize())
                    Text(title, color = TimerInk, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
                Column(
                    modifier = Modifier.fillMaxSize()
                        .padding(start = 23.dp, end = 23.dp, top = 42.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )
            }
        }
    }
}

@Composable
private fun TimerPixelButton(
    label: String,
    fill: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier.height(34.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .background(fill, RoundedCornerShape(7.dp))
            .border(2.dp, TimerInk, RoundedCornerShape(7.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TimerInk, fontWeight = FontWeight.Black, fontSize = 13.sp)
    }
}
