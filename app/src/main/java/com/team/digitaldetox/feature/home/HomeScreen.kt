
package com.team.digitaldetox.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(
    onUsageClick: () -> Unit,
    onActivityClick: () -> Unit,
    onWorldClick: () -> Unit,
    onInteractionClick: () -> Unit,
    onShopClick: () -> Unit,
    onRecordClick: () -> Unit,
    onAchievementClick: () -> Unit,
    onPedometerClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Digital Detox",
            style = MaterialTheme.typography.headlineMedium
        )

        Text("공통 개발 환경 테스트")

        // A. 디지털 디톡스
        Button(onClick = onUsageClick) {
            Text("A. 디지털 디톡스")
        }

        // B. 활동 및 미션
        Button(onClick = onActivityClick) {
            Text("B. 활동 및 미션")
        }

        // C. 마을 성장
        Button(onClick = onWorldClick) {
            Text("C. 마을 성장")
        }

        // D. 캐릭터 상호작용
        Button(onClick = onInteractionClick) {
            Text("D. 캐릭터 상호작용")
        }

        // E. 상점 - 팀원 #22 PR
        Button(onClick = onShopClick) {
            Text("E. 상점")
        }

        // J. 기록 - 내 기능
        Button(onClick = onRecordClick) {
            Text("J. 기록")
        }

        // K. 업적 - 내 기능
        Button(onClick = onAchievementClick) {
            Text("K. 업적")
        }

        // P. 만보기 테스트 - 내 기능
        Button(onClick = onPedometerClick) {
            Text("P. 만보기 테스트")
        }
    }
}
