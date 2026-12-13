
package com.team.digitaldetox.feature.record

import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import java.time.Instant
import java.time.ZoneId

/**
 * 실제 미션 완료 기록을 활동 일지 데이터로 변환합니다.
 * 기존 RecordScreen UI와 메모 저장 기능은 유지합니다.
 */
object MissionRecordAdapter {

    fun fromCompletions(
        completions: List<MissionCompletion>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<DailyRecord> {
        val unique = completions.distinctBy { it.completionId }

        return unique
            .filter { it.outcome == MissionOutcome.SUCCESS }
            .groupBy { completion ->
                val date = Instant
                    .ofEpochMilli(completion.completedAtMillis)
                    .atZone(zoneId)
                    .toLocalDate()

                RecordDate(
                    date.year,
                    date.monthValue,
                    date.dayOfMonth
                )
            }
            .map { (date, entries) ->
                DailyRecord(
                    date = date,
                    missions = entries
                        .sortedBy { it.completedAtMillis }
                        .map { completion ->
                            MissionRecord(
                                title = completion.missionTitle,
                                completed = true,
                                iconName = completion.category.recordIconName(),
                                fallbackIcon = completion.category.label
                            )
                        },
                    earnedLeaves = entries.sumOf {
                        it.reward.coins.coerceAtLeast(0).toLong()
                    }
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                )
            }
            .sortedWith(
                compareByDescending<DailyRecord> { it.date.year }
                    .thenByDescending { it.date.month }
                    .thenByDescending { it.date.day }
            )
    }
}

private fun ActivityCategory.recordIconName(): String =
    when (this) {
        ActivityCategory.WALK,
        ActivityCategory.EXERCISE -> "record_walk"

        ActivityCategory.READING,
        ActivityCategory.STUDY -> "record_book"

        ActivityCategory.REST,
        ActivityCategory.HOBBY,
        ActivityCategory.ETC -> "record_rest"
    }
