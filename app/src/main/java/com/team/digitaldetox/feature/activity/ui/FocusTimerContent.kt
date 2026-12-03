package com.team.digitaldetox.feature.activity.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
 * 처음에는 멈춘 상태로 열리고 '시작'을 눌러야 시간이 흐릅니다. 일시정지한 시간은 진행 시간에 들어가지 않습니다.
 * 시간은 시작 시각(elapsedRealtime) 기준으로 계산하므로 화면 회전이나 잠시 홈 이동에도 틀어지지 않습니다.
 */
@Composable
fun FocusTimerContent(
    running: ActivityPage.Running,
    policy: RewardPolicy,
    contentPadding: PaddingValues,
    elapsedMillis: () -> Long,
    isTargetReached: () -> Boolean,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    onTargetReached: () -> Unit
) {
    val mission = running.mission
    var elapsed by remember { mutableLongStateOf(elapsedMillis()) }
    val currentOnTargetReached by rememberUpdatedState(onTargetReached)

    // 시작·일시정지·초기화로 상태가 바뀔 때마다 다시 계산하고, 흐르는 동안에는 0.25초마다 갱신합니다.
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
    val pausedWithProgress = !running.isTicking && elapsed > 0L

    MissionWindowFrame(contentPadding = contentPadding, title = "타이머",centered = true, onClose = onClose) {
        // 미션 이름 표
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                mission.title,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(PaperLight)
                    .border(2.dp, DarkEdge, RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black
            )
        }

        // 알람 시계 + 큰 남은 시간
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OptionalPixelImage("icon_alarm_clock", Modifier.size(68.dp)) {
                DrawnClock(progress, Modifier.size(60.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                formatMillis(remaining),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFEAF2D2))
                    .border(3.dp, DarkEdge, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                color = Ink, fontSize = 46.sp, fontWeight = FontWeight.Black
            )
        }

        // 진행 막대
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Tan)
        ) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Green))
        }

        // 초기화 / 시작 / 일시정지
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperButton("초기화", Modifier.weight(1f), enabled = elapsed > 0L, onClick = onReset)
            GreenButton(
                if (pausedWithProgress) "계속" else "시작",
                enabled = !running.isTicking,
                modifier = Modifier.weight(1f),
                onClick = onStart
            )
            PaperButton("일시정지", Modifier.weight(1f), enabled = running.isTicking, onClick = onPause)
        }

        Text(
            "목표 ${mission.targetMinutes}분 · 진행 ${elapsedMinutes}분",
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        Text(
            if (!running.isTicking && elapsed == 0L) "'시작'을 누르면 타이머가 시작돼요."
            else "목표 시간을 채우면 경험치(${policy.expMin}~${policy.expMax})와 재화(~${policy.coinBase})를 받아요.\n중간에 그만두면 보상이 없어요.",
            modifier = Modifier.fillMaxWidth(),
            color = HintInk, fontSize = 13.sp, textAlign = TextAlign.Center
        )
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