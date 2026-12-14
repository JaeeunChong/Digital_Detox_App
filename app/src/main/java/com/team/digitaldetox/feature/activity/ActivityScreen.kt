package com.team.digitaldetox.feature.activity

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.activity.ui.FocusTimerContent
import com.team.digitaldetox.feature.activity.ui.GreenButton
import com.team.digitaldetox.feature.activity.ui.Ink
import com.team.digitaldetox.feature.activity.ui.MissionListContent
import com.team.digitaldetox.feature.activity.ui.MissionResultContent
import com.team.digitaldetox.feature.activity.ui.PaperButton
import com.team.digitaldetox.feature.activity.ui.PixelDialogWindow
import com.team.digitaldetox.feature.activity.ui.PixelImage
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * B. 현실 활동 및 미션 화면 (진입점) — 미션 창 → 타이머 창 → 결과 창
 * AppNavGraph 의 composable("activity") 에서 호출되므로 함수 이름과 매개변수(onBack)는 그대로 유지합니다.
 * 배경은 저장소의 village_background(마을 그림)를 쓰고, 그 위에 미션 창을 띄웁니다.
 * 타이머는 백그라운드에서도 시간이 흐르고, 앱이 종료돼도 다시 열면 이어집니다.
 */
@Composable
fun ActivityScreen(onBack: () -> Unit, showBackground: Boolean = true) {
    val context = LocalContext.current
    val module = remember { ActivityDependencies.get(context) }
    val controller = module.controller
    val stepSensor = module.stepSensor
    var uiState by remember { mutableStateOf(controller.state()) }
    var showGiveUpDialog by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }

    // 같은 안내 문구가 연속으로 나와도 다시 보이도록 순번을 둡니다.
    var noticeSeq by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun update(newState: ActivityUiState) {
        uiState = newState
        newState.notice?.let {
            notice = it
            noticeSeq++
        }
    }

    // 타이머 창의 X·뒤로가기: 아직 시작 전이면 기록 없이 닫고, 진행 시간이 있으면 '그만둘까요?' 창
    fun requestCloseTimer() {
        if (controller.elapsedMillis() == 0L) update(controller.closeTimerIfNotStarted())
        else showGiveUpDialog = true
    }

    LaunchedEffect(noticeSeq) {
        notice?.let { snackbarHostState.showSnackbar(it) }
    }

    // '신체 활동' 권한 요청 (권한 자체는 팀장님이 Manifest 에 추가해 둠)
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) stepSensor.start()
        update(controller.state(notice = if (granted) null else "권한이 없으면 걸음을 셀 수 없어요."))
    }

    // 미션 화면이 보이는 동안만 걸음 센서를 켭니다.
    DisposableEffect(Unit) {
        stepSensor.start()
        onDispose { stepSensor.stop() }
    }

    // 화면을 열 때: 앱이 꺼져 있던 동안 다른 앱을 썼는지 먼저 확인 (이어진 타이머가 있을 때)
    LaunchedEffect(Unit) {
        update(controller.checkAllowedApps())
    }

    // 타이머가 흐르는 동안 3초마다 허용 앱 확인 (앱이 백그라운드에 있어도 프로세스가 살아 있으면 계속 확인)
    val ticking = (uiState.page as? ActivityPage.Running)?.isTicking == true
    LaunchedEffect(ticking) {
        while (ticking) {
            delay(3_000)
            val checked = controller.checkAllowedApps()
            if (checked.page !is ActivityPage.Running) {
                showGiveUpDialog = false
                update(checked)
                break
            }
            // 권한을 방금 허용하고 돌아온 경우 안내 문구를 바꾸기 위해 화면 상태 갱신
            if (checked.canCheckApps != uiState.canCheckApps) uiState = checked
        }
    }

    fun openUsageSettings() {
        try {
            context.startActivity(
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            update(controller.state(notice = "설정 → 애플리케이션 → 특별한 접근 → 사용 정보 접근에서 OFF:ON을 허용해 주세요."))
        }
    }

    // 미션 창에서는 2초마다 걸음 수·취침 시간을 다시 읽어 화면을 갱신합니다.
    val onList = uiState.page is ActivityPage.MissionList
    LaunchedEffect(onList) {
        while (onList) {
            delay(2_000)
            uiState = controller.state()
        }
    }

    // 미션 창에서는 기본 뒤로가기(홈으로), 타이머 창에서는 닫기 처리, 결과 창에서는 미션 창으로
    BackHandler(enabled = !onList) {
        when (uiState.page) {
            is ActivityPage.Running -> requestCloseTimer()
            is ActivityPage.Result -> update(controller.backToList())
            ActivityPage.MissionList -> Unit
        }
    }

    // 배경: 저장소의 마을 그림 위에 미션 창을 띄웁니다.
    Box(Modifier.fillMaxSize()) {
        if (showBackground) {
            PixelImage(R.drawable.village_background, Modifier.fillMaxSize(), ContentScale.Crop)
        }

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                when (val page = uiState.page) {
                    ActivityPage.MissionList -> MissionListContent(
                        state = uiState,
                        policy = controller.policy,
                        contentPadding = innerPadding,
                        onClose = onBack,
                        onStart = { update(controller.startMission(it)) },
                        onDrawRandom = { update(controller.drawRandomMission()) },
                        onAddCustom = { title, category, minutes ->
                            update(controller.addCustomMission(title, category, minutes))
                        },
                        onRemoveCustom = { update(controller.removeCustomMission(it)) },
                        onEditCustom = { id, title, category, minutes ->
                            update(controller.updateCustomMission(id, title, category, minutes))
                        },
                        onUnlockSleep = { showUnlockDialog = true },
                        onRequestStepPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            }
                        },
                        onClaimStepReward = { update(controller.claimStepReward()) },
                        onAddTestSteps = { update(controller.addTestSteps(1_000)) }
                    )

                    is ActivityPage.Running -> FocusTimerContent(
                        running = page,
                        policy = controller.policy,
                        allowedAppLabels = uiState.allowedAppLabels,
                        canCheckApps = uiState.canCheckApps,
                        onOpenUsageSettings = { openUsageSettings() },
                        contentPadding = innerPadding,
                        elapsedMillis = { controller.elapsedMillis() },
                        isTargetReached = { controller.isTargetReached() },
                        onStart = { update(controller.resumeTimer()) },
                        onComplete = { update(controller.completeMission()) },
                        onClose = { requestCloseTimer() },
                        onTargetReached = { update(controller.finishMission()) }
                    )

                    is ActivityPage.Result -> MissionResultContent(
                        completion = page.completion,
                        contentPadding = innerPadding,
                        onDone = { update(controller.backToList()) }
                    )
                }
            }
        }
    }

    // 취침 시간 '잠금 풀기' 확인
    if (showUnlockDialog) {
        PixelDialog(
            title = "미션 잠금을 풀까요?",
            message = "지금은 취침 시간이에요.\n이번 취침 시간 동안만 미션을 시작할 수 있게 해요.",
            confirmText = "잠금 풀기",
            dismissText = "취소",
            onConfirm = {
                showUnlockDialog = false
                update(controller.unlockSleep())
            },
            onDismiss = { showUnlockDialog = false }
        )
    }

    // 수면 시간과 겹치는 미션을 시작하려 할 때
    uiState.pendingSleepOverlap?.let { mission ->
        val w = uiState.sleepWindow
        PixelDialog(
            title = "수면 시간과 겹쳐요",
            message = "'${mission.title}'(${mission.targetMinutes}분)을 지금 시작하면 수면 시간(" +
                    String.format(Locale.KOREA, "%02d:%02d", w.sleepHour, w.sleepMinute) +
                    ")과 겹쳐요.\n이번만 수면 시간을 무시하고 시작할까요?",
            confirmText = "이번만 무시하고 시작",
            dismissText = "취소",
            onConfirm = { update(controller.confirmSleepOverlap()) },
            onDismiss = { update(controller.cancelSleepOverlap()) }
        )
    }

    // 진행 중인 타이머를 그만두려 할 때 (목표 도달로 자동 종료된 뒤에는 띄우지 않음)
    if (showGiveUpDialog && uiState.page is ActivityPage.Running) {
        PixelDialog(
            title = "미션을 그만둘까요?",
            message = "목표 시간 전에 그만두면 경험치와 재화를 받을 수 없어요.",
            confirmText = "계속하기",
            dismissText = "그만두기",
            onConfirm = { showGiveUpDialog = false },
            onDismiss = {
                showGiveUpDialog = false
                update(controller.finishMission())
            },
            onOutsideClick = { showGiveUpDialog = false }
        )
    }
}


/** 미션 창 모양의 확인 창 (초록 버튼 = confirm, 크림 버튼 = dismiss) */
@Composable
private fun PixelDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onOutsideClick: () -> Unit = onDismiss
) {
    PixelDialogWindow(
        title = title,
        onDismissRequest = onOutsideClick,
        buttons = {
            PaperButton(dismissText, Modifier.weight(1f), onClick = onDismiss)
            GreenButton(confirmText, true, Modifier.weight(1f), onClick = onConfirm)
        }
    ) {
        Text(
            message,
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center
        )
    }
}
