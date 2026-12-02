package com.team.digitaldetox.feature.shop

import androidx.compose.runtime.Composable
import com.team.digitaldetox.ui.components.PlaceholderScreen

/**
 * E. Shop screen, reached from the "E. 상점" button on the test home.
 *
 * For now it is a placeholder, like the A–D screens were at the start. The shop itself
 * (buying items with leaves, the storage box for residents' gifts) is built in later PRs.
 *
 * @param onBack Returns to the test home.
 */
@Composable
fun ShopScreen(onBack: () -> Unit) {
    PlaceholderScreen(
        title = "E. 상점",
        description = "상점 화면을 준비하고 있어요. 나뭇잎으로 아이템을 사고, 주민이 준 선물은 보관함에 모일 예정입니다.",
        onBack = onBack
    )
}
