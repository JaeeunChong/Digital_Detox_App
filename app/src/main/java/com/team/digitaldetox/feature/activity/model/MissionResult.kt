package com.team.digitaldetox.feature.activity.model

/** 미션 결과. 회의 결정: 성공했을 때만 경험치와 재화를 줍니다. */
enum class MissionOutcome(val label: String) {
    /** 목표 시간을 채움 → 경험치 + 재화 */
    SUCCESS("미션 성공"),

    /** 목표 시간 전에 그만둠 → 보상 없음 */
    GAVE_UP("중간 종료"),

    /** 타이머가 도는 동안 허용하지 않은 앱을 사용함 → 보상 없음 */
    USED_OTHER_APP("다른 앱 사용")
}

/** 미션 성공 보상 (회의 결정: 경험치 20~30, 재화 100 부근에서 랜덤) */
data class MissionReward(val exp: Int, val coins: Int) {
    companion object {
        val NONE = MissionReward(0, 0)
    }
}

/**
 * 미션 한 번의 결과 기록 (B 내부용).
 * 다른 파트(마을 레벨·재화 등)와의 연결은 팀장님이 병합할 때 하므로, B 에서는 연결하지 않습니다.
 */
data class MissionCompletion(
    /** 기록마다 다른 고유 번호. 같은 기록을 두 번 받아도 보상이 두 번 나가지 않게 하는 데 씁니다. */
    val completionId: String,
    val missionId: String,
    val missionTitle: String,
    val category: ActivityCategory,
    val type: MissionType,
    val outcome: MissionOutcome,
    /** 실제로 진행한 시간(분, 내림). 걸음 보상은 0 */
    val elapsedMinutes: Int,
    val reward: MissionReward,
    /** 끝난 시각 (System.currentTimeMillis 기준) */
    val completedAtMillis: Long,
    /** USED_OTHER_APP 일 때 사용한 앱 이름 (없으면 null) */
    val usedAppLabel: String? = null
)