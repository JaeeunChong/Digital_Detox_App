package com.team.digitaldetox.feature.activity.data

import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionReward
import com.team.digitaldetox.feature.activity.model.MissionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 미션 데이터 저장소. 지금은 메모리에만 저장합니다(앱을 완전히 종료하면 사라짐).
 * 영구 저장 방식은 팀에서 정한 뒤 구현체만 바꾸면 됩니다.
 */
interface MissionRepository {
    fun customMissions(): List<Mission>
    fun addCustomMission(title: String, category: ActivityCategory, targetMinutes: Int): Mission
    fun removeCustomMission(id: String)

    /** 내가 만든 미션의 이름·종류·시간을 바꿉니다. id 와 목록 순서는 그대로. 없는 id 면 null */
    fun updateCustomMission(id: String, title: String, category: ActivityCategory, targetMinutes: Int): Mission?

    fun completions(): List<MissionCompletion>
    fun addCompletion(completion: MissionCompletion)
    fun completionsOn(date: LocalDate): List<MissionCompletion>

    /** 그날 받은 보상 합계 */
    fun rewardsOn(date: LocalDate): MissionReward =
        completionsOn(date).fold(MissionReward.NONE) { sum, c ->
            MissionReward(sum.exp + c.reward.exp, sum.coins + c.reward.coins)
        }

    /** 그날 걸음 보상을 이미 받았는지 */
    fun stepRewardClaimedOn(date: LocalDate): Boolean =
        completionsOn(date).any { it.type == MissionType.STEPS }
}

class InMemoryMissionRepository(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : MissionRepository {

    private val custom = mutableListOf<Mission>()
    private val history = mutableListOf<MissionCompletion>()
    private var nextCustomId = 1

    @Synchronized
    override fun customMissions(): List<Mission> = custom.toList()

    @Synchronized
    override fun addCustomMission(
        title: String,
        category: ActivityCategory,
        targetMinutes: Int
    ): Mission {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "title must not be blank" }
        require(targetMinutes > 0) { "targetMinutes must be positive" }
        val mission = Mission(
            id = "custom-${nextCustomId++}",
            title = trimmed,
            category = category,
            type = MissionType.CUSTOM,
            targetMinutes = targetMinutes
        )
        custom += mission
        return mission
    }

    @Synchronized
    override fun removeCustomMission(id: String) {
        custom.removeAll { it.id == id }
    }

    @Synchronized
    override fun updateCustomMission(
        id: String,
        title: String,
        category: ActivityCategory,
        targetMinutes: Int
    ): Mission? {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "title must not be blank" }
        require(targetMinutes > 0) { "targetMinutes must be positive" }
        val index = custom.indexOfFirst { it.id == id }
        if (index < 0) return null
        val updated = custom[index].copy(title = trimmed, category = category, targetMinutes = targetMinutes)
        custom[index] = updated
        return updated
    }

    @Synchronized
    override fun completions(): List<MissionCompletion> = history.toList()

    @Synchronized
    override fun addCompletion(completion: MissionCompletion) {
        history += completion
    }

    @Synchronized
    override fun completionsOn(date: LocalDate): List<MissionCompletion> =
        history.filter {
            Instant.ofEpochMilli(it.completedAtMillis).atZone(zoneId).toLocalDate() == date
        }
}