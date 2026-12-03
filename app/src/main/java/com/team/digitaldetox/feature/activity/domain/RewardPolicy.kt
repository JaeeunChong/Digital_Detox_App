package com.team.digitaldetox.feature.activity.domain

/**
 * B 미션 보상·규칙 숫자를 한곳에 모아 둔 설정. (회의 '수치 기준' 반영)
 * 숫자를 바꾸고 싶으면 이 파일만 고치면 됩니다.
 */
data class RewardPolicy(
    /** 미션 성공 경험치: 이 범위에서 랜덤 (2~30) */
    val expMin: Int = 20,
    val expMax: Int = 30,
    /** 미션 성공 재화: coinBase ± coinSpread 범위에서 랜덤 (100 부근 → 80~120) */
    val coinBase: Int = 100,
    val coinSpread: Int = 20,
    /** 하루 걸음 수 목표. 채우면 '보상 받기'로 경험치·재화를 받습니다. */
    val stepGoal: Int = 7_000,
    /** 취침 시간에는 미션을 잠글지 ('잠금 풀기' 버튼으로 이번만 풀 수 있음) */
    val blockTimerDuringSleep: Boolean = true,
    /** 내가 정한 미션의 목표 시간: + / - 버튼으로 이 범위 안에서 조절 */
    val customMinMinutes: Int = 5,
    val customMaxMinutes: Int = 180,
    val customMinuteStep: Int = 5
) {
    init {
        require(expMin in 0..expMax)
        require(coinSpread in 0..coinBase)
        require(stepGoal > 0)
        require(customMinuteStep > 0 && customMinMinutes in 1..customMaxMinutes)
    }

    companion object {
        val DEFAULT = RewardPolicy()
    }
}