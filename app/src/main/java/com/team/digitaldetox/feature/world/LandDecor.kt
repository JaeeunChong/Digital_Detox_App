package com.team.digitaldetox.feature.world

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.annotation.DrawableRes
import com.team.digitaldetox.feature.shop.GiftItem
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopItem
import com.team.digitaldetox.feature.shop.ShopTab

/**
 * Where a bought item stands on a land picture: the middle of its bottom edge and its width,
 * as fractions of the picture. Its height follows the item picture's own ratio, so the item is
 * not stretched with the land. The spots are the same on the barren, normal and good pictures,
 * because decorating and upgrading a land are separate.
 */
internal class DecorSpot(val bottomCenter: Offset, val width: Float)

/** Returns the spot of [item] on a land, or null if it is not drawn on the land (outfits). */
internal fun decorSpot(item: ShopItem): DecorSpot? = ItemSpots[item.id]

/** Middle of the main character on every land but the home land, as fractions of the picture. */
internal val CharacterSpot = Offset(0.512f, 0.462f)

// Laid out like the home land (world_land_home.webp), so every land feels like the first one:
// the house on the left with the tree behind it on the right, the field below, and the
// residents on the grass around them. Each item has its own spot, because the small and big
// pictures differ in shape. Placed by hand on a drag-and-drop preview.
private val ItemSpots = mapOf(
    "house_small" to DecorSpot(Offset(0.293f, 0.473f), width = 0.495f),
    "house_big" to DecorSpot(Offset(0.293f, 0.473f), width = 0.585f),
    "field_sprout" to DecorSpot(Offset(0.347f, 0.709f), width = 0.485f),
    "field_crops" to DecorSpot(Offset(0.349f, 0.725f), width = 0.575f),
    "tree_small" to DecorSpot(Offset(0.657f, 0.388f), width = 0.47f),
    "tree_big" to DecorSpot(Offset(0.681f, 0.372f), width = 0.47f),
    "resident_bird" to DecorSpot(Offset(0.832f, 0.394f), width = 0.11f),
    "resident_rabbit" to DecorSpot(Offset(0.815f, 0.641f), width = 0.12f),
    "resident_squirrel" to DecorSpot(Offset(0.155f, 0.553f), width = 0.11f)
)

/**
 * Returns where the resident [id] (e.g. `resident_bird`) stands on the home land (the first
 * screen), or null if it has no spot there. The home picture has its own layout (tent, path,
 * stream), so its spots are separate from the other lands'.
 */
internal fun homeResidentSpot(id: String): DecorSpot? = HomeResidentSpots[id]

// Grass around the character in the middle of world_land_home.webp, clear of the tent, path and stream.
private val HomeResidentSpots = mapOf(
    "resident_bird" to DecorSpot(Offset(0.667f, 0.417f), width = 0.11f),
    "resident_rabbit" to DecorSpot(Offset(0.311f, 0.613f), width = 0.12f),
    "resident_squirrel" to DecorSpot(Offset(0.25f, 0.492f), width = 0.11f)
)

/**
 * Returns the spot of gift place [index] (0, 1 or 2) on a land: where a squirrel gift (a
 * flower, pebble, mushroom, clover) can be put down, or null if there is no such place.
 * Every land has three; the home land has its own three ([isHome]), because its picture differs.
 */
internal fun giftSpot(index: Int, isHome: Boolean): DecorSpot? =
    (if (isHome) HomeGiftSpots else GiftSpots).getOrNull(index)

// Grass around the house, field and tree of a new land, clear of them. Placed on the drag-and-drop page.
private val GiftSpots = listOf(
    DecorSpot(Offset(0.784f, 0.484f), width = 0.09f),
    DecorSpot(Offset(0.619f, 0.583f), width = 0.09f),
    DecorSpot(Offset(0.086f, 0.603f), width = 0.09f)
)

// Grass on the home land, clear of the tent, path, stream and residents.
private val HomeGiftSpots = listOf(
    DecorSpot(Offset(0.5f, 0.762f), width = 0.09f),
    DecorSpot(Offset(0.799f, 0.623f), width = 0.09f),
    DecorSpot(Offset(0.152f, 0.598f), width = 0.09f)
)

/** The residents on the home land: all three always live there, at their home spots. */
internal fun homeResidents(): List<ShopItem> = ShopCatalog.itemsFor(ShopTab.Resident)

/**
 * Draws [items] at the spots [spotOf] gives over a land picture that fills the page: by default
 * bought items (from `ShopOwnership.shownIn`) on a new land, or [homeResidentSpot] on the home
 * land. Lower items are drawn later, so they stand in front of higher ones.
 */
@Composable
internal fun LandDecor(items: List<ShopItem>, spotOf: (ShopItem) -> DecorSpot? = ::decorSpot) {
    SpotImages(items.mapNotNull { item -> spotOf(item)?.let { SpotImage(item.id, item.imageRes, it, item.name) } })
}

/**
 * The beat the village character moves on: 0 (standing) to 1 (most squashed) and back,
 * [IdleHalfMillis] each way. The residents stand still.
 */
@Composable
internal fun rememberIdleBeat(): State<Float> =
    rememberInfiniteTransition(label = "idle").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(IdleHalfMillis, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "idleBeat"
    )

/** Time to squash once (the same time again to stretch back), in milliseconds. */
internal const val IdleHalfMillis = 550

/**
 * Draws the squirrel gifts put down on a land, at its gift places ([giftSpot]).
 *
 * @param gifts Gift by place, from `GiftStorage.placedOn`.
 * @param isHome Whether this is the home land, which has its own places.
 */
@Composable
internal fun PlacedGifts(gifts: Map<Int, GiftItem>, isHome: Boolean) {
    SpotImages(gifts.mapNotNull { (place, gift) ->
        giftSpot(place, isHome)?.let { SpotImage("gift$place", gift.imageRes, it, gift.label) }
    })
}

/** One picture standing still on a land at [spot]. */
private class SpotImage(
    val key: String,
    @DrawableRes val imageRes: Int,
    val spot: DecorSpot,
    val label: String
)

/** Draws [images] over a land picture that fills the page; lower ones in front of higher ones. */
@Composable
private fun SpotImages(images: List<SpotImage>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val box = Size(maxWidth.value, maxHeight.value)
        images.sortedBy { it.spot.bottomCenter.y }
            .forEach { image ->
                val spot = image.spot
                key(image.key) {
                    val bitmap = ImageBitmap.imageResource(image.imageRes)
                    val width = spot.width * box.width
                    val height = width * bitmap.height / bitmap.width
                    val bottom = stretchPoint(spot.bottomCenter, box)
                    Image(
                        bitmap = bitmap,
                        contentDescription = image.label,
                        modifier = Modifier
                            .offset(x = (bottom.x - width / 2).dp, y = (bottom.y - height).dp)
                            .size(width.dp, height.dp),
                        filterQuality = FilterQuality.None
                    )
                }
            }
    }
}

/**
 * Draws a bubble over each resident in [kinds] whose gift is ready, using the same spots as
 * [LandDecor]. The bubble floats just above the resident's head and bobs gently; tapping it
 * calls [onTap] with that resident.
 */
@Composable
internal fun ResidentBubbles(
    kinds: List<ResidentKind>,
    spotOf: (ShopItem) -> DecorSpot?,
    onTap: (ResidentKind) -> Unit
) {
    if (kinds.isEmpty()) return
    val bob by rememberInfiniteTransition(label = "bubble").animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(tween(BubbleBobMillis), RepeatMode.Reverse),
        label = "bubbleBob"
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val box = Size(maxWidth.value, maxHeight.value)
        val residents = ShopCatalog.itemsFor(ShopTab.Resident)
        kinds.forEach { kind ->
            val item = residents.firstOrNull { it.id == kind.id } ?: return@forEach
            val spot = spotOf(item) ?: return@forEach
            key(kind) {
                val resident = ImageBitmap.imageResource(item.imageRes)
                val bubble = ImageBitmap.imageResource(kind.bubbleRes)
                val residentHeight = spot.width * box.width * resident.height / resident.width
                val size = BubbleWidth * box.width
                val bottom = stretchPoint(spot.bottomCenter, box)
                Image(
                    bitmap = bubble,
                    contentDescription = "${kind.label}의 선물 받기",
                    modifier = Modifier
                        .offset(x = (bottom.x - size / 2).dp, y = (bottom.y - residentHeight - size - 2f + bob).dp)
                        .size(size.dp, (size * bubble.height / bubble.width).dp)
                        .clickable(role = Role.Button) { onTap(kind) },
                    filterQuality = FilterQuality.None
                )
            }
        }
    }
}

/** Bubble width as a fraction of the land picture's width. */
private const val BubbleWidth = 0.12f

/** Time for one bob of the bubble, up or down, in milliseconds. */
private const val BubbleBobMillis = 700

