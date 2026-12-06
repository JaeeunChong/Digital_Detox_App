package com.team.digitaldetox.feature.activity.data

import com.team.digitaldetox.feature.activity.ActivityPage

/**
 * 진행 중인 타이머를 저장하는 곳.
 * 앱이 백그라운드에 있다가 시스템에 의해 종료되어도, 다시 열면 타이머가 이어지도록 합니다.
 */
interface TimerStore {
    fun load(): ActivityPage.Running?

    /** null 이면 저장된 타이머를 지웁니다. */
    fun save(running: ActivityPage.Running?)
}

/** 테스트용 */
class InMemoryTimerStore : TimerStore {
    var saved: ActivityPage.Running? = null
    override fun load(): ActivityPage.Running? = saved
    override fun save(running: ActivityPage.Running?) {
        saved = running
    }
}