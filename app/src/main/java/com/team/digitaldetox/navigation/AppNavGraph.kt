
package com.team.digitaldetox.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

import com.team.digitaldetox.feature.activity.ActivityScreen
import com.team.digitaldetox.feature.achievement.AchievementScreen
import com.team.digitaldetox.feature.home.HomeScreen
import com.team.digitaldetox.feature.interaction.InteractionScreen
import com.team.digitaldetox.feature.onboarding.AllowedAppsScreen
import com.team.digitaldetox.feature.onboarding.CharacterSelectScreen
import com.team.digitaldetox.feature.onboarding.SleepSetupScreen
import com.team.digitaldetox.feature.pedometer.PedometerScreen
import com.team.digitaldetox.feature.record.RecordPreviewData
import com.team.digitaldetox.feature.record.RecordScreen
import com.team.digitaldetox.feature.shop.ShopScreen
import com.team.digitaldetox.feature.start.StartScreen
import com.team.digitaldetox.feature.usage.UsageScreen
import com.team.digitaldetox.feature.world.WorldScreen

@Composable
fun AppNavGraph() {

    val navController = rememberNavController()

    // 온보딩에서 선택한 사용자 정보
    var nickname by rememberSaveable {
        mutableStateOf("")
    }

    var character by rememberSaveable {
        mutableStateOf("boy")
    }

    NavHost(
        navController = navController,
        startDestination = "start"
    ) {

        // 0. OFF:ON 시작 화면
        composable("start") {
            StartScreen(
                onStart = {
                    navController.navigate("onboarding/sleep") {
                        popUpTo("start") {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        // 1. 수면 시간 설정
        composable("onboarding/sleep") {
            SleepSetupScreen(
                onNext = {
                    navController.navigate("onboarding/apps")
                }
            )
        }

        // 2. 사용 앱 설정
        composable("onboarding/apps") {
            AllowedAppsScreen(
                onNext = {
                    navController.navigate("onboarding/character")
                }
            )
        }

        // 3. 캐릭터 및 닉네임 설정
        composable("onboarding/character") {
            CharacterSelectScreen(
                onFinish = { chosenCharacter, chosenNickname ->

                    character = chosenCharacter
                    nickname = chosenNickname

                    navController.navigate("home") {
                        popUpTo("onboarding/sleep") {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        // 4. 공통 개발용 홈
        composable("home") {
            HomeScreen(
                onUsageClick = {
                    navController.navigate("usage")
                },
                onActivityClick = {
                    navController.navigate("activity")
                },
                onWorldClick = {
                    navController.navigate("world")
                },
                onInteractionClick = {
                    navController.navigate("interaction")
                },
                onShopClick = {
                    navController.navigate("shop")
                },
                onRecordClick = {
                    navController.navigate("records")
                },
                onAchievementClick = {
                    navController.navigate("achievements")
                },
                onPedometerClick = {
                    navController.navigate("pedometer")
                }
            )
        }

        // A. 디지털 디톡스
        composable("usage") {
            UsageScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // B. 활동 및 미션
        composable("activity") {
            ActivityScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // C. 마을 성장
        composable("world") {
            WorldScreen(
                onBack = {
                    navController.popBackStack()
                },
                character = character
            )
        }

        // D. 캐릭터 상호작용
        composable("interaction") {
            InteractionScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // E. 상점 - PR #22
        composable("shop") {
            ShopScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        // J. 기록 (활동일지)
        composable("records") {
            RecordScreen(
                onBack = {
                    navController.popBackStack()
                },
                records = remember {
                    RecordPreviewData.sample()
                },
                character = character
            )
        }

        // K. 업적 도감
        composable("achievements") {
            AchievementScreen(
                onBack = {
                    navController.popBackStack()
                },
                previewMode = true
            )
        }

        // P. 만보기 테스트
        composable("pedometer") {
            PedometerScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
