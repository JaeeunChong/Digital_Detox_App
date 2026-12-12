package com.team.digitaldetox.feature.activity.data

import android.content.Context

/**
 * 미션 기록을 B 전용 저장소(SharedPreferences "offon_activity_missions")에 저장합니다.
 * 앱을 완전히 종료하거나 휴대폰을 껐다 켜도 남습니다. (앱 삭제·데이터 삭제 시에는 지워짐)
 * 다른 파트와 같은 방식(SharedPreferences)이고, 파일 이름이 달라 서로 겹치지 않습니다.
 */
class SharedPrefsMissionStore(context: Context) : MissionStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(key: String): String? = prefs.getString(key, null)

    override fun save(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    private companion object {
        const val PREFS = "offon_activity_missions"
    }
}