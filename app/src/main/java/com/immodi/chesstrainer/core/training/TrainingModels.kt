package com.immodi.chesstrainer.core.training

import com.immodi.chesstrainer.core.analysis.CoachExplanation
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.content.AcceptedMoveDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.ExplanationDto
import com.immodi.chesstrainer.core.content.RejectedMoveDto

enum class TrainingPhase {
    OBSERVE,
    CANDIDATES,
    CALCULATE,
    REVIEW,
    COMPLETE
}

data class CandidateChoice(
    val move: ChessMove,
    val accepted: Boolean,
    val note: String? = null
)

data class TrainingFeedback(
    val correct: Boolean,
    val score: Double,
    val headline: String,
    val whatChanged: String,
    val overlooked: String,
    val explanation: ExplanationDto,
    val acceptedMoves: List<String>,
    val playedSan: String,
    val opponentReply: String?,
    val coachExplanation: CoachExplanation? = null,
    val conceptNames: List<String> = emptyList()
)

data class TrainingState(
    val exercise: ExerciseDto,
    val phase: TrainingPhase,
    val fen: String,
    val selectedSquare: String? = null,
    val lastMove: ChessMove? = null,
    val candidates: List<CandidateChoice> = emptyList(),
    val pendingMove: ChessMove? = null,
    val line: List<ChessMove> = emptyList(),
    val lineSan: List<String> = emptyList(),
    val hintIndex: Int = 0,
    val hintText: String? = null,
    val hintsUsed: Int = 0,
    val feedback: TrainingFeedback? = null,
    val solutionRevealed: Boolean = false,
    val startedAt: Long = System.currentTimeMillis()
) {
    val sideToMove: ChessSide get() = com.immodi.chesstrainer.core.chess.ChessSide.fromFenLetter(
        fen.trim().split(Regex("\\s+")).getOrNull(1) ?: "w"
    )
    val isReview: Boolean get() = phase == TrainingPhase.REVIEW || phase == TrainingPhase.COMPLETE
    val acceptsCalculation: Boolean get() = exercise.type.uppercase() == "CALCULATION"
}

data class TrainingOutcome(
    val outcome: String,
    val score: Double,
    val hintsUsed: Int,
    val playedMoves: List<String>,
    val candidates: List<String>
)
