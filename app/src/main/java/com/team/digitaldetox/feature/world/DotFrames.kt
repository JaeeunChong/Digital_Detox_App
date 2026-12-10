package com.team.digitaldetox.feature.world

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R

/**
 * Draws the cream pixel-art panel (world_notice_panel) behind the content: brown dotted border,
 * rounded corners drawn [corner] wide. A small piece such as the leaf counter takes a smaller
 * corner; the corners on both sides must fit in its height.
 */
@Composable
internal fun Modifier.dotPanel(corner: Dp = PanelCorner): Modifier =
    slicedBackground(
        ImageBitmap.imageResource(R.drawable.world_notice_panel),
        if (corner == PanelCorner) PanelSlices else Slices.nine(785, 524, inset = 100, scale = corner / 100)
    )

/**
 * Green pixel-art plate (world_notice_title) as a button with [text] on it. When not [enabled]
 * it is faded and does nothing.
 */
@Composable
internal fun DotButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fontSize: TextUnit = 18.sp
) {
    Box(
        modifier = modifier
            .height(TitleHeight)
            .alpha(if (enabled) 1f else 0.45f)
            .slicedBackground(ImageBitmap.imageResource(R.drawable.world_notice_title), PlateSlices)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = CardInk, fontSize = fontSize, fontWeight = FontWeight.Black)
    }
}

/** Corner width of [PanelSlices]. */
private val PanelCorner: Dp = 26.dp
