package com.team.digitaldetox.feature.achievement

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.team.digitaldetox.R
import com.team.digitaldetox.debug.DebugMissionOverrides
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val Ink = Color(0xFF663B24)
private val Paper = Color(0xFFFFEDD4)
private val Green = Color(0xFF76B847)
private val GreenLight = Color(0xFFE8F3D5)
private val CardBorder = Color(0xFFC28C55)
private val LockedCardBorder = Color(0xFFC5B099)

// 기존 업적 분류·조건 및 다른 기능에서 호출하는 저장 API 유지
enum class AchievementMetric {
    MISSIONS_COMPLETED,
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
    val missionAchievements = listOf(
        AchievementDefinition("mission_10", "첫걸음 수집가", "미션을 누적 10개 완료하기", AchievementMetric.MISSIONS_COMPLETED, 10, "개", "achievement_01"),
        AchievementDefinition("mission_50", "성실한 모험가", "미션을 누적 50개 완료하기", AchievementMetric.MISSIONS_COMPLETED, 50, "개", "achievement_02"),
        AchievementDefinition("mission_100", "미션 마스터", "미션을 누적 100개 완료하기", AchievementMetric.MISSIONS_COMPLETED, 100, "개", "achievement_03")
    )
    val detoxAchievements = listOf(
        AchievementDefinition("detox_3days", "3일의 쉼표", "하루 디톡스 목표를 3일 연속 달성하기", AchievementMetric.DETOX_BEST_STREAK_DAYS, 3, "일", "achievement_04"),
        AchievementDefinition("detox_7days", "일주일의 변화", "하루 디톡스 목표를 7일 연속 달성하기", AchievementMetric.DETOX_BEST_STREAK_DAYS, 7, "일", "achievement_05")
    )
    val all = missionAchievements + detoxAchievements
}

class AchievementStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        "offon_achievements", Context.MODE_PRIVATE
    )

    fun getTotal(metric: AchievementMetric): Int = prefs.getInt("metric_${metric.name}", 0)
    fun getUnlockedAt(id: String): Long = prefs.getLong("unlocked_$id", 0L)

    /** An unlocked condition is claimable, but the medal is obtained ONLY by tapping Claim. */
    fun isClaimed(id: String): Boolean {
        if (prefs.getBoolean("claimed_$id", false)) return true
        val achievement = AchievementCatalog.all.firstOrNull { it.id == id } ?: return false
        // A test-only completion cannot permanently grant a real medal.
        val realEligible = getUnlockedAt(id) > 0L || getTotal(achievement.metric) >= achievement.target
        return !realEligible && DebugMissionOverrides(appContext).isTestClaimed(id)
    }

    fun claimedAt(id: String): Long = prefs.getLong("claimed_at_$id", 0L)

    fun claimAchievement(id: String): Boolean {
        val achievement = AchievementCatalog.all.firstOrNull { it.id == id } ?: return false
        if (isClaimed(id)) return false
        val realEligible = getUnlockedAt(id) > 0L || getTotal(achievement.metric) >= achievement.target
        if (realEligible) {
            return prefs.edit()
                .putBoolean("claimed_$id", true)
                .putLong("claimed_at_$id", System.currentTimeMillis())
                .commit()
        }
        return achievement.metric == AchievementMetric.MISSIONS_COMPLETED &&
            DebugMissionOverrides(appContext).claimTestAchievement(id)
    }

    /** Keep the red dot visible until every claimable achievement has been claimed. */
    fun hasUnseenUnlocked(): Boolean {
        val totals = readTotals()
        return AchievementCatalog.all.any { achievement ->
            ((totals[achievement.metric] ?: 0) >= achievement.target || getUnlockedAt(achievement.id) > 0L) &&
                !isClaimed(achievement.id)
        }
    }

    // Compatibility for existing callers. Merely viewing an achievement does not claim it.
    fun markUnlockedAsSeen() = Unit

    fun reportTotal(metric: AchievementMetric, total: Int) {
        val highestValue = maxOf(getTotal(metric), total.coerceAtLeast(0))
        val editor = prefs.edit().putInt("metric_${metric.name}", highestValue)
        val now = System.currentTimeMillis()
        AchievementCatalog.all
            .filter { it.metric == metric && highestValue >= it.target }
            .forEach { achievement ->
                if (getUnlockedAt(achievement.id) == 0L) {
                    editor.putLong("unlocked_${achievement.id}", now)
                }
            }
        editor.apply()
    }

    fun reportCompletedMissions(totalCompleted: Int) {
        reportTotal(AchievementMetric.MISSIONS_COMPLETED, totalCompleted)
    }

    fun reportBestDetoxStreak(bestConsecutiveDays: Int) {
        reportTotal(AchievementMetric.DETOX_BEST_STREAK_DAYS, bestConsecutiveDays)
    }

    fun readTotals(): Map<AchievementMetric, Int> {
        val actual = AchievementMetric.values().associateWith { getTotal(it) }.toMutableMap()
        // Overrides affect the debug achievement display ONLY, not the real unlock history.
        DebugMissionOverrides(appContext).totalOverride()?.let {
            actual[AchievementMetric.MISSIONS_COMPLETED] = it
        }
        return actual
    }
}

private object AchievementPreviewData {
    val totals = mapOf(
        AchievementMetric.MISSIONS_COMPLETED to 55,
        AchievementMetric.DETOX_BEST_STREAK_DAYS to 4
    )
}

private fun progressOf(achievement: AchievementDefinition, totals: Map<AchievementMetric, Int>): Int =
    totals[achievement.metric] ?: 0

private fun isEligible(
    achievement: AchievementDefinition,
    totals: Map<AchievementMetric, Int>,
    store: AchievementStore,
    previewMode: Boolean
): Boolean = progressOf(achievement, totals) >= achievement.target ||
        (!previewMode && store.getUnlockedAt(achievement.id) > 0L)

private fun isClaimed(
    achievement: AchievementDefinition,
    totals: Map<AchievementMetric, Int>,
    store: AchievementStore,
    previewMode: Boolean
): Boolean = if (previewMode) isEligible(achievement, totals, store, true) else store.isClaimed(achievement.id)

private fun formatNumber(value: Int): String = String.format(Locale.KOREA, "%,d", value)

// 새 ach_*.png 묶음을 사용하는 상점형 업적 도감 UI.
// ach_panel / ach_card / ach_track 등은 늘려도 모서리가 유지되도록 9-slice로 그립니다.
@Composable
private fun Modifier.achievementNineSlice(
    @DrawableRes resource: Int,
    horizontalCap: Dp = 13.dp,
    verticalCap: Dp = 12.dp,
    sourceHorizontalFraction: Float = 0.10f,
    sourceVerticalFraction: Float = 0.12f,
    preserveCornerRatio: Boolean = false
): Modifier {
    val image = ImageBitmap.imageResource(resource)
    val density = LocalDensity.current
    val hCap = with(density) { horizontalCap.roundToPx() }
    val vCap = with(density) { verticalCap.roundToPx() }

    return drawBehind {
        val width = size.width.roundToInt().coerceAtLeast(2)
        val height = size.height.roundToInt().coerceAtLeast(2)
        val sw = image.width
        val sh = image.height
        val srcLeft = (sw * sourceHorizontalFraction).roundToInt().coerceIn(1, (sw / 3).coerceAtLeast(1))
        val srcTop = (sh * sourceVerticalFraction).roundToInt().coerceIn(1, (sh / 3).coerceAtLeast(1))
        // The large ach_panel is 1026 x 2048. Its corners must be scaled
        // uniformly from the image width, not independently squashed to 25dp.
        val uniformScale = width.toFloat() / sw.toFloat()
        val desiredLeft = if (preserveCornerRatio) (srcLeft * uniformScale).roundToInt() else hCap
        val desiredTop = if (preserveCornerRatio) (srcTop * uniformScale).roundToInt() else vCap
        val dstLeft = desiredLeft.coerceIn(1, ((width - 1) / 2).coerceAtLeast(1))
        val dstTop = desiredTop.coerceIn(1, ((height - 1) / 2).coerceAtLeast(1))
        val srcXs = intArrayOf(0, srcLeft, sw - srcLeft, sw)
        val srcYs = intArrayOf(0, srcTop, sh - srcTop, sh)
        val dstXs = intArrayOf(0, dstLeft, width - dstLeft, width)
        val dstYs = intArrayOf(0, dstTop, height - dstTop, height)
        for (row in 0..2) {
            for (col in 0..2) {
                val srcWidth = srcXs[col + 1] - srcXs[col]
                val srcHeight = srcYs[row + 1] - srcYs[row]
                val dstWidth = dstXs[col + 1] - dstXs[col]
                val dstHeight = dstYs[row + 1] - dstYs[row]
                if (srcWidth > 0 && srcHeight > 0 && dstWidth > 0 && dstHeight > 0) {
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(srcXs[col], srcYs[row]),
                        srcSize = IntSize(srcWidth, srcHeight),
                        dstOffset = IntOffset(dstXs[col], dstYs[row]),
                        dstSize = IntSize(dstWidth, dstHeight),
                        filterQuality = FilterQuality.None
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementSprite(
    @DrawableRes drawable: Int,
    modifier: Modifier,
    description: String? = null
) {
    val image = ImageBitmap.imageResource(drawable)
    Image(
        painter = BitmapPainter(image, filterQuality = FilterQuality.None),
        contentDescription = description,
        modifier = modifier,
        contentScale = ContentScale.FillBounds
    )
}

@DrawableRes
private fun medalFor(definition: AchievementDefinition, unlocked: Boolean): Int {
    return when (definition.id) {
        "mission_10" -> if (unlocked) R.drawable.ach_medal_purple else R.drawable.ach_medal_locked
        "mission_50" -> if (unlocked) R.drawable.ach_medal_blue else R.drawable.ach_medal_locked
        "mission_100" -> if (unlocked) R.drawable.ach_medal_red else R.drawable.ach_medal_locked
        "detox_3days" -> if (unlocked) R.drawable.ach_star_green else R.drawable.ach_star_locked
        "detox_7days" -> if (unlocked) R.drawable.ach_star_orange else R.drawable.ach_star_locked
        else -> R.drawable.ach_medal_locked
    }
}

@Composable
private fun PixelProgress(
    numerator: Int,
    denominator: Int,
    modifier: Modifier = Modifier
) {
    val fraction = if (denominator <= 0) 0f else
        (numerator.toFloat() / denominator.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(12.dp)
            .achievementNineSlice(
                R.drawable.ach_track,
                horizontalCap = 8.dp, verticalCap = 5.dp,
                sourceHorizontalFraction = 0.24f,
                sourceVerticalFraction = 0.25f
            )
            .padding(2.dp)
    ) {
        if (fraction > 0f) {
            Box(
                Modifier.fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .achievementNineSlice(
                        R.drawable.ach_fill,
                        horizontalCap = 6.dp, verticalCap = 4.dp,
                        sourceHorizontalFraction = 0.22f,
                        sourceVerticalFraction = 0.25f
                    )
            )
        }
    }
}

@Composable
private fun SummaryRow(unlocked: Int) {
    Column(
        Modifier.fillMaxWidth()
            .height(65.dp)
            .achievementNineSlice(
                R.drawable.ach_summary,
                horizontalCap = 15.dp, verticalCap = 12.dp,
                sourceHorizontalFraction = 0.12f,
                sourceVerticalFraction = 0.22f
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "수집한 메달", color = Ink, fontWeight = FontWeight.Black,
                fontSize = 15.sp, modifier = Modifier.weight(1f)
            )
            Text(
                "$unlocked / ${AchievementCatalog.all.size}개",
                color = Ink, fontWeight = FontWeight.Black, fontSize = 16.sp
            )
        }
        Spacer(Modifier.height(7.dp))
        PixelProgress(unlocked, AchievementCatalog.all.size, Modifier.fillMaxWidth())
    }
}

@Composable
private fun FilterTabs(selected: Int, onSelect: (Int) -> Unit) {
    val active = intArrayOf(
        R.drawable.ach_tab_all_selected,
        R.drawable.ach_tab_earned_selected,
        R.drawable.ach_tab_pending_selected
    )
    val inactive = intArrayOf(
        R.drawable.ach_tab_all_idle,
        R.drawable.ach_tab_earned_idle,
        R.drawable.ach_tab_pending_idle
    )
    val titles = listOf("전체", "획득", "미획득")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        titles.forEachIndexed { index, label ->
            AchievementSprite(
                drawable = if (selected == index) active[index] else inactive[index],
                modifier = Modifier.weight(1f).height(43.dp).clickable { onSelect(index) },
                description = "$label 필터"
            )
        }
    }
}

@Composable
private fun AchievementItem(
    item: AchievementDefinition,
    value: Int,
    unlocked: Boolean,
    claimable: Boolean,
    onClick: () -> Unit,
    onClaim: () -> Unit
) {
    val shownProgress = value.coerceAtMost(item.target).coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .achievementNineSlice(
                if (unlocked) R.drawable.ach_card else R.drawable.ach_card_locked,
                horizontalCap = 19.dp,
                verticalCap = 17.dp,
                sourceHorizontalFraction = 0.09f,
                sourceVerticalFraction = 0.18f
            )
            // 원본 PNG의 외곽선이 얇아지지 않도록 실제 카드 테두리를 함께 고정.
            .border(
                width = 1.5.dp,
                color = if (unlocked) CardBorder else LockedCardBorder,
                shape = RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        AchievementSprite(
            medalFor(item, unlocked),
            Modifier.size(55.dp), item.title
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    item.title,
                    fontSize = 14.sp,
                    color = if (unlocked) Ink else Color(0xFF958579),
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                when {
                    unlocked -> AchievementSprite(
                        R.drawable.ach_done_label,
                        Modifier.width(69.dp).height(25.dp),
                        "획득 완료"
                    )
                    claimable -> Box(
                        modifier = Modifier
                            .width(75.dp).height(26.dp)
                            .background(Color(0xFFF2B6AD), RoundedCornerShape(6.dp))
                            .border(2.dp, Color(0xFF92554B), RoundedCornerShape(6.dp))
                            .clickable(onClick = onClaim),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "획득하기", color = Color(0xFF66382D),
                            fontSize = 11.sp, fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                    else -> AchievementSprite(
                        R.drawable.ach_lock,
                        Modifier.size(23.dp),
                        "잠긴 업적"
                    )
                }
            }
            Text(
                item.description,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = if (unlocked) Color(0xFF987257) else Color(0xFF9F968D)
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelProgress(
                    shownProgress, item.target,
                    Modifier.weight(1f)
                )
                Text(
                    "${formatNumber(shownProgress)} / ${formatNumber(item.target)}",
                    color = if (unlocked) Ink else Color(0xFF897E72),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.width(52.dp)
                )
            }
        }
    }
}

@Composable
private fun AchievementGroup(
    heading: String,
    allItems: List<AchievementDefinition>,
    items: List<AchievementDefinition>,
    totals: Map<AchievementMetric, Int>,
    store: AchievementStore,
    previewMode: Boolean,
    onSelect: (AchievementDefinition) -> Unit,
    onClaim: (AchievementDefinition) -> Unit
) {
    if (items.isEmpty()) return
    val earnedCount = allItems.count { isClaimed(it, totals, store, previewMode) }
    Row(
        Modifier.fillMaxWidth().height(25.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            heading, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f)
        )
        Text(
            "$earnedCount / ${allItems.size}",
            color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold
        )
    }
    Spacer(Modifier.height(6.dp))
    items.forEach { definition ->
        AchievementItem(
            item = definition,
            value = progressOf(definition, totals),
            unlocked = isClaimed(definition, totals, store, previewMode),
            claimable = isEligible(definition, totals, store, previewMode) &&
                !isClaimed(definition, totals, store, previewMode),
            onClick = { onSelect(definition) },
            onClaim = { onClaim(definition) }
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun AchievementScreen(
    onBack: () -> Unit,
    previewMode: Boolean = false,
    showBackground: Boolean = true
) {
    val context = LocalContext.current
    val store = remember(context) { AchievementStore(context) }
    val totals = if (previewMode) AchievementPreviewData.totals else store.readTotals()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var selectedAchievement by remember { mutableStateOf<AchievementDefinition?>(null) }
    var claimRevision by remember { mutableIntStateOf(0) }
    var justClaimed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(justClaimed) {
        if (justClaimed != null) {
            delay(2_100L)
            justClaimed = null
        }
    }

    fun claimAndCelebrate(definition: AchievementDefinition) {
        if (!previewMode && store.claimAchievement(definition.id)) {
            claimRevision += 1
            justClaimed = "${definition.title} 획득!"
            selectedAchievement = null
        }
    }

    val unlockedCount = AchievementCatalog.all.count { isClaimed(it, totals, store, previewMode) }
    val missions = AchievementCatalog.missionAchievements.filter {
        val claimed = isClaimed(it, totals, store, previewMode)
        filter == 0 || (filter == 1 && claimed) || (filter == 2 && !claimed)
    }
    val detox = AchievementCatalog.detoxAchievements.filter {
        val claimed = isClaimed(it, totals, store, previewMode)
        filter == 0 || (filter == 1 && claimed) || (filter == 2 && !claimed)
    }

    Box(Modifier.fillMaxSize()) {
        if (showBackground) {
            Image(
                painter = painterResource(R.drawable.village_background),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().blur(8.dp),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(Color(0x5E000000)))
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 17.dp),
            contentAlignment = Alignment.Center
        ) {
            val panelWidth = maxWidth.coerceAtMost(370.dp)
            // 5개 카드가 가능한 화면에서는 모두 보이도록 높이를 확보합니다.
            // 작은 기기에서는 아래 카드 목록만 스크롤됩니다.
            val panelHeight = (maxHeight - 30.dp).coerceAtMost(790.dp)

            Box(
                Modifier.width(panelWidth)
                    .height(panelHeight)
                    .achievementNineSlice(
                        R.drawable.ach_panel,
                        sourceHorizontalFraction = 0.105f,
                        sourceVerticalFraction = 0.052f,
                        preserveCornerRatio = true
                    )
            ) {
                // 제목판 공간을 따로 예약하여 제목·필터·카드가 서로 겹치지 않음.
                Column(
                    Modifier.fillMaxSize()
                        .padding(start = 19.dp, end = 19.dp, top = 56.dp, bottom = 14.dp)
                ) {
                    // 참고 이미지 순서: 제목판 -> 필터 -> 수집 현황 -> 업적 목록.
                    FilterTabs(filter) { filter = it }
                    Spacer(Modifier.height(10.dp))
                    SummaryRow(unlockedCount)
                    Spacer(Modifier.height(11.dp))

                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        AchievementGroup(
                            heading = "미션 업적",
                            allItems = AchievementCatalog.missionAchievements,
                            items = missions,
                            totals = totals, store = store, previewMode = previewMode,
                            onSelect = { selectedAchievement = it },
                            onClaim = { claimAndCelebrate(it) }
                        )
                        if (missions.isNotEmpty() && detox.isNotEmpty()) {
                            Spacer(Modifier.height(5.dp))
                        }
                        AchievementGroup(
                            heading = "디톡스 업적",
                            allItems = AchievementCatalog.detoxAchievements,
                            items = detox,
                            totals = totals, store = store, previewMode = previewMode,
                            onSelect = { selectedAchievement = it },
                            onClaim = { claimAndCelebrate(it) }
                        )
                        if (missions.isEmpty() && detox.isEmpty()) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 25.dp), contentAlignment = Alignment.Center) {
                                Text("조건에 해당하는 업적이 없어요.", fontSize = 12.sp, color = Ink)
                            }
                        }
                    }
                }

                AchievementSprite(
                    R.drawable.ach_header,
                    Modifier.align(Alignment.TopCenter)
                        .offset(y = (-24).dp)
                        .width(206.dp)
                        .height(62.dp),
                    "업적 도감"
                )
                AchievementSprite(
                    R.drawable.ach_close,
                    Modifier.align(Alignment.TopEnd)
                        .padding(top = 12.dp, end = 13.dp)
                        .size(35.dp)
                        .clickable(onClick = onBack),
                    "닫기"
                )
            }
        }

        justClaimed?.let { message ->
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = 28.dp)
                    .achievementNineSlice(R.drawable.ach_tab_selected, 18.dp, 9.dp)
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(message, fontSize = 14.sp, fontWeight = FontWeight.Black, color = Ink)
            }
        }
        selectedAchievement?.let { definition ->
            AchievementInfoDialog(
                item = definition,
                value = progressOf(definition, totals),
                unlocked = isClaimed(definition, totals, store, previewMode),
                eligible = isEligible(definition, totals, store, previewMode),
                unlockedAt = if (previewMode) 0L else store.claimedAt(definition.id),
                previewMode = previewMode,
                onClaim = { claimAndCelebrate(definition) },
                onClose = { selectedAchievement = null }
            )
        }
    }
}

@Composable
private fun AchievementInfoDialog(
    item: AchievementDefinition,
    value: Int,
    unlocked: Boolean,
    eligible: Boolean,
    unlockedAt: Long,
    previewMode: Boolean,
    onClaim: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(onDismissRequest = onClose) {
        Box(
            Modifier.fillMaxWidth()
                .heightIn(max = 465.dp)
                .achievementNineSlice(
                    R.drawable.ach_panel,
                    sourceHorizontalFraction = 0.105f,
                    sourceVerticalFraction = 0.052f,
                    preserveCornerRatio = true
                )
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AchievementSprite(medalFor(item, unlocked), Modifier.size(101.dp), item.title)
                Spacer(Modifier.height(12.dp))
                Text(item.title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Ink)
                Spacer(Modifier.height(8.dp))
                Text(item.description, fontSize = 12.sp, lineHeight = 18.sp, color = Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                PixelProgress(value, item.target, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        unlocked -> "획득 완료"
                        eligible -> "달성 완료 · 수령 대기"
                        else -> "${formatNumber(value)} / ${formatNumber(item.target)} ${item.unit}"
                    },
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Ink
                )
                if (unlocked) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            previewMode -> "시연용 획득 상태"
                            unlockedAt > 0L -> "획득 날짜: " + SimpleDateFormat("yyyy.MM.dd", Locale.KOREA).format(Date(unlockedAt))
                            else -> "획득 조건을 달성했어요!"
                        },
                        fontSize = 11.sp, color = Green
                    )
                }
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.width(132.dp).height(42.dp)
                        .achievementNineSlice(R.drawable.ach_tab_selected, 18.dp, 9.dp)
                        .clickable(onClick = if (eligible && !unlocked && !previewMode) onClaim else onClose),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (eligible && !unlocked && !previewMode) "획득하기" else "확인",
                        fontSize = 13.sp, color = Ink, fontWeight = FontWeight.Black
                    )
                }
            }
            AchievementSprite(
                R.drawable.ach_header_blank,
                Modifier.align(Alignment.TopCenter).offset(y = (-18).dp)
                    .width(176.dp).height(53.dp),
                "업적 상세"
            )
            Text(
                "업적 상세",
                fontSize = 15.sp, fontWeight = FontWeight.Black, color = Ink,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
            )
            AchievementSprite(
                R.drawable.ach_close,
                Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp)
                    .size(30.dp).clickable(onClick = onClose),
                "닫기"
            )
        }
    }
}
