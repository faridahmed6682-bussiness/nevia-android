package com.farid.nevia

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MiniGameTest {
    @Test fun diceInRangeAndScoreAddsUp() {
        var score = MiniGame.Score()
        val rng = Random(42)
        repeat(200) {
            val m = MiniGame.play(score, rng)
            assertTrue(m.playerDice in 1..6 && m.botDice in 1..6)
            assertEquals(score.matches + 1, m.score.matches)
            assertEquals(score.points + m.pointsEarned, m.score.points)
            score = m.score
        }
        assertEquals(200, score.wins + score.losses + score.draws)
        assertEquals(score.wins * MiniGame.WIN_POINTS + score.draws * MiniGame.DRAW_POINTS, score.points)
    }

    @Test fun outcomeMatchesDice() {
        val rng = Random(7)
        repeat(100) {
            val m = MiniGame.play(MiniGame.Score(), rng)
            val expected = when {
                m.playerDice > m.botDice -> MiniGame.Outcome.WIN
                m.playerDice < m.botDice -> MiniGame.Outcome.LOSE
                else -> MiniGame.Outcome.DRAW
            }
            assertEquals(expected, m.outcome)
        }
    }
}
