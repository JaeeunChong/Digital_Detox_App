package com.team.digitaldetox.feature.activity.data

/**
 * 타이머가 도는 동안 써도 되는 앱 규칙.
 *
 * 온보딩 '계속 사용할 앱을 선택해요' 화면의 키(calendar, memo, file, message, phone, music)를
 * 실제 앱 패키지 이름으로 바꿉니다. 휴대폰 제조사마다 기본 앱이 달라서 여러 개를 넣었습니다.
 * 목록에 없는 앱이 기본 앱인 휴대폰이라면 여기에 한 줄 추가하면 됩니다.
 */
object AllowedApps {

    /** 온보딩 앱 키 → 화면에 보여 줄 이름 */
    val labels: Map<String, String> = mapOf(
        "calendar" to "캘린더",
        "memo" to "메모",
        "file" to "파일",
        "message" to "메시지",
        "phone" to "전화",
        "music" to "음악"
    )

    /** 온보딩 앱 키 → 실제 패키지 이름들 */
    val packagesByKey: Map<String, Set<String>> = mapOf(
        "calendar" to setOf(
            "com.google.android.calendar", "com.samsung.android.calendar", "com.android.calendar"
        ),
        "memo" to setOf(
            "com.samsung.android.app.notes", "com.google.android.keep", "com.miui.notes"
        ),
        "file" to setOf(
            "com.google.android.documentsui", "com.android.documentsui",
            "com.sec.android.app.myfiles", "com.google.android.apps.nbu.files"
        ),
        "message" to setOf(
            "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms"
        ),
        "phone" to setOf(
            "com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer"
        ),
        "music" to setOf(
            "com.google.android.apps.youtube.music", "com.sec.android.app.music",
            "com.iloen.melon", "com.ktmusic.geniemusic", "com.spotify.music"
        )
    )

    /**
     * 항상 허용: 홈 화면, 알림창, 설정, 권한 창, 전화 수신 화면, 그리고
     * 허용 앱을 쓰는 중에 시스템이 잠깐 띄우는 보조 화면
     * (예: 캘린더를 열 때 뜨는 Google 계정 로그인 = Google Play 서비스, 키보드, 공유 창)
     */
    private val alwaysAllowed: Set<String> = setOf(
        "android", // 시스템 선택 창 (어떤 앱으로 열지 고르는 창)
        "com.android.systemui",
        "com.android.settings",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.android.launcher3",
        "com.miui.home",
        // 허용 앱 안에서 뜨는 시스템 보조 화면
        "com.google.android.gms", // Google Play 서비스 (계정 로그인·동기화)
        "com.google.android.gsf", // Google 서비스 프레임워크
        "com.android.intentresolver", // 공유하기 창 (Android 14+)
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.inputmethod.latin", // Gboard 키보드
        "com.samsung.android.honeyboard" // 삼성 키보드
    )

    /** 온보딩에서 아무것도 넘겨받지 못했을 때 쓰는 기본값 (온보딩 화면의 기본 선택과 같음) */
    val DEFAULT_KEYS: Set<String> = setOf("calendar", "memo", "file")

    /**
     * [packageName] 을 타이머 중에 써도 되는지.
     * @param allowedKeys 사용자가 고른 앱 키
     * @param ownPackage 우리 앱(OFF:ON) 패키지 이름. 우리 앱은 항상 허용
     */
    fun isAllowed(packageName: String, allowedKeys: Set<String>, ownPackage: String): Boolean {
        if (packageName == ownPackage) return true
        if (packageName in alwaysAllowed) return true
        if ("launcher" in packageName) return true // 제조사별 홈 화면
        return allowedKeys.any { key -> packageName in packagesByKey[key].orEmpty() }
    }

    fun labelsOf(keys: Set<String>): List<String> =
        labels.filterKeys { it in keys }.values.toList()
}