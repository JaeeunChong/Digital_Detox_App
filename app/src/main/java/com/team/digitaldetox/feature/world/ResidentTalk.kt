package com.team.digitaldetox.feature.world

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopTab

/**
 * Talk window that opens when a resident with a gift ready is tapped: its name on a plate, its
 * picture, a speech bubble with one of its [ResidentKind.talks], and a button to take the gift.
 * The button calls [onTake]; tapping outside the window calls [onClose] and leaves the gift.
 */
@Composable
internal fun ResidentTalk(kind: ResidentKind, onTake: () -> Unit, onClose: () -> Unit) {
    // A new line each time the window opens, kept while it stays open.
    val line = remember(kind) { kind.talks.random() }
    val resident = remember(kind) { ShopCatalog.itemsFor(ShopTab.Resident).first { it.id == kind.id } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TalkDim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "닫기",
                onClick = onClose
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                // Taps on the window itself do not close it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
        ) {
            Column(
                modifier = Modifier
                    .padding(top = TitleHeight / 2)
                    .fillMaxWidth()
                    .slicedBackground(ImageBitmap.imageResource(R.drawable.world_notice_panel), PanelSlices)
                    .padding(start = 16.dp, end = 16.dp, top = TitleHeight / 2 + 12.dp, bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(PortraitSize)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PortraitBack)
                            .border(2.dp, CardInk, RoundedCornerShape(6.dp))
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = ImageBitmap.imageResource(resident.imageRes),
                            contentDescription = null,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = PortraitSize)
                            .slicedBackground(ImageBitmap.imageResource(R.drawable.world_talk_bubble), BubbleSlices)
                            .padding(start = 22.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(line, color = CardInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
                    }
                }
                Box(
                    modifier = Modifier
                        .height(TitleHeight)
                        .slicedBackground(ImageBitmap.imageResource(R.drawable.world_notice_title), PlateSlices)
                        .clickable(role = Role.Button, onClick = onTake)
                        .padding(horizontal = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${kind.giftLabel} 받기", color = CardInk, fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
            // Name plate over the window's top edge.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .height(TitleHeight)
                    .slicedBackground(ImageBitmap.imageResource(R.drawable.world_notice_title), PlateSlices)
                    .padding(horizontal = 30.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(kind.label, color = CardInk, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

/** See-through dark layer behind the talk window, as behind a notice. */
private val TalkDim = Color.Black.copy(alpha = 0.5f)

/** Warm sand behind the resident's picture, a shade darker than the window. */
private val PortraitBack = Color(0xFFF3DDB8)

private val PortraitSize = 84.dp

/**
 * world_talk_bubble (780 × 172), tail on the left. Down, the tail band (pixels 70 to 132) keeps
 * its shape with a stretching band above and below, so the tail stays in the middle.
 */
private val BubbleSlices = Slices(
    xs = listOf(0, 75, 750, 780), stretchX = listOf(false, true, false),
    ys = listOf(0, 30, 70, 132, 142, 172), stretchY = listOf(false, true, false, true, false),
    scale = 0.2.dp
)
