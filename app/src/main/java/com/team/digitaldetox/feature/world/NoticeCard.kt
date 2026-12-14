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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R

/**
 * Card for a level-up, a land opening or upgrade, or a resident's gift: a cream panel with the
 * notice lines. A level-up has the "Level up" picture above the panel and the new level inside
 * it; the others have their title on a green plate over the panel's top edge, and a gift shows
 * its picture above the lines. A sprout sits on the corner.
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
                    .slicedBackground(panel, PanelSlices)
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
                    Text(keepWords(notice.title), color = CardInk, fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                }
                notice.imageRes?.let {
                    Image(
                        bitmap = ImageBitmap.imageResource(it),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        filterQuality = FilterQuality.None
                    )
                }
                notice.lines.forEach {
                    Text(keepWords(it), color = CardInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                // The level-up and gift cards close by themselves, so only the others say how to close them.
                if (notice.kind == NoticeKind.Opened || notice.kind == NoticeKind.Upgraded) {
                    Text("눌러서 닫기", color = CardInk.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            if (!isLevelUp) {
                val plate = ImageBitmap.imageResource(R.drawable.world_notice_title)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .height(TitleHeight)
                        .slicedBackground(plate, PlateSlices)
                        .padding(horizontal = 30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        keepWords(notice.title),
                        color = CardInk,
                        fontSize = if (notice.title.length > 12) 16.sp else 20.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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

/** Dark brown of the pictures' outlines, used for the card text. */
internal val CardInk = Color(0xFF4B260E)

private val CardMaxWidth: Dp = 320.dp
internal val TitleHeight: Dp = 44.dp

/** world_notice_panel (785 × 524): corners of 100 pixels, drawn 26 dp wide. */
internal val PanelSlices = Slices.nine(785, 524, inset = 100, scale = 0.26.dp)

/** world_notice_title (968 × 190): end caps of 70 pixels, drawn 16 dp wide on the 44 dp plate. */
internal val PlateSlices = Slices.three(968, 190, cap = 70, scale = (16.0 / 70).dp)

/** Width ÷ height of world_notice_levelup and world_notice_sprout. */
private const val LevelUpRatio = 960f / 255f
private const val SproutRatio = 215f / 138f
