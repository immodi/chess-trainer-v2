package com.immodi.chesstrainer.core.training

import com.immodi.chesstrainer.core.chess.ChesslibRules
import com.immodi.chesstrainer.core.content.ExplanationDto
import com.immodi.chesstrainer.core.content.ExplanationPointDto
import com.immodi.chesstrainer.core.content.PuzzleDto
import com.immodi.chesstrainer.core.content.PuzzleSolutionDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleRunnerTest {
    private val rules = ChesslibRules()

    private fun puzzle(vararg solutions: List<String>) = PuzzleDto(
        id = "puzzle-test",
        title = "Fork",
        fen = "3q3k/6pp/8/4N3/8/8/8/4K3 w - - 0 1",
        sideToMove = "WHITE",
        themes = listOf("fork", "king-safety"),
        difficulty = 1,
        rating = 1000,
        objective = "Win the queen.",
        solutions = solutions.map { PuzzleSolutionDto(it) },
        hints = listOf("Hint one", "Hint two"),
        explanation = ExplanationDto(
            summary = "Fork the king and queen.",
            points = listOf(ExplanationPointDto("The knight attacks h8 and d8.", "The king must move."))
        )
    )

    @Test
    fun `correct solution auto-plays the opponent and solves`() {
        val runner = PuzzleRunner(rules, puzzle(listOf("Nf7+", "Kg8", "Nxd8")))
        assertTrue(runner.playMove("e5", "f7"))
        assertEquals(PuzzleStatus.PLAYER_TURN, runner.state.value.status)
        assertEquals(listOf("Nf7+", "Kg8"), runner.state.value.lineSan)
        assertTrue(runner.playMove("f7", "d8"))
        assertEquals(PuzzleStatus.SOLVED, runner.state.value.status)
        assertEquals(1.0, runner.outcome().score, 0.0001)
        assertTrue(runner.outcome().solved)
    }

    @Test
    fun `wrong move fails without accepting the line`() {
        val runner = PuzzleRunner(rules, puzzle(listOf("Nf7+", "Kg8", "Nxd8")))
        assertTrue(runner.playMove("e5", "f3"))
        assertEquals(PuzzleStatus.FAILED, runner.state.value.status)
        assertFalse(runner.outcome().solved)
        assertEquals(0.0, runner.outcome().score, 0.0001)
    }

    @Test
    fun `multiple first moves are accepted`() {
        val runner = PuzzleRunner(
            rules,
            puzzle(
                listOf("Nf7+", "Kg8", "Nxd8"),
                listOf("Nf7+", "Kg8", "Nxd8")
            )
        )
        assertTrue(runner.playMove("e5", "f7"))
        assertTrue(runner.playMove("f7", "d8"))
        assertEquals(PuzzleStatus.SOLVED, runner.state.value.status)
    }

    @Test
    fun `hints and reveal are recorded`() {
        val runner = PuzzleRunner(rules, puzzle(listOf("Nf7+", "Kg8", "Nxd8")))
        runner.requestHint()
        assertEquals(1, runner.state.value.hintsUsed)
        assertEquals("Hint one", runner.state.value.hintText)
        runner.revealSolution()
        assertEquals(PuzzleStatus.REVEALED, runner.state.value.status)
        assertEquals(0.2, runner.outcome().score, 0.0001)
    }

    @Test
    fun `reset starts a new attempt`() {
        val runner = PuzzleRunner(rules, puzzle(listOf("Nf7+", "Kg8", "Nxd8")))
        val firstAttempt = runner.state.value.attemptId
        runner.playMove("e5", "f7")
        runner.reset()
        assertEquals(PuzzleStatus.PLAYER_TURN, runner.state.value.status)
        assertTrue(runner.state.value.lineSan.isEmpty())
        assertFalse(firstAttempt == runner.state.value.attemptId)
    }
}
