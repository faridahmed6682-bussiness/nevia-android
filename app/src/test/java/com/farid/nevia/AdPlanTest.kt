package com.farid.nevia

import org.junit.Assert.*
import org.junit.Test

class AdPlanTest {
    private val d = "2026-12-16"
    @Test fun interstitialOnlyAfterTasksAndGap() {
        var c = AdPlan.Caps(dayKey = d)
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 1_000_000, d))
        c = AdPlan.onTaskFinished(c, d); c = AdPlan.onTaskFinished(c, d)
        assertTrue(AdPlan.canShow(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 1_000_000, d))
        c = AdPlan.onShown(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 1_000_000, d)
        c = AdPlan.onTaskFinished(c, d); c = AdPlan.onTaskFinished(c, d)
        // 3-min gap + 60s fullscreen gap not over yet
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 1_060_000, d))
        assertTrue(AdPlan.canShow(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 1_180_001, d))
    }
    @Test fun dailyCapsAndReset() {
        val c = AdPlan.Caps(dayKey = d, interstitialToday = AdPlan.INTERSTITIAL_DAILY_CAP,
            appOpenToday = AdPlan.APP_OPEN_DAILY_CAP, itemRewardedToday = AdPlan.ITEM_REWARDED_DAILY_CAP,
            tasksSinceInterstitial = 99)
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.INTERSTITIAL_TASK_END, 9_999_999, d))
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.APP_OPEN, 9_999_999, d))
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.REWARDED_ITEM, 9_999_999, d))
        assertTrue(AdPlan.canShow(c, AdPlan.Placement.REWARDED_ITEM, 9_999_999, "2026-12-17"))
    }
    @Test fun appOpenGap4h() {
        val c = AdPlan.Caps(dayKey = d, appOpenToday = 1, lastAppOpenAtMs = 1_000_000)
        assertFalse(AdPlan.canShow(c, AdPlan.Placement.APP_OPEN, 1_000_000 + 3_600_000, d))
        assertTrue(AdPlan.canShow(c, AdPlan.Placement.APP_OPEN, 1_000_000 + 4 * 3_600_000L + 1, d))
    }
    @Test fun shopItemUnlocksAtAdsNeeded() {
        val item = AdPlan.SHOP.first()
        var p = emptyMap<String, Int>()
        repeat(item.adsNeeded - 1) { p = AdPlan.grantItemAd(p, item) }
        assertFalse(AdPlan.isUnlocked(p, item))
        p = AdPlan.grantItemAd(p, item)
        assertTrue(AdPlan.isUnlocked(p, item))
        assertEquals(item.adsNeeded, AdPlan.itemProgress(AdPlan.grantItemAd(p, item), item))
    }
}
