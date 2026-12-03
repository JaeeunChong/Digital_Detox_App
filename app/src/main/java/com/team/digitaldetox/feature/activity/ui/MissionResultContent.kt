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
 * result_success / result_stopped 이미지가 들어오면 그 이미지, 없으면 체크 이미지를 씁니다.
 */
@Composable
fun MissionResultContent(
    completion: MissionCompletion,
    contentPadding: PaddingValues,
    onDone: () -> Unit
) {
    val success = completion.outcome == MissionOutcome.SUCCESS

    MissionWindowFrame(contentPadding = contentPadding, title = "결과",centered = true, onClose = onDone) {
        OptionalPixelImage(
            if (success) "result_success" else "result_stopped",
            Modifier.align(Alignment.CenterHorizontally).size(96.dp)
        ) {
            PixelImage(
                if (success) R.drawable.check_filled else R.drawable.check_empty,
                Modifier.size(88.dp)
            )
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
            modifier = Modifier.innerBox().padding(horizontal = 14.dp, vertical = 12.dp),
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
                else -> "목표 시간 전에 그만둬서 보상을 받지 못했어요."
            },
            modifier = Modifier.fillMaxWidth(),
            color = Ink, fontSize = 14.sp, textAlign = TextAlign.Center
        )

        GreenButton("미션 목록으로", true, Modifier.fillMaxWidth(), onClick = onDone)
    }
}