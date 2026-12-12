package com.team.digitaldetox.feature.activity.data

import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionReward
import com.team.digitaldetox.feature.activity.model.MissionType

/**
 * 미션 기록을 글자(String)로 넣고 꺼내는 저장 공간.
 * 앱에서는 SharedPrefsMissionStore(휴대폰에 저장), 테스트에서는 InMemoryMissionStore(메모리)를 씁니다.
 */
interface MissionStore {
    fun load(key: String): String?
    fun save(key: String, value: String)
}

/** 메모리에만 저장 (테스트·미리보기용). 앱을 끄면 사라집니다. */
class InMemoryMissionStore : MissionStore {
    private val values = mutableMapOf<String, String>()

    @Synchronized
    override fun load(key: String): String? = values[key]

    @Synchronized
    override fun save(key: String, value: String) {
        values[key] = value
    }
}

/**
 * 미션·기록 ↔ 글자 변환.
 * 한 줄에 하나씩, 칸은 탭(\t)으로 나눕니다. 첫 줄은 형식 버전("v1").
 * 읽을 수 없는 줄(형식이 바뀌었거나 없는 종류 이름 등)은 건너뛰어 앱이 멈추지 않게 합니다.
 */
internal object MissionRecordCodec {
    private const val VERSION = "v1"

    fun encodeMissions(missions: List<Mission>): String =
        encode(missions.map { listOf(it.id, it.title, it.category.name, it.type.name, it.targetMinutes.toString()) })

    fun decodeMissions(text: String?): List<Mission> =
        decode(text).mapNotNull { f ->
            if (f.size < 5) return@mapNotNull null
            runCatching {
                Mission(
                    id = f[0],
                    title = f[1],
                    category = ActivityCategory.valueOf(f[2]),
                    type = MissionType.valueOf(f[3]),
                    targetMinutes = f[4].toInt()
                )
            }.getOrNull()
        }

    fun encodeCompletions(completions: List<MissionCompletion>): String =
        encode(completions.map {
            listOf(
                it.completionId, it.missionId, it.missionTitle,
                it.category.name, it.type.name, it.outcome.name,
                it.elapsedMinutes.toString(), it.reward.exp.toString(), it.reward.coins.toString(),
                it.completedAtMillis.toString(),
                // null 과 빈 글자를 구분하려고, 값이 있으면 앞에 + 를 붙입니다
                it.usedAppLabel?.let { label -> "+$label" } ?: ""
            )
        })

    fun decodeCompletions(text: String?): List<MissionCompletion> =
        decode(text).mapNotNull { f ->
            if (f.size < 11) return@mapNotNull null
            runCatching {
                MissionCompletion(
                    completionId = f[0],
                    missionId = f[1],
                    missionTitle = f[2],
                    category = ActivityCategory.valueOf(f[3]),
                    type = MissionType.valueOf(f[4]),
                    outcome = MissionOutcome.valueOf(f[5]),
                    elapsedMinutes = f[6].toInt(),
                    reward = MissionReward(f[7].toInt(), f[8].toInt()),
                    completedAtMillis = f[9].toLong(),
                    usedAppLabel = f[10].takeIf { it.startsWith("+") }?.substring(1)
                )
            }.getOrNull()
        }

    private fun encode(rows: List<List<String>>): String =
        buildString {
            append(VERSION)
            rows.forEach { row ->
                append('\n')
                append(row.joinToString("\t") { escape(it) })
            }
        }

    private fun decode(text: String?): List<List<String>> {
        if (text.isNullOrEmpty()) return emptyList()
        val lines = text.split('\n')
        if (lines.first() != VERSION) return emptyList()
        return lines.drop(1).filter { it.isNotEmpty() }.map { line -> line.split('\t').map { unescape(it) } }
    }

    /** 미션 이름에 탭·줄바꿈·\ 가 들어가도 칸이 깨지지 않게 바꿔 적습니다 */
    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun unescape(value: String): String {
        if ('\\' !in value) return value
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    'r' -> out.append('\r')
                    else -> out.append(value[i + 1])
                }
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}