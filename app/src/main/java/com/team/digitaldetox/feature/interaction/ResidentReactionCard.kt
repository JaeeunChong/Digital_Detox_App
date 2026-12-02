package com.team.digitaldetox.feature.interaction

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.team.digitaldetox.R
import java.time.LocalDate
import kotlinx.coroutines.delay

internal enum class Resident(
    val displayName: String,
    @get:DrawableRes val imageRes: Int,
    val reward: String,
    val greeting: String,
    val rewardLine: String,
) {
    BIRD("새", R.drawable.resident_bird, "재화 20", "안녕! 오늘 네게 줄 선물을 가져왔어.",
        "날아다니며 모은 재화야. 받아 줘!"),
    SQUIRREL("다람쥐", R.drawable.resident_squirrel, "아이템 · 도토리", "도토리 창고에 가볼래?",
        "도토리 창고에 숨겨 둔 선물이야!"),
    RABBIT("토끼", R.drawable.resident_rabbit, "사용자 경험치 12", "깡충! 오늘도 만나서 반가워.",
        "오늘의 선물이야. 경험치를 받아 줘!"),
}

@Composable
internal fun ResidentReactionCard(resident: Resident) {
    val context = LocalContext.current
    // Demo receipts are stored independently of the team's shared reward data.
    val receipts = remember(context) {
        context.getSharedPreferences("resident_gift_demo", Context.MODE_PRIVATE)
    }
    val key = resident.name
    var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var lastClaim by remember(receipts, key) {
        mutableLongStateOf(receipts.getLong(key, Long.MIN_VALUE))
    }
    val canClaim = lastClaim < today

    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now().toEpochDay()
            delay(1_000)
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(
                    painter = painterResource(resident.imageRes),
                    contentDescription = null,
                    modifier = Modifier
                        .size(80.dp)
                        .clickable(
                            enabled = canClaim,
                            role = Role.Button,
                            onClickLabel = "${resident.displayName}의 선물 받기",
                        ) {
                            val claimDay = LocalDate.now().toEpochDay()
                            today = claimDay
                            if (receipts.getLong(key, Long.MIN_VALUE) < claimDay) {
                                receipts.edit().putLong(key, claimDay).apply()
                            }
                            lastClaim = receipts.getLong(key, Long.MIN_VALUE)
                        },
                )
                Text(resident.displayName, style = MaterialTheme.typography.titleMedium)
            }
            Text(if (canClaim) resident.greeting else resident.rewardLine)
            Text(if (canClaim) "오늘의 선물 받기" else "오늘 받은 선물 · ${resident.reward}")
        }
    }
}
