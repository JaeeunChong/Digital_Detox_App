package com.team.digitaldetox.feature.world

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.team.digitaldetox.R

/**
 * The four tabs of the bottom bar.
 *
 * @property label Name of the tab, written on its button and read out by screen readers.
 * @property buttonRes Pixel-art button: a yellow plate with the icon and the name.
 */
enum class VillageTab(val label: String, @DrawableRes val buttonRes: Int) {
    Mission("미션", R.drawable.world_nav_mission),
    Shop("상점", R.drawable.world_nav_shop),
    Achievement("업적", R.drawable.world_nav_trophy),
    Record("기록", R.drawable.world_nav_chart)
}

/**
 * Wooden pixel-art bar at the bottom of the village with four tabs. The bar keeps the
 * picture's ratio, so its pixels stay square on every screen width. Each tab is a yellow
 * button; the chosen tab, and a tab while it is pressed, sinks a little and darkens.
 *
 * @param selected The tab whose screen is open, or null when none is (the village itself).
 * @param onSelect Called with the tapped tab.
 */
@Composable
fun VillageNavBar(
    selected: VillageTab?,
    onSelect: (VillageTab) -> Unit,
    modifier: Modifier = Modifier,
    showAchievementDot: Boolean = false
) {
    val bar = ImageBitmap.imageResource(R.drawable.world_nav_bar)
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(bar.width.toFloat() / bar.height)) {
        // One cell of the bar picture (80 × 18 cells), used for the padding around the tabs.
        val cell = maxWidth / BarCells
        Image(bitmap = bar, contentDescription = null, modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None)
        Row(
            Modifier.fillMaxSize().padding(horizontal = cell * 2, vertical = cell * 2),
            horizontalArrangement = Arrangement.spacedBy(cell)
        ) {
            VillageTab.entries.forEach { tab ->
                NavTab(
                    tab,
                    isSelected = tab == selected,
                    showNewDot = tab == VillageTab.Achievement && showAchievementDot,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NavTab(
    tab: VillageTab,
    isSelected: Boolean,
    showNewDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lit = isSelected || pressed
    Box(
        modifier
            .fillMaxHeight()
            .semantics { selected = isSelected }
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = ImageBitmap.imageResource(tab.buttonRes),
            contentDescription = tab.label,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val scale = if (lit) PressedScale else 1f
                scaleX = scale
                scaleY = scale
            },
            contentScale = ContentScale.Fit,
            // The button pictures are finer than the bar's cells, so they are scaled smoothly.
            colorFilter = if (lit) PressedTint else null
        )
        if (showNewDot) {
            Box(
                Modifier.align(Alignment.TopEnd)
                    .offset(x = (-8).dp, y = 2.dp)
                    .size(12.dp)
                    .background(Color(0xFFE54338), CircleShape)
                    .border(1.5.dp, Color(0xFFFFEAB6), CircleShape)
            )
        }
    }
}

/** Size of a pressed or chosen button, as a fraction of its normal size. */
private const val PressedScale = 0.92f

/** Shade over a pressed or chosen button. */
private val PressedTint = ColorFilter.tint(Color(0xFFD8C8B0), BlendMode.Modulate)

/**
 * Space the bar takes at the bottom of the village (without the system navigation bar), so
 * the panels there can stand above it. Matches the margins [WorldScreen] gives the bar.
 */
@Composable
internal fun villageNavBarSpace(): Dp {
    val width = LocalConfiguration.current.screenWidthDp.dp - NavBarSide * 2
    return width * BarCellsHigh / BarCells + NavBarBottom
}

/** Margin on each side of the bar. */
internal val NavBarSide = 12.dp

/** Margin under the bar. */
internal val NavBarBottom = 8.dp

/** Height of the bar picture in cells. */
private const val BarCellsHigh = 18

/** Width of the bar picture in cells. */
private const val BarCells = 80
