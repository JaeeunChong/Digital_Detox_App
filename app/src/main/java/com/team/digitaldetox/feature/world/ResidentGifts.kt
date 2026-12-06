package com.team.digitaldetox.feature.world

import android.content.Context
import androidx.annotation.DrawableRes
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopItem
import com.team.digitaldetox.feature.shop.ShopOwnership
import com.team.digitaldetox.feature.shop.ShopTab
import com.team.digitaldetox.feature.shop.SquirrelGift
import kotlin.random.Random

/**
 * The three residents and what each one gives when its bubble is tapped.
 *
 * @property id Resident item id in the shop (e.g. `resident_bird`).
 * @property label Name used in the notice.
 * @property bubbleRes Pixel-art bubble shown over the resident while its gift is ready.
 */
enum class ResidentKind(val id: String, val label: String, @DrawableRes val bubbleRes: Int) {
    /** Gives leaves every day. */
    Bird("resident_bird", "새", R.drawable.world_bubble_leaf),

    /** Gives exp (affinity, which raises the village level) every day. */
    Rabbit("resident_rabbit", "토끼", R.drawable.world_bubble_exp),

    /** Gives a gift box for the shop's storage every [SquirrelGift.DAYS_BETWEEN] days. */
    Squirrel("resident_squirrel", "다람쥐", R.drawable.world_bubble_gift);

    companion object {
        /** Returns the kind of the resident item [id], or null if [id] is not a resident. */
        fun of(id: String): ResidentKind? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Which residents give gifts, and how much.
 *
 * Only one resident of each kind gives gifts: the one in the latest region where it was
 * bought, or the one on the home land (region 0) if it was never bought. Buying it in a
 * new region stops the earlier one, which stays on its land as a picture.
 *
 * Gifts grow by 5 for each region, following the team's rule (bird 15–25 leaves and rabbit
 * 10–15 exp in region 1). The home land is one step below region 1, so buying the first
 * resident is still worth it.
 */
object ResidentGifts {

    /**
     * Returns the region whose resident of [kind] gives gifts.
     *
     * @param ownership What was bought in each region.
     * @param regions Number of the last region to look at (the last land's page).
     * @return The latest region in 1..[regions] where it was bought, or 0 (the home land).
     */
    fun activeRegion(kind: ResidentKind, ownership: ShopOwnership, regions: Int): Int {
        val item = residentItem(kind)
        return (regions downTo 1).firstOrNull { ownership.isOwned(it, item) } ?: 0
    }

    /** Returns the range of leaves (bird) or exp (rabbit) a resident in [region] gives; null for the squirrel. */
    fun amountRange(kind: ResidentKind, region: Int): IntRange? {
        require(region >= 0) { "region cannot be negative" }
        val bonus = 5 * (region - 1)
        return when (kind) {
            ResidentKind.Bird -> (15 + bonus)..(25 + bonus)
            ResidentKind.Rabbit -> (10 + bonus)..(15 + bonus)
            ResidentKind.Squirrel -> null
        }
    }

    /** Picks today's leaves or exp from [amountRange]; null for the squirrel. */
    fun pickAmount(kind: ResidentKind, region: Int, random: Random = Random.Default): Int? =
        amountRange(kind, region)?.let { random.nextInt(it.first, it.last + 1) }

    /**
     * Region number kept with a squirrel box. A box from the home squirrel counts as region 1,
     * because [SquirrelGift.rareChance] starts at region 1.
     */
    fun boxRegion(region: Int): Int = maxOf(1, region)

    private fun residentItem(kind: ResidentKind): ShopItem =
        ShopCatalog.itemsFor(ShopTab.Resident).first { it.id == kind.id }
}

/**
 * The last day the bird and the rabbit gave their gift. (The squirrel's day is kept in the
 * shop storage, `GiftStorage.lastGiftDay`, so its 3-day wait is in one place.)
 *
 * @property lastDay Epoch day of the last gift per kind; a missing kind never gave one.
 */
data class DailyGifts(val lastDay: Map<ResidentKind, Long> = emptyMap()) {

    /** True if [kind] has not given its gift on [today] yet. */
    fun isReady(kind: ResidentKind, today: Long): Boolean = lastDay[kind] != today

    /** Returns these gifts with [kind]'s gift taken on [today]. */
    fun taken(kind: ResidentKind, today: Long): DailyGifts = copy(lastDay = lastDay + (kind to today))

    /** Turns the days into one line of text for saving. Read it back with [decode]. */
    fun encode(): String = lastDay.entries.joinToString(",") { "${it.key.name}:${it.value}" }

    companion object {
        /** Reads days saved with [encode]. Parts it cannot read are skipped. */
        fun decode(text: String?): DailyGifts = DailyGifts(
            text.orEmpty().split(",").mapNotNull { entry ->
                val (name, day) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val kind = ResidentKind.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                kind to (day.toLongOrNull() ?: return@mapNotNull null)
            }.toMap()
        )

        private const val PREFS = "resident_gifts"
        private const val KEY = "last_day"

        /** Loads the saved days on this device. */
        fun load(context: Context): DailyGifts =
            decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

        /** Saves [gifts] on this device. */
        fun save(context: Context, gifts: DailyGifts) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, gifts.encode()).apply()
        }
    }
}
