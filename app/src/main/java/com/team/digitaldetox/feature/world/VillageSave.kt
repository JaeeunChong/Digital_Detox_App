package com.team.digitaldetox.feature.world

import android.content.Context

/**
 * Everything the village screen keeps when the app is closed or the phone is rotated.
 *
 * @property progress Level, affinity and leaves.
 * @property lands Every land in order, ending with one locked land (see [withNextLand]).
 * @property characterPage Index of the land the main character is on.
 */
data class VillageState(
    val progress: VillageProgress,
    val lands: List<VillageRegion>,
    val characterPage: Int
)

/**
 * Turns a [VillageState] into one line of text and back, e.g. `1;5;320;750;1;2/1,0`
 * (version; level; affinity; leaves; character page; stage of each opened new land, with the
 * chosen picture after a slash when it is an earlier stage's).
 *
 * Only the stages are stored, not the prices: lands are rebuilt with [VillageRegion.newLand],
 * so a price change in the code also applies to saved villages.
 */
object VillageCodec {
    private const val Version = "1"

    /** Text form of [state]. */
    fun encode(state: VillageState): String {
        val p = state.progress
        return listOf(Version, p.level, p.affinity, p.leaves, state.characterPage, encodeLands(state.lands)).joinToString(";")
    }

    /**
     * Stage of each opened new land, e.g. "2/1,0" (the first land is good and shows the normal
     * picture). The home land and locked lands are not written.
     */
    fun encodeLands(lands: List<VillageRegion>): String =
        lands.drop(1).filter { it.isUnlocked }.joinToString(",") { land ->
            val look = land.shownStage.takeIf { it != land.stage }
            land.stage.ordinal.toString() + (look?.let { "/${it.ordinal}" } ?: "")
        }

    /** Lands rebuilt from [encodeLands], ending with one locked land. Throws on broken text. */
    fun decodeLands(text: String): List<VillageRegion> {
        val opened = if (text.isEmpty()) emptyList() else text.split(",").map { it.split("/") }
        return (listOf(VillageRegion.Home) + opened.mapIndexed { index, parts ->
            val land = VillageRegion.newLand(index + 1).copy(isUnlocked = true, stage = LandStage.entries[parts[0].toInt()])
            parts.getOrNull(1)?.let { land.withLook(LandStage.entries[it.toInt()]) } ?: land
        }).withNextLand()
    }

    /** The state written by [encode], or null if [text] is empty, from another version, or broken. */
    fun decode(text: String?): VillageState? = runCatching {
        val parts = text?.split(";") ?: return null
        if (parts.size != 6 || parts[0] != Version) return null
        val progress = VillageProgress(level = parts[1].toInt(), affinity = parts[2].toInt(), leaves = parts[3].toInt())
        val all = decodeLands(parts[5])
        // The character can only stand on an open land.
        val page = parts[4].toInt().takeIf { it in all.indices && all[it].isUnlocked } ?: 0
        VillageState(progress, all, page)
    }.getOrNull()
}

/**
 * The single transaction boundary for village currency, progress and shop ownership.
 * All writers must use this store; the old SharedPreferences key `state` is preserved.
 */
class VillageStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("offon_village", Context.MODE_PRIVATE)

    fun load(): VillageState? = runCatching {
        VillageCodec.decode(preferences.getString(KEY_STATE, null))
    }.getOrNull()

    /**
     * An absent key means a fresh installation. A present but unreadable key means
     * damaged data: NEVER replace it with the initial village during a transaction.
     * The original value remains untouched for manual recovery.
     */
    private fun writableVillageOrNull(): VillageState? =
        if (preferences.contains(KEY_STATE)) load() else initialVillage()

    private fun requireWritableVillage(): VillageState =
        writableVillageOrNull() ?: error(
            "기존 마을 저장 데이터를 읽지 못했습니다. 데이터 보호를 위해 변경을 중단했습니다."
        )

    /** Atomic read-modify-write; null means rejected without changing anything. */
    fun update(change: (VillageState) -> VillageState?): VillageState? = synchronized(LOCK) {
        val before = writableVillageOrNull() ?: return@synchronized null
        val after = change(before) ?: return@synchronized null
        if (!preferences.edit().putString(KEY_STATE, VillageCodec.encode(after)).commit()) null else after
    }

    /** Kept for callers outside WorldScreen. All economy writes should use update instead. */
    fun save(state: VillageState) {
        synchronized(LOCK) {
            requireWritableVillage()
            check(preferences.edit().putString(KEY_STATE, VillageCodec.encode(state)).commit()) {
                "마을 상태 저장에 실패했습니다."
            }
        }
    }

    fun grantMission(completionId: String, leaves: Int, affinity: Int): VillageState? = synchronized(LOCK) {
        if (completionId.isBlank()) return@synchronized null
        val key = "mission_reward_$completionId"
        if (preferences.getBoolean(key, false)) return@synchronized null
        val previous = requireWritableVillage()
        val old = previous.progress
        val earned = leaves.coerceAtLeast(0)
        val updated = previous.copy(progress = old.addAffinity(affinity.coerceAtLeast(0)).copy(
            leaves = (old.leaves.toLong() + earned).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        ))
        if (!preferences.edit()
                .putString(KEY_STATE, VillageCodec.encode(updated))
                .putBoolean(key, true)
                .commit()) error("미션 재화 정산 저장에 실패했습니다.")
        updated
    }

    /** Records the timer reward and daily cap in the same commit as the balance. */
    fun grantHouseReward(id: Long, requested: Int, day: String, dailyLimit: Int): Pair<VillageState, Int>? = synchronized(LOCK) {
        val lastId = preferences.getLong("house_timer_last_reward_id", 0L)
        if (id <= lastId) return@synchronized null
        val dailyKey = "house_timer_daily_reward_$day"
        val paidToday = preferences.getInt(dailyKey, 0).coerceIn(0, dailyLimit)
        val allowance = minOf(requested.coerceAtLeast(0), (dailyLimit - paidToday).coerceAtLeast(0))
        val before = writableVillageOrNull() ?: return@synchronized null
        val actual = minOf(allowance.toLong(),
            (Int.MAX_VALUE.toLong() - before.progress.leaves).coerceAtLeast(0L)).toInt()
        val after = before.copy(progress = before.progress.copy(leaves = before.progress.leaves + actual))
        if (!preferences.edit()
                .putString(KEY_STATE, VillageCodec.encode(after))
                .putLong("house_timer_last_reward_id", id)
                .putInt(dailyKey, paidToday + actual)
                .commit()) return@synchronized null
        after to actual
    }

    /** Migrates older purchases when first needed without deleting the original backup. */
    fun loadOwnership(): com.team.digitaldetox.feature.shop.ShopOwnership = synchronized(LOCK) {
        val encoded = preferences.getString(KEY_OWNERSHIP, null)
            ?: appContext.getSharedPreferences("shop_ownership", Context.MODE_PRIVATE)
                .getString("ownership", null)
        com.team.digitaldetox.feature.shop.ShopOwnership.decode(encoded)
    }

    fun saveOwnership(value: com.team.digitaldetox.feature.shop.ShopOwnership): Boolean = synchronized(LOCK) {
        preferences.edit().putString(KEY_OWNERSHIP, value.encode()).commit()
    }

    /** Purchases debit leaves and add ownership within ONE durable SharedPreferences commit. */
    fun purchase(region: Int, item: com.team.digitaldetox.feature.shop.ShopItem,
                 residentSlots: Int): com.team.digitaldetox.feature.shop.ShopOwnership.BuyResult = synchronized(LOCK) {
        val village = requireWritableVillage()
        val owned = loadOwnership()
        when (val result = owned.buy(region, item, village.progress.leaves, residentSlots)) {
            is com.team.digitaldetox.feature.shop.ShopOwnership.BuyResult.Bought -> {
                val after = village.copy(progress = village.progress.copy(leaves = result.leavesLeft))
                if (!preferences.edit()
                        .putString(KEY_STATE, VillageCodec.encode(after))
                        .putString(KEY_OWNERSHIP, result.ownership.encode())
                        .commit()) error("상점 구매 저장에 실패했습니다.")
                result
            }
            else -> result
        }
    }

    /**
     * Resident gifts and storage now share the same durable transaction boundary as currency.
     * Legacy preferences are read only when the new key has never been written.
     */
    fun loadResidentStock(): ResidentStock = synchronized(LOCK) {
        val encoded = preferences.getString(KEY_RESIDENT_STOCK, null)
            ?: appContext.getSharedPreferences("resident_gifts", Context.MODE_PRIVATE)
                .getString("stock", null)
        ResidentStock.decode(encoded)
    }

    fun saveResidentStock(value: ResidentStock): Boolean = synchronized(LOCK) {
        preferences.edit().putString(KEY_RESIDENT_STOCK, value.encode()).commit()
    }

    fun recordResidentVisit(day: Long): ResidentStock = synchronized(LOCK) {
        val before = loadResidentStock()
        val next = before.visit(day)
        if (next != before) {
            check(saveResidentStock(next)) { "주민 방문 기록 저장에 실패했습니다." }
        }
        next
    }

    fun loadGiftStorage(): com.team.digitaldetox.feature.shop.GiftStorage = synchronized(LOCK) {
        val encoded = preferences.getString(KEY_GIFT_STORAGE, null)
            ?: appContext.getSharedPreferences("shop_storage", Context.MODE_PRIVATE)
                .getString("storage", null)
        com.team.digitaldetox.feature.shop.GiftStorage.decode(encoded)
    }

    fun saveGiftStorage(value: com.team.digitaldetox.feature.shop.GiftStorage): Boolean = synchronized(LOCK) {
        preferences.edit().putString(KEY_GIFT_STORAGE, value.encode()).commit()
    }

    /**
     * Atomically changes the CURRENT gift storage rather than overwriting it with a stale
     * Compose snapshot. Returning null (or the unchanged value) means no write.
     * Resident gift claims use the same lock, so their newly granted boxes cannot be lost.
     */
    fun updateGiftStorage(
        change: (com.team.digitaldetox.feature.shop.GiftStorage) -> com.team.digitaldetox.feature.shop.GiftStorage?
    ): com.team.digitaldetox.feature.shop.GiftStorage? = synchronized(LOCK) {
        val previous = loadGiftStorage()
        val updated = change(previous) ?: return@synchronized null
        if (updated == previous) return@synchronized null
        if (!preferences.edit().putString(KEY_GIFT_STORAGE, updated.encode()).commit()) {
            return@synchronized null
        }
        updated
    }

    data class ResidentGiftClaim(
        val count: Int,
        val amount: Int,
        val village: VillageState,
        val stock: ResidentStock,
        val storage: com.team.digitaldetox.feature.shop.GiftStorage
    )

    /**
     * Atomic claim: consume the queued gift and grant leaves, affinity or squirrel boxes
     * in one SharedPreferences commit. Returns null if no gift exists or persistence fails.
     * The random reward is rolled only after checking the latest persisted stock.
     */
    fun claimResidentGift(kind: ResidentKind, region: Int): ResidentGiftClaim? = synchronized(LOCK) {
        val stock = loadResidentStock()
        val count = stock.count(kind)
        if (count <= 0) return@synchronized null

        val village = writableVillageOrNull() ?: return@synchronized null
        val storage = loadGiftStorage()
        val earned = when (kind) {
            ResidentKind.Bird, ResidentKind.Rabbit ->
                List(count) { ResidentGifts.pickAmount(kind, region) ?: 0 }.sum()
            ResidentKind.Squirrel -> 0
        }
        val updatedVillage = when (kind) {
            ResidentKind.Bird -> village.copy(progress = village.progress.copy(
                leaves = (village.progress.leaves.toLong() + earned.toLong())
                    .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            ))
            ResidentKind.Rabbit -> village.copy(progress = village.progress.addAffinity(earned))
            ResidentKind.Squirrel -> village
        }
        val updatedStorage = if (kind == ResidentKind.Squirrel) {
            storage.withSquirrelBoxes(ResidentGifts.boxRegion(region), count)
        } else storage
        val updatedStock = stock.taken(kind)

        val written = preferences.edit()
            .putString(KEY_STATE, VillageCodec.encode(updatedVillage))
            .putString(KEY_RESIDENT_STOCK, updatedStock.encode())
            .putString(KEY_GIFT_STORAGE, updatedStorage.encode())
            .commit()
        if (!written) return@synchronized null
        ResidentGiftClaim(count, earned, updatedVillage, updatedStock, updatedStorage)
    }

    private fun initialVillage() = VillageState(VillageProgress.Start, VillageRegion.Start, 0)

    private companion object {
        const val KEY_STATE = "state"
        const val KEY_OWNERSHIP = "shop_ownership_v2"
        const val KEY_RESIDENT_STOCK = "resident_stock_v2"
        const val KEY_GIFT_STORAGE = "gift_storage_v2"
        val LOCK = Any()
    }
}
