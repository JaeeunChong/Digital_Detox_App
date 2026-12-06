package com.team.digitaldetox.feature.activity.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.activity.ActivityController
import com.team.digitaldetox.feature.activity.ActivityUiState
import com.team.digitaldetox.feature.activity.data.StepSensorStatus
import com.team.digitaldetox.feature.activity.domain.RewardPolicy
import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.Mission
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import java.util.Locale

/**
 * 미션 창 (Figma '미션' 팝업).
 * 탭 3개: 오늘의 미션(걸음 목표 + 오늘 3개 + 랜덤 뽑기) / 일반 미션(내가 정한 미션) / 달성 미션(오늘 끝낸 기록)
 */
@Composable
fun MissionListContent(
    state: ActivityUiState,
    policy: RewardPolicy,
    contentPadding: PaddingValues,
    onClose: () -> Unit,
    onStart: (Mission) -> Unit,
    onDrawRandom: () -> Unit,
    onAddCustom: (String, ActivityCategory, Int) -> Unit,
    onRemoveCustom: (String) -> Unit,
    onUnlockSleep: () -> Unit,
    onRequestStepPermission: () -> Unit,
    onClaimStepReward: () -> Unit,
    onAddTestSteps: () -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val startEnabled = state.canStartTimer
    val rewardText = "EXP ${policy.expMin}~${policy.expMax}"
    val coinText = "~${policy.coinBase}"

    MissionWindowFrame(
        contentPadding = contentPadding,
        title = "미션",
        // 미션 로고: Figma 클립보드(icon_mission_clipboard)가 들어오면 그것, 지금은 저장소의 icon_phone_check
        badgeIcons = listOf("icon_mission_clipboard", "icon_phone_check"),
        onClose = onClose
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TABS.forEachIndexed { index, label ->
                PixelTab(label, tab == index, Modifier.weight(1f)) { tab = index }
            }
        }

        TodaySummary(state, onUnlockSleep)

        when (tab) {
            0 -> {
                StepCard(state, rewardText, coinText, onRequestStepPermission, onClaimStepReward, onAddTestSteps)
                state.dailyMissions.forEach { mission ->
                    MissionRow(
                        mission = mission,
                        expText = rewardText,
                        coinText = coinText,
                        done = mission.id in state.completedTodayIds,
                        startEnabled = startEnabled,
                        onStart = { onStart(mission) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "랜덤 미션",
                        color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f)
                    )
                    PaperButton(if (state.randomMission == null) "뽑기" else "다시 뽑기", onClick = onDrawRandom)
                }
                val random = state.randomMission
                if (random == null) {
                    HintText("뽑기를 누르면 내용과 시간이 랜덤인 미션이 나와요.")
                } else {
                    MissionRow(
                        mission = random,
                        expText = rewardText,
                        coinText = coinText,
                        done = random.id in state.completedTodayIds,
                        startEnabled = startEnabled,
                        onStart = { onStart(random) }
                    )
                }
            }

            1 -> {
                PaperButton("+ 미션 추가", Modifier.fillMaxWidth()) { showAddDialog = true }
                if (state.customMissions.isEmpty()) {
                    HintText("하고 싶은 활동을 직접 미션으로 추가해 보세요.")
                } else {
                    state.customMissions.forEach { mission ->
                        MissionRow(
                            mission = mission,
                            expText = rewardText,
                            coinText = coinText,
                            done = false, // 내가 정한 미션은 반복 가능하므로 완료 표시를 하지 않음
                            startEnabled = startEnabled,
                            onStart = { onStart(mission) },
                            onDelete = { onRemoveCustom(mission.id) }
                        )
                    }
                }
            }

            else -> {
                if (state.todayCompletions.isEmpty()) {
                    HintText("아직 오늘 달성한 미션이 없어요. 미션을 시작해 보세요!")
                } else {
                    state.todayCompletions.forEach { CompletionRow(it) }
                }
            }
        }
    }

    if (showAddDialog) {
        AddCustomMissionDialog(
            policy = policy,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, category, minutes ->
                showAddDialog = false
                onAddCustom(title, category, minutes)
            }
        )
    }
}

private val TABS = listOf("오늘의 미션", "일반 미션", "달성 미션")

/** 오늘 받은 경험치·재화 + 취침 시간 잠금 안내 */
@Composable
private fun TodaySummary(state: ActivityUiState, onUnlockSleep: () -> Unit) {
    Column(Modifier.innerBox().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("오늘 ", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            ExpLabel("EXP +${state.todayReward.exp}")
            Spacer(Modifier.width(6.dp))
            LeafIcon()
            Text(
                " +${state.todayReward.coins} · 성공 ${state.todaySuccessCount}회",
                color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold
            )
        }
        if (state.isSleepTimeNow) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                PixelImage(R.drawable.icon_sleep, Modifier.width(32.dp).height(24.dp))
                Spacer(Modifier.width(6.dp))
                val w = state.sleepWindow
                val time = String.format(
                    Locale.KOREA, "%02d:%02d~%02d:%02d",
                    w.sleepHour, w.sleepMinute, w.wakeHour, w.wakeMinute
                )
                if (state.sleepUnlocked) {
                    Text(
                        "취침 시간($time)이지만 이번만 잠금을 풀었어요.",
                        color = DarkGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        "취침 시간($time)이라 미션이 잠겨 있어요.",
                        color = Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    PaperButton("잠금 풀기", onClick = onUnlockSleep)
                }
            }
        }
    }
}

/** 걸음 목표(7,000보) 카드: 진행 막대, 권한·센서 안내, 보상 받기 */
@Composable
private fun StepCard(
    state: ActivityUiState,
    expText: String,
    coinText: String,
    onRequestPermission: () -> Unit,
    onClaim: () -> Unit,
    onAddTestSteps: () -> Unit
) {
    val progress = (state.todaySteps.toFloat() / state.stepGoal).coerceIn(0f, 1f)
    Column(
        modifier = Modifier.rowBox().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionalPixelImage("icon_activity_walk", Modifier.size(28.dp)) {
                Text("👟", fontSize = 18.sp)
            }
            Spacer(Modifier.width(6.dp))
            Text("오늘 걸음", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text(
                String.format(Locale.KOREA, "%,d / %,d", state.todaySteps, state.stepGoal),
                color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Tan)
        ) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Green))
        }
        when (state.stepStatus) {
            StepSensorStatus.NEED_PERMISSION -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "걸음을 세려면 '신체 활동' 권한이 필요해요.",
                    color = HintInk, fontSize = 12.sp, modifier = Modifier.weight(1f)
                )
                PaperButton("권한 허용", onClick = onRequestPermission)
            }
            StepSensorStatus.NO_SENSOR -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "이 기기에는 걸음 센서가 없어요. (에뮬레이터 테스트용 버튼)",
                    color = HintInk, fontSize = 12.sp, modifier = Modifier.weight(1f)
                )
                PaperButton("+1,000", onClick = onAddTestSteps)
            }
            StepSensorStatus.COUNTING -> Unit
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpLabel(expText)
            Spacer(Modifier.width(6.dp))
            LeafIcon()
            Text(" $coinText", color = DarkGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            if (state.stepRewardClaimed) {
                Text("오늘 보상 받음 ✓", color = DarkGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
            } else {
                GreenButton("보상 받기", state.canClaimStepReward, onClick = onClaim)
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        color = HintInk, fontSize = 13.sp, textAlign = TextAlign.Center
    )
}

/** 활동 분류 아이콘. icon_activity_reading 같은 이미지가 들어오면 그 이미지, 없으면 글자 상자 */
@Composable
private fun ActivityIcon(category: ActivityCategory) {
    val name = when (category) {
        ActivityCategory.READING -> "icon_activity_reading"
        ActivityCategory.WALK -> "icon_activity_walk"
        ActivityCategory.EXERCISE -> "icon_activity_exercise"
        ActivityCategory.STUDY -> "icon_activity_study"
        ActivityCategory.HOBBY -> "icon_activity_hobby"
        ActivityCategory.REST -> "icon_activity_rest"
        ActivityCategory.ETC -> "icon_activity_etc"
    }
    OptionalPixelImage(name, Modifier.size(40.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF5D9B8))
                .border(2.dp, Edge, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(category.label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black)
        }
    }
}

/** 미션 한 줄: 아이콘 · 이름 · 시간 · 보상(경험치·재화) · 시작 */
@Composable
private fun MissionRow(
    mission: Mission,
    expText: String,
    coinText: String,
    done: Boolean,
    startEnabled: Boolean,
    onStart: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.rowBox().padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActivityIcon(mission.category)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(mission.title, color = Ink, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Black)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${mission.targetMinutes}분" + if (done) " · 오늘 완료 ✓" else "",
                    color = if (done) DarkGreen else Ink, fontSize = 12.sp
                )
                if (onDelete != null) {
                    Text(
                        "  삭제",
                        color = Color(0xFF9A5A32), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onDelete)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeafIcon()
                Text(coinText, color = DarkGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
            }
            ExpLabel(expText)
        }
        Spacer(Modifier.width(6.dp))
        GreenButton(if (done) "다시" else "시작", startEnabled, onClick = onStart)
    }
}

/** 달성 미션 한 줄: 아이콘 · 이름 · 결과 · 받은 보상 */
@Composable
private fun CompletionRow(completion: MissionCompletion) {
    val success = completion.outcome == MissionOutcome.SUCCESS
    Row(
        modifier = Modifier.rowBox().padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActivityIcon(completion.category)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(completion.missionTitle, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
            Text(
                if (completion.elapsedMinutes > 0) "${completion.outcome.label} · ${completion.elapsedMinutes}분"
                else completion.outcome.label,
                color = if (success) DarkGreen else Ink, fontSize = 12.sp
            )
        }
        if (success) {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LeafIcon()
                    Text("+${completion.reward.coins}", color = DarkGreen, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
                ExpLabel("EXP +${completion.reward.exp}")
            }
        } else {
            Text("보상 없음", color = HintInk, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PixelChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) Green else PaperLight)
            .border(2.dp, if (selected) DarkGreen else Color(0xFFD9B08A), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.White else Ink,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** 내가 정한 미션 추가 창. 목표 시간은 - / + 버튼으로 직접 조절 (회의 결정) */
@Composable
private fun AddCustomMissionDialog(
    policy: RewardPolicy,
    onDismiss: () -> Unit,
    onConfirm: (String, ActivityCategory, Int) -> Unit
) {
    // 한글 조합이 깨지지 않도록 입력 중에는 글자 수를 자르지 않고, 확인 버튼에서만 검사합니다.
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(ActivityCategory.HOBBY) }
    var minutes by rememberSaveable { mutableIntStateOf(20) }
    val tooLong = title.trim().length > ActivityController.MAX_TITLE_LENGTH
    val canAdd = title.isNotBlank() && !tooLong

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Paper,
        titleContentColor = Ink,
        textContentColor = Ink,
        title = { Text("내가 정한 미션 추가", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("미션 이름") },
                    singleLine = true,
                    isError = tooLong,
                    supportingText = {
                        Text("${title.trim().length} / ${ActivityController.MAX_TITLE_LENGTH}자")
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = DarkEdge,
                        unfocusedBorderColor = Edge,
                        focusedLabelColor = Ink,
                        unfocusedLabelColor = Edge,
                        cursorColor = Ink
                    )
                )
                Text("활동 종류", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ActivityCategory.entries.forEach { c ->
                        PixelChip(c.label, c == category) { category = c }
                    }
                }
                Text("목표 시간", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${minutes}분",
                    modifier = Modifier.fillMaxWidth(),
                    color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
                )
                // 1분 단위로 조절 (회의 의견). 길게 바꿀 때는 -5 / +5
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-policy.customBigStep, -policy.customMinuteStep, policy.customMinuteStep, policy.customBigStep)
                        .forEach { delta ->
                            val next = minutes + delta
                            PaperButton(
                                if (delta > 0) "+$delta" else "$delta",
                                Modifier.weight(1f),
                                enabled = next in policy.customMinMinutes..policy.customMaxMinutes
                            ) { minutes = next }
                        }
                }
                Text(
                    "${policy.customMinuteStep}분 단위 · ${policy.customMinMinutes}~${policy.customMaxMinutes}분",
                    modifier = Modifier.fillMaxWidth(),
                    color = HintInk, fontSize = 12.sp, textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            GreenButton("추가", canAdd) { onConfirm(title.trim(), category, minutes) }
        },
        dismissButton = {
            PaperButton("취소", onClick = onDismiss)
        }
    )
}