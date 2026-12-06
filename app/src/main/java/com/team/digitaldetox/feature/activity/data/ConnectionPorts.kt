package com.team.digitaldetox.feature.activity.data

import com.team.digitaldetox.feature.activity.domain.SleepWindow
import com.team.digitaldetox.feature.activity.model.MissionCompletion

/*
 * 다른 파트와 연결할 '자리'입니다.
 * 회의 결정에 따라 B 는 연결하지 않고 기본값만 넣어 둡니다.
 * 병합 담당이 ActivityDependencies.kt 에서 아래 기본값을 실제 구현으로 바꿔 넣으면 연결됩니다.
 */

/** 취침 시간 (연결 대상: 온보딩에서 입력한 취침·기상 시간 — A 의 SleepScheduleRepository) */
fun interface SleepScheduleSource {
    fun current(): SleepWindow
}

/** B 기본값: 23:00 ~ 07:00 */
object DefaultSleepSchedule : SleepScheduleSource {
    override fun current(): SleepWindow = SleepWindow.DEFAULT
}

/** 타이머 중 허용 앱 (연결 대상: 온보딩 '계속 사용할 앱' 선택값 — 키: calendar, memo, file, message, phone, music) */
fun interface AllowedAppsSource {
    fun allowedKeys(): Set<String>
}

/** B 기본값: 온보딩 화면의 기본 선택(캘린더·메모·파일) */
object DefaultAllowedApps : AllowedAppsSource {
    override fun allowedKeys(): Set<String> = AllowedApps.DEFAULT_KEYS
}

/**
 * 미션이 끝날 때마다 불리는 자리 (연결 대상: C 마을 경험치·재화, 업적, 기록).
 * completion.completionId 로 같은 기록을 두 번 처리하지 않게 해 주세요.
 */
fun interface MissionResultListener {
    fun onMissionCompleted(completion: MissionCompletion)
}

/** B 기본값: 아무 데도 보내지 않음 */
object NoOpMissionResultListener : MissionResultListener {
    override fun onMissionCompleted(completion: MissionCompletion) = Unit
}