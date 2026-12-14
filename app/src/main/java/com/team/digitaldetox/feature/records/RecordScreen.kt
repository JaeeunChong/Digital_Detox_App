
package com.team.digitaldetox.feature.record

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.team.digitaldetox.R
import java.util.Calendar
import java.util.Locale

private val Ink = Color(0xFF542B14)
private val MutedInk = Color(0xFF916041)
private val Paper = Color(0xFFFFEFD8)
private val CellPaper = Color(0xFFFFF8ED)
private val GreenInk = Color(0xFF6F9D31)

// 기존 모델 및 호출 계약 유지
// 날짜와 메모는 이미지에 그려 넣지 않고 Compose에서 생성합니다.
data class RecordDate(val year: Int, val month: Int, val day: Int) {
    fun moveDays(amount: Int): RecordDate {
        val c = Calendar.getInstance().apply {
            clear(); set(year, month - 1, day); add(Calendar.DAY_OF_MONTH, amount)
        }
        return RecordDate(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun koreanLabel(): String {
        val c = Calendar.getInstance().apply { clear(); set(year, month - 1, day) }
        val weekday = listOf("일", "월", "화", "수", "목", "금", "토")[c.get(Calendar.DAY_OF_WEEK) - 1]
        return "${year}년 ${month}월 ${day}일 ($weekday)"
    }

    fun storageKey() = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    companion object {
        fun today(): RecordDate {
            val c = Calendar.getInstance()
            return RecordDate(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        }
    }
}

data class MissionRecord(
    val title: String,
    val completed: Boolean,
    val iconName: String,
    val fallbackIcon: String
)

data class DailyRecord(
    val date: RecordDate,
    val missions: List<MissionRecord>,
    val earnedLeaves: Int
) {
    val allCompleted: Boolean get() = missions.isNotEmpty() && missions.all { it.completed }
}

object RecordPreviewData {
    fun sample(): List<DailyRecord> {
        val today = RecordDate.today()
        fun missions(all: Boolean) = listOf(
            MissionRecord("산책하기 15분", true, "record_walk", "걷기"),
            MissionRecord("책 읽기 20분", all, "record_book", "독서"),
            MissionRecord("음악 들으며 휴식하기 10분", true, "record_rest", "휴식")
        )
        return listOf(
            DailyRecord(today, missions(true), 130),
            DailyRecord(today.moveDays(-3), missions(false), 70),
            DailyRecord(today.moveDays(-6), missions(true), 130)
        )
    }
}

private class RecordMemoStore(context: Context) {
    private val prefs = context.getSharedPreferences("offon_daily_memos", Context.MODE_PRIVATE)
    private fun key(date: RecordDate) = "memo_${date.storageKey()}"
    fun get(date: RecordDate): String = prefs.getString(key(date), "").orEmpty()
    fun hasMemo(date: RecordDate) = get(date).isNotBlank()
    fun save(date: RecordDate, content: String) {
        val value = content.trim()
        prefs.edit().apply {
            if (value.isBlank()) remove(key(date)) else putString(key(date), value)
        }.apply()
    }
}

@Composable
private fun assetId(name: String): Int {
    val context = LocalContext.current
    return remember(context, name) {
        @Suppress("DiscouragedApi")
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
}

@Composable
private fun PixelAsset(
    name: String,
    modifier: Modifier = Modifier,
    scale: ContentScale = ContentScale.Fit,
    fallback: (@Composable () -> Unit)? = null
) {
    val res = assetId(name)
    if (res != 0) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            contentScale = scale,
            modifier = modifier
        )
    } else if (fallback != null) {
        Box(modifier, contentAlignment = Alignment.Center) { fallback() }
    }
}

@Composable
private fun PixelText(value: String, size: Int = 16, modifier: Modifier = Modifier, color: Color = Ink) {
    Text(value, modifier = modifier, color = color, fontWeight = FontWeight.Black, fontSize = size.sp, textAlign = TextAlign.Center)
}

@Composable
private fun ImageButton(
    image: String,
    fallback: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier.clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        PixelAsset(image, Modifier.fillMaxSize(), fallback = { PixelText(fallback, 21) })
    }
}

/**
 * log_panel is a pixel-art frame. Scaling the whole image with FillBounds
 * squashes its corner pixels and changes the thickness of its top/bottom border.
 * Keep the corners fixed and stretch only the middle of the paper (9-slice).
 */
@Composable
private fun PanelFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val panelId = assetId("log_panel")
    val bitmap = if (panelId != 0) ImageBitmap.imageResource(panelId) else null
    val density = LocalDensity.current

    Box(modifier) {
        if (bitmap != null) {
            Box(Modifier.matchParentSize().drawBehind {
                val dstW = size.width.roundToInt().coerceAtLeast(1)
                val dstH = size.height.roundToInt().coerceAtLeast(1)
                // Preserve corner proportions in the source; the destination border
                // stays the same physical size regardless of calendar height.
                // The supplied log_panel is 1026x2048 px. Its stepped
                // corner finishes within roughly the first 96 pixels on
                // both axes. Crop a SQUARE source corner so its proportions
                // remain intact when rendered into a square destination.
                val srcCorner = minOf(96, bitmap.width / 2, bitmap.height / 2)
                val corner = with(density) { 36.dp.toPx() }.roundToInt()
                val dstCorner = corner.coerceAtMost(minOf(dstW, dstH) / 2)
                val srcX = srcCorner
                val srcY = srcCorner
                val dstX = dstCorner
                val dstY = dstCorner
                val xs = intArrayOf(0, srcX, bitmap.width - srcX, bitmap.width)
                val ys = intArrayOf(0, srcY, bitmap.height - srcY, bitmap.height)
                val xd = intArrayOf(0, dstX, dstW - dstX, dstW)
                val yd = intArrayOf(0, dstY, dstH - dstY, dstH)
                for (row in 0..2) {
                    for (col in 0..2) {
                        val sw = xs[col + 1] - xs[col]
                        val sh = ys[row + 1] - ys[row]
                        val dw = xd[col + 1] - xd[col]
                        val dh = yd[row + 1] - yd[row]
                        if (sw > 0 && sh > 0 && dw > 0 && dh > 0) {
                            drawImage(
                                image = bitmap,
                                srcOffset = IntOffset(xs[col], ys[row]),
                                srcSize = IntSize(sw, sh),
                                dstOffset = IntOffset(xd[col], yd[row]),
                                dstSize = IntSize(dw, dh),
                                filterQuality = FilterQuality.None
                            )
                        }
                    }
                }
            })
        } else {
            Box(Modifier.matchParentSize().clip(RoundedCornerShape(24.dp)).background(Paper))
        }
        content()
    }
}

@Composable
fun RecordScreen(
    onBack: () -> Unit,
    records: List<DailyRecord> = emptyList(),
    character: String = "boy",
    showBackground: Boolean = true
) {
    val context = LocalContext.current
    val memos = remember(context) { RecordMemoStore(context.applicationContext) }
    val today = remember { RecordDate.today() }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var month by rememberSaveable { mutableIntStateOf(today.month) }
    var selectedDate by remember { mutableStateOf<RecordDate?>(null) }
    var memoVersion by remember { mutableIntStateOf(0) }
    val recordMap = remember(records) { records.associateBy { it.date } }

    fun shiftMonth(amount: Int) {
        val c = Calendar.getInstance().apply { clear(); set(year, month - 1, 1); add(Calendar.MONTH, amount) }
        year = c.get(Calendar.YEAR)
        month = c.get(Calendar.MONTH) + 1
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showBackground) {
            Image(painterResource(R.drawable.village_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0x66000000)))
        }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            // 패널 폭에 맞춰 모든 크기를 비례 조절합니다. 하단 메뉴가 가려지는 작은 화면도 고려.
            val w = minOf(maxWidth * 0.95f, 460.dp, maxHeight * 0.76f)
            val start = Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }
            val offset = start.get(Calendar.DAY_OF_WEEK) - 1
            val days = start.getActualMaximum(Calendar.DAY_OF_MONTH)
            val weeks = (offset + days + 6) / 7
            val memoDays = remember(year, month, memoVersion) {
                (1..days).filter { memos.hasMemo(RecordDate(year, month, it)) }.toSet()
            }
            // Panel은 레퍼런스 비율, 제목은 패널 상단 바깥에 겹칩니다.
            Box(Modifier.width(w).heightIn(max = maxHeight)) {
                PanelFrame(Modifier.fillMaxWidth().padding(top = 26.dp)) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(start = 19.dp, end = 19.dp, top = 46.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            ImageButton("log_prev", "‹", Modifier.size(38.dp)) { shiftMonth(-1) }
                            PixelText("${year}년 ${month}월", 19)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ImageButton("log_next", "›", Modifier.size(38.dp)) { shiftMonth(1) }
                                Spacer(Modifier.width(5.dp))
                                ImageButton("log_close", "×", Modifier.size(38.dp)) { onBack() }
                            }
                        }
                        Spacer(Modifier.height(15.dp))
                        Row(Modifier.fillMaxWidth()) {
                            listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { i, d ->
                                PixelText(d, 15, Modifier.weight(1f), when(i) { 0 -> Color(0xFFCB513C); 6 -> Color(0xFF3672B8); else -> Ink })
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        repeat(weeks) { row ->
                            Row(Modifier.fillMaxWidth()) {
                                repeat(7) { column ->
                                    val day = row * 7 + column - offset + 1
                                    if (day in 1..days) {
                                        val date = RecordDate(year, month, day)
                                        val rec = recordMap[date]
                                        val completed = rec?.missions?.any { it.completed } == true
                                        DayTile(
                                            day = day,
                                            weekday = column,
                                            isToday = date == today,
                                            completed = completed,
                                            hasMemo = day in memoDays,
                                            modifier = Modifier.weight(1f).aspectRatio(0.96f)
                                        ) { selectedDate = date }
                                    } else {
                                        Spacer(Modifier.weight(1f).aspectRatio(0.96f))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        RecordLegend()
                    }
                }
                RecordTitle(Modifier.align(Alignment.TopCenter))
            }
        }

        selectedDate?.let { date ->
            DetailDialog(
                date = date,
                record = recordMap[date],
                character = character,
                memo = memos.get(date),
                onDismiss = { selectedDate = null },
                onMove = { selectedDate = date.moveDays(it) },
                onSave = { memos.save(date, it); memoVersion++ }
            )
        }
    }
}

@Composable
private fun DayTile(
    day: Int,
    weekday: Int,
    isToday: Boolean,
    completed: Boolean,
    hasMemo: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(modifier.padding(1.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        PixelAsset(if (isToday) "log_today" else "log_day", Modifier.fillMaxSize(), ContentScale.FillBounds,
            fallback = { Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(if (isToday) Color(0xFFEBF7BF) else CellPaper)) })
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val textColor = when (weekday) {
                0 -> Color(0xFFCC5539)
                6 -> Color(0xFF3875B9)
                else -> Ink
            }
            PixelText("$day", 16, color = textColor)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                if (completed) PixelAsset("log_check", Modifier.size(16.dp), fallback = { PixelText("✓", 16, color = GreenInk) })
                if (hasMemo) PixelAsset("log_pencil", Modifier.size(16.dp), fallback = { PixelText("✎", 16) })
            }
        }
    }
}

@Composable
private fun DetailDialog(
    date: RecordDate,
    record: DailyRecord?,
    character: String,
    memo: String,
    onDismiss: () -> Unit,
    onMove: (Int) -> Unit,
    onSave: (String) -> Unit
) {
    var editing by remember(date) { mutableStateOf(false) }
    var draft by remember(date, memo) { mutableStateOf(memo) }
    val done = record?.missions?.filter { it.completed }.orEmpty()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            val width = minOf(maxWidth * 0.96f, 460.dp, maxHeight * 0.70f)
            val height = minOf(maxHeight * 0.91f, width * 1.51f)
            Box(Modifier.width(width).height(height)) {
                PanelFrame(Modifier.fillMaxSize().padding(top = 26.dp)) {
                    Column(
                        Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 44.dp, bottom = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            ImageButton("log_prev", "‹", Modifier.size(37.dp)) { onMove(-1) }
                            PixelText(date.koreanLabel(), 17)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ImageButton("log_next", "›", Modifier.size(37.dp)) { onMove(1) }
                                Spacer(Modifier.width(3.dp))
                                ImageButton("log_close", "×", Modifier.size(37.dp)) { onDismiss() }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            Box(Modifier.fillMaxWidth().height(120.dp)) {
                                PixelAsset("log_camp", Modifier.fillMaxSize(), ContentScale.Crop)
                                Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.57f).height(74.dp)) {
                                    PixelAsset("log_bubble", Modifier.fillMaxSize(), ContentScale.FillBounds)
                                    PixelText(
                                        if (done.isEmpty()) "이날은 아직\n완료한 미션이 없어요."
                                        else "이날 완료한 미션은\n${done.size}개예요!",
                                        15, Modifier.align(Alignment.Center)
                                    )
                                }
                            }
                            Box(Modifier.fillMaxWidth().heightIn(min = 94.dp)) {
                                PixelAsset("log_card", Modifier.matchParentSize(), ContentScale.FillBounds)
                                Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PixelAsset("log_clipboard", Modifier.size(27.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text("이날 수행한 미션", color = Ink, fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.weight(1f))
                                        PixelText("${done.size}개", 16)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    if (done.isEmpty()) {
                                        Text("완료한 미션이 없습니다.", color = MutedInk, fontSize = 14.sp)
                                    } else {
                                        done.forEach { mission ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                PixelAsset("log_check", Modifier.size(18.dp))
                                                Spacer(Modifier.width(7.dp))
                                                Text(mission.title, color = MutedInk, fontSize = 14.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(58.dp)) {
                                PixelAsset("log_reward", Modifier.fillMaxSize(), ContentScale.FillBounds)
                                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PixelAsset("log_pouch", Modifier.size(34.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text("획득한 보상", modifier = Modifier.weight(1f), fontSize = 16.sp, color = Ink, fontWeight = FontWeight.Black)
                                    PixelAsset("log_leaf", Modifier.size(25.dp))
                                    Spacer(Modifier.width(5.dp))
                                    PixelText("+${record?.earnedLeaves ?: 0}", 17)
                                }
                            }
                            Box(Modifier.fillMaxWidth().heightIn(min = 156.dp)) {
                                PixelAsset("log_card", Modifier.matchParentSize(), ContentScale.FillBounds)
                                Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        PixelAsset("log_pencil", Modifier.size(25.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("오늘의 한 줄 기록", fontSize = 17.sp, color = Ink, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                                        Text("선택 사항", fontSize = 12.sp, color = MutedInk)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    if (editing) {
                                        Box(Modifier.fillMaxWidth().heightIn(min = 46.dp)) {
                                            PixelAsset("log_input", Modifier.matchParentSize(), ContentScale.FillBounds)
                                            BasicTextField(
                                                value = draft,
                                                onValueChange = { if (it.length <= 250) draft = it },
                                                textStyle = TextStyle(fontSize = 14.sp, color = Ink),
                                                modifier = Modifier.fillMaxWidth().padding(9.dp),
                                                decorationBox = { inner ->
                                                    Box {
                                                        if (draft.isEmpty()) Text("디지털 기기 대신 무엇을 했나요?", fontSize = 13.sp, color = MutedInk)
                                                        inner()
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Text(memo.ifBlank { "디지털 기기 대신 무엇을 했나요?" }, fontSize = 14.sp, color = MutedInk)
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        ImageButton(if (editing) "log_cancel" else "log_back", if (editing) "취소" else "달력으로", Modifier.width(118.dp).height(39.dp)) {
                                            if (editing) { draft = memo; editing = false } else onDismiss()
                                        }
                                        ImageButton(if (editing) "log_save" else if (memo.isBlank()) "log_write" else "log_edit", if (editing) "저장" else if (memo.isBlank()) "기록 남기기" else "기록 수정", Modifier.width(132.dp).height(39.dp)) {
                                            if (editing) { onSave(draft); editing = false } else editing = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                RecordTitle(Modifier.align(Alignment.TopCenter))
            }
        }
    }
}


@Composable
private fun RecordTitle(modifier: Modifier) {
    val title = if (assetId("btn_activity_log") != 0) "btn_activity_log" else "log_header"
    PixelAsset(title, modifier.width(198.dp).aspectRatio(198f / 52f), ContentScale.FillBounds) {
        PixelText("활동 일지", 22)
    }
}

@Composable
private fun RecordLegend() {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        PixelAsset("log_summary", Modifier.matchParentSize(), ContentScale.FillBounds)
        val available = maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)
        val font = if (available >= 284.dp) 15 else 14
        val entries = listOf("log_check" to "미션 완료", "log_pencil" to "한 줄 기록", "log_today" to "오늘")
        if (available >= 254.dp) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEach { (icon, label) -> RecordLegendItem(icon, label, font) }
            }
        } else {
            Column(
                Modifier.padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                entries.forEach { (icon, label) -> RecordLegendItem(icon, label, font) }
            }
        }
    }
}

@Composable
private fun RecordLegendItem(icon: String, label: String, font: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        PixelAsset(icon, Modifier.size(if (icon == "log_today") 18.dp else 20.dp))
        PixelText(label, font)
    }
}

