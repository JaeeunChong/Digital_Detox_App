package com.team.digitaldetox.feature.activity.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.team.digitaldetox.R

/*
 * B 미션 창들이 함께 쓰는 픽셀아트 UI 부품 (미션 창·타이머 창·결과 창)
 * - 회의 결정: B 는 '미션 창'만 만들고, 마을 배경·위쪽 바·아래쪽 탭바는 그리지 않습니다.
 *   (팀장님이 병합할 때 마을 화면 위에 이 창을 올립니다)
 * - 색과 종이 패널 모양은 온보딩 화면과 같은 값입니다. (온보딩 코드는 private 이라 B 폴더에 따로 둠)
 * - internal: 같은 앱 모듈 안에서만 쓸 수 있다는 뜻입니다.
 */
internal val Ink = Color(0xFF552B12)
internal val DarkEdge = Color(0xFF69370F)
internal val Tan = Color(0xFFDCAD79)
internal val Edge = Color(0xFFA66A3B)
internal val Paper = Color(0xFFFDEBD2)
internal val PaperLight = Color(0xFFFFF1DE)
internal val InnerPaper = Color(0xFFFFE9CA)
internal val RowPaper = Color(0xFFFFF7EA)
internal val Green = Color(0xFF73C33B)
internal val DarkGreen = Color(0xFF418C22)
internal val BadgeGreen = Color(0xFFD6E8A6)
internal val TabYellow = Color(0xFFF6C453)
internal val Warn = Color(0xFFB3261E)
internal val HintInk = Color(0xFF7A4A2A)

/**
 * 미션 창 틀 (Figma '미션'·'타이머' 팝업): 위쪽 제목 배지, 오른쪽 위 X, 종이 패널.
 * @param contentPadding 상태바·내비게이션바 영역
 * @param badgeImage 글자까지 들어 있는 제목 배지 이미지 이름 (예: mission_title_list). 없으면 글자 없는 배지 위에 [title] 을 씁니다.
 * @param badgeIcons 배지 왼쪽 아이콘 후보 이미지 이름. 저장소에 있는 첫 번째 이미지를 쓰고, 하나도 없으면 글자만 표시
 * @param showSprout 패널 오른쪽 위에 새싹 장식(mission_sprout)을 올릴지 (Figma 타이머 창)
 * @param centered true 면 창을 화면 세로 가운데에 둡니다 (타이머 창·결과 창). 내용이 화면보다 길면 스크롤됩니다.
 */
@Composable
internal fun MissionWindowFrame(
    contentPadding: PaddingValues,
    title: String,
    badgeImage: String? = null,
    badgeIcons: List<String> = emptyList(),
    showSprout: Boolean = false,
    centered: Boolean = false,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = if (centered) Alignment.Center else Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 24.dp, bottom = 24.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                PaperPanel(Modifier.padding(top = 32.dp)) {
                    Spacer(Modifier.height(30.dp)) // 제목 배지·X 버튼과 내용이 겹치지 않도록
                    content()
                }
                if (showSprout) {
                    OptionalPixelImage("mission_sprout", Modifier.align(Alignment.TopEnd).padding(top = 14.dp, end = 64.dp).width(46.dp).height(30.dp)) {}
                }
                TitleBadge(title, badgeImage, badgeIcons, Modifier.align(Alignment.TopCenter))
                CloseButton(onClose, Modifier.align(Alignment.TopEnd).padding(top = 46.dp, end = 16.dp))
            }
        }
    }
}

@Composable
private fun TitleBadge(
    title: String,
    badgeImage: String?,
    iconNames: List<String>,
    modifier: Modifier,
    fontSize: TextUnit = 24.sp
) {
    // 1) 글자까지 들어 있는 배지 이미지 (미션·타이머)
    val imageId = badgeImage?.let { drawableIdOrZero(it) } ?: 0
    if (imageId != 0) {
        SkinImage(imageId, modifier.height(64.dp))
        return
    }
    // 2) 글자 없는 배지(mission_title_blank) 위에 제목을 씀, 3) 이미지가 없으면 직접 그린 배지
    val iconId = iconNames.map { drawableIdOrZero(it) }.firstOrNull { it != 0 }
    Row(
        modifier = modifier
            .skinOr(
                rememberSkin("mission_title_blank"),
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(BadgeGreen)
                    .border(3.dp, DarkEdge, RoundedCornerShape(16.dp))
            )
            .padding(horizontal = 30.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconId != null) {
            PixelImage(iconId, Modifier.size(40.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(title, color = Ink, fontSize = fontSize, fontWeight = FontWeight.Black)
    }
}

/**
 * 미션 창과 같은 모양의 작은 확인 창 (잠금 풀기, 수면 시간 겹침, 그만두기, 미션 추가).
 * 크림 패널 + 글자 없는 연두 배지 위의 제목 + 새싹 장식 + 아래쪽 버튼 줄.
 */
@Composable
internal fun PixelDialogWindow(
    title: String,
    onDismissRequest: () -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
            PaperPanel(Modifier.padding(top = 28.dp)) {
                Spacer(Modifier.height(22.dp)) // 제목 배지와 겹치지 않도록
                content()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = buttons
                )
            }
            OptionalPixelImage(
                "mission_sprout",
                Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 34.dp).width(46.dp).height(30.dp)
            ) {}
            TitleBadge(title, null, emptyList(), Modifier.align(Alignment.TopCenter), fontSize = 20.sp)
        }
    }
}

/** 진행 막대 (타이머·걸음): 연두색 칸(mission_time_box) 안에 초록 막대 */
@Composable
internal fun PixelProgressBar(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(20.dp)
            .skinOr(
                rememberSkin("mission_time_box"),
                Modifier.clip(RoundedCornerShape(5.dp)).background(Tan)
            )
            .padding(horizontal = 7.dp, vertical = 6.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(Green)
        )
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier) {
    val id = drawableIdOrZero("mission_btn_close")
    if (id != 0) {
        SkinImage(id, modifier.size(38.dp).clickable(onClick = onClick))
        return
    }
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(PaperLight)
            .border(2.5.dp, DarkEdge, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("✕", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}

/* ---------------- 디자이너 이미지(스킨) ----------------
 * res/drawable-nodpi 에 mission_ 으로 시작하는 이미지가 있으면 그 이미지를 쓰고,
 * 없으면 지금까지처럼 코드로 그린 모양을 씁니다. (이미지를 빠뜨려도 빌드 오류가 나지 않음)
 */

/** [name] 이미지가 있으면 ImageBitmap, 없으면 null */
@Composable
internal fun rememberSkin(name: String): ImageBitmap? {
    val id = drawableIdOrZero(name)
    return if (id != 0) ImageBitmap.imageResource(id) else null
}

/**
 * [skin] 이미지가 있으면 배경으로 깔고(모서리는 그대로, 가운데만 늘림), 없으면 [fallback] 모양을 씁니다.
 * 버튼·탭·패널처럼 크기가 바뀌는 곳에 씁니다.
 */
internal fun Modifier.skinOr(skin: ImageBitmap?, fallback: Modifier): Modifier =
    if (skin == null) this.then(fallback) else this.drawBehind { drawStretched(skin) }

/** 9조각으로 나눠 그리기: 네 모서리는 비율을 유지하고 테두리·가운데만 늘립니다. */
private fun DrawScope.drawStretched(image: ImageBitmap) {
    val sw = image.width
    val sh = image.height
    val slice = (min(sw, sh) * 0.32f).roundToInt().coerceAtLeast(1)
    val scale = min(size.width / sw, size.height / sh)
    val corner = (slice * scale).roundToInt()
        .coerceAtMost((size.width / 2).toInt())
        .coerceAtMost((size.height / 2).toInt())
    val w = size.width.roundToInt()
    val h = size.height.roundToInt()
    val srcX = intArrayOf(0, slice, sw - slice, sw)
    val srcY = intArrayOf(0, slice, sh - slice, sh)
    val dstX = intArrayOf(0, corner, w - corner, w)
    val dstY = intArrayOf(0, corner, h - corner, h)
    for (i in 0..2) for (j in 0..2) {
        val dw = dstX[i + 1] - dstX[i]
        val dh = dstY[j + 1] - dstY[j]
        if (dw <= 0 || dh <= 0) continue
        drawImage(
            image,
            srcOffset = IntOffset(srcX[i], srcY[j]),
            srcSize = IntSize(srcX[i + 1] - srcX[i], srcY[j + 1] - srcY[j]),
            dstOffset = IntOffset(dstX[i], dstY[j]),
            dstSize = IntSize(dw, dh)
        )
    }
}

/** 글자까지 그려진 버튼·배지 이미지를 비율 그대로 표시 */
@Composable
internal fun SkinImage(@DrawableRes id: Int, modifier: Modifier) {
    Image(painter = painterResource(id), contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
}

/**
 * 글자까지 그려진 버튼 이미지 (타이머의 시작·일시정지·종료).
 * 이미지가 없으면 [fallback] 버튼을 보여줍니다.
 */
@Composable
internal fun ImageButton(
    name: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    fallback: @Composable () -> Unit
) {
    val id = drawableIdOrZero(name)
    if (id == 0) {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
        return
    }
    SkinImage(
        id,
        modifier
            .height(52.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
    )
}

/** 픽셀아트가 흐려지지 않도록 확대할 때 보간 없이(FilterQuality.None) 그립니다. */
@Composable
internal fun PixelImage(
    @DrawableRes id: Int,
    modifier: Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val bitmap = ImageBitmap.imageResource(id)
    val painter = remember(bitmap) { BitmapPainter(bitmap, filterQuality = FilterQuality.None) }
    Image(painter = painter, contentDescription = null, modifier = modifier, contentScale = contentScale)
}

/** res/drawable 에 [name] 이미지가 있으면 그 id, 없으면 0 (온보딩 화면과 같은 방식) */
@Composable
internal fun drawableIdOrZero(name: String): Int {
    val context = LocalContext.current
    @Suppress("DiscouragedApi")
    return remember(context, name) {
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
}

/**
 * 아직 저장소에 없는 Figma 이미지를 위한 자리.
 * [name] 이미지가 res/drawable 에 들어오면 코드 수정 없이 그 이미지가 보이고, 없으면 [fallback] 을 보여줍니다.
 */
@Composable
internal fun OptionalPixelImage(
    name: String,
    modifier: Modifier,
    fallback: @Composable () -> Unit
) {
    val id = drawableIdOrZero(name)
    if (id != 0) {
        PixelImage(id, modifier)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
    }
}

/**
 * 미션 창 배경: mission_panel 이미지(없으면 저장소의 panel_beige)를 창 크기에 맞춰 늘려 씁니다.
 * (온보딩과 같은 종이 질감, 회의 결정: 미션 창 배경 이미지 활용)
 */
@Composable
internal fun PaperPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .skinOr(
                rememberSkin("mission_panel"), // 디자이너 패널 이미지 (없으면 저장소의 panel_beige)
                Modifier.paint(painterResource(R.drawable.panel_beige), contentScale = ContentScale.FillBounds)
            )
            .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** 안쪽 종이 상자 공통 모양 (mission_inner_panel 이미지) */
@Composable
internal fun Modifier.innerBox(): Modifier = this
    .fillMaxWidth()
    .skinOr(
        rememberSkin("mission_inner_panel"),
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(InnerPaper)
            .border(2.dp, Edge, RoundedCornerShape(14.dp))
    )

/** 결과 창의 보상 상자 (mission_square_panel 이미지) */
@Composable
internal fun Modifier.resultBox(): Modifier = this
    .fillMaxWidth()
    .skinOr(
        rememberSkin("mission_square_panel"),
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(InnerPaper)
            .border(2.dp, Edge, RoundedCornerShape(14.dp))
    )

/** 미션 한 줄 상자 (Figma 미션 목록의 흰 종이 줄, mission_row_panel 이미지) */
@Composable
internal fun Modifier.rowBox(): Modifier = this
    .fillMaxWidth()
    .skinOr(
        rememberSkin("mission_row_panel"),
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(RowPaper)
            .border(2.dp, Edge, RoundedCornerShape(14.dp))
    )

/** 미션 창의 탭 (오늘의 미션 / 일반 미션 / 달성 미션) */
@Composable
internal fun PixelTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .skinOr(
                rememberSkin(if (selected) "mission_tab_on" else "mission_tab_off"),
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) TabYellow else PaperLight)
                    .border(2.dp, if (selected) DarkEdge else Edge, RoundedCornerShape(12.dp))
            )
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold)
    }
}

/** 종이 질감의 버튼 (뽑기, 추가, 취소, 일시정지, 그만두기, 잠금 풀기) */
@Composable
internal fun PaperButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .skinOr(
                rememberSkin("mission_btn_paper"),
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PaperLight)
                    .border(2.dp, Edge, RoundedCornerShape(10.dp))
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** 온보딩 '다음' 버튼과 같은 색의 초록 버튼 (시작, 보상 받기, 추가, 계속하기) */
@Composable
internal fun GreenButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .skinOr(
                rememberSkin("mission_btn_green"),
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Green)
                    .drawBehind {
                        val shade = 4.dp.toPx()
                        drawRect(DarkGreen, topLeft = Offset(0f, size.height - shade), size = Size(size.width, shade))
                    }
                    .border(3.dp, DarkEdge, RoundedCornerShape(12.dp))
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

/** 나뭇잎(재화) 아이콘. 디자이너 잎(mission_leaf) → 저장소의 world_icon_leaf → 초록 동그라미 순서 */
@Composable
internal fun LeafIcon(modifier: Modifier = Modifier.size(16.dp)) {
    val name = if (drawableIdOrZero("mission_leaf") != 0) "mission_leaf" else "world_icon_leaf"
    OptionalPixelImage(name, modifier) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Green))
    }
}

/** 재화 보상 칸 (Figma '🍃 +50' 칸, mission_reward_chip 이미지) */
@Composable
internal fun RewardChip(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .skinOr(
                rememberSkin("mission_reward_chip"),
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RowPaper)
                    .border(2.dp, Tan, RoundedCornerShape(10.dp))
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LeafIcon(Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

/** 경험치 표시 (작은 'EXP' 글자 상자) */
@Composable
internal fun ExpLabel(text: String) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFFFE08A))
            .padding(horizontal = 5.dp),
        color = Color(0xFF6B4A00), fontSize = 11.sp, fontWeight = FontWeight.Black
    )
}