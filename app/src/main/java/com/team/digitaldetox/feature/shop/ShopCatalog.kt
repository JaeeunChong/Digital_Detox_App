package com.team.digitaldetox.feature.shop

import androidx.annotation.DrawableRes
import com.team.digitaldetox.R

/**
 * The four tabs at the top of the shop window, in the order they are drawn.
 *
 * @property label Text shown on the tab button.
 * @property sellsItems Whether the tab lists things to buy. The storage tab does not sell;
 *   it will hold residents' gifts.
 */
enum class ShopTab(val label: String, val sellsItems: Boolean) {
    Village("마을", true),
    Resident("주민", true),
    Character("캐릭터", true),
    Storage("보관함", false)
}

/**
 * Small tabs inside the village tab (집 / 밭 / 나무), in the order they are drawn.
 *
 * @property label Text shown on the small tab button.
 */
enum class VillageKind(val label: String) {
    House("집"),
    Field("밭"),
    Tree("나무")
}

/**
 * One thing that can be bought in the shop.
 *
 * @property id Stable key, used later to remember what the player owns.
 * @property name Name shown in the item slot.
 * @property description One short line under the name.
 * @property price Cost in leaves. Always positive.
 * @property imageRes Pixel-art picture of the item (`shop_` drawable).
 */
data class ShopItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Int,
    @DrawableRes val imageRes: Int
)

/**
 * Fixed list of items sold in each shop tab.
 *
 * Prices follow the team's price sheet: houses 300 / 500, residents 500 each,
 * every other item between 500 and 800.
 */
object ShopCatalog {

    private val house = listOf(
        ShopItem("house_small", "작은 집", "아늑한 벽돌집", 300, R.drawable.shop_house_small),
        ShopItem("house_big", "큰 집", "다락방이 있는 큰 벽돌집", 500, R.drawable.shop_house_big)
    )

    private val field = listOf(
        ShopItem("field_sprout", "새싹 밭", "막 싹이 튼 작은 밭", 500, R.drawable.shop_field_sprout),
        ShopItem("field_crops", "채소 밭", "채소가 가득 자란 밭", 800, R.drawable.shop_field_crops)
    )

    private val tree = listOf(
        ShopItem("tree_small", "작은 나무", "마을에 심는 어린 나무", 500, R.drawable.shop_tree_small),
        ShopItem("tree_big", "큰 나무", "그늘이 넓은 큰 나무", 800, R.drawable.shop_tree_big)
    )

    private val resident = listOf(
        ShopItem("resident_bird", "새", "노래를 좋아하는 파랑새", 500, R.drawable.shop_resident_bird),
        ShopItem("resident_rabbit", "토끼", "깡충깡충 하얀 토끼", 500, R.drawable.shop_resident_rabbit),
        ShopItem("resident_squirrel", "다람쥐", "도토리를 모으는 다람쥐", 500, R.drawable.shop_resident_squirrel)
    )

    // Outfits only. The straw-hat farmer is the character's default look, not an item.
    // The outfit in use is worn by the character in the village (characterImage in CharacterLook.kt).
    private val character = listOf(
        ShopItem("outfit_green", "초록 멜빵옷", "풀잎 색 작업복", 600, R.drawable.shop_outfit_green),
        ShopItem("outfit_purple", "할로윈 호박옷", "호박 얼굴이 그려진 할로윈 옷", 600, R.drawable.shop_outfit_purple),
        ShopItem("outfit_red", "산타 옷", "흰 털이 달린 포근한 산타 옷", 600, R.drawable.shop_outfit_red)
    )

    /**
     * Returns the items sold in [tab], in display order.
     *
     * @param tab The selected shop tab.
     * @return The tab's items; empty for [ShopTab.Storage]. For [ShopTab.Village] this is
     *   every village kind together; the screen shows one kind at a time with [villageItems].
     */
    fun itemsFor(tab: ShopTab): List<ShopItem> = when (tab) {
        ShopTab.Village -> VillageKind.entries.flatMap { villageItems(it) }
        ShopTab.Resident -> resident
        ShopTab.Character -> character
        ShopTab.Storage -> emptyList()
    }

    /**
     * Returns the village items of one kind, in display order (small one first).
     *
     * @param kind The selected small tab inside the village tab.
     * @return Two items for each kind.
     */
    fun villageItems(kind: VillageKind): List<ShopItem> = when (kind) {
        VillageKind.House -> house
        VillageKind.Field -> field
        VillageKind.Tree -> tree
    }

    /**
     * Returns the text shown under [item]'s name in the shop of [region]. Residents say what
     * they give there in two short lines, since a resident in a later region gives 5 more
     * every day; other items use their own [ShopItem.description].
     *
     * The gift numbers follow the team's rule (bird 15–25 leaves, rabbit 10–15 exp in region
     * 1, +5 per region; squirrel a box every [SquirrelGift.DAYS_BETWEEN] days). Giving them
     * is done by the resident feature (D); this only shows them.
     *
     * @param item Item in the catalog.
     * @param region Region whose shop is open, from 1.
     * @throws IllegalArgumentException If [region] is less than 1.
     */
    fun descriptionIn(item: ShopItem, region: Int): String {
        require(region >= 1) { "region must be at least 1" }
        val bonus = 5 * (region - 1)
        return when (item.id) {
            "resident_bird" -> "매일 나뭇잎 ${15 + bonus}~${25 + bonus}개를\n물어다 줘요"
            "resident_rabbit" -> "매일 경험치 ${10 + bonus}~${15 + bonus}를\n나눠 줘요"
            "resident_squirrel" -> {
                val rarePercent = (SquirrelGift.rareChance(region) * 100).toInt()
                "${SquirrelGift.DAYS_BETWEEN}일마다 선물 상자를 줘요\n귀한 선물 확률 $rarePercent%"
            }
            else -> item.description
        }
    }

    /** Returns the tab that sells [item], or null if it is not in the catalog. */
    fun tabOf(item: ShopItem): ShopTab? =
        ShopTab.entries.firstOrNull { tab -> itemsFor(tab).any { it.id == item.id } }

    /** Returns the village kind (집 / 밭 / 나무) of [item], or null if it is not a village item. */
    fun villageKindOf(item: ShopItem): VillageKind? =
        VillageKind.entries.firstOrNull { kind -> villageItems(kind).any { it.id == item.id } }
}
