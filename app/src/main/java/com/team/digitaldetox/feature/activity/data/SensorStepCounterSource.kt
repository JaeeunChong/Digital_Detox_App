package com.team.digitaldetox.feature.activity.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import java.time.LocalDate

/**
 * 휴대폰 걸음 센서(TYPE_STEP_COUNTER)로 오늘 걸음 수를 셉니다.
 *
 * - 센서는 '휴대폰을 켠 뒤 지금까지의 누적 걸음'을 알려 주므로, 직전 값과의 차이만큼 오늘 걸음에 더합니다.
 * - 날짜가 바뀌면 0부터 다시 셉니다. 휴대폰을 껐다 켜서 누적 값이 줄어들어도 이어서 셉니다.
 * - 오늘 걸음과 직전 센서 값은 B 전용 저장소(SharedPreferences "offon_activity_steps")에 남겨서
 *   앱을 다시 열어도 이어집니다.
 * - 한계: 그날 앱을 처음 연 시점부터 셉니다. (앱을 열기 전 걸음은 들어가지 않음)
 * - '신체 활동'(ACTIVITY_RECOGNITION) 권한은 Manifest 에 팀장님이 이미 추가했습니다. 화면에서 허용만 요청합니다.
 */
class SensorStepCounterSource(
    context: Context,
    private val today: () -> LocalDate = { LocalDate.now() }
) : StepCounterSource, SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var listening = false
    private var testSteps = 0

    override val status: StepSensorStatus
        get() = when {
            sensor == null -> StepSensorStatus.NO_SENSOR
            !hasPermission() -> StepSensorStatus.NEED_PERMISSION
            else -> StepSensorStatus.COUNTING
        }

    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                appContext.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

    /** 미션 화면이 보일 때 호출: 권한이 있으면 센서 값을 받기 시작합니다. */
    fun start() {
        if (listening || sensor == null || !hasPermission()) return
        listening = sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    /** 미션 화면을 벗어날 때 호출 */
    fun stop() {
        if (listening) {
            sensorManager.unregisterListener(this)
            listening = false
        }
    }

    override fun todaySteps(): Int {
        if (sensor == null) return testSteps
        return if (prefs.getString(KEY_DAY, null) == today().toString()) prefs.getInt(KEY_STEPS, 0) else 0
    }

    override fun addTestSteps(steps: Int) {
        if (sensor == null) testSteps += steps
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        onTotal(event.values[0].toLong())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @Synchronized
    private fun onTotal(total: Long) {
        val day = today().toString()
        val lastTotal = prefs.getLong(KEY_LAST_TOTAL, -1L)
        var steps = prefs.getInt(KEY_STEPS, 0)
        if (prefs.getString(KEY_DAY, null) != day) {
            steps = 0 // 새 날짜: 0부터
        } else if (lastTotal >= 0) {
            // 누적 값이 줄었다면 휴대폰을 다시 켠 것 → 새 누적 값만큼 더함
            steps += if (total >= lastTotal) (total - lastTotal).toInt() else total.toInt()
        }
        prefs.edit()
            .putString(KEY_DAY, day)
            .putLong(KEY_LAST_TOTAL, total)
            .putInt(KEY_STEPS, steps)
            .apply()
    }

    private companion object {
        const val PREFS = "offon_activity_steps"
        const val KEY_DAY = "day"
        const val KEY_LAST_TOTAL = "last_total"
        const val KEY_STEPS = "steps"
    }
}