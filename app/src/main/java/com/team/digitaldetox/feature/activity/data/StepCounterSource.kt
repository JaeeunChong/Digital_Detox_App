package com.team.digitaldetox.feature.activity.data

/** 걸음 센서 상태 */
enum class StepSensorStatus {
    /** 센서로 걸음을 세는 중 */
    COUNTING,

    /** '신체 활동' 권한을 아직 허용하지 않음 */
    NEED_PERMISSION,

    /** 이 기기에 걸음 센서가 없음 (에뮬레이터 등) */
    NO_SENSOR
}

/** 오늘 걸음 수 제공 */
interface StepCounterSource {
    val status: StepSensorStatus
    fun todaySteps(): Int

    /** 센서가 없는 기기(에뮬레이터)에서 걸음 보상을 테스트하기 위해 걸음을 더합니다. 실제 센서가 있으면 무시합니다. */
    fun addTestSteps(steps: Int) {}
}

/** 테스트용: 정해 둔 걸음 수를 돌려줍니다. */
class FakeStepCounterSource(
    private var steps: Int = 0,
    override val status: StepSensorStatus = StepSensorStatus.NO_SENSOR
) : StepCounterSource {
    override fun todaySteps(): Int = steps
    override fun addTestSteps(steps: Int) {
        this.steps += steps
    }
}