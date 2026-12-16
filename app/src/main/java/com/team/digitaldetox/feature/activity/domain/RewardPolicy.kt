package com.team.digitaldetox.feature.activity.domain

/**
 * B 미션 보상·규칙 숫자를 한곳에 모아 둔 설정. (회의 '수치 기준' 반영)
 * 숫자를 바꾸고 싶으면 이 파일만 고치면 됩니다.
 */
data class RewardPolicy(
    /** 미션 성공 경험치: 이 범위에서 랜덤 (20~30) */
    val expMin: Int = 20,
    val expMax: Int = 30,
    /** 미션 성공 재화: coinBase ± coinSpread 범위에서 랜덤 (100 부근 → 80~120) */
    val coinBase: Int = 100,
    val coinSpread: Int = 20,
    /** 하루 걸음 수 목표. 채우면 '보상 받기'로 경험치·재화를 받습니다. */
    val stepGoal: Int = 7_000,
    /** 취침 시간에는 미션을 잠글지 ('잠금 풀기' 버튼으로 이번만 풀 수 있음) */
    val blockTimerDuringSleep: Boolean = true,
    /**
     * 내가 정한 미션의 목표 시간: 1분 단위로 조절 (회의 의견: 1분 단위)
     * 버튼은 -5 / -1 / +1 / +5. 최소 5분은 아주 짧은 미션으로 보상만 반복해서 받는 것을 막기 위한 값입니다.
     */
    val customMinMinutes: Int = 5,
    val customMaxMinutes: Int = 180,
    val customMinuteStep: Int = 1,
    val customBigStep: Int = 5,
    /**
     * '완료' 버튼을 누를 수 있는 최소 진행 시간(분). (회의 결정: 5분)
     * 바로 완료를 눌러 보상만 받는 것을 막기 위한 값입니다. 목표 시간이 이보다 짧으면 목표 시간을 씁니다.
     */
    val minCompleteMinutes: Int = 5
) {
    init {
        require(expMin in 0..expMax)
        require(coinSpread in 0..coinBase)
        require(stepGoal > 0)
        require(minCompleteMinutes >= 1)
        require(customMinuteStep > 0 && customBigStep > 0 && customMinMinutes in 1..customMaxMinutes)
    }

    companion object {
        val DEFAULT = RewardPolicy()
    }
}