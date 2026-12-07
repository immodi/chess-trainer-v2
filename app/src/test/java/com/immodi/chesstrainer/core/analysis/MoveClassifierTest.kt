package com.immodi.chesstrainer.core.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveClassifierTest {

    @Test
    fun `engine's own forced move is not labelled a blunder in a lost position`() {
        val result = MoveClassifier.classify(
            playedUci = "d7b8",
            bestUci = "d7b8",
            lossCp = 0,
            bestMateForMover = null,
            opponentMate = 1,
            concrete = true,
            depth = 14
        )
        assertEquals(MoveClassification.GOOD, result)
    }

    @Test
    fun `winning sacrifice that is the engine's choice is excellent`() {
        val result = MoveClassifier.classify(
            playedUci = "b3b8",
            bestUci = "b3b8",
            lossCp = 0,
            bestMateForMover = 2,
            opponentMate = null,
            concrete = true,
            depth = 14
        )
        assertEquals(MoveClassification.EXCELLENT, result)
    }

    @Test
    fun `a different move that allows mate is a blunder`() {
        val result = MoveClassifier.classify(
            playedUci = "f6d7",
            bestUci = "e6d7",
            lossCp = 900,
            bestMateForMover = null,
            opponentMate = 2,
            concrete = true,
            depth = 14
        )
        assertEquals(MoveClassification.BLUNDER, result)
    }

    @Test
    fun `missing a forced mate is a missed opportunity`() {
        val result = MoveClassifier.classify(
            playedUci = "h2h3",
            bestUci = "d1d8",
            lossCp = 0,
            bestMateForMover = 1,
            opponentMate = null,
            concrete = true,
            depth = 14
        )
        assertEquals(MoveClassification.MISSED_OPPORTUNITY, result)
    }

    @Test
    fun `small loss without concrete evidence is not a blunder`() {
        val result = MoveClassifier.classify(
            playedUci = "a2a3",
            bestUci = "e2e4",
            lossCp = 180,
            bestMateForMover = null,
            opponentMate = null,
            concrete = false,
            depth = 14
        )
        assertEquals(MoveClassification.WORTH_REVIEW, result)
    }

    @Test
    fun `no comparison means no label`() {
        assertNull(
            MoveClassifier.classify(
                playedUci = "e2e4",
                bestUci = null,
                lossCp = null,
                bestMateForMover = null,
                opponentMate = null,
                concrete = false,
                depth = 0
            )
        )
    }
}
