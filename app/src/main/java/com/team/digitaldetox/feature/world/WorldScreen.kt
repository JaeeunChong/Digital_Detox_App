package com.team.digitaldetox.feature.world

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.alpha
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
private val BarTrack = Color(0xFFF5D9B8)
private val Green = Color(0xFF73C33B)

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
        onPauseOrDispose { }
    }
    // The shop storage: the gifts put down on each land. Read again when the shop closes, since
    // boxes are opened there.
    var gifts by remember(context, showShop) { mutableStateOf(GiftStorage.load(context)) }
    // Opens on the land the character is on. The pager keeps its page through rotation itself.
    val pagerState = rememberPagerState(initialPage = characterPage) { lands.size }
    LaunchedEffect(current, lands, characterPage) { store.save(VillageState(current, lands, characterPage)) }
    LaunchedEffect(pagerState.settledPage, lands) {
        if (lands[pagerState.settledPage].isUnlocked) characterPage = pagerState.settledPage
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
        val count = stock.count(kind)
        if (count == 0) return
        val region = ResidentGifts.activeRegion(kind, ownership, lands.lastIndex)
        when (kind) {
            ResidentKind.Bird -> {
                val n = List(count) { ResidentGifts.pickAmount(kind, region)!! }.sum()
                current = current.copy(leaves = current.leaves + n)
                notice = VillageNotice.gift(kind, "${kind.label}가 선물을 줬어요", listOf("나뭇잎 +$n"))
            }
            ResidentKind.Rabbit -> {
                val n = List(count) { ResidentGifts.pickAmount(kind, region)!! }.sum()
                val after = current.addAffinity(n)
                val levelUp = if (after.level > current.level) VillageNotice.levelUp(current.level, after, lands) else null
                notice = levelUp?.copy(lines = listOf("경험치 +$n") + levelUp.lines)
                    ?: VillageNotice.gift(kind, "${kind.label}가 선물을 줬어요", listOf("경험치 +$n"))
                current = after
            }
            ResidentKind.Squirrel -> {
                val next = GiftStorage.load(context).withSquirrelBoxes(ResidentGifts.boxRegion(region), count)
                GiftStorage.save(context, next)
                gifts = next
                val title = if (count == 1) "${kind.label}가 선물 상자를 줬어요" else "${kind.label}가 선물 상자 ${count}개를 줬어요"
                notice = VillageNotice.gift(kind, title, listOf("상점 보관함에서 열어 보세요"))
            }
        }
        stock = stock.taken(kind)
        ResidentStock.save(context, stock)
    }

    // New affinity from the caller (residents, later) raises the level here. Leaves are kept as
    // saved, and an older progress (e.g. the sample after a restart) is ignored.
    LaunchedEffect(progress.level, progress.affinity) {
        val ahead = progress.level > current.level ||
            (progress.level == current.level && progress.affinity > current.affinity)
        if (!ahead) return@LaunchedEffect
        val after = current.copy(level = progress.level, affinity = progress.affinity)
        if (after.level > current.level) notice = VillageNotice.levelUp(current.level, after, lands)
        current = after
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

    /** Applies an unlock or upgrade to the land on [page] if it succeeds. */
    fun change(page: Int, action: (VillageRegion) -> Pair<VillageProgress, VillageRegion>?): VillageRegion? =
        action(lands[page])?.let { (paid, land) ->
            current = paid
            // After an opening, the next land is added, so there is always one more to open.
            lands = lands.toMutableList().also { it[page] = land }.withNextLand()
            land
        }

    BackHandler(onBack = onBack)
    // Registered later, so while the shop is open the back key closes the shop first.
    BackHandler(enabled = showShop) { showShop = false }
    KeepPortrait()

    Box(Modifier.fillMaxSize()) {
        // The whole village blurs behind the shop. Modifier.blur works on Android 12+; older
        // phones only get the dark layer below, which is enough to make the window stand out.
        Box(Modifier.fillMaxSize().then(if (showShop) Modifier.blur(ShopBlur) else Modifier)) {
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
                        change(page) { if (lands.canOpenNext(current)) it.unlock(current) else null }
                            ?.let { notice = VillageNotice.opened(it) }
                    },
                    onUpgrade = {
                        change(page) { it.upgrade(current) }
                            ?.let { notice = VillageNotice.upgraded(it, opensNext = lands.canOpenNext(current)) }
                    },
                    onLook = { look ->
                        lands[page].withLook(look)?.let { land -> lands = lands.toMutableList().also { it[page] = land } }
                    }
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
                onSpend = { price -> current.spendLeaves(price)?.let { current = it } },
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
    }
}

/** How much the village blurs behind the shop. */
private val ShopBlur = 8.dp

/** Dark layer over the village while the shop is open (about 37% black). */
private val ShopDim = Color(0x5E000000)

/** Space above the shop window, so it stays clear of the leaf counter. */
private val ShopTopSpace = 64.dp

/**
 * Leaf counter at the top right, with the level card under it on the left.
 *
 * Drawn twice while the shop is open: blurred with the village, and again on top with
 * [leavesOnly], where the card is invisible but keeps its space. Both copies use
 * this one layout, so the sharp leaf counter sits exactly over the blurred one.
 */
@Composable
private fun TopOverlay(
    current: VillageProgress,
    nickname: String,
    characterBitmap: ImageBitmap,
    leavesOnly: Boolean
) {
    val hidden = if (leavesOnly) Modifier.alpha(0f) else Modifier
    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            LeafCounter(current.leaves)
        }
        Spacer(Modifier.height(12.dp))
        LevelCard(current, nickname, characterBitmap, Modifier.align(Alignment.Start).then(hidden))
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
    onLook: (LandStage) -> Unit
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
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = villageNavBarSpace() + 12.dp)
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

/** Current stage of an opened land and the button to raise it one stage. */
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
    Column(
        modifier = modifier.paperPanel(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(land.stage.label, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text("주민 최대 ${land.residentSlots}명", color = Ink, fontSize = 14.sp)
        // Once improved, the land can show the picture of any stage it has reached.
        if (land.looks.size > 1) LookPicker(land, onLook)
        if (cost != null && next != null) {
            CostText(cost)
            DotButton("${next.label}으로 가꾸기", onClick = onUpgrade, enabled = canUpgrade)
        }
    }
}

/** "Lv. 5 + (leaf) 500", read aloud as one sentence. */
/**
 * Small pictures of every stage [land] has reached; tapping one shows that picture on the land.
 * Only the picture changes: the stage, its residents and the next upgrade stay the same.
 */
@Composable
private fun LookPicker(land: VillageRegion, onLook: (LandStage) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        land.looks.forEach { look ->
            val chosen = look == land.shownStage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.RadioButton, onClickLabel = "${look.label} 모습으로 바꾸기") { onLook(look) }
                    .semantics { selected = chosen }
                    .padding(2.dp)
            ) {
                Image(
                    painter = painterResource(stageImage(look)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 44.dp, height = 44.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .border(if (chosen) 3.dp else 1.dp, if (chosen) LookChosen else Ink.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                )
                Text(look.label, color = Ink, fontSize = 11.sp, fontWeight = if (chosen) FontWeight.Black else FontWeight.Normal)
            }
        }
    }
}

/** Frame of the picture the land shows now, in the green of the buttons. */
private val LookChosen = Color(0xFF5E9E2F)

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
private fun LeafCounter(leaves: Int) {
    val text = formatLeaves(leaves)
    Row(
        modifier = Modifier
            .dotPanel(corner = 14.dp)
            .padding(horizontal = 16.dp, vertical = 7.dp)
            // Read as one phrase; the icon and number inside are not read again.
            .clearAndSetSemantics { contentDescription = "나뭇잎 $text 개" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LeafIcon(Modifier.size(24.dp))
        Text(text, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
    }
}

/** Leaf currency icon (world_icon_leaf.webp). Decorative: the text next to it says the amount. */
@Composable
private fun LeafIcon(modifier: Modifier = Modifier) {
    Image(painter = painterResource(R.drawable.world_icon_leaf), contentDescription = null, modifier = modifier)
}

/** Nickname and level, cumulative affinity bar and affinity numbers next to the character portrait. */
@Composable
private fun LevelCard(progress: VillageProgress, nickname: String, characterBitmap: ImageBitmap, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .widthIn(max = 260.dp)
            .fillMaxWidth()
            .dotPanel()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            bitmap = characterBitmap,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            filterQuality = FilterQuality.None
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lv. ${progress.level}", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
                if (nickname.isNotBlank()) {
                    // A long name is cut with "…" so the level always stays visible.
                    Text(
                        nickname,
                        color = Ink,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Box(
                Modifier
                    .padding(vertical = 6.dp)
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(BarTrack)
                    .semantics {
                        contentDescription = "호감도"
                        progressBarRangeInfo = ProgressBarRangeInfo(progress.affinityFraction, 0f..1f)
                    }
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.affinityFraction).background(Green))
            }
            Text(
                "${progress.affinity} / ${progress.affinityToNextLevel}",
                color = Ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}
