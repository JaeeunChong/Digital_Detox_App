package com.team.digitaldetox.feature.world

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.team.digitaldetox.R

/**
 * The four tabs of the bottom bar.
 *
 * @property label Name under the icon.
 * @property iconRes Pixel-art icon.
 */
enum class VillageTab(val label: String, @DrawableRes val iconRes: Int) {
    Mission("미션", R.drawable.world_nav_mission),
    Shop("상점", R.drawable.shop_icon_stall),
    Achievement("업적", R.drawable.world_nav_trophy),
    Record("기록", R.drawable.world_nav_chart)
}

/**
 * Wooden pixel-art bar at the bottom of the village with four tabs. The bar keeps the
 * picture's ratio, so its pixels stay square on every screen width. The chosen tab, and a
 * tab while it is pressed, stands on a yellow plate.
 *
 * @param selected The tab whose screen is open, or null when none is (the village itself).
 * @param onSelect Called with the tapped tab.
 */
@Composable
fun VillageNavBar(selected: VillageTab?, onSelect: (VillageTab) -> Unit, modifier: Modifier = Modifier) {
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
                NavTab(tab, isSelected = tab == selected, cell = cell, onClick = { onSelect(tab) }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NavTab(tab: VillageTab, isSelected: Boolean, cell: Dp, onClick: () -> Unit, modifier: Modifier) {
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
        if (lit) {
            Image(bitmap = ImageBitmap.imageResource(R.drawable.world_nav_selected), contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Image(bitmap = ImageBitmap.imageResource(tab.iconRes), contentDescription = null,
                modifier = Modifier.size(cell * 7), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
            OutlinedLabel(tab.label, dark = lit, size = (cell.value * 3.2f).sp)
        }
    }
}

/** Bold label: white with a dark brown outline on the wood, plain dark brown on the yellow plate. */
@Composable
private fun OutlinedLabel(text: String, dark: Boolean, size: androidx.compose.ui.unit.TextUnit) {
    val style = TextStyle(fontSize = size, fontWeight = FontWeight.ExtraBold)
    if (dark) {
        Text(text, style = style, color = NavInk)
    } else {
        Box {
            Text(text, style = style.copy(drawStyle = Stroke(width = 6f)), color = NavInk)
            Text(text, style = style, color = Color.White)
        }
    }
}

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

/** The outline brown of the pixel art. */
private val NavInk = Color(0xFF482D22)
