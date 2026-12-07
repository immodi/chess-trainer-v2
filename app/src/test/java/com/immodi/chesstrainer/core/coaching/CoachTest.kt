package com.immodi.chesstrainer.core.coaching

import com.immodi.chesstrainer.core.analysis.ExplanationConfidence
import com.immodi.chesstrainer.core.analysis.MoveClassification
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChesslibRules
import com.immodi.chesstrainer.core.chess.PositionFactExtractor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachTest {
    private val rules = ChesslibRules()
    private val facts = PositionFactExtractor(rules)
    private val coach = Coach(rules)
    private val fen = "4k3/8/8/3q4/8/8/8/3QK3 w - - 0 1"

    @Test
    fun `facts find the loose queen`() {
        val extracted = facts.extract(fen)
        assertTrue(extracted.hanging.any { it.square == "d5" && it.piece.side == com.immodi.chesstrainer.core.chess.ChessSide.BLACK })
    }

    @Test
    fun `legal line validation`() {
        assertTrue(coach.lineIsLegal(fen, listOf("Qxd5")))
        assertFalse(coach.lineIsLegal(fen, listOf("Ke3")))
    }

    @Test
    fun `explanation cites only legal lines`() {
        val played = ChessMove("d1d2", "Qd2")
        val after = rules.applyUci(fen, played.uci)!!
        val explanation = coach.explain(
            ExplanationInput(
                fenBefore = fen,
                fenAfter = after.fen,
                playedMove = played,
                playedSan = "Qd2",
                bestMove = ChessMove("d1d5", "Qxd5"),
                bestSan = "Qxd5",
                bestLineSan = listOf("Qxd5"),
                playedContinuationSan = emptyList(),
                factsBefore = facts.extract(fen),
                factsAfter = facts.extract(after.fen),
                lossCp = 900,
                classification = MoveClassification.MISSED_OPPORTUNITY,
                confidence = ExplanationConfidence.VERIFIED_TACTICAL
            )
        )
        assertTrue(explanation.validated)
        assertTrue(explanation.citedLineSan.isNotEmpty())
        assertTrue(coach.lineIsLegal(fen, explanation.citedLineSan))
        assertTrue(explanation.alternative.contains("Qxd5"))
        assertTrue(explanation.remember.isNotBlank())
    }

    @Test
    fun `an illegal cited line is downgraded and removed`() {
        val played = ChessMove("d1d2", "Qd2")
        val after = rules.applyUci(fen, played.uci)!!
        val explanation = coach.explain(
            ExplanationInput(
                fenBefore = fen,
                fenAfter = after.fen,
                playedMove = played,
                playedSan = "Qd2",
                bestMove = ChessMove("d1d5", "Qxd5"),
                bestSan = "Qxd5",
                bestLineSan = listOf("Ke3"),
                playedContinuationSan = emptyList(),
                factsBefore = facts.extract(fen),
                factsAfter = facts.extract(after.fen),
                lossCp = 900,
                classification = MoveClassification.BLUNDER,
                confidence = ExplanationConfidence.VERIFIED_TACTICAL
            )
        )
        assertFalse(explanation.validated)
        assertFalse(explanation.citedLineSan.contains("Ke3"))
        assertTrue(explanation.confidence == ExplanationConfidence.TENTATIVE_INTERPRETATION)
    }
}
