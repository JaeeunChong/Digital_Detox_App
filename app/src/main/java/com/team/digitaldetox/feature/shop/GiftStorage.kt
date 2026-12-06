package com.team.digitaldetox.feature.shop

import android.content.Context
import kotlin.random.Random

/**
 * What is in the shop's storage tab.
 *
 * @property boxes Unopened squirrel gift boxes, each holding the region number of the
 *   squirrel that gave it (the region decides how likely a rare item is).
 * @property items How many of each opened gift item the player has. No zero entries.
 * @property lastGiftDay Epoch day of the last squirrel box, or null if none yet.
 * @property placed Gifts put down on a land, by `"<land>/<place>"`: land 0 is the home land,
 *   n the land of region n; place is 0 until [PLACES]. A placed gift is not in [items].
 */
data class GiftStorage(
    val boxes: List<Int> = emptyList(),
    val items: Map<GiftItem, Int> = emptyMap(),
    val lastGiftDay: Long? = null,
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
     * Puts a new squirrel gift box into storage if [SquirrelGift.isReady] allows it today.
     *
     * @param today Today's epoch day.
     * @param region Number of the region where the active squirrel lives, from 1.
     * @return The storage with one more box, or null if the squirrel gave a box less than
     *   [SquirrelGift.DAYS_BETWEEN] days ago.
     * @throws IllegalArgumentException If [region] is less than 1.
     */
    fun receiveSquirrelBox(today: Long, region: Int): GiftStorage? {
        require(region >= 1) { "region must be at least 1" }
        if (!SquirrelGift.isReady(lastGiftDay, today)) return null
        return copy(boxes = boxes + region, lastGiftDay = today)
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
        return "$boxText|$itemText|${lastGiftDay ?: ""}|$placedText"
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
            val lastGiftDay = parts.getOrNull(2)?.toLongOrNull()
            val placed = parts.getOrNull(3).orEmpty().split(",").mapNotNull { entry ->
                val (key, name) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val (land, place) = key.split("/").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return@mapNotNull null
                if (land < 0 || place !in 0 until PLACES) return@mapNotNull null
                val item = GiftItem.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                placeKey(land, place) to item
            }.toMap()
            return GiftStorage(boxes, items, lastGiftDay, placed)
        }

        /** Places for gifts on each land. */
        const val PLACES = 3

        private fun placeKey(land: Int, place: Int) = "$land/$place"

        private const val PREFS = "shop_storage"
        private const val KEY = "storage"

        /** Loads the saved storage on this device. */
        fun load(context: Context): GiftStorage =
            decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

        /** Saves [storage] on this device so it stays after the app is closed. */
        fun save(context: Context, storage: GiftStorage) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, storage.encode())
                .apply()
        }
    }
}
