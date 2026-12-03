package com.team.digitaldetox.feature.activity.model

/**
 * 미션 종류.
 * 화면에서는 탭(오늘의 미션 / 일반 미션 / 달성 미션)으로 나눠 보여주고, 시작하면 모두 타이머로 넘어갑니다.
 * STEPS 는 하루 걸음 수 목표(7,000보)를 채웠을 때 받는 보상 기록에만 씁니다.
 */
enum class MissionType(val label: String) {
    RANDOM("랜덤"),
    DAILY("오늘의"),
    CUSTOM("내가 정한"),
    STEPS("걸음")
}

/** 현실 활동 분류. 미션 줄의 아이콘과, 내가 정한 미션을 추가할 때 고르는 종류입니다. */
enum class ActivityCategory(val label: String) {
    READING("독서"),
    WALK("산책"),
    EXERCISE("운동"),
    STUDY("공부"),
    HOBBY("취미"),
    REST("휴식"),
    ETC("기타")
}

data class Mission(
    val id: String,
    val title: String,
    val category: ActivityCategory,
    val type: MissionType,
    /** 목표 시간(분). 타이머가 이 시간에 도달하면 성공입니다. */
    val targetMinutes: Int
)