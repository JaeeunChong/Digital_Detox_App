package com.team.digitaldetox.feature.world

import android.content.Context
import androidx.annotation.DrawableRes
import com.team.digitaldetox.R
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopItem
import com.team.digitaldetox.feature.shop.ShopOwnership
import com.team.digitaldetox.feature.shop.ShopTab
import com.team.digitaldetox.feature.shop.SquirrelGift
import java.time.LocalDate
import kotlin.random.Random

/**
 * The three residents and what each one gives when its bubble is tapped.
 *
 * @property id Resident item id in the shop (e.g. `resident_bird`).
 * @property label Name used in the notice.
 * @property bubbleRes Pixel-art bubble shown over the resident while its gift is ready.
 * @property iconRes The same picture without the bubble's tail, a rounded square, shown on the
 *   card when the gift is taken.
 * @property giftLabel What it gives, for the button in its talk window ("나뭇잎 받기").
 * @property talks What it says when it gives the gift; one is picked at random each time.
 */
enum class ResidentKind(
    val id: String,
    val label: String,
    @DrawableRes val bubbleRes: Int,
    @DrawableRes val iconRes: Int,
    val giftLabel: String,
    val talks: List<String>
) {
    /** Gives leaves on every day the app is opened. */
    Bird(
        "resident_bird", "새", R.drawable.world_bubble_leaf, R.drawable.world_gift_icon_leaf, "나뭇잎",
        listOf(
            "짹짹! 네 몫으로 나뭇잎을 모아 왔어. 부리에서 떨어지기 전에 받아 줘!",
            "짹! 반짝이는 나뭇잎을 발견했어. 제일 예쁜 건 네 거야!",
            "오늘은 날개가 가벼워서 한 바퀴 더 돌았어! 덕분에 네 나뭇잎도 챙겼지!"
        )
    ),

    /** Gives exp (affinity, which raises the village level) on every day the app is opened. */
    Rabbit(
        "resident_rabbit", "토끼", R.drawable.world_bubble_exp, R.drawable.world_gift_icon_exp, "경험치",
        listOf(
            "깡충! 한 뼘 더 자랄 수 있게 경험치를 가져왔어!",
            "오늘도 한 걸음 나아갔네! 다음 레벨에 가까워지도록 경험치를 줄게.",
            "내가 힘껏 응원하면 얼마나 높이 뛸 수 있을까? 자, 경험치 받아!"
        )
    ),

    /** Gives a gift box for the shop's storage every [SquirrelGift.DAYS_BETWEEN] days the app is opened. */
    Squirrel(
        "resident_squirrel", "다람쥐", R.drawable.world_bubble_gift, R.drawable.world_gift_icon_gift, "선물 상자",
        listOf(
            "짜잔! 도토리 상자를 보관함에 넣어 뒀어. 열면 뭐가 나올까?",
            "네 몫으로 챙겨 둔 도토리 상자야! 보관함에 넣어 뒀으니까 열어 봐.",
            "보관함에 도토리 상자 넣어 뒀어! 뭐가 나올지 나도 궁금한걸?"
        )
    );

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
 * Gifts the residents have ready, which pile up only on days the app is opened.
 *
 * On each new day the app is opened ([visit]), the bird and the rabbit get one more gift, and
 * the squirrel gets a box on the first visit and then every [SquirrelGift.DAYS_BETWEEN] visits.
 * Days the app stays closed add nothing. Each resident keeps at most [MAX_READY] gifts, and
 * tapping its bubble takes them all ([taken]).
 *
 * @property lastVisit Epoch day the app was last opened, or null if never.
 * @property visits Number of days the app was opened.
 * @property ready Gifts waiting per resident; a missing kind has none.
 */
data class ResidentStock(
    val lastVisit: Long? = null,
    val visits: Int = 0,
    val ready: Map<ResidentKind, Int> = emptyMap()
) {

    /** Returns how many gifts [kind] has ready. */
    fun count(kind: ResidentKind): Int = ready[kind] ?: 0

    /**
     * Returns the stock after the app is opened on [today]. A second visit on the same day,
     * or a clock set back to an earlier day, changes nothing.
     */
    fun visit(today: Long): ResidentStock {
        if (lastVisit != null && today <= lastVisit) return this
        val squirrelDay = visits % SquirrelGift.DAYS_BETWEEN == 0
        val added = ResidentKind.entries.filter { it != ResidentKind.Squirrel || squirrelDay }
        return ResidentStock(
            lastVisit = today,
            visits = visits + 1,
            ready = ready + added.associateWith { minOf(count(it) + 1, MAX_READY) }
        )
    }

    /** Returns the stock with every gift of [kind] taken. */
    fun taken(kind: ResidentKind): ResidentStock = copy(ready = ready - kind)

    /** Turns the stock into one line of text for saving. Read it back with [decode]. */
    fun encode(): String =
        "${lastVisit ?: ""}|$visits|" + ready.entries.joinToString(",") { "${it.key.name}:${it.value}" }

    companion object {
        /** Most gifts one resident keeps waiting. */
        const val MAX_READY = 3

        /** Reads a stock saved with [encode]. Parts it cannot read are skipped. */
        fun decode(text: String?): ResidentStock {
            val parts = text.orEmpty().split("|")
            if (parts.size != 3) return ResidentStock()
            val ready = parts[2].split(",").mapNotNull { entry ->
                val (name, n) = entry.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
                val kind = ResidentKind.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
                kind to (n.toIntOrNull()?.takeIf { it in 1..MAX_READY } ?: return@mapNotNull null)
            }.toMap()
            return ResidentStock(parts[0].toLongOrNull(), parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0, ready)
        }

        private const val PREFS = "resident_gifts"
        private const val KEY = "stock"

        /** Loads the saved stock on this device. */
        fun load(context: Context): ResidentStock =
            decode(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

        /** Saves [stock] on this device. */
        fun save(context: Context, stock: ResidentStock) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, stock.encode()).apply()
        }

        /**
         * Counts today as a day the app was opened, adding the day's gifts once.
         * Called whenever the app comes to the front.
         *
         * @return The stock after the visit.
         */
        fun recordVisit(context: Context, today: Long = LocalDate.now().toEpochDay()): ResidentStock {
            val before = load(context)
            val after = before.visit(today)
            if (after != before) save(context, after)
            return after
        }
    }
}
