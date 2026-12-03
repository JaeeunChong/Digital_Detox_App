package com.team.digitaldetox.feature.activity.domain

import com.team.digitaldetox.feature.activity.model.MissionOutcome

/** 타이머 결과 판정: 목표 시간을 채우면 성공, 그 전에 그만두면 중간 종료 */
object FocusTimerJudge {
    const val MILLIS_PER_MINUTE = 60_000L

    fun judge(elapsedMillis: Long, targetMinutes: Int): MissionOutcome =
        if (elapsedMillis >= targetMinutes * MILLIS_PER_MINUTE) MissionOutcome.SUCCESS
        else MissionOutcome.GAVE_UP

    /** 기록에 남길 진행 시간(분, 내림). 목표 시간을 넘겨도 목표 시간까지만 기록합니다. */
    fun creditedMinutes(elapsedMillis: Long, targetMinutes: Int): Int =
        minOf((elapsedMillis.coerceAtLeast(0) / MILLIS_PER_MINUTE).toInt(), targetMinutes)
}