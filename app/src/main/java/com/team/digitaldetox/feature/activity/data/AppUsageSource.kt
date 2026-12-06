package com.team.digitaldetox.feature.activity.data

/** 어떤 앱이 화면에 떠 있었는지 알려 주는 곳 (허용 앱 확인용) */
interface AppUsageSource {
    /** '사용 정보 접근' 권한이 있어서 확인할 수 있는지 */
    val canCheck: Boolean

    /** [fromMillis] ~ [toMillis] (System.currentTimeMillis 기준) 사이에 화면에 나타난 앱 패키지들 */
    fun foregroundPackagesBetween(fromMillis: Long, toMillis: Long): List<String>

    /** 패키지 이름 → 사람이 읽는 앱 이름 (모르면 패키지 이름 그대로) */
    fun labelOf(packageName: String): String = packageName
}

/** 테스트용 */
class FakeAppUsageSource(
    override var canCheck: Boolean = true
) : AppUsageSource {
    /** (시각, 패키지) 기록 */
    val events = mutableListOf<Pair<Long, String>>()

    override fun foregroundPackagesBetween(fromMillis: Long, toMillis: Long): List<String> =
        events.filter { it.first in fromMillis..toMillis }.map { it.second }.distinct()
}