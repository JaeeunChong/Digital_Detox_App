package com.team.digitaldetox.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

import com.team.digitaldetox.feature.activity.ActivityScreen
import com.team.digitaldetox.feature.activity.ActivityDependencies
import com.team.digitaldetox.feature.achievement.AchievementScreen
import com.team.digitaldetox.feature.achievement.AchievementStore
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionType
import com.team.digitaldetox.feature.home.HomeScreen
import com.team.digitaldetox.feature.interaction.InteractionScreen
import com.team.digitaldetox.feature.onboarding.AllowedAppsScreen
import com.team.digitaldetox.feature.onboarding.CharacterSelectScreen
import com.team.digitaldetox.feature.onboarding.SleepSetupScreen
import com.team.digitaldetox.feature.pedometer.PedometerScreen
import com.team.digitaldetox.feature.record.MissionRecordAdapter
import com.team.digitaldetox.feature.record.RecordScreen
import com.team.digitaldetox.feature.shop.ShopScreen
import com.team.digitaldetox.feature.start.StartScreen
import com.team.digitaldetox.feature.usage.UsageScreen
import com.team.digitaldetox.feature.world.VillageTab
import com.team.digitaldetox.feature.world.WorldScreen

@Composable
fun AppNavGraph() {
    val navController = rememberNavController()
    val context = LocalContext.current

    // Keep the existing onboarding route for demonstrations, but restore the last saved profile.
    val profilePreferences = remember(context) {
        context.applicationContext.getSharedPreferences("offon_user_profile", android.content.Context.MODE_PRIVATE)
    }
    var nickname by rememberSaveable {
        mutableStateOf(profilePreferences.getString("nickname", "").orEmpty())
    }
    var character by rememberSaveable {
        mutableStateOf(profilePreferences.getString("character", "boy").let {
            if (it == "girl") "girl" else "boy"
        })
    }

    NavHost(
        navController = navController,
        startDestination = "start"
    ) {
        // 0. 시작 화면
        composable("start") {
            StartScreen(
                onStart = {
                    // Only first-time users run onboarding. A returning user keeps their
                    // nickname, character, sleep schedule and allowed-app selections.
                    val hasProfile = profilePreferences.getString("nickname", "")
                        ?.isNotBlank() == true && profilePreferences.contains("character")
                    navController.navigate(if (hasProfile) "world" else "onboarding/sleep") {
                        popUpTo("start") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // 1. 수면 시간 설정
        composable("onboarding/sleep") {
            SleepSetupScreen(
                onNext = { navController.navigate("onboarding/apps") }
            )
        }

        // 2. 허용 앱 설정
        composable("onboarding/apps") {
            AllowedAppsScreen(
                onNext = { navController.navigate("onboarding/character") }
            )
        }

        // 3. 캐릭터와 닉네임 설정
        composable("onboarding/character") {
            CharacterSelectScreen(
                onFinish = { chosenCharacter, chosenNickname ->
                    // Commit before navigating: profile survives a full process restart.
                    val savedCharacter = if (chosenCharacter == "girl") "girl" else "boy"
                    val savedNickname = chosenNickname.trim()
                    profilePreferences.edit()
                        .putString("character", savedCharacter)
                        .putString("nickname", savedNickname)
                        .commit()
                    character = savedCharacter
                    nickname = savedNickname
                    navController.navigate("world") {
                        popUpTo("onboarding/sleep") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        // 4. 개발용 홈은 삭제하지 않고 별도 경로로 보존
        composable("home") {
            HomeScreen(
                onUsageClick = { navController.navigate("usage") },
                onActivityClick = { navController.navigate("activity") },
                onWorldClick = { navController.navigate("world") },
                onInteractionClick = { navController.navigate("interaction") },
                onShopClick = { navController.navigate("shop") },
                onRecordClick = { navController.navigate("records") },
                onAchievementClick = { navController.navigate("achievements") },
                onPedometerClick = { navController.navigate("pedometer") }
            )
        }

        // A. 디지털 디톡스 (개발용 경로)
        composable("usage") {
            UsageScreen(onBack = { navController.popBackStack() })
        }

        // B. 미션 (개발용 경로에서는 기존 단독 화면 유지)
        composable("activity") {
            ActivityScreen(onBack = { navController.popBackStack() })
        }

        // C. 실제 마을: 배경을 유지하고 나머지 3개 창을 위에 겹쳐 표시
        composable("world") {
            // 세로 화면 회전 시에도 어떤 창을 열었는지 보존
            var openedPanel by rememberSaveable { mutableStateOf<String?>(null) }

            Box(Modifier.fillMaxSize()) {
                // 실제 마을 자체를 흐리게 만들므로 가짜 숲 이미지를 사용하지 않음
                Box(
                    Modifier.fillMaxSize().then(
                        if (openedPanel != null) Modifier.blur(8.dp) else Modifier
                    )
                ) {
                    WorldScreen(
                        onBack = { navController.popBackStack() },
                        character = character,
                        nickname = nickname,
                        onTab = { tab ->
                            openedPanel = when (tab) {
                                VillageTab.Mission -> "mission"
                                VillageTab.Achievement -> "achievement"
                                VillageTab.Record -> "record"
                                // 상점은 기존 WorldScreen 내부의 ShopWindow 사용
                                VillageTab.Shop -> null
                            }
                        }
                    )
                }

                if (openedPanel != null) {
                    // 먼저 등록되므로 미션 진행 중에는 ActivityScreen의 뒤로가기가 우선함
                    BackHandler {
                        openedPanel = null
                    }

                    // 어두운 반투명 막이 배경 탭을 가로채서 마을이 눌리지 않도록 함
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x5E000000))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { /* 창 밖을 눌러도 미션이 임의 종료되지 않도록 유지 */ }
                            )
                    )

                    when (openedPanel) {
                        "mission" -> ActivityScreen(
                            onBack = { openedPanel = null },
                            showBackground = false
                        )
                        "achievement" -> LiveAchievementScreen(
                            onBack = { openedPanel = null },
                            showBackground = false
                        )
                        "record" -> RecordScreen(
                            onBack = { openedPanel = null },
                            records = MissionRecordAdapter.fromCompletions(
                                ActivityDependencies.get(context).repository.completions()
                            ),
                            character = character,
                            showBackground = false
                        )
                    }
                }
            }
        }

        // D. 상호작용
        composable("interaction") {
            InteractionScreen(onBack = { navController.popBackStack() })
        }

        // E. 개발용 별도 상점 경로 (실제 마을 상점은 WorldScreen 내부)
        composable("shop") {
            ShopScreen(onBack = { navController.popBackStack() })
        }

        // J. 활동일지 (개발용 단독 화면)
        composable("records") {
            RecordScreen(
                onBack = { navController.popBackStack() },
                records = MissionRecordAdapter.fromCompletions(
                    ActivityDependencies.get(context).repository.completions()
                ),
                character = character
            )
        }

        // K. 업적 도감 (개발용 단독 화면)
        composable("achievements") {
            LiveAchievementScreen(
                onBack = { navController.popBackStack() },
                showBackground = true
            )
        }

        // P. 만보기 테스트
        composable("pedometer") {
            PedometerScreen(onBack = { navController.popBackStack() })
        }
    }
}

/** 실제 미션 완료 기록을 업적 저장소에 반영한 뒤 기존 업적 UI를 표시합니다. */
@Composable
private fun LiveAchievementScreen(
    onBack: () -> Unit,
    showBackground: Boolean
) {
    val context = LocalContext.current
    var synced by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        val completed = ActivityDependencies.get(context).repository.completions()
            .distinctBy { it.completionId }
            .count { it.outcome == MissionOutcome.SUCCESS && it.type != MissionType.STEPS }
        AchievementStore(context).reportCompletedMissions(completed)
        synced = true
    }

    if (synced) {
        AchievementScreen(
            onBack = onBack,
            previewMode = false,
            showBackground = showBackground
        )
    }
}
