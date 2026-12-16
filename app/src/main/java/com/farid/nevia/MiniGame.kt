package com.farid.nevia

import kotlin.random.Random

/**
 * Small in-app game: dice match vs bot. Points only (no coins), so the
 * game itself can never be farmed for withdrawable balance. A finished
 * match is a natural break where an interstitial may be attempted,
 * still under AdPlan frequency caps.
 */
object MiniGame {
    enum class Outcome { WIN, LOSE, DRAW }

    data class Score(
        val points: Int = 0,
        val wins: Int = 0,
        val losses: Int = 0,
        val draws: Int = 0,
        val streak: Int = 0,
        val bestStreak: Int = 0,
        val matches: Int = 0,
    )

    data class Match(
        val playerDice: Int,
        val botDice: Int,
        val outcome: Outcome,
        val pointsEarned: Int,
        val score: Score,
    )

    const val WIN_POINTS = 10
    const val DRAW_POINTS = 3

    fun play(score: Score, random: Random = Random.Default): Match {
        val player = random.nextInt(1, 7)
        val bot = random.nextInt(1, 7)
        val outcome = when {
            player > bot -> Outcome.WIN
            player < bot -> Outcome.LOSE
            else -> Outcome.DRAW
        }
        val earned = when (outcome) {
            Outcome.WIN -> WIN_POINTS
            Outcome.DRAW -> DRAW_POINTS
            Outcome.LOSE -> 0
        }
        val streak = if (outcome == Outcome.WIN) score.streak + 1 else 0
        return Match(player, bot, outcome, earned, score.copy(
            points = score.points + earned,
            wins = score.wins + if (outcome == Outcome.WIN) 1 else 0,
            losses = score.losses + if (outcome == Outcome.LOSE) 1 else 0,
            draws = score.draws + if (outcome == Outcome.DRAW) 1 else 0,
            streak = streak,
            bestStreak = maxOf(score.bestStreak, streak),
            matches = score.matches + 1,
        ))
    }

    fun diceFace(n: Int): String = when (n) {
        1 -> "⚀"; 2 -> "⚁"; 3 -> "⚂"; 4 -> "⚃"; 5 -> "⚄"; 6 -> "⚅"
        else -> "🎲"
    }
}
