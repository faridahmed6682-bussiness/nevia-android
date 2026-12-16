package com.farid.nevia

/**
 * Carrom-Pool-style ad plan, policy-safe version.
 *
 * How big games show many ads without a ban:
 *  1. Interstitial ONLY at natural breaks (match/task finished), never
 *     mid-task, never on app start, never back-to-back.
 *  2. Rewarded ONLY when the user taps for a clear reward (item/coins),
 *     reward promised before, granted only on completion.
 *  3. Banner always-on at the bottom, away from buttons.
 *  4. App-open ad only when returning to the app, hours apart.
 *  5. Frequency caps per placement + per day, cooldowns between any
 *     two full-screen ads. Volume comes from many USERS and many
 *     natural breaks, not from forcing one user to binge.
 *
 * No invalid-traffic tricks: no auto-play, no forced clicks, no
 * incentivising clicks, no own-ad clicks, test IDs in development.
 */
object AdPlan {
    enum class Placement { INTERSTITIAL_TASK_END, REWARDED_ITEM, REWARDED_COINS, APP_OPEN }

    // Safe caps (per user). Rewarded coin cap lives in EarnEngine.
    const val INTERSTITIAL_MIN_GAP_MS = 180_000L      // 3 min between interstitials
    const val INTERSTITIAL_DAILY_CAP = 12
    const val INTERSTITIAL_TASKS_BETWEEN = 1          // every finished match/task is eligible
    const val APP_OPEN_MIN_GAP_MS = 4 * 3_600_000L    // 4 hours
    const val APP_OPEN_DAILY_CAP = 3
    const val FULLSCREEN_MIN_GAP_MS = 60_000L         // any two full-screen ads
    const val ITEM_REWARDED_DAILY_CAP = 18            // item-unlock rewarded/day

    data class Caps(
        val dayKey: String = "",
        val interstitialToday: Int = 0,
        val appOpenToday: Int = 0,
        val itemRewardedToday: Int = 0,
        val lastInterstitialAtMs: Long = 0L,
        val lastAppOpenAtMs: Long = 0L,
        val lastFullscreenAtMs: Long = 0L,
        val tasksSinceInterstitial: Int = 0,
    )

    private fun rolled(c: Caps, dayKey: String) =
        if (c.dayKey == dayKey) c else c.copy(
            dayKey = dayKey, interstitialToday = 0, appOpenToday = 0, itemRewardedToday = 0)

    /** May this placement show now? Pure check, no side effects. */
    fun canShow(c: Caps, p: Placement, nowMs: Long, dayKey: String): Boolean {
        val s = rolled(c, dayKey)
        if (s.lastFullscreenAtMs > 0 && nowMs - s.lastFullscreenAtMs < FULLSCREEN_MIN_GAP_MS
            && p != Placement.REWARDED_COINS) return false
        return when (p) {
            Placement.INTERSTITIAL_TASK_END ->
                s.tasksSinceInterstitial >= INTERSTITIAL_TASKS_BETWEEN &&
                s.interstitialToday < INTERSTITIAL_DAILY_CAP &&
                (s.lastInterstitialAtMs == 0L || nowMs - s.lastInterstitialAtMs >= INTERSTITIAL_MIN_GAP_MS)
            Placement.APP_OPEN ->
                s.appOpenToday < APP_OPEN_DAILY_CAP &&
                (s.lastAppOpenAtMs == 0L || nowMs - s.lastAppOpenAtMs >= APP_OPEN_MIN_GAP_MS)
            Placement.REWARDED_ITEM -> s.itemRewardedToday < ITEM_REWARDED_DAILY_CAP
            Placement.REWARDED_COINS -> true // EarnEngine caps/cooldown decide
        }
    }

    fun onTaskFinished(c: Caps, dayKey: String): Caps {
        val s = rolled(c, dayKey)
        return s.copy(tasksSinceInterstitial = s.tasksSinceInterstitial + 1)
    }

    fun onShown(c: Caps, p: Placement, nowMs: Long, dayKey: String): Caps {
        val s = rolled(c, dayKey)
        val base = s.copy(lastFullscreenAtMs = nowMs)
        return when (p) {
            Placement.INTERSTITIAL_TASK_END -> base.copy(
                interstitialToday = s.interstitialToday + 1,
                lastInterstitialAtMs = nowMs, tasksSinceInterstitial = 0)
            Placement.APP_OPEN -> base.copy(
                appOpenToday = s.appOpenToday + 1, lastAppOpenAtMs = nowMs)
            Placement.REWARDED_ITEM -> base.copy(itemRewardedToday = s.itemRewardedToday + 1)
            Placement.REWARDED_COINS -> base
        }
    }

    /** Shop items unlocked by watching rewarded ads (striker-style). */
    data class ShopItem(val id: String, val nameBn: String, val adsNeeded: Int)
    val SHOP = listOf(
        ShopItem("frame_gold", "🥇 Gold Frame", 5),
        ShopItem("theme_neon", "🌈 Neon Theme", 6),
        ShopItem("badge_pro", "🏆 Pro Badge", 6),
        ShopItem("avatar_star", "⭐ Star Avatar", 5),
    )

    /** Progress toward an item; unlocks exactly at adsNeeded. */
    fun itemProgress(progress: Map<String, Int>, item: ShopItem): Int =
        (progress[item.id] ?: 0).coerceIn(0, item.adsNeeded)

    fun grantItemAd(progress: Map<String, Int>, item: ShopItem): Map<String, Int> {
        val cur = itemProgress(progress, item)
        if (cur >= item.adsNeeded) return progress
        return progress + (item.id to cur + 1)
    }

    fun isUnlocked(progress: Map<String, Int>, item: ShopItem): Boolean =
        itemProgress(progress, item) >= item.adsNeeded
}
