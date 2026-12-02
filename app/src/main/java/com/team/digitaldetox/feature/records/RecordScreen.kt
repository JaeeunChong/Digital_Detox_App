package com.team.digitaldetox.feature.record

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.team.digitaldetox.R
import java.util.Calendar

// -----------------------------
// OFF:ON 활동일지 색상
// -----------------------------

private val Brown = Color(0xFF704023)
private val Cream = Color(0xFFFFEBD2)
private val LightCream = Color(0xFFFFF5E7)
private val Green = Color(0xFF79BC45)
private val SoftGreen = Color(0xFFECF3C8)

// -----------------------------
// 1. 날짜 및 미션 기록 모델
// -----------------------------

data class RecordDate(
    val year: Int,
    val month: Int,
    val day: Int
) {
    fun moveDays(amount: Int): RecordDate {
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
            add(Calendar.DAY_OF_MONTH, amount)
        }

        return RecordDate(
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun koreanLabel(): String {
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }

        val weekdays = listOf(
            "일", "월", "화", "수", "목", "금", "토"
        )

        val weekday = weekdays[
            calendar.get(Calendar.DAY_OF_WEEK) - 1
        ]

        return "${year}년 ${month}월 ${day}일($weekday)"
    }

    fun storageKey(): String {
        return "%04d-%02d-%02d".format(
            java.util.Locale.US,
            year,
            month,
            day
        )
    }

    companion object {
        fun today(): RecordDate {
            val calendar = Calendar.getInstance()

            return RecordDate(
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH)
            )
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
    val allCompleted: Boolean
        get() = missions.isNotEmpty() &&
                missions.all { it.completed }
}

// -----------------------------
// 2. 테스트용 미션 기록
// -----------------------------

object RecordPreviewData {

    fun sample(): List<DailyRecord> {
        val today = RecordDate.today()

        fun missions(
            allCompleted: Boolean
        ): List<MissionRecord> {
            return listOf(
                MissionRecord(
                    "산책하기 15분",
                    true,
                    "record_walk",
                    "🥾"
                ),
                MissionRecord(
                    "책 읽기 20분",
                    allCompleted,
                    "record_book",
                    "📚"
                ),
                MissionRecord(
                    "음악 들으며 휴식하기 10분",
                    true,
                    "record_rest",
                    "☕"
                )
            )
        }

        return listOf(
            DailyRecord(
                date = today,
                missions = missions(true),
                earnedLeaves = 130
            ),
            DailyRecord(
                date = today.moveDays(-3),
                missions = missions(false),
                earnedLeaves = 70
            ),
            DailyRecord(
                date = today.moveDays(-6),
                missions = missions(true),
                earnedLeaves = 130
            )
        )
    }
}

// -----------------------------
// 3. 날짜별 개인 메모 저장소
// SharedPreferences 사용
// -----------------------------

private class RecordMemoStore(
    context: Context
) {
    private val preferences =
        context.getSharedPreferences(
            "offon_daily_memos",
            Context.MODE_PRIVATE
        )

    private fun key(date: RecordDate): String {
        return "memo_${date.storageKey()}"
    }

    fun get(date: RecordDate): String {
        return preferences.getString(
            key(date),
            ""
        ).orEmpty()
    }

    fun hasMemo(date: RecordDate): Boolean {
        return get(date).isNotBlank()
    }

    fun save(
        date: RecordDate,
        content: String
    ) {
        val text = content.trim()

        preferences.edit().apply {
            if (text.isEmpty()) {
                remove(key(date))
            } else {
                putString(key(date), text)
            }
        }.apply()
    }
}

// -----------------------------
// 4. 이미지
// -----------------------------

@Composable
private fun recordDrawableId(
    name: String
): Int {
    val context = LocalContext.current

    return remember(context, name) {
        @Suppress("DiscouragedApi")
        context.resources.getIdentifier(
            name,
            "drawable",
            context.packageName
        )
    }
}

@Composable
private fun RecordAsset(
    name: String,
    fallback: String,
    modifier: Modifier = Modifier
) {
    val id = recordDrawableId(name)

    if (id != 0) {
        Image(
            painter = painterResource(id),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallback,
                fontSize = 24.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// -----------------------------
// 5. 공통 패널 및 버튼
// -----------------------------

@Composable
private fun RecordPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(23.dp))
            .background(Cream)
            .border(
                4.dp,
                Brown,
                RoundedCornerShape(23.dp)
            )
            .padding(13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}

@Composable
private fun RecordSmallButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFFFFD9AC))
            .border(
                2.dp,
                Brown,
                RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Brown,
            fontSize = 19.sp,
            fontWeight = FontWeight.Black
        )
    }
}

@Composable
private fun RecordActionButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (enabled) SoftGreen
                else Color(0xFFE2D7C7)
            )
            .border(
                1.5.dp,
                if (enabled) Green
                else Color(0xFFB7A99A),
                RoundedCornerShape(10.dp)
            )
            .clickable(
                enabled = enabled,
                onClick = onClick
            )
            .padding(
                horizontal = 14.dp,
                vertical = 9.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (enabled) Brown
            else Color.Gray,
            fontWeight = FontWeight.Bold
        )
    }
}

// -----------------------------
// 6. 달력 메인 화면
// -----------------------------

@Composable
fun RecordScreen(
    onBack: () -> Unit,
    records: List<DailyRecord> = emptyList(),
    character: String = "boy"
) {
    val context = LocalContext.current

    val memoStore = remember(context) {
        RecordMemoStore(context.applicationContext)
    }

    // 메모 저장 후 달력을 다시 갱신하기 위한 값
    var memoVersion by remember {
        mutableIntStateOf(0)
    }

    val today = remember {
        RecordDate.today()
    }

    var displayYear by rememberSaveable {
        mutableIntStateOf(today.year)
    }

    var displayMonth by rememberSaveable {
        mutableIntStateOf(today.month)
    }

    var selectedDate by remember {
        mutableStateOf<RecordDate?>(null)
    }

    val recordMap = remember(records) {
        records.associateBy { it.date }
    }

    fun changeMonth(amount: Int) {
        val calendar = Calendar.getInstance().apply {
            clear()
            set(displayYear, displayMonth - 1, 1)
            add(Calendar.MONTH, amount)
        }

        displayYear = calendar.get(Calendar.YEAR)
        displayMonth = calendar.get(Calendar.MONTH) + 1
    }

    val monthCalendar = remember(
        displayYear,
        displayMonth
    ) {
        Calendar.getInstance().apply {
            clear()
            set(displayYear, displayMonth - 1, 1)
        }
    }

    val firstOffset =
        monthCalendar.get(Calendar.DAY_OF_WEEK) - 1

    val daysInMonth =
        monthCalendar.getActualMaximum(
            Calendar.DAY_OF_MONTH
        )

    // 메모가 있는 날짜를 달력에 표시
    val memoDays = remember(
        displayYear,
        displayMonth,
        memoVersion
    ) {
        (1..daysInMonth)
            .filter { day ->
                memoStore.hasMemo(
                    RecordDate(
                        displayYear,
                        displayMonth,
                        day
                    )
                )
            }
            .toSet()
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Image(
            painter = painterResource(
                R.drawable.village_background
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            Modifier.fillMaxSize()
                .background(Color(0xBDEEE5D5))
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .widthIn(max = 385.dp),
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {
                val titleId =
                    recordDrawableId("record_title")

                if (titleId != 0) {
                    Image(
                        painter = painterResource(titleId),
                        contentDescription = "활동일지",
                        modifier = Modifier
                            .width(220.dp)
                            .height(65.dp),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text(
                        text = "📖 활동일지 🌱",
                        fontSize = 29.sp,
                        color = Brown,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(Modifier.height(5.dp))

                RecordPanel(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement =
                            Arrangement.SpaceBetween
                    ) {
                        RecordSmallButton("‹") {
                            changeMonth(-1)
                        }

                        Text(
                            text = "${displayYear}년 ${displayMonth}월",
                            fontSize = 18.sp,
                            color = Brown,
                            fontWeight = FontWeight.Black
                        )

                        RecordSmallButton("›") {
                            changeMonth(1)
                        }

                        RecordSmallButton("×") {
                            onBack()
                        }
                    }

                    Spacer(Modifier.height(15.dp))

                    val weekdays = listOf(
                        "일", "월", "화",
                        "수", "목", "금", "토"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        weekdays.forEachIndexed {
                                index, day ->

                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when (index) {
                                        0 -> Color(0xFFD47C69)
                                        6 -> Color(0xFF769CCE)
                                        else -> Brown
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    val numberOfWeeks =
                        (firstOffset + daysInMonth + 6) / 7

                    repeat(numberOfWeeks) { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            repeat(7) { weekday ->
                                val number =
                                    week * 7 +
                                            weekday -
                                            firstOffset + 1

                                if (
                                    number in 1..daysInMonth
                                ) {
                                    val date = RecordDate(
                                        displayYear,
                                        displayMonth,
                                        number
                                    )

                                    CalendarDateCell(
                                        date = date,
                                        record = recordMap[date],
                                        isToday = date == today,
                                        hasMemo = number in memoDays,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            selectedDate = date
                                        }
                                    )
                                } else {
                                    Spacer(
                                        Modifier
                                            .weight(1f)
                                            .height(51.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(11.dp))

                    Text(
                        text = "✓ 미션 완료     ✎ 개인 기록",
                        fontSize = 12.sp,
                        color = Color(0xFF658E45)
                    )
                }
            }
        }

        // 날짜 클릭 시 상세 팝업
        selectedDate?.let { date ->

            val savedMemo = remember(
                date,
                memoVersion
            ) {
                memoStore.get(date)
            }

            DailyRecordDialog(
                date = date,
                record = recordMap[date],
                character = character,
                savedMemo = savedMemo,
                onClose = {
                    selectedDate = null
                },
                onMoveDate = { amount ->
                    selectedDate = date.moveDays(amount)
                },
                onSaveMemo = { newMemo ->
                    memoStore.save(date, newMemo)
                    memoVersion++
                }
            )
        }
    }
}

// -----------------------------
// 7. 달력 날짜 칸
// -----------------------------

@Composable
private fun CalendarDateCell(
    date: RecordDate,
    record: DailyRecord?,
    isToday: Boolean,
    hasMemo: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(51.dp)
            .padding(1.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (isToday) SoftGreen
                else LightCream
            )
            .border(
                if (isToday) 1.5.dp else 0.5.dp,
                if (isToday) Green
                else Color(0xFFE0C3A5),
                RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val dayOfWeek = Calendar.getInstance().apply {
                clear()
                set(date.year, date.month - 1, date.day)
            }.get(Calendar.DAY_OF_WEEK)

            Text(
                text = date.day.toString(),
                fontSize = 14.sp,
                fontWeight = if (isToday) {
                    FontWeight.Black
                } else {
                    FontWeight.Medium
                },
                color = when (dayOfWeek) {
                    Calendar.SUNDAY ->
                        Color(0xFFCF7967)
                    Calendar.SATURDAY ->
                        Color(0xFF7796CD)
                    else -> Brown
                }
            )

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (record?.allCompleted == true) {
                    Text(
                        text = "✓",
                        fontSize = 15.sp,
                        color = Color(0xFF4E962B),
                        fontWeight = FontWeight.Black
                    )
                }

                if (hasMemo) {
                    Text(
                        text = "✎",
                        fontSize = 14.sp,
                        color = Color(0xFFAD783E),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// -----------------------------
// 8. 날짜별 상세 팝업
// -----------------------------

@Composable
private fun DailyRecordDialog(
    date: RecordDate,
    record: DailyRecord?,
    character: String,
    savedMemo: String,
    onClose: () -> Unit,
    onMoveDate: (Int) -> Unit,
    onSaveMemo: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            RecordPanel(
                modifier = Modifier
                    .fillMaxWidth(0.91f)
                    .widthIn(max = 390.dp)
                    .heightIn(
                        max = (maxHeight - 70.dp)
                            .coerceAtLeast(150.dp)
                    )
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {
                    RecordSmallButton("‹") {
                        onMoveDate(-1)
                    }

                    Text(
                        text = date.koreanLabel(),
                        fontSize = 15.sp,
                        color = Brown,
                        fontWeight = FontWeight.Black
                    )

                    RecordSmallButton("›") {
                        onMoveDate(1)
                    }

                    RecordSmallButton("×") {
                        onClose()
                    }
                }

                Spacer(Modifier.height(14.dp))

                // 캐릭터와 메시지
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFB3E5A0))
                ) {
                    val bannerId =
                        recordDrawableId("record_header")

                    Image(
                        painter = painterResource(
                            if (bannerId != 0) {
                                bannerId
                            } else {
                                R.drawable.village_background
                            }
                        ),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RecordAsset(
                            name = if (character == "girl") {
                                "character_girl"
                            } else {
                                "character_boy"
                            },
                            fallback = "🧑‍🌾",
                            modifier = Modifier.size(74.dp)
                        )

                        Spacer(Modifier.width(6.dp))

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(LightCream)
                                .border(
                                    2.dp,
                                    Brown,
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    record == null ->
                                        "이 날은 아직\n미션 기록이 없어요!"
                                    record.allCompleted ->
                                        "오늘의 미션을\n모두 완료했어요!"
                                    else ->
                                        "이 날 수행한\n미션을 확인해요!"
                                },
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Brown,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // 미션 목록
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(LightCream)
                        .border(
                            2.dp,
                            Color(0xFFC89164),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(11.dp)
                ) {
                    Column {
                        Text(
                            text = "오늘 수행한 미션",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Brown
                        )

                        Spacer(Modifier.height(9.dp))

                        if (
                            record == null ||
                            record.missions.isEmpty()
                        ) {
                            Text(
                                text = "저장된 미션 기록이 없습니다.",
                                fontSize = 13.sp,
                                color = Color(0xFF98765F)
                            )
                        } else {
                            record.missions.forEach { mission ->
                                RecordMissionRow(mission)
                                Spacer(Modifier.height(5.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(11.dp))

                // 획득 보상
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftGreen)
                        .border(
                            2.dp,
                            Color(0xFFB5BC69),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RecordAsset(
                        name = "record_reward",
                        fallback = "💰",
                        modifier = Modifier.size(40.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = "획득한 보상",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = Brown,
                        modifier = Modifier.weight(1f)
                    )

                    RecordAsset(
                        name = "record_leaf",
                        fallback = "🍃",
                        modifier = Modifier.size(25.dp)
                    )

                    Text(
                        text = "+${record?.earnedLeaves ?: 0}",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        color = Brown
                    )
                }

                Spacer(Modifier.height(15.dp))

                // 새로 추가한 개인 메모
                DailyMemoSection(
                    date = date,
                    savedMemo = savedMemo,
                    onSave = onSaveMemo
                )
            }
        }
    }
}

// -----------------------------
// 9. 오늘의 한 줄 기록
// -----------------------------

@Composable
private fun DailyMemoSection(
    date: RecordDate,
    savedMemo: String,
    onSave: (String) -> Unit
) {
    var isEditing by remember(date) {
        mutableStateOf(false)
    }

    var draft by remember(date, savedMemo) {
        mutableStateOf(savedMemo)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFFFFF0DB))
            .border(
                2.dp,
                Color(0xFFC89164),
                RoundedCornerShape(15.dp)
            )
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "✎ 오늘의 한 줄 기록",
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = Brown,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = "선택 사항",
                fontSize = 11.sp,
                color = Color(0xFFAC8C6F)
            )
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = "오늘 디지털 기기 대신 무엇을 했나요?",
            fontSize = 13.sp,
            color = Color(0xFF98765F),
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(10.dp))

        when {
            // 메모가 없을 때
            savedMemo.isBlank() && !isEditing -> {
                RecordActionButton(
                    label = "+ 오늘의 기록 남기기",
                    onClick = {
                        draft = ""
                        isEditing = true
                    }
                )
            }

            // 저장된 메모를 보는 상태
            !isEditing -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LightCream)
                        .border(
                            1.dp,
                            Color(0xFFE2C4A8),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = savedMemo,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Brown
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    RecordActionButton(
                        label = "수정하기",
                        onClick = {
                            draft = savedMemo
                            isEditing = true
                        }
                    )
                }
            }

            // 메모 작성 또는 수정 상태
            else -> {
                BasicTextField(
                    value = draft,
                    onValueChange = { text ->
                        if (text.length <= 300) {
                            draft = text
                        }
                    },
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = Brown
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(LightCream)
                                .border(
                                    1.5.dp,
                                    Color(0xFFD9B08B),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(12.dp)
                        ) {
                            if (draft.isEmpty()) {
                                Text(
                                    text = "오늘의 하루를 자유롭게 기록해 보세요.",
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = Color(0xFFB3A08F)
                                )
                            }

                            innerTextField()
                        }
                    }
                )

                Spacer(Modifier.height(5.dp))

                Text(
                    text = "${draft.length} / 300",
                    fontSize = 11.sp,
                    color = Color(0xFFAC8C6F),
                    modifier = Modifier.align(
                        Alignment.End
                    )
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    RecordActionButton(
                        label = "취소",
                        onClick = {
                            draft = savedMemo
                            isEditing = false
                        }
                    )

                    RecordActionButton(
                        label = "기록 저장",
                        enabled = draft.isNotBlank(),
                        onClick = {
                            onSave(draft.trim())
                            isEditing = false
                        }
                    )
                }
            }
        }
    }
}

// -----------------------------
// 10. 개별 미션 행
// -----------------------------

@Composable
private fun RecordMissionRow(
    mission: MissionRecord
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFFFE7CF))
            .border(
                1.dp,
                Color(0xFFD7A47B),
                RoundedCornerShape(8.dp)
            )
            .padding(
                horizontal = 7.dp,
                vertical = 6.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RecordAsset(
            name = mission.iconName,
            fallback = mission.fallbackIcon,
            modifier = Modifier.size(26.dp)
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = mission.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Brown,
            modifier = Modifier.weight(1f)
        )

        if (mission.completed) {
            val checkId =
                recordDrawableId("record_check")

            if (checkId != 0) {
                Image(
                    painter = painterResource(checkId),
                    contentDescription = "완료",
                    modifier = Modifier.size(25.dp)
                )
            } else {
                Text(
                    text = "✓",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF4D972A)
                )
            }
        } else {
            Text(
                text = "○",
                fontSize = 19.sp,
                color = Color(0xFFB5A28E)
            )
        }
    }
}
