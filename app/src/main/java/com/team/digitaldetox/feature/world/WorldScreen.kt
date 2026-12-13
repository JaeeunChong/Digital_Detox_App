
package com.team.digitaldetox.feature.world

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.shop.GiftItem
import com.team.digitaldetox.feature.shop.GiftStorage
import com.team.digitaldetox.feature.shop.HomeShopTabs
import com.team.digitaldetox.feature.shop.ShopItem
import com.team.digitaldetox.feature.shop.ShopOwnership
import com.team.digitaldetox.feature.shop.ShopTab
import com.team.digitaldetox.feature.shop.ShopWindow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.runtime.DisposableEffect

// Same palette as the onboarding paper panels.
private val Ink = Color(0xFF552B12)

/**
 * C. Village screen: the village lands the user swipes through, with the level (affinity)
 * card and leaf counter on top.
 *
 * The first page is the home land with the character. The other pages are new lands that
 * open in order, without end (proposal 3 in issue #4). A new land starts barren and can be
 * opened and raised to normal and then good with level and leaves, and its picture changes
 * each time. The character moves to the open land the user stops on. When the next land can
 * be opened, a bridge appears on the land before it (glowing, with a NEW badge) and stays
 * after that land opens; tapping it slides to the next land. A level-up (from a new
 * [progress]) and an opening or upgrade each pop up a short notice.
 *
 * The village (opened lands, stages, leaves, where the character is) is saved on the phone
 * with [VillageStore], so it stays after the app is closed, and is kept through rotation.
 *
 * @param onBack Returns to the test home. There is no button for it: the phone's back key calls it.
 * @param progress Level and affinity from the residents. Defaults to [VillageProgress.Start]
 *   (Lv. 1, no leaves) until the data sources are agreed in issue #4. Only a progress ahead of
 *   the saved one is applied, so a saved village is never pulled back.
 * @param character "boy" or "girl", the character chosen in onboarding.
 * @param nickname Name typed in onboarding, shown right of the level. Nothing is shown if blank.
 * @param onTab Called when a tab of the bottom bar other than the shop is tapped, to open that screen.
 *   Not passed from `AppNavGraph` yet: C does not edit common files, so the integration lead
 *   connects it (`nickname = nickname` in the `world` route).
 */
@Composable
fun WorldScreen(
    onBack: () -> Unit,
    progress: VillageProgress = VillageProgress.Start,
    character: String = "boy",
    nickname: String = "",
    onTab: (VillageTab) -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember(context) { VillageStore(context) }
    // Saveable: kept when the activity is rebuilt on rotation. The saved village is read once.
    val saved = remember(store) { store.load() }
    var current by rememberSaveable(stateSaver = ProgressSaver) { mutableStateOf(saved?.progress ?: progress) }
    var lands by rememberSaveable(stateSaver = LandsSaver) { mutableStateOf(saved?.lands ?: VillageRegion.Start) }
    // The one main character lives on a single land. It moves only after a swipe has fully
    // settled on an open land, so a half-swiped screen never shows two characters.
    var characterPage by rememberSaveable { mutableIntStateOf(saved?.characterPage ?: 0) }
    var notice by remember { mutableStateOf<VillageNotice?>(null) }
    // The resident whose talk window is open; its gift is taken from the window's button.
    var talking by remember { mutableStateOf<ResidentKind?>(null) }
    var showShop by rememberSaveable { mutableStateOf(false) }
    var showHouseTimer by rememberSaveable { mutableStateOf(false) }
    val houseTimer = remember(context) { HouseDetoxTimerState(context.applicationContext) }
    // 재진입/프로세스 복구 시 진행 중 세션은 반드시 타이머 화면에서 보여줍니다.
    LaunchedEffect(houseTimer.isRunning) {
        if (houseTimer.isRunning) showHouseTimer = true
    }
    LaunchedEffect(houseTimer) {
        while (true) {
            houseTimer.tick()
            // Reflect rewards committed by the mission controller while this screen stays alive.
            store.load()?.let { persisted ->
                if (persisted.progress != current) current = persisted.progress
                if (persisted.lands != lands) lands = persisted.lands
                if (persisted.characterPage != characterPage) characterPage = persisted.characterPage
            }
            // 같은 마을 저장소에 지급 이력을 함께 기록해 중복 지급을 방지합니다.
            houseTimer.claimRewardToVillage(
                VillageState(current, lands, characterPage)
            )?.let { (updatedVillage, leavesEarned) ->
                current = updatedVillage.progress
                notice = if (leavesEarned == 0) {
                    VillageNotice(
                        "오늘 보상 한도 도달",
                        listOf("집 디톡스 보상은 하루 최대 900개예요.")
                    )
                } else {
                    VillageNotice(
                        "디톡스 보상!",
                        listOf("성공률 ${houseTimer.lastSuccessPercent}%", "나뭇잎 +$leavesEarned")
                    )
                }
            }
            delay(500L)
        }
    }
    // Apply all village changes to the most recent persisted state, then refresh Compose state.
    fun updateVillage(change: (VillageState) -> VillageState?): VillageState? {
        val updated = store.update(change) ?: return null
        current = updated.progress
        lands = updated.lands
        characterPage = updated.characterPage
        return updated
    }

    // What was bought in the shop. Held here so a purchase shows on the land as soon as it is made.
    var ownership by remember(context) { mutableStateOf(ShopOwnership.load(context)) }
    // The character wears the outfit in use, so buying or using one in the shop changes it at once.
    // Decoded once per outfit and shared: the picture is large, so loading it twice wastes memory.
    val characterBitmap = ImageBitmap.imageResource(characterImage(character, ownership.outfitInUse()))
    // Resident gifts, which pile up on each day the app is opened. MainActivity counts the day
    // when the app comes to the front; the village counts it too, in case a new day began while
    // it was open, and reads the gifts again.
    var stock by remember(context) { mutableStateOf(ResidentStock.recordVisit(context)) }
    LifecycleResumeEffect(context) {
        stock = ResidentStock.recordVisit(context)
        houseTimer.tick()
        store.load()?.let { persisted ->
            current = persisted.progress
            lands = persisted.lands
            characterPage = persisted.characterPage
        }
        ownership = ShopOwnership.load(context)
        if (houseTimer.isRunning) showHouseTimer = true
        onPauseOrDispose { }
    }
    // The shop storage: the gifts put down on each land. Read again when the shop closes, since
    // boxes are opened there.
    var gifts by remember(context, showShop) { mutableStateOf(GiftStorage.load(context)) }
    // Opens on the land the character is on. The pager keeps its page through rotation itself.
    val pagerState = rememberPagerState(initialPage = characterPage) { lands.size }
    // Do not auto-save a stale Compose snapshot: it can erase mission rewards.
    // Currency and land edits are committed explicitly through updateVillage().
    LaunchedEffect(pagerState.settledPage, lands) {
        val settled = pagerState.settledPage
        if (lands.getOrNull(settled)?.isUnlocked == true && settled != characterPage) {
            updateVillage { latest ->
                if (latest.lands.getOrNull(settled)?.isUnlocked == true)
                    latest.copy(characterPage = settled) else null
            }
        }
    }
    val scope = rememberCoroutineScope()
    val nextLocked = lands.nextLockedIndex()

    // Only the latest resident of each kind gives gifts; its bubble shows on its land while it
    // has any ready, with how many.
    fun bubblesOn(page: Int): Map<ResidentKind, Int> =
        if (!lands[page].isUnlocked) emptyMap()
        else ResidentKind.entries
            .filter { ResidentGifts.activeRegion(it, ownership, lands.lastIndex) == page && stock.count(it) > 0 }
            .associateWith { stock.count(it) }
    fun takeGift(kind: ResidentKind) {
        // Read the latest ownership and land count before determining the active region.
        // The grant, gift consumption, and squirrel boxes are committed as one transaction.
        val latestOwnership = ShopOwnership.load(context)
        val latestVillage = store.load()
        val region = ResidentGifts.activeRegion(
            kind,
            latestOwnership,
            latestVillage?.lands?.lastIndex ?: lands.lastIndex
        )
        val beforeLevel = latestVillage?.progress?.level ?: current.level
        val claimed = store.claimResidentGift(kind, region)
        if (claimed == null) {
            // Already claimed, or the durable write did not succeed.
            stock = store.loadResidentStock()
            return
        }

        // Update the screen only after the transaction has succeeded.
        current = claimed.village.progress
        lands = claimed.village.lands
        characterPage = claimed.village.characterPage
        stock = claimed.stock
        gifts = claimed.storage
        ownership = latestOwnership

        when (kind) {
            ResidentKind.Bird -> {
                notice = VillageNotice.gift(
                    kind,
                    "${kind.label}가 선물을 줬어요",
                    listOf("나뭇잎 +${claimed.amount}")
                )
            }
            ResidentKind.Rabbit -> {
                val after = claimed.village.progress
                val levelUp = if (after.level > beforeLevel) {
                    VillageNotice.levelUp(beforeLevel, after, claimed.village.lands)
                } else null
                notice = levelUp?.copy(lines = listOf("경험치 +${claimed.amount}") + levelUp.lines)
                    ?: VillageNotice.gift(
                        kind,
                        "${kind.label}가 선물을 줬어요",
                        listOf("경험치 +${claimed.amount}")
                    )
            }
            ResidentKind.Squirrel -> {
                val title = if (claimed.count == 1) {
                    "${kind.label}가 선물 상자를 줬어요"
                } else {
                    "${kind.label}가 선물 상자 ${claimed.count}개를 줬어요"
                }
                notice = VillageNotice.gift(
                    kind,
                    title,
                    listOf("상점 보관함에서 열어 보세요")
                )
            }
        }
    }

    // New affinity from the caller (residents, later) raises the level here. Leaves are kept as
    // saved, and an older progress (e.g. the sample after a restart) is ignored.
    LaunchedEffect(progress.level, progress.affinity) {
        val ahead = progress.level > current.level ||
                (progress.level == current.level && progress.affinity > current.affinity)
        if (!ahead) return@LaunchedEffect
        val after = current.copy(level = progress.level, affinity = progress.affinity)
        if (after.level > current.level) notice = VillageNotice.levelUp(current.level, after, lands)
        updateVillage { latest ->
            val newer = progress.level > latest.progress.level ||
                    (progress.level == latest.progress.level && progress.affinity > latest.progress.affinity)
            if (newer) latest.copy(progress = latest.progress.copy(
                level = progress.level, affinity = progress.affinity
            )) else null
        }
    }
    // A plain notice, the level-up card and a gift card hide by themselves after a moment (the
    // cards a little later, as they have more to read). The opening and upgrade cards stay until tapped.
    LaunchedEffect(notice) {
        val millis = when (notice?.kind) {
            NoticeKind.Plain -> NoticeMillis
            NoticeKind.LevelUp, NoticeKind.Gift -> CardMillis
            else -> null
        }
        if (millis != null) {
            delay(millis)
            notice = null
        }
    }

    /** Atomically checks the latest level/balance and applies a land change. */
    fun change(
        page: Int,
        action: (VillageState, VillageRegion) -> Pair<VillageProgress, VillageRegion>?
    ): VillageRegion? {
        var changed: VillageRegion? = null
        updateVillage { latest ->
            val original = latest.lands.getOrNull(page) ?: return@updateVillage null
            val (paid, land) = action(latest, original) ?: return@updateVillage null
            changed = land
            latest.copy(
                progress = paid,
                lands = latest.lands.toMutableList().also { it[page] = land }.withNextLand()
            )
        }
        return changed
    }

    BackHandler(onBack = onBack)
    // Registered later, so while the shop is open the back key closes the shop first.
    BackHandler(enabled = showShop) { showShop = false }
    BackHandler(enabled = showHouseTimer) {
        // 집중 중에는 OFFON 내부 이동 금지. 일시정지 또는 종료 후에만 닫힙니다.
        if (!houseTimer.isRunning) showHouseTimer = false
    }
    KeepPortrait()

    Box(Modifier.fillMaxSize()) {
        // The whole village blurs behind the shop. Modifier.blur works on Android 12+; older
        // phones only get the dark layer below, which is enough to make the window stand out.
        Box(Modifier.fillMaxSize().then(if (showShop || showHouseTimer) Modifier.blur(ShopBlur) else Modifier)) {
            // The pager keeps its own drag handling, so the user can also swipe between lands.
            // One beat for the character on every land.
            // Read only while drawing, so the screen is not recomposed on every frame.
            val idle = rememberIdleBeat()
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                LandPage(
                    idle = idle,
                    land = lands[page],
                    isHome = page == 0,
                    showCharacter = page == characterPage,
                    isNextToOpen = page == nextLocked,
                    previousFinished = lands.previousIsFinished(),
                    canOpen = page == nextLocked && lands.canOpenNext(current),
                    progress = current,
                    characterBitmap = characterBitmap,
                    // Page n is the land of region n and shows what was bought in its shop. The
                    // three residents always live on the home land.
                    decor = if (page == 0) homeResidents() else ownership.shownIn(page),
                    bubbles = bubblesOn(page),
                    placedGifts = gifts.placedOn(page),
                    onBubble = { talking = it },
                    bridge = lands.bridgeAt(page, current),
                    onBridgeClick = {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = page + 1,
                                animationSpec = tween(durationMillis = GateScrollMillis, easing = FastOutSlowInEasing)
                            )
                        }
                    },
                    onUnlock = {
                        // Lands open in order, and only after the land before is finished.
                        change(page) { latest, land -> if (latest.lands.canOpenNext(latest.progress)) land.unlock(latest.progress) else null }
                            ?.let { notice = VillageNotice.opened(it) }
                    },
                    onUpgrade = {
                        change(page) { latest, land -> land.upgrade(latest.progress) }
                            ?.let { notice = VillageNotice.upgraded(it, opensNext = lands.canOpenNext(current)) }
                    },
                    onLook = { look ->
                        updateVillage { latest ->
                            val land = latest.lands.getOrNull(page)?.withLook(look)
                                ?: return@updateVillage null
                            latest.copy(lands = latest.lands.toMutableList().also { it[page] = land })
                        }
                    },
                    onHouseClick = { showHouseTimer = true },
                    timerBadgeText = if (
                        page == pagerState.currentPage &&
                        page != 0 &&
                        lands[page].isUnlocked &&
                        houseTimer.hasStartedOrPaused()
                    ) {
                        if (houseTimer.isPaused) {
                            "일시정지 ${houseTimer.displayPauseRemaining()}"
                        } else {
                            houseTimer.displayTime()
                        }
                    } else null
                )
            }
            // Overlay without click handlers, so swipes still reach the pager.
            TopOverlay(current, nickname, characterBitmap, leavesOnly = false)
            // Each land has its own shop once it is opened.
            val shopPage = pagerState.currentPage
            // Bottom bar. The shop tab opens the shop of the land on screen; the home land's shop only
            // has outfits and the storage. The other tabs belong to other screens, connected with onTab.
            VillageNavBar(
                selected = null,
                onSelect = { tab ->
                    if (tab != VillageTab.Shop) {
                        onTab(tab)
                    } else if (lands[shopPage].isUnlocked) {
                        showShop = true
                    } else {
                        notice = VillageNotice("아직 열리지 않은 땅이에요", listOf("땅을 열면 상점이 생겨요"))
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = NavBarSide, end = NavBarSide, bottom = NavBarBottom)
            )
            talking?.let { kind ->
                ResidentTalk(
                    kind,
                    onTake = {
                        talking = null
                        takeGift(kind)
                    },
                    onClose = { talking = null }
                )
            }
            // A plain notice lets swipes and taps pass through; a card catches taps and closes.
            NoticeOverlay(notice, onDismiss = { notice = null })
        }

        if (showShop) {
            // Dark layer: catches taps so the village under it cannot be used; tapping it closes the shop.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(ShopDim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { showShop = false }
                    )
            )
            // The same top overlay again with only the leaf counter visible, so it stays sharp
            // in its usual corner and shows the leaves going down after a purchase.
            TopOverlay(current, nickname, characterBitmap, leavesOnly = true)
            ShopWindow(
                onClose = { showShop = false },
                // The shop of the land on screen (page n is region n). The home land sells only
                // outfits, which every region shares, so region 1 there only keeps the number valid.
                region = pagerState.currentPage.coerceAtLeast(1),
                leaves = current.leaves,
                onSpend = { /* handled atomically in onPurchase */ },
                onPurchase = { item, region, slots ->
                    val result = store.purchase(region, item, slots)
                    if (result is ShopOwnership.BuyResult.Bought) {
                        store.load()?.let { latest ->
                            current = latest.progress
                            lands = latest.lands
                            characterPage = latest.characterPage
                        }
                        ownership = result.ownership
                    }
                    result
                },
                ownership = ownership,
                onOwnershipChange = { ownership = it },
                showLeaves = false,
                // Residents the land on screen can hold: 2 on a normal land, 3 on a good one.
                residentSlots = lands[pagerState.currentPage].residentSlots,
                // Gifts from the storage go on the land on screen (0 is the home land).
                giftLand = pagerState.currentPage,
                onGiftsChange = { gifts = it },
                tabs = if (pagerState.currentPage == 0) HomeShopTabs else ShopTab.entries,
                modifier = Modifier
                    .safeDrawingPadding()
                    .padding(start = 16.dp, end = 16.dp, top = ShopTopSpace, bottom = 16.dp)
            )
        }

        if (showHouseTimer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ShopDim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!houseTimer.isRunning) showHouseTimer = false }
                    )
            )
            TopOverlay(current, nickname, characterBitmap, leavesOnly = true)
            HouseDetoxTimerPopup(
                state = houseTimer,
                onClose = { if (!houseTimer.isRunning) showHouseTimer = false }
            )
        }
    }
}

/** How much the village blurs behind the shop. */
private val ShopBlur = 8.dp

/** Dark layer over the village while the shop is open (about 37% black). */
private val ShopDim = Color(0x5E000000)

/** Space above the shop window, so it stays clear of the leaf counter. */
private val ShopTopSpace = 72.dp

/**
 * Level and leaf counters share the same top row.
 * While the shop is open, the overlay keeps only the leaf counter visible.
 */
@Composable
private fun TopOverlay(
    current: VillageProgress,
    nickname: String,
    characterBitmap: ImageBitmap,
    leavesOnly: Boolean
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().safeDrawingPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        val compact = maxWidth < 336.dp
        val maxCurrencyWidth = maxWidth * 0.39f
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 상점에서도 프로필의 측정 높이를 유지해 재화 위치가 바뀌지 않게 합니다.
            val hidden = if (leavesOnly) {
                Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }
            } else Modifier
            Box(Modifier.weight(1f).padding(end = 8.dp).then(hidden)) {
                LevelCard(current, nickname, characterBitmap, compact)
            }
            LeafCounter(
                leaves = current.leaves,
                compact = compact,
                modifier = Modifier.widthIn(max = maxCurrencyWidth)
            )
        }
    }
}

/**
 * Keeps the phone upright while the village is open, because the land pictures are tall (9:20).
 * The orientation from before is put back when the village closes, so other screens are not
 * changed (an app-wide setting would need the common AndroidManifest.xml).
 */
@Composable
private fun KeepPortrait() {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        val before = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            // Not while the activity is being rebuilt, or it would turn back and forth.
            if (!activity.isChangingConfigurations) activity.requestedOrientation = before
        }
    }
}

/** The activity this context belongs to, or null if there is none. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Dims the whole screen and shows [notice] in the middle: a plain notice in large white text, a
 * level-up, opening or upgrade as a [NoticeCard]. Tapping a card calls [onDismiss]. Keeps the
 * last notice while it fades out, and reads it aloud once.
 */
@Composable
private fun NoticeOverlay(notice: VillageNotice?, onDismiss: () -> Unit) {
    // Plain holder, not state: it only remembers the text for the fade-out after notice becomes null.
    val last = remember { arrayOfNulls<VillageNotice>(1) }
    if (notice != null) last[0] = notice
    AnimatedVisibility(
        visible = notice != null,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(400))
    ) {
        val current = last[0] ?: return@AnimatedVisibility
        val isCard = current.kind != NoticeKind.Plain
        val dim = Modifier.fillMaxSize().background(NoticeDim)
        val tapSource = remember { MutableInteractionSource() }
        Box(
            modifier = if (!isCard) dim else dim.clickable(
                interactionSource = tapSource,
                indication = null,
                onClickLabel = "닫기",
                onClick = onDismiss
            ),
            contentAlignment = Alignment.Center
        ) {
            if (isCard) {
                NoticeCard(
                    current,
                    Modifier
                        .padding(horizontal = 32.dp)
                        .animateEnterExit(enter = scaleIn(initialScale = 0.7f, animationSpec = tween(350)))
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                )
                return@Box
            }
            Column(
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    // The text pops in slightly larger than the dim layer fades in.
                    .animateEnterExit(enter = scaleIn(initialScale = 0.7f, animationSpec = tween(350)))
                    .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(keepWords(current.title), color = NoticeTitle, fontSize = 32.sp, fontWeight = FontWeight.Black, style = NoticeShadow)
                current.lines.forEach {
                    Text(keepWords(it), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, style = NoticeShadow)
                }
            }
        }
    }
}

/** See-through dark layer behind a notice. */
private val NoticeDim = Color.Black.copy(alpha = 0.5f)

/** Warm yellow for the notice title, so it stands out from the white lines. */
private val NoticeTitle = Color(0xFFFFE27A)

/** Soft shadow so the white text stays readable on light parts of the land. */
private val NoticeShadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 3f), blurRadius = 6f))

/**
 * One swipe page. The land the character is on shows it, popping in when it arrives. A locked land shows the barren land
 * it will start as, dimmed, with its condition. An opened land shows its current stage
 * picture (fading to the new picture after an upgrade) and the next upgrade.
 */
@Composable
private fun LandPage(
    idle: State<Float>,
    land: VillageRegion,
    isHome: Boolean,
    showCharacter: Boolean,
    isNextToOpen: Boolean,
    previousFinished: Boolean,
    canOpen: Boolean,
    progress: VillageProgress,
    characterBitmap: ImageBitmap,
    decor: List<ShopItem>,
    bubbles: Map<ResidentKind, Int>,
    onBubble: (ResidentKind) -> Unit,
    placedGifts: Map<Int, GiftItem>,
    bridge: Bridge,
    onBridgeClick: () -> Unit,
    onUnlock: () -> Unit,
    onUpgrade: () -> Unit,
    onLook: (LandStage) -> Unit,
    onHouseClick: () -> Unit,
    timerBadgeText: String? = null
) {
    Box(Modifier.fillMaxSize()) {
        if (isHome) {
            LandImage(HomeImage)
        } else {
            Crossfade(targetState = land.shownStage, animationSpec = tween(StageFadeMillis), label = "landStage") {
                LandImage(stageImage(it))
            }
        }
        // The residents stand on the home land, and bought items on an open land, behind the
        // character; squirrel gifts put down there are drawn with them, the lower ones in front.
        val gifts = if (land.isUnlocked) placedGifts else emptyMap()
        if (isHome) {
            LandDecor(decor, spotOf = { homeResidentSpot(it.id) }, gifts = gifts, isHome = true)
        } else if (land.isUnlocked) {
            LandDecor(decor, gifts = gifts)
        }
        // The home land keeps the character in the middle; other lands use CharacterSpot, which is
        // placed together with the bought items.
        // Tapping the character shows one of its lines over its head for a moment.
        var talk by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(talk) {
            if (talk != null) {
                delay(CharacterTalkMillis)
                talk = null
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val center = if (isHome) HomeCharacterSpot else CharacterSpot
            AnimatedVisibility(
                visible = showCharacter,
                modifier = Modifier.offset(
                    x = maxWidth * center.x - CharacterSize / 2,
                    y = maxHeight * center.y - CharacterSize / 2
                ),
                enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.6f, animationSpec = tween(350)),
                exit = fadeOut(tween(150))
            ) {
                BouncingCharacter(
                    characterBitmap,
                    idle,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "캐릭터와 이야기하기"
                    ) { talk = nextCharacterTalk(talk) }
                )
            }
        }
        // Gift bubbles over the residents, in front of the character so they can always be tapped.
        ResidentBubbles(bubbles, spotOf = { if (isHome) homeResidentSpot(it.id) else decorSpot(it) }, onTap = onBubble)
        // The character's line over its head, in front of the gift bubbles so they never cover it.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val center = if (isHome) HomeCharacterSpot else CharacterSpot
            AnimatedVisibility(
                visible = showCharacter && talk != null,
                modifier = Modifier
                    .offset(x = maxWidth * (center.x - 0.5f))
                    .fillMaxWidth()
                    .height(maxHeight * center.y - CharacterSize / 2 + 4.dp),
                enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.8f, animationSpec = tween(200)),
                exit = fadeOut(tween(200))
            ) {
                Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.BottomCenter) {
                    // Keep the last line while fading out.
                    var shown by remember { mutableStateOf("") }
                    talk?.let { shown = it }
                    CharacterSpeech(shown)
                }
            }
        }
        if (!isHome && land.isUnlocked) {
            HouseTapTarget(onHouseClick)
            if (timerBadgeText != null) {
                HouseTimerBadge(
                    text = timerBadgeText,
                    onClick = onHouseClick
                )
            }
        }

        when {
            isHome -> Unit
            !land.isUnlocked -> {
                Box(Modifier.fillMaxSize().background(LockedDim))
                LockPanel(
                    land = land,
                    isNextToOpen = isNextToOpen,
                    previousFinished = previousFinished,
                    canUnlock = canOpen,
                    onUnlock = onUnlock,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            else -> StagePanel(
                land = land,
                canUpgrade = land.canUpgrade(progress),
                onUpgrade = onUpgrade,
                onLook = onLook,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = villageNavBarSpace() + 3.dp)
            )
        }
        // Only the home and good land pictures have a stream to bridge. A next land can open
        // only after a good land, so barren and normal lands never need one.
        val spot = when {
            isHome -> HomeBridge
            land.shownStage == LandStage.GOOD -> GoodBridge
            else -> null
        }
        if (spot != null) {
            AnimatedVisibility(
                visible = bridge != Bridge.NONE,
                modifier = Modifier.fillMaxSize(),
                enter = fadeIn(tween(BridgeAppearMillis)),
                exit = fadeOut(tween(150))
            ) {
                BridgeOnImage(spot, isNew = bridge == Bridge.NEW, onClick = onBridgeClick)
            }
        }
    }
}

@DrawableRes
private val HomeImage = R.drawable.world_land_home

@DrawableRes
private fun stageImage(stage: LandStage): Int = when (stage) {
    LandStage.BARREN -> R.drawable.world_land_barren
    LandStage.NORMAL -> R.drawable.world_land_normal
    LandStage.GOOD -> R.drawable.world_land_good
}

/** 디톡스 일시정지 시간을 집 지붕 위에 표시합니다. 누르면 타이머 창이 다시 열립니다. */
@Composable
private fun HouseTimerBadge(
    text: String,
    onClick: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 배경 이미지에 그려진 집 지붕 기준. 필요하면 비율만 조정합니다.
        val badgeX = maxWidth * 0.15f
        val badgeY = maxHeight * 0.305f - 40.dp

        Row(
            modifier = Modifier
                .offset(x = badgeX, y = badgeY)
                .dotPanel(corner = 12.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "디톡스 타이머 열기",
                    onClick = onClick
                )
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "⏱",
                color = Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = text,
                color = Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

/** 새 땅의 집 위치는 구매한 집의 종류나 스프라이트 크기와 무관하게 고정합니다. */
@Composable
private fun HouseTapTarget(onClick: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // LandDecor.kt의 집 위치를 기준으로 작은 집과 큰 집을 모두 포함하는 범위입니다.
        val targetWidth = maxWidth * 0.55f
        val targetHeight = maxHeight * 0.175f
        val centerX = maxWidth * 0.315f
        val bottomY = maxHeight * 0.466f
        Box(
            Modifier
                .offset(x = centerX - targetWidth / 2, y = bottomY - targetHeight)
                .size(targetWidth, targetHeight)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "집 디톡스 타이머 열기",
                    onClick = onClick
                )
        )
    }
}

/**
 * A land picture filling the whole page, nothing cut off. The home and good land pictures are
 * 9:20 like most phones, so they are barely stretched. The barren and normal pictures are
 * still 9:16 and are stretched up and down (about 25%) until 9:20 ones arrive from the designer.
 */
@Composable
private fun LandImage(@DrawableRes image: Int) {
    Image(
        painter = painterResource(image),
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.FillBounds
    )
}

/**
 * Draws the bridge over its [spot] on a stretched land picture. While [isNew], it pops in,
 * glows and has a NEW badge above it. Tapping it moves to the next land.
 */
@Composable
private fun AnimatedVisibilityScope.BridgeOnImage(spot: BridgeSpot, isNew: Boolean, onClick: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val box = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val topLeft = stretchPoint(spot.topLeft, box)
        val bottomRight = stretchPoint(spot.bottomRight, box)
        val density = LocalDensity.current
        Box(
            modifier = Modifier
                .offset { IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()) }
                .size(
                    width = with(density) { (bottomRight.x - topLeft.x).toDp() },
                    height = with(density) { (bottomRight.y - topLeft.y).toDp() }
                )
                .animateEnterExit(enter = scaleIn(initialScale = 0.5f, animationSpec = tween(BridgeAppearMillis)))
                .clickable(onClickLabel = "다음 땅으로 이동", role = Role.Button, onClick = onClick)
                .semantics {
                    contentDescription = if (isNew) "다리가 생겼어요. 다음 땅을 열 수 있어요" else "다음 땅으로 가는 다리"
                }
        ) {
            if (isNew) PulsingGlow(Modifier.matchParentSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.8f })
            Image(
                painter = painterResource(R.drawable.world_bridge),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )
            if (isNew) {
                Image(
                    painter = painterResource(R.drawable.world_badge_new),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = (-36).dp).size(width = 72.dp, height = 36.dp)
                )
            }
        }
    }
}

/**
 * Where the point [fraction] of a picture lands on screen when the picture is stretched over
 * the whole [box] ([ContentScale.FillBounds]): the same fraction of the box.
 */
internal fun stretchPoint(fraction: Offset, box: Size): Offset =
    Offset(fraction.x * box.width, fraction.y * box.height)

/** Soft red light that brightens and fades forever, drawn behind a new bridge. */
@Composable
private fun PulsingGlow(modifier: Modifier = Modifier) {
    val pulse = rememberInfiniteTransition(label = "gatePulse")
    val glow by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = GatePulseMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gateGlow"
    )
    Box(
        modifier
            .graphicsLayer { alpha = glow }
            .background(Brush.radialGradient(listOf(GateRed, GateRed.copy(alpha = 0.4f), Color.Transparent)))
    )
}

/** Lock, open condition and open button for a locked land. */
@Composable
private fun LockPanel(
    land: VillageRegion,
    isNextToOpen: Boolean,
    previousFinished: Boolean,
    canUnlock: Boolean,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cost = land.unlock ?: return
    Column(
        modifier = modifier.paperPanel(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.world_icon_lock),
            contentDescription = "잠긴 땅",
            modifier = Modifier.size(width = 40.dp, height = 45.dp)
        )
        Text(land.name, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
        CostText(cost)
        DotButton("땅 열기", onClick = onUnlock, enabled = canUnlock)
        when {
            !isNextToOpen -> Text("앞의 땅을 먼저 열어야 해요", color = Ink, fontSize = 13.sp)
            !previousFinished -> Text("앞 땅을 꽃밭까지 가꾸면 열 수 있어요", color = Ink, fontSize = 13.sp)
            !canUnlock -> Text("조건을 채우면 열 수 있어요", color = Ink, fontSize = 13.sp)
        }
    }
}

// 4x PNG의 가장자리만 고정해 패널 폭이 바뀌어도 픽셀 모서리를 유지합니다.
@Composable
private fun Modifier.villageSkin(@DrawableRes id: Int, edge: Int): Modifier {
    val bitmap = ImageBitmap.imageResource(id)
    val px = with(LocalDensity.current) { edge.dp.roundToPx() }
    return drawBehind {
        val w = size.width.roundToInt()
        val h = size.height.roundToInt()
        val src = edge * 4
        val dx = minOf(px, w / 2)
        val dy = minOf(px, h / 2)
        val sx = intArrayOf(0, src, bitmap.width - src, bitmap.width)
        val sy = intArrayOf(0, src, bitmap.height - src, bitmap.height)
        val x = intArrayOf(0, dx, w - dx, w)
        val y = intArrayOf(0, dy, h - dy, h)
        for (j in 0..2) for (i in 0..2) {
            val width = x[i+1] - x[i]
            val height = y[j+1] - y[j]
            if (width > 0 && height > 0) {
                drawImage(
                    image = bitmap,
                    srcOffset = IntOffset(sx[i], sy[j]),
                    srcSize = IntSize(sx[i+1] - sx[i], sy[j+1] - sy[j]),
                    dstOffset = IntOffset(x[i], y[j]),
                    dstSize = IntSize(width, height),
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}

@Composable
private fun FieldArt(@DrawableRes id: Int, modifier: Modifier) {
    Image(bitmap = ImageBitmap.imageResource(id), contentDescription = null,
        modifier = modifier, filterQuality = FilterQuality.None, contentScale = ContentScale.FillBounds)
}

@Composable
private fun StagePanel(
    land: VillageRegion,
    canUpgrade: Boolean,
    onUpgrade: () -> Unit,
    onLook: (LandStage) -> Unit,
    modifier: Modifier = Modifier
) {
    val cost = land.nextUpgrade
    val next = land.stage.next
    val looks = land.looks
    BoxWithConstraints(modifier.padding(horizontal = 12.dp).widthIn(max = 460.dp).fillMaxWidth()) {
        val usable = (maxWidth.value - 34f) / LocalDensity.current.fontScale.coerceAtLeast(1f)
        val small = usable < 320f
        val stacked = usable < 288f
        Box(Modifier.fillMaxWidth().padding(top = 15.dp).villageSkin(R.drawable.vg_wood, 16)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 13.dp)) {
                RegionSummary(land, small, stacked)
                FieldArt(R.drawable.vg_divider, Modifier.fillMaxWidth().height(2.dp))
                Spacer(Modifier.height(4.dp))
                when {
                    next == null || cost == null -> {
                        LookPicker(land, onLook, small, Modifier.fillMaxWidth())
                    }
                    looks.size <= 1 -> {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.weight(1f)) { RegionPrice(cost, if (small) 13 else 15) }
                            RegionAction(next, null, canUpgrade, onUpgrade, small, Modifier.weight(1.12f))
                        }
                    }
                    stacked || looks.size > 2 -> {
                        LookPicker(land, onLook, small, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        RegionAction(next, cost, canUpgrade, onUpgrade, small, Modifier.fillMaxWidth())
                    }
                    else -> {
                        // 현재 외형 선택과 다음 성장 비용을 한 줄에 함께 표시합니다.
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            LookPicker(land, onLook, small, Modifier.weight(0.57f))
                            RegionAction(next, cost, canUpgrade, onUpgrade, small, Modifier.weight(0.43f))
                        }
                    }
                }
            }
            FieldArt(R.drawable.vg_sprout, Modifier.align(Alignment.TopStart).offset(20.dp, (-15).dp).size(30.dp))
            FieldArt(R.drawable.vg_daisy, Modifier.align(Alignment.TopEnd).offset((-16).dp, (-17).dp).size(34.dp))
            FieldArt(R.drawable.vg_bolt, Modifier.align(Alignment.TopStart).offset(3.dp, 3.dp).size(13.dp))
            FieldArt(R.drawable.vg_bolt, Modifier.align(Alignment.TopEnd).offset((-3).dp, 3.dp).size(13.dp))
            FieldArt(R.drawable.vg_bolt, Modifier.align(Alignment.BottomStart).offset(3.dp, (-5).dp).size(13.dp))
            FieldArt(R.drawable.vg_bolt, Modifier.align(Alignment.BottomEnd).offset((-3).dp, (-5).dp).size(13.dp))
        }
    }
}

@Composable
private fun RegionSummary(land: VillageRegion, small: Boolean, stacked: Boolean) {
    val done = land.stage.next == null
    val label = if (done) "성장 완료" else "성장 · ${land.stage.label}"
    val font = if (small) 11.sp else 12.sp
    val resident: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            FieldArt(R.drawable.vg_resident, Modifier.size(if (small) 18.dp else 21.dp))
            Text("주민 최대 ${land.residentSlots}명", fontSize = font, lineHeight = 17.sp,
                color = Ink, fontWeight = FontWeight.Bold)
        }
    }
    val status: @Composable () -> Unit = {
        Row(if (done) Modifier.background(Color(0xFFDBF291), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp) else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Text(label, color = if (done) Color(0xFF365B13) else Ink,
                fontSize = font, lineHeight = 17.sp, fontWeight = FontWeight.Bold)
            if (done) FieldArt(R.drawable.vg_check, Modifier.size(12.dp))
        }
    }
    val divider: @Composable () -> Unit = {
        Spacer(Modifier.size(1.dp, 16.dp).background(Color(0xFFD89C56)))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (small) 4.dp else 7.dp)) {
            Text(land.name, color = Ink, fontSize = if (small) 14.sp else 16.sp,
                lineHeight = 19.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!stacked) {
                divider()
                Box(Modifier.weight(1.15f), contentAlignment = Alignment.Center) { status() }
            }
            divider()
            resident()
        }
        if (stacked) status()
    }
}

@Composable
private fun RegionPrice(cost: Requirement, font: Int) {
    Row(Modifier.clearAndSetSemantics {
        contentDescription = "레벨 ${cost.level}, 나뭇잎 ${formatLeaves(cost.leaves)}개 필요"
    }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Lv. ${cost.level} +", color = Ink, fontSize = font.sp,
            lineHeight = (font + 3).sp, fontWeight = FontWeight.Bold)
        LeafIcon(Modifier.size((font + 3).dp))
        Text(formatLeaves(cost.leaves), color = Ink, fontSize = font.sp,
            lineHeight = (font + 3).sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RegionAction(
    next: LandStage, cost: Requirement?, enabled: Boolean, onUpgrade: () -> Unit,
    small: Boolean, modifier: Modifier
) {
    Box(modifier.heightIn(min = 48.dp)
        .clickable(enabled = enabled, role = Role.Button, onClick = onUpgrade),
        contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth()
            .villageSkin(if (enabled) R.drawable.vg_ready else R.drawable.vg_locked, 11)
            .heightIn(min = if (cost == null) 38.dp else 46.dp)
            .padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (!enabled) FieldArt(R.drawable.vg_lock, Modifier.size(14.dp))
                Text("${next.label}으로 가꾸기",
                    color = if (enabled) Color(0xFF304B0E) else Color(0xFF865120),
                    fontSize = if (small) 12.sp else 14.sp, lineHeight = 17.sp,
                    fontWeight = FontWeight.Black)
            }
            if (cost != null) RegionPrice(cost, if (small) 11 else 12)
        }
    }
}

@Composable
private fun LookPicker(
    land: VillageRegion, onLook: (LandStage) -> Unit, small: Boolean, modifier: Modifier
) {
    BoxWithConstraints(modifier) {
        val options = land.looks
        val scroll = options.size > 3 || maxWidth.value / LocalDensity.current.fontScale < options.size * 72f
        Row(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            options.forEach { look ->
                val chosen = look == land.shownStage
                val wide = options.size == 2 && look == LandStage.BARREN
                val slot = if (scroll) Modifier.widthIn(min = 100.dp)
                else Modifier.weight(if (wide) 1.23f else 1f)
                Box(slot.heightIn(min = 48.dp)
                    .semantics { selected = chosen }
                    .clickable(role = Role.RadioButton, onClickLabel = "${look.label} 모습으로 바꾸기") {
                        onLook(look)
                    }, contentAlignment = Alignment.Center) {
                    Row(Modifier.fillMaxWidth()
                        .villageSkin(if (chosen) R.drawable.vg_picked else R.drawable.vg_idle, 10)
                        .heightIn(min = 38.dp).padding(horizontal = 4.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(stageImage(look)), contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(if (small) 16.dp else 19.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .border(1.dp, Ink.copy(alpha = 0.45f), RoundedCornerShape(3.dp)))
                        Text(look.label, color = Ink, fontSize = if (small) 10.sp else 11.sp,
                            lineHeight = 14.sp, fontWeight = if (chosen) FontWeight.Black else FontWeight.Bold)
                        if (chosen) FieldArt(R.drawable.vg_check, Modifier.size(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CostText(cost: Requirement) {
    Row(
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "레벨 ${cost.level}, 나뭇잎 ${formatLeaves(cost.leaves)} 개 필요"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Lv. ${cost.level} +", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        LeafIcon(Modifier.size(18.dp))
        Text(formatLeaves(cost.leaves), color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** Pixel-art paper panel shared by the panels on a land. */
@Composable
private fun Modifier.paperPanel(): Modifier = this
    .dotPanel()
    .padding(horizontal = 24.dp, vertical = 18.dp)

/**
 * Where the bridge goes on a land picture: its top-left and bottom-right corners, as fractions
 * of the picture width and height.
 */
private class BridgeSpot(val topLeft: Offset, val bottomRight: Offset)

/** Bridge over the stream in world_land_home.webp (the main screen), where the designer drew it. */
private val HomeBridge = BridgeSpot(Offset(0.687f, 0.489f), Offset(0.880f, 0.544f))

/** Bridge over the stream in world_land_good.webp, where the designer drew it. */
private val GoodBridge = BridgeSpot(Offset(0.744f, 0.440f), Offset(0.972f, 0.500f))

/** Time for a new bridge to pop in, in milliseconds. */
private const val BridgeAppearMillis = 500

private val GateRed = Color(0xFFE53935)

/** Dark layer over a locked land. */
private val LockedDim = Color.Black.copy(alpha = 0.45f)

/** Time for the slide to the next land after tapping the bridge, in milliseconds. */
private const val GateScrollMillis = 900

/** Time for the light to brighten once (the same time again to fade), in milliseconds. */
private const val GatePulseMillis = 700

/** Time for a land picture to fade into its next stage, in milliseconds. */
private const val StageFadeMillis = 700

/** Keeps the level, affinity and leaves through rotation. */
private val ProgressSaver = Saver<VillageProgress, IntArray>(
    save = { intArrayOf(it.level, it.affinity, it.leaves) },
    restore = { VillageProgress(level = it[0], affinity = it[1], leaves = it[2]) }
)

/** Keeps the lands through rotation, in the same text form as [VillageStore]. */
private val LandsSaver = Saver<List<VillageRegion>, String>(
    save = { VillageCodec.encodeLands(it) },
    restore = { VillageCodec.decodeLands(it) }
)

/** Time a plain notice stays on screen, in milliseconds. */
private const val NoticeMillis = 2_200L

/** Time the level-up and gift cards stay on screen, in milliseconds. Tapping one closes it sooner. */
private const val CardMillis = 3_000L

/**
 * Village character that bobs in place forever: the body squashes down and stretches back
 * while the feet stay on the ground. Uses the existing image (no extra frames).
 */
@Composable
private fun BouncingCharacter(characterBitmap: ImageBitmap, idle: State<Float>, modifier: Modifier = Modifier) {
    Image(
        bitmap = characterBitmap,
        contentDescription = "마을에 있는 캐릭터",
        modifier = modifier
            .size(CharacterSize)
            // Scale in the draw phase only, so the layout around the character stays still.
            .graphicsLayer {
                transformOrigin = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = FeetLine)
                scaleY = 1f - (1f - SquashedHeightScale) * idle.value
            },
        filterQuality = FilterQuality.None
    )
}

/** Size of the character on the home land, about the size of the tent in the picture. */
private val CharacterSize = 96.dp

/** Middle of the character on the home land: the centre of the screen. */
private val HomeCharacterSpot = Offset(0.5f, 0.5f)

/** Height of the character at the lowest point of a bob (1.0 = normal height). */
private const val SquashedHeightScale = 0.94f

/**
 * Where the feet are, as a share of the image height. character_boy and character_girl
 * both have about 7.5% transparent space under the feet, so the pivot sits at 92.5%.
 */
private const val FeetLine = 0.925f

/** Leaf currency pill in the top right corner. */
@Composable
private fun LeafCounter(leaves: Int, compact: Boolean, modifier: Modifier) {
    // 처음 표시하거나 소비할 때는 숫자를 강조하지 않습니다.
    var lastLeaves by remember { mutableIntStateOf(leaves) }
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(leaves) {
        val gained = leaves > lastLeaves
        lastLeaves = leaves
        if (gained) {
            pop.animateTo(1.12f, tween(110, easing = FastOutSlowInEasing))
            pop.animateTo(1f, tween(190, easing = FastOutSlowInEasing))
        } else {
            pop.snapTo(1f)
        }
    }
    val text = formatLeaves(leaves)
    val small = compact || text.length > 5
    Row(
        modifier = modifier
            .villageSkin(R.drawable.hud_wallet, 12)
            .padding(horizontal = if (small) 10.dp else 14.dp, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = "나뭇잎 $text 개" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        FieldArt(R.drawable.hud_leaf, Modifier.size(if (small) 19.dp else 22.dp))
        Text(
            text, color = Ink, fontWeight = FontWeight.Black,
            fontSize = when {
                text.length > 7 -> 12.sp
                small -> 15.sp
                else -> 18.sp
            },
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
            lineHeight = 22.sp
        )
    }
}

/** Leaf currency icon (world_icon_leaf.webp). Decorative: the text next to it says the amount. */
@Composable
private fun LeafIcon(modifier: Modifier = Modifier) {
    Image(painter = painterResource(R.drawable.world_icon_leaf), contentDescription = null, modifier = modifier)
}

/** Nickname and level, cumulative affinity bar and affinity numbers next to the character portrait. */
@Composable
private fun LevelCard(
    progress: VillageProgress,
    nickname: String,
    characterBitmap: ImageBitmap,
    compact: Boolean
) {
    // 레벨이나 목표치가 바뀌면 새 기준으로 시작합니다.
    val target = progress.affinity
    val goal = progress.affinityToNextLevel
    val targetFraction = progress.affinityFraction.coerceIn(0f, 1f)
    val counter = remember(progress.level, goal) {
        androidx.compose.animation.core.Animatable(target.toFloat())
    }
    val gauge = remember(progress.level, goal) {
        androidx.compose.animation.core.Animatable(targetFraction)
    }
    LaunchedEffect(target, targetFraction, progress.level, goal) {
        if (target > counter.value) {
            kotlinx.coroutines.coroutineScope {
                launch { counter.animateTo(target.toFloat(), tween(650, easing = FastOutSlowInEasing)) }
                launch { gauge.animateTo(targetFraction, tween(650, easing = FastOutSlowInEasing)) }
            }
        } else {
            counter.snapTo(target.toFloat())
            gauge.snapTo(targetFraction)
        }
    }
    val fraction = gauge.value.coerceIn(0f, 1f)
    val amount = "${counter.value.roundToInt()} / $goal"
    val finalAmount = "$target / $goal"
    val portrait = if (compact) 60.dp else 66.dp
    BoxWithConstraints(Modifier.widthIn(max = 288.dp).fillMaxWidth()) {
        val split = maxWidth < 244.dp || finalAmount.length > 11 ||
                LocalDensity.current.fontScale > 1.08f || progress.level >= 100
        Box(Modifier.fillMaxWidth().heightIn(min = portrait), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier.fillMaxWidth().padding(start = portrait * 0.42f)
                    .villageSkin(R.drawable.hud_plate, 12)
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .padding(start = portrait * 0.58f + 5.dp, end = 15.dp,
                            top = 13.dp, bottom = 22.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Lv. ${progress.level}", color = Ink,
                            fontSize = if (compact) 14.sp else 16.sp,
                            lineHeight = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        Text(nickname, modifier = Modifier.weight(1f), maxLines = 1,
                            overflow = TextOverflow.Ellipsis, color = Ink,
                            fontSize = if (compact) 13.sp else 15.sp,
                            lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                        if (!split) HudAmount(amount)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(10.dp)
                        .villageSkin(R.drawable.hud_track, 4)
                        .semantics {
                            contentDescription = "호감도"
                            progressBarRangeInfo = ProgressBarRangeInfo(targetFraction, 0f..1f)
                        }) {
                        if (fraction > 0f) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction)
                                .villageSkin(R.drawable.hud_fill, 4))
                        }
                    }
                    if (split) {
                        Box(Modifier.align(Alignment.End)) { HudAmount(amount) }
                    }
                }
                FieldArt(R.drawable.hud_pin,
                    Modifier.align(Alignment.TopEnd).offset((-4).dp, 4.dp).size(10.dp))
            }
            // 마을과 동일한 캐릭터 비트맵을 확대해 모자와 상반신을 표시합니다.
            Box(Modifier.size(portrait), contentAlignment = Alignment.Center) {
                FieldArt(R.drawable.hud_back, Modifier.fillMaxSize(0.87f))
                Box(Modifier.fillMaxSize(0.83f).clip(androidx.compose.foundation.shape.CircleShape)) {
                    Image(bitmap = characterBitmap, contentDescription = null,
                        contentScale = ContentScale.Fit, filterQuality = FilterQuality.None,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = 1.24f
                            scaleY = 1.24f
                            translationY = size.height * 0.125f
                        })
                }
                FieldArt(R.drawable.hud_ring, Modifier.fillMaxSize())
            }
            FieldArt(R.drawable.hud_sprout, Modifier.align(Alignment.TopStart)
                .offset(x = portrait - 8.dp, y = (-6).dp)
                .size(width = 23.dp, height = 18.dp))
        }
    }
}

@Composable
private fun HudAmount(value: String) {
    Text(value, color = Ink, fontSize = 12.sp, lineHeight = 16.sp,
        fontWeight = FontWeight.Bold, maxLines = 1)
}
