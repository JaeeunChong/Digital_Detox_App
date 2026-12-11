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
 * 미션 데이터 저장소 (내가 만든 미션 + 미션 기록).
 * 앱에서는 StoredMissionRepository + SharedPrefsMissionStore 로 휴대폰에 저장되어, 앱을 껐다 켜도 남습니다.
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

/**
 * 미션 저장소 기본 구현. 내가 만든 미션·미션 기록을 바뀔 때마다 [store] 에 저장하고,
 * 만들어질 때 [store] 에서 다시 읽어 옵니다.
 * 앱에서는 SharedPrefsMissionStore 를 넣어 앱을 껐다 켜도 기록이 남습니다.
 */
open class StoredMissionRepository(
    private val store: MissionStore,
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : MissionRepository {

    private val custom = MissionRecordCodec.decodeMissions(store.load(KEY_CUSTOM)).toMutableList()
    private val history = MissionRecordCodec.decodeCompletions(store.load(KEY_HISTORY)).toMutableList()

    /**
     * 다음 미션 번호. 지운 미션의 번호를 다시 쓰면 예전 기록·'오늘 완료'가 새 미션에 붙으므로,
     * 번호는 따로 저장하고 남은 미션 번호보다 항상 크게 둡니다.
     */
    private var nextCustomId = maxOf(
        store.load(KEY_NEXT_ID)?.toIntOrNull() ?: 1,
        (custom.mapNotNull { it.id.removePrefix(CUSTOM_PREFIX).toIntOrNull() }.maxOrNull() ?: 0) + 1
    )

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
            id = "$CUSTOM_PREFIX${nextCustomId++}",
            title = trimmed,
            category = category,
            type = MissionType.CUSTOM,
            targetMinutes = targetMinutes
        )
        custom += mission
        store.save(KEY_NEXT_ID, nextCustomId.toString())
        saveCustom()
        return mission
    }

    @Synchronized
    override fun removeCustomMission(id: String) {
        if (custom.removeAll { it.id == id }) saveCustom()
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
        saveCustom()
        return updated
    }

    @Synchronized
    override fun completions(): List<MissionCompletion> = history.toList()

    @Synchronized
    override fun addCompletion(completion: MissionCompletion) {
        history += completion
        store.save(KEY_HISTORY, MissionRecordCodec.encodeCompletions(history))
    }

    @Synchronized
    override fun completionsOn(date: LocalDate): List<MissionCompletion> =
        history.filter {
            Instant.ofEpochMilli(it.completedAtMillis).atZone(zoneId).toLocalDate() == date
        }

    private fun saveCustom() {
        store.save(KEY_CUSTOM, MissionRecordCodec.encodeMissions(custom))
    }

    private companion object {
        const val KEY_CUSTOM = "custom_missions"
        const val KEY_HISTORY = "history"
        const val KEY_NEXT_ID = "next_custom_id"
        const val CUSTOM_PREFIX = "custom-"
    }
}

/** 메모리에만 저장하는 저장소 (테스트·미리보기용). 앱을 끄면 사라집니다. */
class InMemoryMissionRepository(
    zoneId: ZoneId = ZoneId.systemDefault()
) : StoredMissionRepository(InMemoryMissionStore(), zoneId)