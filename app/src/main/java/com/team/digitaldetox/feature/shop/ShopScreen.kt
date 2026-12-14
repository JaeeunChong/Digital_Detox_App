package com.team.digitaldetox.feature.shop

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.world.LandStage
import com.team.digitaldetox.feature.world.VillageProgress
import com.team.digitaldetox.feature.world.VillageRegion
import com.team.digitaldetox.feature.world.VillageState
import com.team.digitaldetox.feature.world.VillageStore

// Size of shop_window.webp. Every position below is in these image pixels.
private const val WINDOW_W = 728f
private const val WINDOW_H = 946f

private val ScreenBg = Color(0xFFA9CF7C)
private val Ink = Color(0xFF452408)
private val SubInk = Color(0xFF866532)
private val SlotFill = Color(0xFFFBEACF)
private val SlotEdge = Color(0xFFB58B5E)
private val RareFill = Color(0xFFF3E9FB)
private val RareEdge = Color(0xFF7C62C0)

/**
 * E. Shop screen, reached from the "E. 상점" button on the test home: the [ShopWindow] on a
 * plain green background, with its own leaf tag. It uses the village's saved leaves, the same
 * ones the village shows, and a purchase here is saved back to the village.
 *
 * @param onBack Returns to the test home; called by the window's X button.
 */
@Composable
fun ShopScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { VillageStore(context) }
    // The saved village, or the village a first launch starts with (as in WorldScreen).
    var village by remember(store) {
        mutableStateOf(store.load() ?: VillageState(VillageProgress.Start, VillageRegion.Start, characterPage = 0))
    }
    val leaves = village.progress.leaves
    var ownership by remember { mutableStateOf(ShopOwnership.load(context)) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBg)
            .safeDrawingPadding()
            .padding(12.dp)
    ) {
        ShopWindow(
            onClose = onBack,
            region = 1,
            leaves = leaves,
            onSpend = { /* purchase is committed atomically in onPurchase */ },
            onPurchase = { item, region, slots ->
                val result = store.purchase(region, item, slots)
                if (result is ShopOwnership.BuyResult.Bought) {
                    village = store.load() ?: village
                    ownership = result.ownership
                }
                result
            },
            ownership = ownership,
            onOwnershipChange = { ownership = it },
            showLeaves = true,
            // This screen is region 1's shop, so its land decides how many residents fit.
            residentSlots = village.lands.getOrNull(1)?.residentSlots ?: 0
        )
    }
}

/**
 * The shop window: four tabs (마을 / 주민 / 캐릭터 / 보관함) and the items each tab sells, with
 * their leaf price. The village tab has small 집 / 밭 / 나무 tabs that show two items each.
 * The storage tab shows the squirrel's gift boxes, which open into one random [GiftItem],
 * and the items kept so far.
 *
 * Tapping 구매 asks to buy an item with leaves. A bought house, field, tree or outfit gets a
 * "사용" button; only one item per group (one region's houses, fields or trees, or the
 * outfits) is in use at a time. What was bought is saved on the device.
 *
 * The window fills the space it is given as far as its picture's ratio allows, centred.
 *
 * @param onClose Called by the window's X button.
 * @param region Region (land) whose shop is open, from 1.
 * @param leaves Leaves the player has now.
 * @param onSpend Called with the price after a purchase; the caller takes it from its leaves.
 * @param ownership What was bought and what is in use, held by the caller so the village can
 *   draw it as soon as it changes.
 * @param onOwnershipChange Called with the new ownership after a purchase or a "사용" tap,
 *   after it was saved on the device.
 * @param showLeaves Whether to draw a leaf tag on the window. Off over the village, which
 *   already shows its leaf counter.
 * @param residentSlots Residents the land of [region] can hold now (1, 2, 3 by its stage).
 *   The resident tab shows how many are placed, and a resident cannot be bought once it is full.
 * @param giftLand Land whose gift places the storage tab fills: 0 for the home land, else
 *   the region. Defaults to [region].
 * @param onGiftsChange Called with the storage after a gift was put down or picked up, so the
 *   village can draw it at once.
 * @param tabs Tabs this shop offers; the others leave their places empty. The home land offers
 *   only [HomeShopTabs]: outfits, which every land shares, and the storage for the squirrel's
 *   gift boxes.
 * @param modifier Placement of the window area.
 */
@Composable
fun ShopWindow(
    onClose: () -> Unit,
    region: Int,
    leaves: Int,
    onSpend: (Int) -> Unit,
    ownership: ShopOwnership,
    onOwnershipChange: (ShopOwnership) -> Unit,
    showLeaves: Boolean,
    residentSlots: Int,
    giftLand: Int = region,
    onGiftsChange: (GiftStorage) -> Unit = {},
    tabs: List<ShopTab> = ShopTab.entries,
    modifier: Modifier = Modifier,
    onPurchase: ((ShopItem, Int, Int) -> ShopOwnership.BuyResult)? = null
) {
    val context = LocalContext.current
    var chosenTab by rememberSaveable { mutableStateOf(ShopTab.Village) }
    // The first offered tab when the one chosen before is not offered here.
    val tab = if (chosenTab in tabs) chosenTab else tabs.first()
    var villageKind by rememberSaveable { mutableStateOf(VillageKind.House) }
    var asking by remember { mutableStateOf<ShopItem?>(null) }
    val change = { next: ShopOwnership ->
        ShopOwnership.save(context, next)
        onOwnershipChange(next)
    }

    val slotState = SlotState(
        isOwned = { ownership.isOwned(region, it) },
        isInUse = { ownership.isInUse(region, it) },
        canUse = { ShopOwnership.groupKey(region, it) != null },
        describe = { ShopCatalog.descriptionIn(it, region) },
        onBuy = { asking = it },
        onUse = { change(ownership.use(region, it)) }
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Fit the window into the space, keeping the picture's ratio.
        val scale = minOf(maxWidth.value / WINDOW_W, maxHeight.value / WINDOW_H)
        val px = { v: Float -> (v * scale).dp }

        Box(modifier = Modifier.size(px(WINDOW_W), px(WINDOW_H))) {
            PixelImage(
                id = R.drawable.shop_window,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds
            )

            if (showLeaves) LeafBalance(leaves = leaves, px = px, modifier = Modifier.offset(px(30f), px(22f)))

            // X button painted on the window picture.
            Box(
                modifier = Modifier
                    .offset(px(598f), px(100f))
                    .size(px(70f), px(66f))
                    .noRippleClick(onClose)
            )

            ShopTabs(
                selected = tab,
                onSelect = { chosenTab = it },
                tabs = tabs,
                px = px,
                modifier = Modifier.offset(px(if (tabs.size < 4) 212f else 52f), px(170f))
            )

            Box(
                modifier = Modifier
                    .offset(px(58f), px(268f))
                    .size(px(605f), px(596f))
            ) {
                when {
                    tab == ShopTab.Village -> Column(verticalArrangement = Arrangement.spacedBy(px(18f))) {
                        VillageKindTabs(selected = villageKind, onSelect = { villageKind = it }, px = px)
                        ShopItemList(items = ShopCatalog.villageItems(villageKind), state = slotState, px = px)
                    }
                    tab == ShopTab.Resident -> Column(verticalArrangement = Arrangement.spacedBy(px(12f))) {
                        Text(
                            text = "이 땅의 주민 ${ownership.residentsIn(region)} / ${residentSlots}명",
                            color = SubInk,
                            fontSize = px(24f).asSp(),
                            fontWeight = FontWeight.Bold
                        )
                        ShopItemList(items = ShopCatalog.itemsFor(tab), state = slotState, px = px)
                    }
                    tab.sellsItems -> ShopItemList(items = ShopCatalog.itemsFor(tab), state = slotState, px = px)
                    else -> StorageTab(px = px, land = giftLand, onGiftsChange = onGiftsChange)
                }
            }

            asking?.let { item ->
                val full = ShopCatalog.tabOf(item) == ShopTab.Resident && ownership.residentsIn(region) >= residentSlots
                BuyDialog(
                    item = item,
                    leaves = leaves,
                    // Why a resident cannot be bought here; null when it can.
                    blocked = when {
                        !full -> null
                        residentSlots == 0 -> listOf("땅을 열면 주민을 둘 수 있어요")
                        else -> listOfNotNull(
                            "이 땅에는 주민을 ${residentSlots}명까지 둘 수 있어요",
                            "땅을 가꾸면 더 둘 수 있어요".takeIf { residentSlots < LandStage.GOOD.residentSlots }
                        )
                    },
                    px = px,
                    onBuy = {
                        if (onPurchase != null) {
                            // Currency and item ownership are committed together by VillageStore.
                            val result = onPurchase(item, region, residentSlots)
                            if (result is ShopOwnership.BuyResult.Bought) {
                                onOwnershipChange(result.ownership)
                            }
                        } else {
                            // Compatibility path for external ShopWindow callers.
                            val result = ownership.buy(region, item, leaves, residentSlots)
                            if (result is ShopOwnership.BuyResult.Bought) {
                                change(result.ownership)
                                onSpend(item.price)
                            }
                        }
                        asking = null
                    },
                    onClose = { asking = null }
                )
            }
        }
    }
}

/** What an item slot needs to know and do, so the list does not take six parameters. */
private class SlotState(
    val isOwned: (ShopItem) -> Boolean,
    val isInUse: (ShopItem) -> Boolean,
    val canUse: (ShopItem) -> Boolean,
    val describe: (ShopItem) -> String,
    val onBuy: (ShopItem) -> Unit,
    val onUse: (ShopItem) -> Unit
)

/** Leaf count in a small paper tag at the top left of the window. */
@Composable
private fun LeafBalance(leaves: Int, px: (Float) -> Dp, modifier: Modifier = Modifier) {
    val shape = CutCornerShape(px(10f))
    Row(
        modifier = modifier
            .background(SlotFill, shape)
            .border(px(3f), SlotEdge, shape)
            .padding(horizontal = px(14f), vertical = px(6f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelImage(id = R.drawable.world_icon_leaf, modifier = Modifier.size(px(34f)), contentScale = ContentScale.Fit)
        Spacer(Modifier.width(px(8f)))
        Text(leaves.toString(), color = Ink, fontSize = px(26f).asSp(), fontWeight = FontWeight.ExtraBold)
    }
}

/**
 * Asks before buying [item]. With too few leaves it says how many are missing, and with
 * [blocked] lines (a land full of residents) it says why; then it only offers to close.
 * Tapping outside the panel closes it.
 */
@Composable
private fun BuyDialog(
    item: ShopItem,
    leaves: Int,
    blocked: List<String>?,
    px: (Float) -> Dp,
    onBuy: () -> Unit,
    onClose: () -> Unit
) {
    val missing = item.price - leaves
    val canBuy = missing <= 0 && blocked == null
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .noRippleClick(onClose),
        contentAlignment = Alignment.Center
    ) {
        val shape = CutCornerShape(px(18f))
        Column(
            modifier = Modifier
                .width(px(520f))
                .background(SlotFill, shape)
                .border(px(4f), SlotEdge, shape)
                .noRippleClick { }
                .padding(px(28f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(px(14f))
        ) {
            PixelImage(id = item.imageRes, modifier = Modifier.size(px(150f)), contentScale = ContentScale.Fit)
            Text(
                text = when {
                    blocked != null -> "주민 자리가 없어요"
                    missing > 0 -> "나뭇잎이 ${missing}개 부족해요"
                    else -> "${withParticle(item.name, "을", "를")} 살까요?"
                },
                color = Ink,
                fontSize = px(28f).asSp(),
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            blocked?.forEach { line ->
                Text(line, color = SubInk, fontSize = px(23f).asSp(), textAlign = TextAlign.Center)
            }
            if (blocked == null) Row(verticalAlignment = Alignment.CenterVertically) {
                PixelImage(id = R.drawable.world_icon_leaf, modifier = Modifier.size(px(32f)), contentScale = ContentScale.Fit)
                Spacer(Modifier.width(px(6f)))
                Text(
                    text = "${item.price}  (가진 나뭇잎 $leaves)",
                    color = SubInk,
                    fontSize = px(23f).asSp()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(px(20f))) {
                if (canBuy) PixelButton("사기", on = true, px = px, onClick = onBuy)
                PixelButton(if (canBuy) "취소" else "닫기", on = false, px = px, onClick = onClose)
            }
        }
    }
}

/** Button drawn with the tab pictures: yellow when [on], cream otherwise. */
@Composable
private fun PixelButton(label: String, on: Boolean, px: (Float) -> Dp, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(px(140f), px(66f))
            .noRippleClick(onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelImage(
            id = if (on) R.drawable.shop_tab_on else R.drawable.shop_tab_off,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        Text(label, color = Ink, fontSize = px(24f).asSp(), fontWeight = FontWeight.ExtraBold)
    }
}

/** The four tab buttons in one row; the selected one uses the yellow button picture. */
@Composable
private fun ShopTabs(
    selected: ShopTab,
    onSelect: (ShopTab) -> Unit,
    px: (Float) -> Dp,
    modifier: Modifier = Modifier,
    tabs: List<ShopTab> = ShopTab.entries
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(px(8f))) {
        tabs.forEach { t ->
            Box(
                modifier = Modifier
                    .size(px(148f), px(76f))
                    .noRippleClick { onSelect(t) },
                contentAlignment = Alignment.Center
            ) {
                PixelImage(
                    id = if (t == selected) R.drawable.shop_tab_on else R.drawable.shop_tab_off,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                Text(
                    text = t.label,
                    color = Ink,
                    fontSize = px(26f).asSp(),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/** Small 집 / 밭 / 나무 tabs inside the village tab; the same button pictures, smaller. */
@Composable
private fun VillageKindTabs(
    selected: VillageKind,
    onSelect: (VillageKind) -> Unit,
    px: (Float) -> Dp
) {
    Row(horizontalArrangement = Arrangement.spacedBy(px(10f))) {
        VillageKind.entries.forEach { k ->
            Box(
                modifier = Modifier
                    .size(px(112f), px(56f))
                    .noRippleClick { onSelect(k) },
                contentAlignment = Alignment.Center
            ) {
                PixelImage(
                    id = if (k == selected) R.drawable.shop_tab_on else R.drawable.shop_tab_off,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                Text(
                    text = k.label,
                    color = Ink,
                    fontSize = px(22f).asSp(),
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/** Scrollable list of item slots; about three slots fit in the window at once. */
@Composable
private fun ShopItemList(items: List<ShopItem>, state: SlotState, px: (Float) -> Dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(
            px(if (items.isNotEmpty() && ShopCatalog.tabOf(items.first()) == ShopTab.Resident) 12f else 20f)
        ),
        contentPadding = PaddingValues(bottom = px(8f))
    ) {
        items(items, key = { it.id }) { item ->
            // Residents use their own compact row. Their price and purchase button are
            // independent of the description height, so the last row fits the window.
            if (ShopCatalog.tabOf(item) == ShopTab.Resident) {
                ResidentItemSlot(item, state, px)
            } else {
                ShopItemSlot(item, state, px)
            }
        }
    }
}

/**
 * Resident-only compact card. Three residents fit below the section title without
 * squeezing the description or placing the price under clipped text.
 * The original pixel-art sprites, purchase dialog, and storage behavior are reused.
 */
@Composable
private fun ResidentItemSlot(item: ShopItem, state: SlotState, px: (Float) -> Dp) {
    val shape = CutCornerShape(px(14f))
    val owned = state.isOwned(item)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(px(164f))
            .background(SlotFill, shape)
            .border(px(3f), SlotEdge, shape)
            .padding(horizontal = px(16f), vertical = px(10f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelImage(
            id = item.imageRes,
            modifier = Modifier.size(px(110f)),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width(px(12f)))
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = item.name,
                color = Ink,
                fontSize = px(30f).asSp(),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(px(5f)))
            Text(
                text = state.describe(item),
                color = SubInk,
                fontSize = px(23f).asSp(),
                lineHeight = px(26f).asSp(),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(px(10f)))
        Column(
            modifier = Modifier.width(px(146f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (owned) {
                SlotLabel("보유", px)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelImage(
                        id = R.drawable.world_icon_leaf,
                        modifier = Modifier.size(px(30f)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(px(5f)))
                    Text(
                        item.price.toString(),
                        color = Ink,
                        fontSize = px(27f).asSp(),
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(px(8f)))
                PixelButton("구매", on = false, px = px) { state.onBuy(item) }
            }
        }
    }
}

/**
 * One slot: picture, then name, description and leaf price, then a button on the right:
 * 구매 before buying, 사용 / 사용 중 after (보유 for residents, which have no use group).
 */
@Composable
private fun ShopItemSlot(item: ShopItem, state: SlotState, px: (Float) -> Dp) {
    val shape = CutCornerShape(px(16f))
    val isResident = ShopCatalog.tabOf(item) == ShopTab.Resident
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(px(if (isResident) 184f else 172f))
            .background(SlotFill, shape)
            .border(px(3f), SlotEdge, shape)
            .padding(horizontal = px(20f), vertical = px(14f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelImage(
            id = item.imageRes,
            modifier = Modifier.size(px(if (isResident) 116f else 140f)),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.width(px(if (isResident) 12f else 20f)))
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(px(6f))
            ) {
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f),
                    color = Ink,
                    fontSize = px(if (isResident) 27f else 30f).asSp(),
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = state.describe(item),
                color = SubInk,
                fontSize = px(if (isResident) 18f else 21f).asSp(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            // Consistent visible price placement for residents and other shop items.
            if (!isResident || !state.isOwned(item)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelImage(R.drawable.world_icon_leaf, Modifier.size(px(32f)), ContentScale.Fit)
                    Spacer(Modifier.width(px(6f)))
                    Text(
                        item.price.toString(), color = Ink,
                        fontSize = px(26f).asSp(), fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }
        when {
            !state.isOwned(item) -> PixelButton("구매", on = false, px = px) { state.onBuy(item) }
            !state.canUse(item) -> SlotLabel("보유", px)
            state.isInUse(item) -> PixelButton("사용 중", on = true, px = px) { }
            else -> PixelButton("사용", on = false, px = px) { state.onUse(item) }
        }
    }
}

/**
 * Storage tab: unopened squirrel gift boxes first, each with an "열기" button, then the
 * gift items kept so far with their count. The storage is saved on the device.
 */
@Composable
private fun StorageTab(px: (Float) -> Dp, land: Int, onGiftsChange: (GiftStorage) -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { VillageStore(context) }
    var storage by remember(context) { mutableStateOf(store.loadGiftStorage()) }
    var opened by remember { mutableStateOf<GiftItem?>(null) }
    // Apply each operation to the latest persisted storage. Never save a stale UI snapshot.
    val keep: ((GiftStorage) -> GiftStorage?) -> Boolean = { change ->
        val updated = store.updateGiftStorage(change)
        if (updated != null) {
            storage = updated
            onGiftsChange(updated)
        } else {
            // Another writer might have added boxes while this tab was open.
            storage = store.loadGiftStorage()
            onGiftsChange(storage)
        }
        updated != null
    }
    val placed = storage.placedOn(land)
    // The gift chosen with 놓기, waiting for the player to pick one of the free places.
    var choosing by remember { mutableStateOf<GiftItem?>(null) }

    if (storage.boxes.isEmpty() && storage.items.isEmpty() && placed.isEmpty()) {
        StorageEmpty(px)
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(px(16f)),
        contentPadding = PaddingValues(bottom = px(8f))
    ) {
        opened?.let { item ->
            item(key = "opened") {
                Text(
                    text = if (item.rarity == GiftRarity.Rare) {
                        "귀한 선물! 상자에서 ${withParticle(item.label, "이", "가")} 나왔어요!"
                    } else {
                        "상자에서 ${withParticle(item.label, "이", "가")} 나왔어요!"
                    },
                    color = if (item.rarity == GiftRarity.Rare) RareEdge else Ink,
                    fontSize = px(24f).asSp(),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        items(storage.boxes.size) { index ->
            GiftBoxSlot(
                region = storage.boxes[index],
                px = px,
                onOpen = {
                    // Resolve by the displayed box region against the latest saved list.
                    // Otherwise a new gift could shift the indexes of the visible boxes.
                    val displayedRegion = storage.boxes.getOrNull(index)
                    var drawnItem: GiftItem? = null
                    if (displayedRegion != null && keep { latest ->
                            val currentIndex = latest.boxes.indexOfFirst { it == displayedRegion }
                            if (currentIndex < 0) null else {
                                val (next, item) = latest.openBox(currentIndex)
                                drawnItem = item
                                next
                            }
                        }) {
                        opened = drawnItem
                    }
                }
            )
        }
        // The three gift places of the land on screen: a placed gift can be picked up again.
        item(key = "placesTitle") {
            StorageTitle(
                choosing?.let { "${withParticle(it.label, "을", "를")} 놓을 자리를 골라 주세요" } ?: "이 땅의 선물 자리",
                px
            )
        }
        item(key = "places") {
            Row(horizontalArrangement = Arrangement.spacedBy(px(17f))) {
                repeat(GiftStorage.PLACES) { place ->
                    GiftPlaceCell(
                        placed[place], place, px,
                        onTakeBack = {
                            keep { latest ->
                                latest.takeBack(land, place).takeIf { it != latest }
                            }
                        },
                        // A free place takes the chosen gift.
                        onPutHere = choosing?.let { gift ->
                            {
                                if (keep { latest -> latest.place(land, gift, place) }) {
                                    choosing = null
                                }
                            }
                        }
                    )
                }
            }
        }
        val kept = GiftItem.entries.filter { (storage.items[it] ?: 0) > 0 }
        if (kept.isNotEmpty()) item(key = "keptTitle") { StorageTitle("가진 선물", px) }
        val hasRoom = placed.size < GiftStorage.PLACES
        items(kept.chunked(3)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(px(17f))) {
                row.forEach { item ->
                    GiftItemCell(
                        item, storage.items.getValue(item), px,
                        isChoosing = choosing == item,
                        // Picks this gift (tap again to cancel); then a free place is chosen above.
                        onPlace = if (hasRoom) ({ choosing = if (choosing == item) null else item }) else null
                    )
                }
            }
        }
    }
}

/** Plain text where a button would be, for states with nothing to tap. */
@Composable
private fun SlotLabel(text: String, px: (Float) -> Dp) {
    Box(modifier = Modifier.size(px(140f), px(66f)), contentAlignment = Alignment.Center) {
        Text(text, color = SubInk, fontSize = px(24f).asSp(), fontWeight = FontWeight.Bold)
    }
}

/**
 * Adds a Korean particle after [word]: [withFinal] (이, 을) if its last letter has a final
 * consonant, else [withoutFinal] (가, 를).
 */
private fun withParticle(word: String, withFinal: String, withoutFinal: String): String {
    val last = word.lastOrNull() ?: return word
    val hasFinal = last in '가'..'힣' && (last - '가') % 28 != 0
    return word + if (hasFinal) withFinal else withoutFinal
}

/** One unopened gift box, in the same paper slot as shop items, with an "열기" button. */
@Composable
private fun GiftBoxSlot(region: Int, px: (Float) -> Dp, onOpen: () -> Unit) {
    val shape = CutCornerShape(px(16f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(px(150f))
            .background(SlotFill, shape)
            .border(px(3f), SlotEdge, shape)
            .padding(horizontal = px(20f), vertical = px(12f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PixelImage(id = R.drawable.shop_gift_box, modifier = Modifier.size(px(110f)), contentScale = ContentScale.Fit)
        Spacer(Modifier.width(px(20f)))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(px(6f))) {
            Text("다람쥐 선물 상자", color = Ink, fontSize = px(28f).asSp(), fontWeight = FontWeight.ExtraBold)
            Text("${region}번째 땅 다람쥐", color = SubInk, fontSize = px(21f).asSp())
        }
        Box(
            modifier = Modifier
                .size(px(120f), px(62f))
                .noRippleClick(onOpen),
            contentAlignment = Alignment.Center
        ) {
            PixelImage(id = R.drawable.shop_tab_on, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            Text("열기", color = Ink, fontSize = px(24f).asSp(), fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * One kept gift item: picture, name and how many. Three fit in a row. Rare items get a
 * purple border so they stand out from common ones.
 */
@Composable
private fun GiftItemCell(item: GiftItem, count: Int, px: (Float) -> Dp, isChoosing: Boolean, onPlace: (() -> Unit)?) {
    val shape = CutCornerShape(px(12f))
    val rare = item.rarity == GiftRarity.Rare
    Column(
        modifier = Modifier
            .size(px(190f), px(275f))
            .background(if (rare) RareFill else SlotFill, shape)
            .border(px(if (rare) 5f else 3f), if (rare) RareEdge else SlotEdge, shape)
            .padding(px(10f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(px(4f))
    ) {
        PixelImage(id = item.imageRes, modifier = Modifier.size(px(100f)), contentScale = ContentScale.Fit)
        Text(item.label, color = Ink, fontSize = px(22f).asSp(), fontWeight = FontWeight.Bold)
        Text("× $count", color = SubInk, fontSize = px(21f).asSp())
        // Keep the button inside the gift card even when the font is tall.
        Spacer(Modifier.weight(1f))
        // Chooses this gift to put down; hidden when all three places are taken.
        if (onPlace != null) SmallButton(if (isChoosing) "취소" else "놓기", on = !isChoosing, px = px, onClick = onPlace)
    }
}

/** Small bold heading inside the storage tab. */
@Composable
private fun StorageTitle(text: String, px: (Float) -> Dp) {
    Text(text, color = Ink, fontSize = px(24f).asSp(), fontWeight = FontWeight.ExtraBold)
}

/**
 * One gift place of the land: the gift put there with a "치우기" button, or an empty place,
 * which shows a "여기에" button while a gift is being placed ([onPutHere] not null).
 */
@Composable
private fun GiftPlaceCell(item: GiftItem?, place: Int, px: (Float) -> Dp, onTakeBack: () -> Unit, onPutHere: (() -> Unit)?) {
    val shape = CutCornerShape(px(12f))
    Column(
        modifier = Modifier
            .size(px(190f), px(200f))
            .background(if (item == null) Color.Transparent else SlotFill, shape)
            .border(px(3f), SlotEdge, shape)
            .padding(px(10f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(px(4f), Alignment.CenterVertically)
    ) {
        if (item == null) {
            Text("자리 ${place + 1}", color = SubInk, fontSize = px(22f).asSp(), fontWeight = FontWeight.Bold)
            if (onPutHere != null) {
                SmallButton("여기에", on = true, px = px, onClick = onPutHere)
            } else {
                Text("비어 있어요", color = SubInk, fontSize = px(20f).asSp())
            }
        } else {
            PixelImage(id = item.imageRes, modifier = Modifier.size(px(82f)), contentScale = ContentScale.Fit)
            Text(item.label, color = Ink, fontSize = px(20f).asSp(), fontWeight = FontWeight.Bold)
            // Use the raised yellow button, not the recessed idle-tab picture.
            SmallButton("치우기", on = true, px = px, onClick = onTakeBack)
        }
    }
}

/** Short button with the tab pictures, for inside a gift cell. */
@Composable
private fun SmallButton(label: String, on: Boolean, px: (Float) -> Dp, onClick: () -> Unit) {
    Box(modifier = Modifier.size(px(120f), px(54f)).noRippleClick(onClick), contentAlignment = Alignment.Center) {
        PixelImage(
            id = if (on) R.drawable.shop_tab_on else R.drawable.shop_tab_off,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        Text(label, color = Ink, fontSize = px(20f).asSp(), fontWeight = FontWeight.ExtraBold)
    }
}

/** Storage tab with nothing in it: a short message in the middle of the list area. */
@Composable
private fun StorageEmpty(px: (Float) -> Dp) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = "아직 보관함이 비어 있어요\n주민에게 받은 선물이 여기에 모여요",
            color = SubInk,
            fontSize = px(24f).asSp(),
            textAlign = TextAlign.Center
        )
    }
}

/** Draws pixel art without smoothing so it stays sharp when scaled up. */
@Composable
private fun PixelImage(
    @DrawableRes id: Int,
    modifier: Modifier,
    contentScale: ContentScale
) {
    val bitmap: ImageBitmap = ImageBitmap.imageResource(id)
    val painter = remember(bitmap) { BitmapPainter(bitmap, filterQuality = FilterQuality.None) }
    Image(painter = painter, contentDescription = null, modifier = modifier, contentScale = contentScale)
}

@Composable
private fun Dp.asSp(): TextUnit = with(LocalDensity.current) { this@asSp.toSp() }

@Composable
private fun Modifier.noRippleClick(onClick: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick
)

/** Tabs of the shop on the home land, which sells no land items or residents. */
val HomeShopTabs = listOf(ShopTab.Character, ShopTab.Storage)
