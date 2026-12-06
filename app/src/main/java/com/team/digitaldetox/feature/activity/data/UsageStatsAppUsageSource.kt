package com.team.digitaldetox.feature.activity.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process

/**
 * Android '사용 정보 접근'(UsageStats)으로 타이머가 도는 동안 화면에 뜬 앱을 확인합니다.
 *
 * - 권한(PACKAGE_USAGE_STATS)은 A 파트에서 이미 Manifest 에 있습니다. B 는 Manifest 를 고치지 않습니다.
 * - 사용자가 설정 화면에서 'OFF:ON 사용 정보 접근'을 허용해야 동작합니다. 허용 전에는 확인하지 않습니다.
 * - 다른 앱을 '막는' 기능은 아닙니다. Android 정책상 일반 앱은 다른 앱 실행을 막을 수 없어서,
 *   허용하지 않은 앱을 쓴 것을 '확인'하고 미션을 실패로 처리합니다.
 */
class UsageStatsAppUsageSource(context: Context) : AppUsageSource {

    private val appContext = context.applicationContext
    private val usageStats = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    override val canCheck: Boolean
        get() {
            val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName
                )
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }

    override fun foregroundPackagesBetween(fromMillis: Long, toMillis: Long): List<String> {
        if (toMillis <= fromMillis || !canCheck) return emptyList()
        val result = linkedSetOf<String>()
        val events = usageStats.queryEvents(fromMillis, toMillis) ?: return emptyList()
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION") // ACTIVITY_RESUMED(API 29+)와 같은 값(1)입니다.
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                result += event.packageName
            }
        }
        return result.toList()
    }

    override fun labelOf(packageName: String): String = try {
        val pm = appContext.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        packageName // Android 11 이상에서는 다른 앱 이름을 못 읽을 수 있어 패키지 이름을 그대로 씁니다.
    }
}