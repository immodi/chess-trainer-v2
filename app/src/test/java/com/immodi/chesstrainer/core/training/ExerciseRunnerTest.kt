package com.immodi.chesstrainer.core.training

import com.immodi.chesstrainer.core.chess.ChesslibRules
import com.immodi.chesstrainer.core.content.AcceptedMoveDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.ExplanationDto
import com.immodi.chesstrainer.core.content.ExplanationPointDto
import com.immodi.chesstrainer.core.content.RejectedMoveDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseRunnerTest {
    private val rules = ChesslibRules()
    private val fen = "3q3k/6pp/8/4N3/8/8/8/4K3 w - - 0 1"

    private fun exercise(type: String = "TACTICAL_RECOGNITION") = ExerciseDto(
        id = "fork-test",
        title = "Fork the king and queen",
        fen = fen,
        sideToMove = "WHITE",
        type = type,
        objective = "Find the fork.",
        conceptIds = listOf("fork", "king-safety"),
        difficulty = 1,
        acceptedMoves = listOf(
            AcceptedMoveDto(
                move = "Nf7+",
                continuation = listOf("Kg8", "Nxd8"),
                opponentReplies = listOf("Kg8"),
                note = "The knight attacks h8 and d8."
            )
        ),
        rejectedMoves = listOf(RejectedMoveDto("Nf3", reason = "No forcing threat.")),
        hints = listOf("Look at the knight.", "Which two pieces can it attack?", "Try Nf7+."),
        explanation = ExplanationDto(
            summary = "A royal fork wins the queen.",
            points = listOf(ExplanationPointDto("The knight attacks h8 and d8.", "The king must move.")),
            lesson = "A fork is strongest when one target is the king."
        ),
        transferIds = emptyList(),
        provenance = "test",
        reviewStatus = "REVIEWED"
    )

    @Test
    fun `correct tactical move reaches review and full score`() {
        val runner = ExerciseRunner(rules, exercise())
        assertTrue(runner.playMove("e5", "f7"))
        val state = runner.state.value
        assertEquals(TrainingPhase.REVIEW, state.phase)
        assertNotNull(state.feedback)
        assertTrue(state.feedback!!.correct)
        assertEquals(1.0, state.feedback!!.score, 0.0001)
        assertEquals("CORRECT", runner.outcome().outcome)
    }

    @Test
    fun `rejected move gets partial credit and feedback`() {
        val runner = ExerciseRunner(rules, exercise())
        assertTrue(runner.playMove("e5", "f3"))
        val feedback = runner.state.value.feedback
        assertNotNull(feedback)
        assertFalse(feedback!!.correct)
        assertTrue(feedback.score < 0.5)
        assertTrue(feedback.overlooked.contains("No forcing threat"))
    }

    @Test
    fun `hints are progressive and counted`() {
        val runner = ExerciseRunner(rules, exercise())
        runner.requestHint()
        assertEquals(1, runner.state.value.hintsUsed)
        assertEquals("Look at the knight.", runner.state.value.hintText)
        runner.requestHint()
        assertEquals(2, runner.state.value.hintsUsed)
        assertEquals("Which two pieces can it attack?", runner.state.value.hintText)
    }

    @Test
    fun `candidate mode records candidates before committing`() {
        val runner = ExerciseRunner(rules, exercise("CANDIDATE_MOVES"))
        assertEquals(TrainingPhase.CANDIDATES, runner.state.value.phase)
        runner.toggleCandidate("e5f7")
        assertEquals(1, runner.state.value.candidates.size)
        runner.commitCandidate("e5f7")
        assertEquals(TrainingPhase.REVIEW, runner.state.value.phase)
        assertTrue(runner.state.value.feedback?.correct == true)
        assertEquals(listOf("e5f7"), runner.outcome().candidates)
    }

    @Test
    fun `calculation mode requires a verified continuation`() {
        val runner = ExerciseRunner(rules, exercise("CALCULATION"))
        runner.playMove("e5", "f7")
        assertEquals(TrainingPhase.CALCULATE, runner.state.value.phase)
        runner.extendLine("h8", "g8")
        runner.extendLine("f7", "d8")
        val feedback = runner.checkCalculation()
        assertEquals(TrainingPhase.REVIEW, runner.state.value.phase)
        assertTrue(feedback.correct)
        assertEquals(1.0, feedback.score, 0.0001)
    }

    @Test
    fun `showing the solution records a review with reduced credit`() {
        val runner = ExerciseRunner(rules, exercise())
        runner.revealSolution()
        assertEquals(TrainingPhase.REVIEW, runner.state.value.phase)
        assertTrue(runner.state.value.solutionRevealed)
        assertEquals(0.2, runner.state.value.feedback!!.score, 0.0001)
    }

    @Test
    fun `skipping still produces a review`() {
        val runner = ExerciseRunner(rules, exercise())
        runner.skip()
        assertEquals(TrainingPhase.REVIEW, runner.state.value.phase)
        assertEquals(0.0, runner.state.value.feedback!!.score, 0.0001)
        assertEquals("INCORRECT", runner.outcome().outcome)
    }
}
