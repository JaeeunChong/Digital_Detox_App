package com.team.digitaldetox.feature.activity.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.feature.activity.ActivityPage
import com.team.digitaldetox.feature.activity.domain.FocusTimerJudge
import com.team.digitaldetox.feature.activity.domain.RewardPolicy
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * 타이머 창 (Figma '타이머' 팝업).
 * 처음에는 멈춘 상태로 열리고 '시작'을 눌러야 시간이 흐릅니다. (회의 결정: 일시정지 없음)
 * 5분이 지나면 '완료'로 목표 시간 전에도 성공 처리할 수 있습니다. 목표 시간을 채우면 자동으로 성공합니다.
 * 시간은 시작 시각(elapsedRealtime) 기준으로 계산하므로 화면 회전이나 잠시 홈 이동에도 틀어지지 않습니다.
 */
@Composable
fun FocusTimerContent(
    running: ActivityPage.Running,
    policy: RewardPolicy,
    /** 타이머 중 써도 되는 앱 이름 (예: 캘린더, 메모, 파일) */
    allowedAppLabels: List<String>,
    /** '사용 정보 접근' 권한이 있어 허용 앱 확인이 되는지 */
    canCheckApps: Boolean,
    onOpenUsageSettings: () -> Unit,
    contentPadding: PaddingValues,
    elapsedMillis: () -> Long,
    isTargetReached: () -> Boolean,
    onStart: () -> Unit,
    /** '완료' 버튼: 5분이 지나면 목표 전이라도 성공으로 끝냄 */
    onComplete: () -> Unit,
    onClose: () -> Unit,
    onTargetReached: () -> Unit
) {
    val mission = running.mission
    var elapsed by remember { mutableLongStateOf(elapsedMillis()) }
    val currentOnTargetReached by rememberUpdatedState(onTargetReached)

    // 시작·계속으로 상태가 바뀔 때마다 다시 계산하고, 흐르는 동안에는 0.25초마다 갱신합니다.
    LaunchedEffect(running) {
        elapsed = elapsedMillis()
        while (running.isTicking) {
            if (isTargetReached()) {
                currentOnTargetReached()
                break
            }
            delay(TICK_MILLIS)
            elapsed = elapsedMillis()
        }
    }

    val targetMillis = mission.targetMinutes * FocusTimerJudge.MILLIS_PER_MINUTE
    val remaining = (targetMillis - elapsed).coerceAtLeast(0L)
    val progress = if (targetMillis == 0L) 1f else (elapsed.toFloat() / targetMillis).coerceIn(0f, 1f)
    val elapsedMinutes = (elapsed / FocusTimerJudge.MILLIS_PER_MINUTE).toInt()

    MissionWindowFrame(
        contentPadding = contentPadding,
        title = "타이머",
        badgeImage = "mission_title_timer", // 디자이너 '타이머' 배지 (없으면 글자 배지)
        badgeIcons = listOf("icon_alarm_clock"),
        showSprout = true,
        centered = true,
        onClose = onClose
    ) {
        // 미션 이름 표 (Figma 처럼 가로로 넓고 큼직하게)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                mission.title,
                modifier = Modifier
                    .widthIn(min = 220.dp)
                    .skinOr(
                        rememberSkin("mission_name_plate"), // 디자이너 이름 표 (글자 없는 연두색 바)
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(PaperLight)
                            .border(3.dp, DarkEdge, RoundedCornerShape(18.dp))
                    )
                    .padding(horizontal = 32.dp, vertical = 10.dp),
                color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center, maxLines = 2
            )
        }

        // 알람 시계 + 큰 남은 시간
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OptionalPixelImage("icon_alarm_clock", Modifier.size(76.dp)) {
                DrawnClock(progress, Modifier.size(60.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                formatMillis(remaining),
                modifier = Modifier
                    .skinOr(
                        rememberSkin("mission_time_box"), // 디자이너 시간 칸 (글자 없는 연두색 칸)
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFEAF2D2))
                            .border(3.dp, DarkEdge, RoundedCornerShape(14.dp))
                    )
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                color = Ink, fontSize = 46.sp, fontWeight = FontWeight.Black
            )
        }

        // 진행 막대
        PixelProgressBar(progress)

        // 버튼 2개 (회의 결정: 초기화·일시정지 없음)
        // 왼쪽 버튼: 시작 전 = 시작 → 흐르는 중 = 종료
        //   (휴대폰을 껐다 켜서 멈춘 채 돌아온 경우에만 '계속'이 나옴)
        // 오른쪽 버튼: 완료 — 진행 5분이 지나야 누를 수 있음 (회의 결정: 바로 완료 악용 방지)
        // 종료 = X 와 같음: 진행 시간이 있으면 '그만둘까요?' 확인 창
        val notStarted = !running.isTicking && elapsed == 0L
        val completeAtMillis = minOf(policy.minCompleteMinutes, mission.targetMinutes) * FocusTimerJudge.MILLIS_PER_MINUTE
        val canComplete = !notStarted && elapsed >= completeAtMillis
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                running.isTicking -> ImageButton("mission_btn_stop", enabled = true, modifier = Modifier.weight(1f), onClick = onClose) {
                    PaperButton("종료", Modifier.fillMaxWidth(), onClick = onClose)
                }
                notStarted -> ImageButton("mission_btn_start", enabled = true, modifier = Modifier.weight(1f), onClick = onStart) {
                    GreenButton("시작", true, Modifier.fillMaxWidth(), onClick = onStart)
                }
                else -> ImageButton("mission_btn_resume", enabled = true, modifier = Modifier.weight(1f), onClick = onStart) {
                    GreenButton("계속", true, Modifier.fillMaxWidth(), onClick = onStart)
                }
            }
            ImageButton("mission_btn_complete", enabled = canComplete, modifier = Modifier.weight(1f), onClick = onComplete) {
                GreenButton("완료", canComplete, Modifier.fillMaxWidth(), onClick = onComplete)
            }
        }

        Text(
            "목표 ${mission.targetMinutes}분 · 진행 ${elapsedMinutes}분",
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        val completeMinutes = completeAtMillis / FocusTimerJudge.MILLIS_PER_MINUTE
        Text(
            when {
                notStarted -> "'시작'을 누르면 타이머가 시작돼요.\n${completeMinutes}분이 지나면 '완료'를 누를 수 있어요."
                !canComplete -> "${formatMillis(completeAtMillis - elapsed)} 뒤부터 '완료'를 누를 수 있어요.\n'종료'로 그만두면 보상이 없어요."
                else -> "다 했으면 '완료'를 눌러 주세요. 목표 시간을 채우면 자동으로 완료돼요.\n완료하면 경험치(${policy.expMin}~${policy.expMax})와 재화(~${policy.coinBase})를 받아요."
            },
            modifier = Modifier.fillMaxWidth(),
            color = HintInk, fontSize = 13.sp, textAlign = TextAlign.Center
        )

        // 허용 앱 안내 (회의 결정: 타이머 중에는 허용한 앱만)
        Column(
            modifier = Modifier.innerBox().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "타이머 중 써도 되는 앱: " + allowedAppLabels.ifEmpty { listOf("없음") }.joinToString(" · "),
                color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "다른 앱을 쓰면 미션이 '다른 앱 사용'으로 끝나고 보상이 없어요.",
                color = HintInk, fontSize = 12.sp
            )
            if (!canCheckApps) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "확인하려면 '사용 정보 접근' 권한이 필요해요.",
                        color = Warn, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    PaperButton("권한 설정", onClick = onOpenUsageSettings)
                }
            }
        }
    }
}

/** icon_alarm_clock 이미지가 없을 때 Canvas 로 그리는 간단한 시계. 분침이 진행률만큼 돕니다. */
@Composable
private fun DrawnClock(progress: Float, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(Color(0xFFFFE08A), radius = r)
        drawCircle(DarkEdge, radius = r, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, radius = r * 0.72f)
        val angle = Math.toRadians((progress * 360f - 90f).toDouble())
        val hand = r * 0.6f
        drawLine(
            DarkEdge, c,
            Offset(c.x + (cos(angle) * hand).toFloat(), c.y + (sin(angle) * hand).toFloat()),
            strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round
        )
        drawLine(DarkEdge, c, Offset(c.x, c.y - r * 0.35f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(DarkEdge, radius = 3.dp.toPx(), center = c)
    }
}

private const val TICK_MILLIS = 250L

private fun formatMillis(millis: Long): String {
    // 남은 시간은 올림으로 표시해 '00:00'이 목표 도달 시점과 일치하도록 합니다.
    val totalSeconds = (millis + 999) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.KOREA, "%02d:%02d", minutes, seconds)
}