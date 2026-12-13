package com.team.digitaldetox.feature.shop

import android.content.Context
import com.team.digitaldetox.feature.world.VillageStore
import kotlin.random.Random

/**
 * What is in the shop's storage tab.
 *
 * @property boxes Unopened squirrel gift boxes, each holding the region number of the
 *   squirrel that gave it (the region decides how likely a rare item is).
 * @property items How many of each opened gift item the player has. No zero entries.
 * @property placed Gifts put down on a land, by `"<land>/<place>"`: land 0 is the home land,
 *   n the land of region n; place is 0 until [PLACES]. A placed gift is not in [items].
 */
data class GiftStorage(
    val boxes: List<Int> = emptyList(),
    val items: Map<GiftItem, Int> = emptyMap(),
    val placed: Map<String, GiftItem> = emptyMap()
) {

    /** Returns the gifts put down on [land], by place (0 until [PLACES]). */
    fun placedOn(land: Int): Map<Int, GiftItem> =
        (0 until PLACES).mapNotNull { place -> placed[placeKey(land, place)]?.let { place to it } }.toMap()

    /**
     * Takes one [item] out of storage and puts it down on [land].
     *
     * @param place The place to use (0 until [PLACES]), or null for the first free one.
     * @return The new storage, or null if there is no [item] left, or the place is taken or
     *   does not exist (with null: every place is taken).
     */
    fun place(land: Int, item: GiftItem, place: Int? = null): GiftStorage? {
        val count = items[item] ?: 0
        if (count <= 0) return null
        val free = if (place == null) {
            (0 until PLACES).firstOrNull { placeKey(land, it) !in placed } ?: return null
        } else {
            place.takeIf { it in 0 until PLACES && placeKey(land, it) !in placed } ?: return null
        }
        val left = if (count == 1) items - item else items + (item to count - 1)
        return copy(items = left, placed = placed + (placeKey(land, free) to item))
    }

    /** Picks up the gift at [place] of [land] and keeps it in storage again; unchanged if the place is free. */
    fun takeBack(land: Int, place: Int): GiftStorage {
        val key = placeKey(land, place)
        val item = placed[key] ?: return this
        return copy(items = items + (item to (items[item] ?: 0) + 1), placed = placed - key)
    }

    /**
     * Puts [count] squirrel gift boxes into storage.
     *
     * @param region Number of the region where the active squirrel lives, from 1.
     * @param count Boxes the squirrel had ready (`ResidentStock.count`).
     * @throws IllegalArgumentException If [region] is less than 1 or [count] is negative.
     */
    fun withSquirrelBoxes(region: Int, count: Int): GiftStorage {
        require(region >= 1) { "region must be at least 1" }
        require(count >= 0) { "count cannot be negative" }
        return copy(boxes = boxes + List(count) { region })
    }

    /**
     * Opens the box at [index] and keeps the item inside.
     *
     * @param index Position in [boxes].
     * @param random Source of randomness; pass a seeded one in tests.
     * @return The new storage and the item that came out.
     * @throws IndexOutOfBoundsException If there is no box at [index].
     */
    fun openBox(index: Int, random: Random = Random.Default): Pair<GiftStorage, GiftItem> {
        val region = boxes[index]
        val item = SquirrelGift.pick(region, random)
        val next = copy(
            boxes = boxes.filterIndexed { i, _ -> i != index },
            items = items + (item to (items[item] ?: 0) + 1)
        )
        return next to item
    }

    /** Turns the storage into one line of text for saving. Read it back with [decode]. */
    fun encode(): String {
        val boxText = boxes.joinToString(",")
        val itemText = items.entries.joinToString(",") { "${it.key.name}:${it.value}" }
        val placedText = placed.entries.joinToString(",") { "${it.key}:${it.value.name}" }
        // The third part held the squirrel's last box day; it is kept empty so older saves still read.
        return "$boxText|$itemText||$placedText"
    }

    companion object {
        /**
         * Reads a storage saved with [encode]. Parts it cannot read (an old item name, a
         * broken number) are skipped, so a bad save never crashes the shop.
         *
         * @param text Saved text, or null when nothing was saved yet.
         * @return The saved storage, or an empty one.
         */
        fun decode(text: String?): GiftStorage {
            if (text.isNullOrEmpty()) return GiftStorage()
            val parts = text.split("|")
            val boxes = parts.getOrNull(0).orEmpty().split(",")
                .mapNotNull { it.toIntOrNull()?.takeIf { region -> region >= 1 } }
            val items = parts.getOrNull(1).orEmpty().split(",").mapNotNull { entry ->
                val (name, count) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val item = GiftItem.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                val n = count.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                item to n
            }.toMap()
            val placed = parts.getOrNull(3).orEmpty().split(",").mapNotNull { entry ->
                val (key, name) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val (land, place) = key.split("/").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
                if (land < 0 || place !in 0 until PLACES) return@mapNotNull null
                val item = GiftItem.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                placeKey(land, place) to item
            }.toMap()
            return GiftStorage(boxes, items, placed)
        }

        /** Places for gifts on each land. */
        const val PLACES = 3

        private fun placeKey(land: Int, place: Int) = "$land/$place"

        /**
         * 공통 VillageStore에서 보관함을 읽습니다.
         * 저장된 통합 데이터가 없다면 VillageStore가 구버전 shop_storage를 읽습니다.
         */
        fun load(context: Context): GiftStorage =
            VillageStore(context.applicationContext).loadGiftStorage()

        /**
         * 마을 재화 및 주민 선물과 같은 저장소에 보관함을 저장합니다.
         * 기존 호출부를 위해 반환형은 Unit으로 유지합니다.
         */
        fun save(context: Context, storage: GiftStorage) {
            check(VillageStore(context.applicationContext).saveGiftStorage(storage)) {
                "선물 보관함 저장에 실패했습니다."
            }
        }
    }
}
