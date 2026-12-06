package com.team.digitaldetox.feature.activity.domain

import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionReward
import kotlin.random.Random

/**
 * 미션 보상 계산. 성공하면 경험치와 재화를 랜덤으로 정하고, 중간 종료는 보상이 없습니다.
 * @param random 테스트에서 결과를 고정할 수 있도록 바꿔 넣을 수 있습니다.
 */
class RewardCalculator(
    private val policy: RewardPolicy = RewardPolicy.DEFAULT,
    private val random: Random = Random.Default
) {
    /** 미션 성공 또는 걸음 목표 달성 보상 */
    fun rollSuccessReward(): MissionReward = MissionReward(
        exp = random.nextInt(policy.expMin, policy.expMax + 1),
        coins = random.nextInt(policy.coinBase - policy.coinSpread, policy.coinBase + policy.coinSpread + 1)
    )

    fun rewardFor(outcome: MissionOutcome): MissionReward =
        if (outcome == MissionOutcome.SUCCESS) rollSuccessReward() else MissionReward.NONE
}