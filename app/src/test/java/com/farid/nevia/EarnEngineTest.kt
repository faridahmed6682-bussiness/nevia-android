package com.farid.nevia

import org.junit.Assert.*
import org.junit.Test

class EarnEngineTest {
    @Test fun rewardGrantsCoins() {
        val r = EarnEngine.grantReward(EarnEngine.State(), "n1", 100_000, "2026-12-16")
        assertTrue(r is EarnEngine.Result.Ok)
        assertEquals(50, (r as EarnEngine.Result.Ok).state.balance)
    }
    @Test fun duplicateNonceRejected() {
        val s = EarnEngine.State(usedNonces = setOf("n1"), lastSeenMs = 1)
        val r = EarnEngine.grantReward(s, "n1", 200_000, "2026-12-16")
        assertEquals(EarnEngine.Reject.DUPLICATE, (r as EarnEngine.Result.No).reason)
    }
    @Test fun cooldownRejected() {
        val s = EarnEngine.State(lastRewardAtMs = 100_000, lastSeenMs = 100_000, dayKey = "d", rewardedToday = 1)
        val r = EarnEngine.grantReward(s, "n2", 110_000, "d")
        assertEquals(EarnEngine.Reject.COOLDOWN, (r as EarnEngine.Result.No).reason)
    }
    @Test fun dailyCapRejectedAndResetsNextDay() {
        val s = EarnEngine.State(dayKey = "d1", rewardedToday = EarnEngine.DAILY_REWARDED_CAP, lastSeenMs = 1)
        assertTrue(EarnEngine.grantReward(s, "a", 999_999, "d1") is EarnEngine.Result.No)
        assertTrue(EarnEngine.grantReward(s, "b", 999_999, "d2") is EarnEngine.Result.Ok)
    }
    @Test fun clockRollbackRejected() {
        val s = EarnEngine.State(lastSeenMs = 1_000_000)
        val r = EarnEngine.grantReward(s, "n", 100_000, "d")
        assertEquals(EarnEngine.Reject.CLOCK_ROLLBACK, (r as EarnEngine.Result.No).reason)
    }
    @Test fun highModeHourlyCap30() {
        val now = 10_000_000L
        val s = EarnEngine.State(dayKey = "d", rewardedToday = 30, lastSeenMs = now,
            rewardTimestampsMs = (1..30).map { now - it * 60_000L })
        val r = EarnEngine.grantReward(s, "h1", now, "d", highMode = true)
        assertEquals(EarnEngine.Reject.HOURLY_CAP, (r as EarnEngine.Result.No).reason)
        // after an hour passes, allowed again
        val r2 = EarnEngine.grantReward(s, "h2", now + 3_600_001L, "d", highMode = true)
        assertTrue(r2 is EarnEngine.Result.Ok)
    }
    @Test fun withdrawRules() {
        val s = EarnEngine.State(balance = 6_000)
        assertTrue(EarnEngine.withdraw(s, 5_000, "01636410157") is EarnEngine.Result.Ok)
        assertTrue(EarnEngine.withdraw(s, 4_999, "01636410157") is EarnEngine.Result.No)
        assertTrue(EarnEngine.withdraw(s, 7_000, "01636410157") is EarnEngine.Result.No)
        assertTrue(EarnEngine.withdraw(s, 5_000, "123") is EarnEngine.Result.No)
        assertTrue(EarnEngine.isValidBdNumber("+8801636410157"))
        assertFalse(EarnEngine.isValidBdNumber("02123456789"))
    }
    @Test fun hashChainChangesWithLine() {
        assertNotEquals(EarnEngine.chainHash("x", "a"), EarnEngine.chainHash("x", "b"))
        assertEquals(EarnEngine.chainHash("x", "a"), EarnEngine.chainHash("x", "a"))
    }
}
