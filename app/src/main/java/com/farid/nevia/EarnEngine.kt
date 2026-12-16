package com.farid.nevia

import java.security.MessageDigest

/** Pure, unit-testable coin/wallet/anti-fraud rules. No Android deps. */
object EarnEngine {
    const val COINS_PER_REWARDED_AD = 50
    const val DAILY_REWARDED_CAP = 20 // safe daily limit (owner-approved)
    const val COOLDOWN_MS = 30_000L
    const val MIN_WITHDRAW_COINS = 5_000
    const val COINS_PER_TAKA = 100 // 5000 coins = 50 taka estimate

    enum class Reject { DAILY_CAP, COOLDOWN, CLOCK_ROLLBACK, DUPLICATE, INVALID_AMOUNT, INSUFFICIENT, BAD_NUMBER }

    data class State(
        val balance: Int = 0,
        val dayKey: String = "",
        val rewardedToday: Int = 0,
        val lastRewardAtMs: Long = 0L,
        val lastSeenMs: Long = 0L,
        val usedNonces: Set<String> = emptySet(),
    )

    sealed interface Result {
        data class Ok(val state: State, val coins: Int) : Result
        data class No(val reason: Reject) : Result
    }

    /** Reward only via AdMob onUserEarnedReward; nonce = one ad session. */
    fun grantReward(s: State, nonce: String, nowMs: Long, dayKey: String): Result {
        if (nonce.isBlank() || nonce in s.usedNonces) return Result.No(Reject.DUPLICATE)
        if (nowMs < s.lastSeenMs - 60_000L) return Result.No(Reject.CLOCK_ROLLBACK)
        val today = if (s.dayKey == dayKey) s.rewardedToday else 0
        if (today >= DAILY_REWARDED_CAP) return Result.No(Reject.DAILY_CAP)
        if (s.lastRewardAtMs > 0 && nowMs - s.lastRewardAtMs < COOLDOWN_MS) return Result.No(Reject.COOLDOWN)
        return Result.Ok(
            s.copy(
                balance = s.balance + COINS_PER_REWARDED_AD,
                dayKey = dayKey,
                rewardedToday = today + 1,
                lastRewardAtMs = nowMs,
                lastSeenMs = maxOf(s.lastSeenMs, nowMs),
                usedNonces = (s.usedNonces + nonce).toList().takeLast(200).toSet(),
            ), COINS_PER_REWARDED_AD
        )
    }

    fun withdraw(s: State, coins: Int, number: String): Result {
        if (coins < MIN_WITHDRAW_COINS) return Result.No(Reject.INVALID_AMOUNT)
        if (coins > s.balance) return Result.No(Reject.INSUFFICIENT)
        if (!isValidBdNumber(number)) return Result.No(Reject.BAD_NUMBER)
        return Result.Ok(s.copy(balance = s.balance - coins), coins)
    }

    fun isValidBdNumber(raw: String): Boolean {
        val n = raw.filter { it.isDigit() || it == '+' }
        val local = when {
            n.startsWith("+880") -> n.drop(3)
            n.startsWith("880") -> n.drop(2)
            else -> n
        }
        return local.length == 11 && local.startsWith("01") && local[2] in '3'..'9'
    }

    fun takaEstimate(coins: Int): Double = coins.toDouble() / COINS_PER_TAKA

    /** Hash-chain over ledger lines: tampering with old entries breaks it. */
    fun chainHash(prev: String, line: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("$prev|$line".toByteArray(Charsets.UTF_8))
        return d.joinToString("") { "%02x".format(it) }.take(16)
    }
}
