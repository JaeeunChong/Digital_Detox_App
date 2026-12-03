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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
 * 미션 창 틀 (Figma '미션'·'타이머' 팝업): 위쪽 제목 배지, 오른쪽 위 X, 계단식 종이 패널.
 * @param contentPadding 상태바·내비게이션바 영역
 * @param badgeIconName 배지 왼쪽 아이콘 이미지 이름. 저장소에 그 이미지가 없으면 글자만 표시
 * @param centered true 면 창을 화면 세로 가운데에 둡니다 (타이머 창·결과 창). 내용이 화면보다 길면 스크롤됩니다.
 */
@Composable
internal fun MissionWindowFrame(
    contentPadding: PaddingValues,
    title: String,
    badgeIconName: String? = null,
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
                PaperPanel(Modifier.padding(top = 28.dp)) {
                    Spacer(Modifier.height(28.dp)) // 제목 배지·X 버튼과 내용이 겹치지 않도록
                    content()
                }
                TitleBadge(title, badgeIconName, Modifier.align(Alignment.TopCenter))
                CloseButton(onClose, Modifier.align(Alignment.TopEnd).padding(top = 44.dp, end = 16.dp))
            }
        }
    }
}

@Composable
private fun TitleBadge(title: String, iconName: String?, modifier: Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(BadgeGreen)
            .border(3.dp, DarkEdge, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconName != null && drawableIdOrZero(iconName) != 0) {
            OptionalPixelImage(iconName, Modifier.size(40.dp)) {}
            Spacer(Modifier.width(8.dp))
        }
        Text(title, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier) {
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

/** 온보딩과 같은 계단식 종이 패널 외곽선 */
private fun paperOutline(w: Float, h: Float, inset: Float, corner: Float): Path {
    val l = inset
    val r = w - inset
    val t = inset + 4f
    val b = h - inset
    val c = corner
    return Path().apply {
        moveTo(l + c, t)
        lineTo(r - c * 1.6f, t)
        lineTo(r - c * 1.6f, t - 4f)
        lineTo(r - c * .8f, t - 4f)
        lineTo(r - c * .8f, t + c * .28f)
        lineTo(r - c * .42f, t + c * .28f)
        lineTo(r - c * .42f, t + c * .55f)
        lineTo(r, t + c * .55f)
        lineTo(r, b - c)
        lineTo(r - c * .25f, b - c)
        lineTo(r - c * .25f, b - c * .45f)
        lineTo(r - c * .55f, b - c * .45f)
        lineTo(r - c * .55f, b)
        lineTo(l + c * .6f, b)
        lineTo(l + c * .6f, b - c * .18f)
        lineTo(l + c * .28f, b - c * .18f)
        lineTo(l + c * .28f, b - c * .55f)
        lineTo(l, b - c * .55f)
        lineTo(l, t + c)
        lineTo(l + c * .3f, t + c)
        lineTo(l + c * .3f, t + c * .35f)
        lineTo(l + c, t + c * .35f)
        close()
    }
}

@Composable
internal fun PaperPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val corner = 30.dp.toPx()
                drawPath(paperOutline(size.width, size.height, 0f, corner), DarkEdge)
                drawPath(paperOutline(size.width, size.height, 4.dp.toPx(), corner), Tan)
                drawPath(
                    paperOutline(size.width, size.height, 7.dp.toPx(), corner),
                    Brush.verticalGradient(listOf(PaperLight, Paper, Color(0xFFFFE9D0)))
                )
            }
            .padding(start = 18.dp, end = 18.dp, top = 30.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** 안쪽 종이 상자 공통 모양 */
internal fun Modifier.innerBox(): Modifier = this
    .fillMaxWidth()
    .clip(RoundedCornerShape(14.dp))
    .background(InnerPaper)
    .border(2.dp, Edge, RoundedCornerShape(14.dp))

/** 미션 한 줄 상자 (Figma 미션 목록의 흰 종이 줄) */
internal fun Modifier.rowBox(): Modifier = this
    .fillMaxWidth()
    .clip(RoundedCornerShape(14.dp))
    .background(RowPaper)
    .border(2.dp, Edge, RoundedCornerShape(14.dp))

/** 미션 창의 탭 (오늘의 미션 / 일반 미션 / 달성 미션) */
@Composable
internal fun PixelTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) TabYellow else PaperLight)
            .border(2.dp, if (selected) DarkEdge else Edge, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold)
    }
}

/** 종이 질감의 버튼 (뽑기, 추가, 취소, 초기화, 일시정지, 그만두기, 잠금 풀기) */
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
            .clip(RoundedCornerShape(10.dp))
            .background(PaperLight)
            .border(2.dp, Edge, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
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
            .clip(RoundedCornerShape(12.dp))
            .background(Green)
            .drawBehind {
                val shade = 4.dp.toPx()
                drawRect(DarkGreen, topLeft = Offset(0f, size.height - shade), size = Size(size.width, shade))
            }
            .border(3.dp, DarkEdge, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
    }
}

/** 나뭇잎(재화) 아이콘. 저장소의 world_icon_leaf 이미지를 쓰고, 없으면 초록 동그라미 */
@Composable
internal fun LeafIcon(modifier: Modifier = Modifier.size(16.dp)) {
    OptionalPixelImage("world_icon_leaf", modifier) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Green))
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