package com.immodi.chesstrainer.core.analysis

/**
 * Move classification from staged evidence. It deliberately refuses to label a
 * forced move as a blunder just because the position is already lost.
 */
object MoveClassifier {
    fun classify(
        playedUci: String,
        bestUci: String?,
        lossCp: Int?,
        bestMateForMover: Int?,
        opponentMate: Int?,
        concrete: Boolean,
        depth: Int
    ): MoveClassification? {
        if (bestUci == null || lossCp == null) return null
        // If the move is the engine's own choice, it is not the player's error,
        // even when the resulting position is lost or mated.
        if (playedUci == bestUci) {
            return when {
                bestMateForMover != null -> MoveClassification.EXCELLENT
                concrete && opponentMate == null -> MoveClassification.EXCELLENT
                else -> MoveClassification.GOOD
            }
        }
        if (bestMateForMover != null) {
            return if (opponentMate != null) MoveClassification.BLUNDER
            else MoveClassification.MISSED_OPPORTUNITY
        }
        if (opponentMate != null) return MoveClassification.BLUNDER
        return when {
            lossCp <= 25 -> MoveClassification.GOOD
            lossCp <= 70 -> MoveClassification.INACCURACY
            lossCp <= 150 -> if (concrete) MoveClassification.MISTAKE else MoveClassification.WORTH_REVIEW
            concrete && depth >= 8 -> MoveClassification.BLUNDER
            concrete -> MoveClassification.MISTAKE
            else -> MoveClassification.WORTH_REVIEW
        }
    }
}
