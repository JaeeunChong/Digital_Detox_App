package com.team.digitaldetox.feature.activity.domain

import com.team.digitaldetox.feature.activity.data.MissionCatalog
import com.team.digitaldetox.feature.activity.data.MissionTemplate
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionType
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

/**
 * 오늘의 미션 / 랜덤 미션 생성.
 * - 오늘의 미션: 날짜를 시드로 사용해 같은 날에는 항상 같은 미션이 나옵니다.
 * - 랜덤 미션: 내용과 시간이 모두 랜덤. 취침 시간에 걸치면 만들지 않습니다.
 *   (취침 잠금을 푼 경우에는 sleepWindow 에 null 을 넘겨 제한 없이 뽑습니다.)
 */
class MissionGenerator(
    private val templates: List<MissionTemplate> = MissionCatalog.templates,
    private val random: Random = Random.Default
) {
    init {
        require(templates.isNotEmpty()) { "mission templates must not be empty" }
    }

    fun dailyMissions(date: LocalDate, count: Int = DAILY_COUNT): List<Mission> {
        val seeded = Random(date.toEpochDay())
        return templates.shuffled(seeded)
            .take(count.coerceAtMost(templates.size))
            .map { template ->
                Mission(
                    id = "daily-$date-${template.key}",
                    title = template.title,
                    category = template.category,
                    type = MissionType.DAILY,
                    targetMinutes = template.defaultMinutes
                )
            }
    }

    /**
     * 랜덤 미션 하나를 뽑습니다.
     * - 지금이 취침 시간이면 null (잠금을 풀었으면 sleepWindow 에 null 이 들어와 제한 없음)
     * - 취침 시간에 걸리지 않는 미션이 있으면 그중에서 뽑고,
     *   전부 걸리면(예: 22:55) 그래도 하나를 뽑습니다. 시작할 때 '수면 시간과 겹쳐요' 확인 창이 뜹니다.
     */
    fun randomMission(now: LocalTime, sleepWindow: SleepWindow?): Mission? {
        if (sleepWindow != null && sleepWindow.contains(now)) return null
        val all = templates.flatMap { template ->
            RANDOM_DURATIONS.map { minutes -> template to minutes }
        }
        val notOverlapping = all.filterNot { (_, minutes) ->
            sleepWindow != null && sleepWindow.overlaps(now, minutes)
        }
        val candidates = notOverlapping.ifEmpty { all }

        val (template, minutes) = candidates.random(random)
        return Mission(
            id = "random-${System.nanoTime()}-${random.nextInt(0, Int.MAX_VALUE)}",
            title = template.title,
            category = template.category,
            type = MissionType.RANDOM,
            targetMinutes = minutes
        )
    }

    companion object {
        const val DAILY_COUNT = 3
        val RANDOM_DURATIONS = listOf(10, 15, 20, 30)
    }
}