package com.team.digitaldetox.feature.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R

/**
 * Card for a level-up, a land opening or a land upgrade: a cream panel with the notice lines.
 * A level-up has the "Level up" picture above the panel and the new level inside it; the other
 * two have their title on a green plate over the panel's top edge. A sprout sits on the corner.
 */
@Composable
internal fun NoticeCard(notice: VillageNotice, modifier: Modifier = Modifier) {
    val isLevelUp = notice.kind == NoticeKind.LevelUp
    Column(
        modifier = modifier.widthIn(max = CardMaxWidth).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isLevelUp) {
            Image(
                painter = painterResource(R.drawable.world_notice_levelup),
                contentDescription = "레벨 업",
                modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(LevelUpRatio)
            )
        }
        Box(Modifier.fillMaxWidth()) {
            val panel = ImageBitmap.imageResource(R.drawable.world_notice_panel)
            Column(
                modifier = Modifier
                    // Room for the title plate, which hangs over the panel's top edge.
                    .padding(top = if (isLevelUp) 0.dp else TitleHeight / 2)
                    .fillMaxWidth()
                    .drawBehind { drawNineSlice(panel, PanelSourceInset, PanelInset.toPx()) }
                    .padding(
                        start = 24.dp,
                        end = 24.dp,
                        top = if (isLevelUp) 18.dp else TitleHeight / 2 + 14.dp,
                        bottom = 18.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isLevelUp) {
                    Text(notice.title, color = CardInk, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                }
                notice.lines.forEach {
                    Text(it, color = CardInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                // The level-up card closes by itself, so only the others say how to close them.
                if (!isLevelUp) {
                    Text("눌러서 닫기", color = CardInk.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (!isLevelUp) {
                val plate = ImageBitmap.imageResource(R.drawable.world_notice_title)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .height(TitleHeight)
                        .drawBehind { drawThreeSlice(plate, TitleSourceCap, TitleCap.toPx()) }
                        .padding(horizontal = 30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(notice.title, color = CardInk, fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
            }
            Image(
                painter = painterResource(R.drawable.world_notice_sprout),
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = if (isLevelUp) (-20).dp else 2.dp)
                    .width(44.dp)
                    .aspectRatio(SproutRatio)
            )
        }
    }
}

/**
 * Draws [image] over the whole area, keeping its corners ([sourceInset] pixels of the image,
 * drawn [inset] pixels wide) and stretching only its edges and middle, so the rounded border
 * keeps its shape at any size.
 */
private fun DrawScope.drawNineSlice(image: ImageBitmap, sourceInset: Int, inset: Float) {
    val sx = intArrayOf(0, sourceInset, image.width - sourceInset, image.width)
    val sy = intArrayOf(0, sourceInset, image.height - sourceInset, image.height)
    val dx = floatArrayOf(0f, inset, size.width - inset, size.width)
    val dy = floatArrayOf(0f, inset, size.height - inset, size.height)
    for (row in 0..2) for (col in 0..2) {
        drawPart(image, sx[col], sy[row], sx[col + 1], sy[row + 1], dx[col], dy[row], dx[col + 1], dy[row + 1])
    }
}

/** Like [drawNineSlice], but only in width: the two end caps keep their shape, the middle stretches. */
private fun DrawScope.drawThreeSlice(image: ImageBitmap, sourceCap: Int, cap: Float) {
    val sx = intArrayOf(0, sourceCap, image.width - sourceCap, image.width)
    val dx = floatArrayOf(0f, cap, size.width - cap, size.width)
    for (col in 0..2) drawPart(image, sx[col], 0, sx[col + 1], image.height, dx[col], 0f, dx[col + 1], size.height)
}

/** Draws the image part from (sx0, sy0) to (sx1, sy1) into the area from (dx0, dy0) to (dx1, dy1). */
private fun DrawScope.drawPart(
    image: ImageBitmap,
    sx0: Int, sy0: Int, sx1: Int, sy1: Int,
    dx0: Float, dy0: Float, dx1: Float, dy1: Float
) {
    // Whole pixels, rounded the same way on both sides, so the parts meet without gaps.
    val left = Math.round(dx0)
    val top = Math.round(dy0)
    val w = Math.round(dx1) - left
    val h = Math.round(dy1) - top
    if (w <= 0 || h <= 0) return
    drawImage(
        image = image,
        srcOffset = IntOffset(sx0, sy0),
        srcSize = IntSize(sx1 - sx0, sy1 - sy0),
        dstOffset = IntOffset(left, top),
        dstSize = IntSize(w, h)
    )
}

/** Dark brown of the pictures' outlines, used for the card text. */
private val CardInk = Color(0xFF4B260E)

private val CardMaxWidth: Dp = 320.dp
private val TitleHeight: Dp = 44.dp

/** Corner of world_notice_panel in image pixels, and how wide it is drawn. */
private const val PanelSourceInset = 100
private val PanelInset: Dp = 26.dp

/** End cap of world_notice_title in image pixels, and how wide it is drawn. */
private const val TitleSourceCap = 70
private val TitleCap: Dp = 16.dp

/** Width ÷ height of world_notice_levelup and world_notice_sprout. */
private const val LevelUpRatio = 960f / 255f
private const val SproutRatio = 215f / 138f
