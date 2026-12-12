package com.team.digitaldetox.feature.activity.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.activity.model.MissionCompletion
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionType

/**
 * 결과 창 (타이머가 끝났을 때, 걸음 보상을 받았을 때).
 * 결과 로고: B 전용 이미지 result_success / result_stopped / result_gave_up 을 쓰고,
 * 이미지가 없으면 저장소의 achievement_03(메달)과 world_icon_lock(자물쇠)을 씁니다.
 */
@Composable
fun MissionResultContent(
    completion: MissionCompletion,
    contentPadding: PaddingValues,
    onDone: () -> Unit
) {
    val success = completion.outcome == MissionOutcome.SUCCESS

    // 제목 배지: 디자이너의 글자 없는 배지(mission_title_blank) 위에 '결과'를 씀
    MissionWindowFrame(contentPadding = contentPadding, title = "결과", showSprout = true, centered = true, onClose = onDone) {
        // 결과 로고: 성공 = 메달(result_success), 다른 앱 사용 = 휴대폰 금지(result_stopped),
        // 중간 종료 = 모래시계(result_gave_up). 이미지가 없으면 저장소의 메달·자물쇠 / 그림 없음
        when (completion.outcome) {
            MissionOutcome.SUCCESS -> OptionalPixelImage(
                "result_success",
                Modifier.align(Alignment.CenterHorizontally).size(96.dp)
            ) {
                PixelImage(R.drawable.achievement_03, Modifier.size(88.dp))
            }
            MissionOutcome.USED_OTHER_APP -> OptionalPixelImage(
                "result_stopped",
                Modifier.align(Alignment.CenterHorizontally).size(96.dp)
            ) {
                PixelImage(R.drawable.world_icon_lock, Modifier.size(80.dp))
            }
            MissionOutcome.GAVE_UP -> OptionalPixelImage(
                "result_gave_up",
                Modifier.align(Alignment.CenterHorizontally).size(96.dp)
            ) {}
        }
        Text(
            if (completion.type == MissionType.STEPS) "걸음 목표 달성" else completion.outcome.label,
            modifier = Modifier.fillMaxWidth(),
            color = if (success) DarkGreen else Ink,
            fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
        )
        Text(
            completion.missionTitle,
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )

        Column(
            modifier = Modifier.resultBox().padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (completion.type != MissionType.STEPS) {
                Text("진행 시간 ${completion.elapsedMinutes}분", color = Ink, fontSize = 15.sp)
            }
            if (success) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExpLabel("EXP +${completion.reward.exp}")
                    Spacer(Modifier.width(10.dp))
                    LeafIcon(Modifier.size(20.dp))
                    Text(
                        " +${completion.reward.coins}",
                        color = DarkGreen, fontSize = 20.sp, fontWeight = FontWeight.Black
                    )
                }
            } else {
                Text("보상 없음", color = HintInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            when {
                completion.type == MissionType.STEPS -> "오늘 걸음 목표를 채웠어요!"
                success -> "목표 시간을 채웠어요!"
                completion.outcome == MissionOutcome.USED_OTHER_APP ->
                    "타이머 중에 허용하지 않은 앱(${completion.usedAppLabel ?: "다른 앱"})을 사용해서 보상을 받지 못했어요."
                else -> "목표 시간 전에 그만둬서 보상을 받지 못했어요."
            },
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 14.sp, textAlign = TextAlign.Center
        )

        GreenButton("미션 목록으로", true, Modifier.fillMaxWidth(), onClick = onDone)
    }
}