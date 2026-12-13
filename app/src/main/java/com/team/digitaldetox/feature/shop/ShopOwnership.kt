package com.team.digitaldetox.feature.shop

import android.content.Context

/**
 * What the player has bought in the shop and which bought item is in use.
 *
 * Village items (집 / 밭 / 나무) and residents belong to one region: buying a small house in
 * region 1 does not give one in region 2. Outfits are shared by every region.
 * In each use group (one region's houses, fields or trees, or the outfits) only one item is
 * in use at a time.
 *
 * @property owned Keys of bought items, made by [ownKey].
 * @property inUse Item id in use for each use group key, made by [groupKey].
 */
data class ShopOwnership(
    val owned: Set<String> = emptySet(),
    val inUse: Map<String, String> = emptyMap()
) {

    /** Result of [buy]. */
    sealed interface BuyResult {
        /** Bought: [ownership] has the item, and [leavesLeft] leaves remain. */
        data class Bought(val ownership: ShopOwnership, val leavesLeft: Int) : BuyResult
        /** Not bought: [missing] more leaves are needed. */
        data class NotEnoughLeaves(val missing: Int) : BuyResult
        /** Not bought: the item is already owned there. */
        data object AlreadyOwned : BuyResult
        /** Not bought: the land already has its [slots] residents (1, 2, 3 by its stage). */
        data class NoResidentRoom(val slots: Int) : BuyResult
    }

    /** Returns the id of the outfit in use (e.g. `outfit_green`), or null when none was bought. */
    fun outfitInUse(): String? = inUse["$ALL/outfit"]

    /** Returns how many residents were bought in [region]. */
    fun residentsIn(region: Int): Int = ShopCatalog.itemsFor(ShopTab.Resident).count { isOwned(region, it) }

    /** Returns whether [item] is bought (in [region], for region items). */
    fun isOwned(region: Int, item: ShopItem): Boolean = ownKey(region, item) in owned

    /** Returns whether [item] is the one in use in its group. Residents are never "in use". */
    fun isInUse(region: Int, item: ShopItem): Boolean {
        val group = groupKey(region, item) ?: return false
        return inUse[group] == item.id
    }

    /**
     * Buys [item] with [leaves]. If nothing in its group is in use yet, the item is put in
     * use at once, so the first house bought shows up without another tap.
     *
     * @param region Region whose shop is open, from 1.
     * @param item Item to buy.
     * @param leaves Leaves the player has now.
     * @param residentSlots Residents the land of [region] can hold now (its stage's
     *   `residentSlots`). A resident is not bought once the land is full.
     * @return [BuyResult.Bought], or why it could not be bought.
     */
    fun buy(region: Int, item: ShopItem, leaves: Int, residentSlots: Int = Int.MAX_VALUE): BuyResult {
        if (isOwned(region, item)) return BuyResult.AlreadyOwned
        val isResident = ShopCatalog.tabOf(item) == ShopTab.Resident
        if (isResident && residentsIn(region) >= residentSlots) return BuyResult.NoResidentRoom(residentSlots)
        if (leaves < item.price) return BuyResult.NotEnoughLeaves(item.price - leaves)
        var next = copy(owned = owned + ownKey(region, item))
        val group = groupKey(region, item)
        if (group != null && group !in inUse) next = next.copy(inUse = inUse + (group to item.id))
        return BuyResult.Bought(next, leaves - item.price)
    }

    /**
     * Puts a bought [item] in use; the item in use before it in the same group stops.
     *
     * @return The new ownership, or this one unchanged if the item is not owned or has no
     *   use group (residents).
     */
    fun use(region: Int, item: ShopItem): ShopOwnership {
        val group = groupKey(region, item) ?: return this
        if (!isOwned(region, item)) return this
        return copy(inUse = inUse + (group to item.id))
    }

    /**
     * Returns what the village draws on the land of [region]: the house, field and tree in use
     * there, then every resident bought there. Outfits are not drawn on the land.
     *
     * @param region Region (land) from 1.
     * @return Items in catalog order; empty when nothing was bought there.
     */
    fun shownIn(region: Int): List<ShopItem> =
        VillageKind.entries.flatMap { ShopCatalog.villageItems(it) }.filter { isInUse(region, it) } +
                ShopCatalog.itemsFor(ShopTab.Resident).filter { isOwned(region, it) }

    /** Turns the ownership into one line of text for saving. Read it back with [decode]. */
    fun encode(): String =
        owned.sorted().joinToString(",") + "|" +
                inUse.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }

    companion object {
        private const val ALL = "all"

        /** Key of a bought item: `"<region>/<id>"`, or `"all/<id>"` for outfits. */
        internal fun ownKey(region: Int, item: ShopItem): String {
            require(region >= 1) { "region must be at least 1" }
            return if (ShopCatalog.tabOf(item) == ShopTab.Character) "$ALL/${item.id}" else "$region/${item.id}"
        }

        /** Key of the use group of [item], or null for residents, which have none. */
        internal fun groupKey(region: Int, item: ShopItem): String? {
            require(region >= 1) { "region must be at least 1" }
            ShopCatalog.villageKindOf(item)?.let { return "$region/${it.name}" }
            return if (ShopCatalog.tabOf(item) == ShopTab.Character) "$ALL/outfit" else null
        }

        /**
         * Reads ownership saved with [encode]; unreadable parts are skipped.
         *
         * @param text Saved text, or null when nothing was saved yet.
         */
        fun decode(text: String?): ShopOwnership {
            if (text.isNullOrEmpty()) return ShopOwnership()
            val parts = text.split("|")
            val owned = parts.getOrNull(0).orEmpty().split(",").filter { it.contains("/") }.toSet()
            val inUse = parts.getOrNull(1).orEmpty().split(",").mapNotNull { entry ->
                val (key, id) = entry.split("=").takeIf { it.size == 2 } ?: return@mapNotNull null
                key to id
            }.toMap()
            return ShopOwnership(owned, inUse)
        }

        private const val PREFS = "shop_ownership"
        private const val KEY = "ownership"

        /** Loads from shared village transactions, falling back to older shop data. */
        fun load(context: Context): ShopOwnership =
            com.team.digitaldetox.feature.world.VillageStore(context).loadOwnership()

        /** Saves equipping/use changes under the same village transaction lock. */
        fun save(context: Context, ownership: ShopOwnership) {
            check(com.team.digitaldetox.feature.world.VillageStore(context).saveOwnership(ownership)) {
                "상점 소유 정보 저장에 실패했습니다."
            }
        }
    }
}
