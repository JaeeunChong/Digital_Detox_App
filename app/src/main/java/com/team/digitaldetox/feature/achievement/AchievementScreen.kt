
package com.team.digitaldetox.feature.achievement

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.team.digitaldetox.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------
// 1. OFF:ON 디자인 색상
// ---------------------------------

private val Ink = Color(0xFF663B24)
private val Paper = Color(0xFFFFEDD4)
private val PaperLight = Color(0xFFFFF7E8)
private val Green = Color(0xFF76B847)
private val GreenLight = Color(0xFFE8F3D5)
private val Edge = Color(0xFFB98258)

// ---------------------------------
// 2. 업적 달성 기준
// ---------------------------------

enum class AchievementMetric {
    // 지금까지 완료한 미션 총개수
    MISSIONS_COMPLETED,

    // 역대 최장 연속 디톡스 성공 일수
    DETOX_BEST_STREAK_DAYS
}

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val metric: AchievementMetric,
    val target: Int,
    val unit: String,
    val imageName: String
)

object AchievementCatalog {

    // 미션 업적: 10 → 50 → 100개
    val missionAchievements = listOf(
        AchievementDefinition(
            id = "mission_10",
            title = "첫걸음 수집가",
            description = "미션을 누적 10개 완료하기",
            metric = AchievementMetric.MISSIONS_COMPLETED,
            target = 10,
            unit = "개",
            imageName = "achievement_01"
        ),
        AchievementDefinition(
            id = "mission_50",
            title = "성실한 모험가",
            description = "미션을 누적 50개 완료하기",
            metric = AchievementMetric.MISSIONS_COMPLETED,
            target = 50,
            unit = "개",
            imageName = "achievement_02"
        ),
        AchievementDefinition(
            id = "mission_100",
            title = "미션 마스터",
            description = "미션을 누적 100개 완료하기",
            metric = AchievementMetric.MISSIONS_COMPLETED,
            target = 100,
            unit = "개",
            imageName = "achievement_03"
        )
    )

    // 디톡스 업적: 3일 → 7일 연속 성공
    val detoxAchievements = listOf(
        AchievementDefinition(
            id = "detox_3days",
            title = "3일의 쉼표",
            description = "하루 디톡스 목표를 3일 연속 달성하기",
            metric = AchievementMetric.DETOX_BEST_STREAK_DAYS,
            target = 3,
            unit = "일",
            imageName = "achievement_04"
        ),
        AchievementDefinition(
            id = "detox_7days",
            title = "일주일의 변화",
            description = "하루 디톡스 목표를 7일 연속 달성하기",
            metric = AchievementMetric.DETOX_BEST_STREAK_DAYS,
            target = 7,
            unit = "일",
            imageName = "achievement_05"
        )
    )

    val all = missionAchievements + detoxAchievements
}

// ---------------------------------
// 3. 실제 업적 데이터 저장
// ---------------------------------

class AchievementStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(
            "offon_achievements",
            Context.MODE_PRIVATE
        )

    fun getTotal(
        metric: AchievementMetric
    ): Int {
        return prefs.getInt(
            "metric_${metric.name}",
            0
        )
    }

    fun getUnlockedAt(id: String): Long {
        return prefs.getLong(
            "unlocked_$id",
            0L
        )
    }

    // 외부 기능에서 누적 달성값을 전달
    fun reportTotal(
        metric: AchievementMetric,
        total: Int
    ) {
        // 한 번 달성한 최고 기록은 감소하지 않음
        val highestValue = maxOf(
            getTotal(metric),
            total.coerceAtLeast(0)
        )

        val editor = prefs.edit()

        editor.putInt(
            "metric_${metric.name}",
            highestValue
        )

        val now = System.currentTimeMillis()

        // 조건을 달성한 메달의 최초 획득 시각 저장
        AchievementCatalog.all
            .filter {
                it.metric == metric &&
                        highestValue >= it.target
            }
            .forEach { achievement ->
                if (getUnlockedAt(achievement.id) == 0L) {
                    editor.putLong(
                        "unlocked_${achievement.id}",
                        now
                    )
                }
            }

        editor.apply()
    }

    // B 미션 기능에서 사용
    fun reportCompletedMissions(
        totalCompleted: Int
    ) {
        reportTotal(
            AchievementMetric.MISSIONS_COMPLETED,
            totalCompleted
        )
    }

    // A 디톡스 기능에서 사용
    fun reportBestDetoxStreak(
        bestConsecutiveDays: Int
    ) {
        reportTotal(
            AchievementMetric.DETOX_BEST_STREAK_DAYS,
            bestConsecutiveDays
        )
    }

    fun readTotals(): Map<AchievementMetric, Int> {
        return AchievementMetric.values()
            .associateWith { getTotal(it) }
    }
}

// ---------------------------------
// 4. 화면 시연용 데이터
// 실제 저장 데이터와 분리
// ---------------------------------

private object AchievementPreviewData {

    val totals = mapOf(
        // 미션 55개 달성
        // → 10개, 50개 업적 획득
        AchievementMetric.MISSIONS_COMPLETED to 55,

        // 디톡스 최장 4일 연속 성공
        // → 3일 업적 획득
        AchievementMetric.DETOX_BEST_STREAK_DAYS to 4
    )
}

// ---------------------------------
// 5. 업적 계산 함수
// ---------------------------------

private fun progressOf(
    achievement: AchievementDefinition,
    totals: Map<AchievementMetric, Int>
): Int {
    return totals[achievement.metric] ?: 0
}

private fun isUnlocked(
    achievement: AchievementDefinition,
    totals: Map<AchievementMetric, Int>,
    store: AchievementStore,
    previewMode: Boolean
): Boolean {

    val reached =
        progressOf(achievement, totals) >=
                achievement.target

    // 실제 사용 중에는 저장된 최초 획득 기록도 확인
    return reached || (
            !previewMode &&
                    store.getUnlockedAt(achievement.id) > 0L
            )
}

private fun formatNumber(value: Int): String {
    return String.format(
        Locale.KOREA,
        "%,d",
        value
    )
}

// ---------------------------------
// 6. PNG 이미지 불러오기
// ---------------------------------

@Composable
private fun medalImageId(name: String): Int {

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
private fun MedalImage(
    achievement: AchievementDefinition,
    unlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val imageId = medalImageId(
        achievement.imageName
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (imageId != 0) {

            val grayscale = remember {
                ColorMatrix().apply {
                    setToSaturation(0f)
                }
            }

            Image(
                painter = painterResource(imageId),
                contentDescription = achievement.title,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(
                        if (unlocked) 1f
                        else 0.42f
                    ),
                contentScale = ContentScale.Fit,
                colorFilter = if (unlocked) {
                    null
                } else {
                    ColorFilter.colorMatrix(grayscale)
                }
            )

        } else {
            // 메달 PNG가 아직 없을 경우 임시 이미지
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(
                        if (unlocked) 1f
                        else 0.42f
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(57.dp)
                        .border(
                            5.dp,
                            Color(0xFFB78333),
                            CircleShape
                        )
                        .background(
                            Color(0xFFFFD56D),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "★",
                        fontSize = 32.sp,
                        color = Color(0xFF995917)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(61.dp)
                        .height(10.dp)
                        .background(
                            Color(0xFF83B84D)
                        )
                )
            }
        }

        // 잠긴 메달에만 자물쇠 표시
        if (!unlocked) {
            Text(
                text = "🔒",
                fontSize = 18.sp,
                modifier = Modifier.align(
                    Alignment.BottomEnd
                )
            )
        }
    }
}

// ---------------------------------
// 7. 진행률 표시
// ---------------------------------

@Composable
private fun AchievementProgressBar(
    progress: Int,
    target: Int,
    modifier: Modifier = Modifier
) {
    val fraction = if (target <= 0) {
        0f
    } else {
        (
                progress.toFloat() / target
                ).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .height(8.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(Color(0xFFE6D6C1))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(Green)
        )
    }
}

// ---------------------------------
// 8. 메달 카드
// ---------------------------------

@Composable
private fun AchievementCard(
    achievement: AchievementDefinition,
    progress: Int,
    unlocked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(180.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (unlocked) PaperLight
                else Color(0xFFE9E3D9)
            )
            .border(
                2.dp,
                if (unlocked) Edge
                else Color(0xFFC7BCAF),
                RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onClick)
            .padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MedalImage(
            achievement = achievement,
            unlocked = unlocked,
            modifier = Modifier.size(83.dp)
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = achievement.title,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Black,
            color = if (unlocked) Ink
            else Color(0xFF9A8D80),
            textAlign = TextAlign.Center,
            maxLines = 2
        )

        Spacer(Modifier.weight(1f))

        AchievementProgressBar(
            progress = progress,
            target = achievement.target,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(5.dp))

        Text(
            text = if (unlocked) {
                "획득 완료 ✓"
            } else {
                "${formatNumber(progress)} / " +
                        formatNumber(achievement.target)
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (unlocked) {
                Color(0xFF4E8E30)
            } else {
                Color(0xFF978878)
            }
        )
    }
}

// ---------------------------------
// 9. 카테고리별 메달 진열
// ---------------------------------

@Composable
private fun AchievementSection(
    title: String,
    description: String,
    achievements: List<AchievementDefinition>,
    totals: Map<AchievementMetric, Int>,
    store: AchievementStore,
    previewMode: Boolean,
    onAchievementClick: (AchievementDefinition) -> Unit
) {
    if (achievements.isEmpty()) {
        return
    }

    val earnedCount = achievements.count {
        isUnlocked(
            it,
            totals,
            store,
            previewMode
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                fontSize = 17.sp,
                color = Ink,
                fontWeight = FontWeight.Black
            )

            Text(
                text = description,
                fontSize = 11.sp,
                color = Color(0xFF9B795F)
            )
        }

        Text(
            text = "$earnedCount / ${achievements.size}",
            fontSize = 13.sp,
            color = Ink,
            fontWeight = FontWeight.Bold
        )
    }

    Spacer(Modifier.height(11.dp))

    // 3열 진열장. 디톡스 2개는 마지막 한 칸을 비움
    achievements.chunked(3).forEach { rowItems ->

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                Arrangement.spacedBy(7.dp)
        ) {
            rowItems.forEach { achievement ->

                val progress = progressOf(
                    achievement,
                    totals
                )

                val unlocked = isUnlocked(
                    achievement,
                    totals,
                    store,
                    previewMode
                )

                AchievementCard(
                    achievement = achievement,
                    progress = progress,
                    unlocked = unlocked,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onAchievementClick(achievement)
                    }
                )
            }

            repeat(3 - rowItems.size) {
                Spacer(
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

// ---------------------------------
// 10. 업적 화면
// ---------------------------------

@Composable
fun AchievementScreen(
    onBack: () -> Unit,
    previewMode: Boolean = false
) {
    val context = LocalContext.current

    val store = remember(context) {
        AchievementStore(context)
    }

    val totals = if (previewMode) {
        AchievementPreviewData.totals
    } else {
        store.readTotals()
    }

    var filter by rememberSaveable {
        mutableIntStateOf(0)
    }

    var selectedAchievement by remember {
        mutableStateOf<AchievementDefinition?>(null)
    }

    val unlockedCount =
        AchievementCatalog.all.count { achievement ->
            isUnlocked(
                achievement,
                totals,
                store,
                previewMode
            )
        }

    val filteredMission =
        AchievementCatalog.missionAchievements.filter {
                achievement ->
            val unlocked = isUnlocked(
                achievement,
                totals,
                store,
                previewMode
            )

            when (filter) {
                1 -> unlocked
                2 -> !unlocked
                else -> true
            }
        }

    val filteredDetox =
        AchievementCatalog.detoxAchievements.filter {
                achievement ->
            val unlocked = isUnlocked(
                achievement,
                totals,
                store,
                previewMode
            )

            when (filter) {
                1 -> unlocked
                2 -> !unlocked
                else -> true
            }
        }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 기존 숲 배경
        Image(
            painter = painterResource(
                R.drawable.village_background
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC8FBEAD4))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = 15.dp,
                    vertical = 18.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 470.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Paper)
                    .border(
                        3.dp,
                        Ink,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(14.dp)
            ) {
                // 상단 제목과 닫기
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "🏆 업적 도감",
                        fontSize = 23.sp,
                        color = Ink,
                        fontWeight = FontWeight.Black
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(PaperLight)
                            .border(
                                2.dp,
                                Ink,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable(onClick = onBack)
                            .padding(
                                horizontal = 11.dp,
                                vertical = 5.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "×",
                            fontSize = 22.sp,
                            color = Ink,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "디지털 쉼표를 모아 완성하는 나의 컬렉션",
                    fontSize = 12.sp,
                    color = Color(0xFF9B795F)
                )

                Spacer(Modifier.height(19.dp))

                // 전체 수집 현황
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "수집한 메달",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )

                    Text(
                        text = "$unlockedCount / 5개",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        color = Ink
                    )
                }

                Spacer(Modifier.height(8.dp))

                AchievementProgressBar(
                    progress = unlockedCount,
                    target = 5,
                    modifier = Modifier.fillMaxWidth()
                )

                if (previewMode) {
                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "※ 현재는 시연용 업적 데이터입니다.",
                        fontSize = 11.sp,
                        color = Color(0xFF9B795F)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 전체 / 획득 / 미획득
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.spacedBy(7.dp)
                ) {
                    listOf(
                        "전체",
                        "획득",
                        "미획득"
                    ).forEachIndexed { index, label ->

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    if (filter == index) GreenLight
                                    else PaperLight
                                )
                                .border(
                                    1.5.dp,
                                    if (filter == index) Green
                                    else Edge,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    filter = index
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                color = Ink,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(21.dp))

                // 미션 메달 3개
                AchievementSection(
                    title = "미션 업적",
                    description = "누적 미션 완료 개수",
                    achievements = filteredMission,
                    totals = totals,
                    store = store,
                    previewMode = previewMode,
                    onAchievementClick = {
                        selectedAchievement = it
                    }
                )

                if (filteredMission.isNotEmpty() &&
                    filteredDetox.isNotEmpty()
                ) {
                    Spacer(Modifier.height(17.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Color(0xFFD7B79A)
                            )
                    )

                    Spacer(Modifier.height(17.dp))
                }

                // 연속 디톡스 메달 2개
                AchievementSection(
                    title = "디톡스 업적",
                    description = "역대 최장 연속 목표 성공 일수",
                    achievements = filteredDetox,
                    totals = totals,
                    store = store,
                    previewMode = previewMode,
                    onAchievementClick = {
                        selectedAchievement = it
                    }
                )

                if (filteredMission.isEmpty() &&
                    filteredDetox.isEmpty()
                ) {
                    Text(
                        text = "해당하는 업적이 없어요.",
                        fontSize = 13.sp,
                        color = Color(0xFF987054),
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        }

        // 메달 상세 팝업
        selectedAchievement?.let { achievement ->

            AchievementDetailDialog(
                achievement = achievement,
                progress = progressOf(
                    achievement,
                    totals
                ),
                unlocked = isUnlocked(
                    achievement,
                    totals,
                    store,
                    previewMode
                ),
                unlockedAt = if (previewMode) {
                    0L
                } else {
                    store.getUnlockedAt(
                        achievement.id
                    )
                },
                previewMode = previewMode,
                onClose = {
                    selectedAchievement = null
                }
            )
        }
    }
}

// ---------------------------------
// 11. 메달 상세 팝업
// ---------------------------------

@Composable
private fun AchievementDetailDialog(
    achievement: AchievementDefinition,
    progress: Int,
    unlocked: Boolean,
    unlockedAt: Long,
    previewMode: Boolean,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Paper)
                .border(
                    3.dp,
                    Ink,
                    RoundedCornerShape(20.dp)
                )
                .padding(19.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (unlocked) {
                    "업적 달성!"
                } else {
                    "아직 잠겨 있는 업적"
                },
                fontSize = 19.sp,
                color = Ink,
                fontWeight = FontWeight.Black
            )

            Spacer(Modifier.height(14.dp))

            MedalImage(
                achievement = achievement,
                unlocked = unlocked,
                modifier = Modifier.size(125.dp)
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = achievement.title,
                fontSize = 21.sp,
                color = Ink,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = achievement.description,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = Color(0xFF94735B),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            AchievementProgressBar(
                progress = if (unlocked) {
                    achievement.target
                } else {
                    progress
                },
                target = achievement.target,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = if (unlocked) {
                    "달성 완료"
                } else {
                    "${formatNumber(progress)} / " +
                            "${formatNumber(achievement.target)} " +
                            achievement.unit
                },
                fontSize = 14.sp,
                color = Ink,
                fontWeight = FontWeight.Bold
            )

            if (unlocked) {
                Spacer(Modifier.height(11.dp))

                Text(
                    text = when {
                        previewMode ->
                            "시연용 획득 상태"

                        unlockedAt > 0L -> {
                            val formatter =
                                SimpleDateFormat(
                                    "yyyy.MM.dd",
                                    Locale.KOREA
                                )

                            "획득 날짜: " +
                                    formatter.format(
                                        Date(unlockedAt)
                                    )
                        }

                        else ->
                            "획득 조건을 달성했어요!"
                    },
                    fontSize = 12.sp,
                    color = Color(0xFF538D36)
                )
            }

            Spacer(Modifier.height(22.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(GreenLight)
                    .border(
                        2.dp,
                        Green,
                        RoundedCornerShape(11.dp)
                    )
                    .clickable(onClick = onClose)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "확인",
                    fontSize = 15.sp,
                    color = Ink,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}
