package com.team.digitaldetox.feature.shop

import androidx.annotation.DrawableRes
import com.team.digitaldetox.R
import kotlin.random.Random

/** How hard a gift item is to get from the squirrel. */
enum class GiftRarity { Common, Rare }

/**
 * Small decorations the squirrel gives. They are kept in the shop's storage tab.
 *
 * @property label Name shown in the storage tab.
 * @property rarity [GiftRarity.Rare] items come more often in later regions.
 * @property imageRes Pixel-art picture (`shop_gift_` drawable).
 */
enum class GiftItem(val label: String, val rarity: GiftRarity, @DrawableRes val imageRes: Int) {
    Pebble("조약돌", GiftRarity.Common, R.drawable.shop_gift_pebble),
    Daisy("데이지", GiftRarity.Common, R.drawable.shop_gift_flower_yellow),
    RedTulip("빨간 튤립", GiftRarity.Common, R.drawable.shop_gift_flower_red),
    PurpleFlower("보라 꽃", GiftRarity.Rare, R.drawable.shop_gift_flower_purple),
    Mushroom("버섯", GiftRarity.Rare, R.drawable.shop_gift_mushroom),
    Clover("네잎클로버", GiftRarity.Rare, R.drawable.shop_gift_clover)
}

/**
 * Rules for the squirrel's gift: one gift box every [DAYS_BETWEEN] days, and the box holds
 * one random [GiftItem]. A squirrel in a later region gives rare items more often.
 */
object SquirrelGift {

    /** Days between two gift boxes. */
    const val DAYS_BETWEEN = 3

    /**
     * Returns whether a new gift box can be given today.
     *
     * @param lastGiftDay Epoch day of the last box, or null if none was ever given.
     * @param today Today's epoch day (`LocalDate.now().toEpochDay()`).
     * @return True on the first gift, or when at least [DAYS_BETWEEN] days have passed.
     */
    fun isReady(lastGiftDay: Long?, today: Long): Boolean =
        lastGiftDay == null || today - lastGiftDay >= DAYS_BETWEEN

    /**
     * Returns the chance that a box from a squirrel in [region] holds a rare item:
     * 20% in region 1, then 10% more for each region, up to 80%.
     *
     * @param region Number of the region where the active squirrel lives, from 1.
     * @throws IllegalArgumentException If [region] is less than 1.
     */
    fun rareChance(region: Int): Double {
        require(region >= 1) { "region must be at least 1" }
        return minOf(0.2 + 0.1 * (region - 1), 0.8)
    }

    /**
     * Picks the item inside a box from a squirrel in [region]: first rare or common by
     * [rareChance], then one item of that rarity with equal chance.
     *
     * @param region Number of the region where the active squirrel lives, from 1.
     * @param random Source of randomness; pass a seeded one in tests.
     * @return The item in the box.
     */
    fun pick(region: Int, random: Random = Random.Default): GiftItem {
        val rarity = if (random.nextDouble() < rareChance(region)) GiftRarity.Rare else GiftRarity.Common
        return GiftItem.entries.filter { it.rarity == rarity }.random(random)
    }
}
