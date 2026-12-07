package com.immodi.chesstrainer.core.training

import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.coaching.CoachKnowledge
import com.immodi.chesstrainer.core.content.AcceptedMoveDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.ExplanationDto
import com.immodi.chesstrainer.core.content.RejectedMoveDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

class ExerciseRunner(
    private val rules: ChessRules,
    private val exercise: ExerciseDto,
    val attemptId: String = java.util.UUID.randomUUID().toString()
) {
    private val acceptedByUci: Map<String, AcceptedMoveDto> = exercise.acceptedMoves.mapNotNull { accepted ->
        rules.applySan(exercise.fen, accepted.move)?.let { it.uci to accepted }
    }.toMap()

    private val rejectedByUci: Map<String, RejectedMoveDto> = exercise.rejectedMoves.mapNotNull { rejected ->
        rules.applySan(exercise.fen, rejected.move)?.let { it.uci to rejected }
    }.toMap()

    private val _state = MutableStateFlow(
        TrainingState(
            exercise = exercise,
            phase = if (exercise.type.uppercase() == "CANDIDATE_MOVES") TrainingPhase.CANDIDATES else TrainingPhase.OBSERVE,
            fen = exercise.fen
        )
    )
    val state: StateFlow<TrainingState> = _state.asStateFlow()

    fun position(): com.immodi.chesstrainer.core.chess.Position = rules.position(_state.value.fen)

    fun chooseSquare(square: String) {
        val state = _state.value
        if (state.isReview) return
        val piece = position().pieceAt(square)
        val side = position().sideToMove
        when {
            state.selectedSquare == null && piece?.side == side -> {
                _state.value = state.copy(selectedSquare = square)
            }
            state.selectedSquare != null && state.selectedSquare == square -> {
                _state.value = state.copy(selectedSquare = null)
            }
            piece?.side == side -> {
                _state.value = state.copy(selectedSquare = square)
            }
            else -> {
                val move = state.selectedSquare?.let { from ->
                    position().findMove(from, square)
                }
                if (move != null) {
                    playMove(move.from, move.to, move.promotion)
                } else {
                    _state.value = state.copy(selectedSquare = null)
                }
            }
        }
    }

    /**
     * Plays a move on the training board. In candidate mode the move is added
     * to the candidate list instead of being committed.
     */
    fun playMove(from: String, to: String, promotion: Char? = null): Boolean {
        val state = _state.value
        if (state.isReview) return false
        val move = position().findMove(from, to, promotion) ?: return false
        return if (state.phase == TrainingPhase.CANDIDATES) {
            toggleCandidate(move.uci)
            true
        } else {
            commitFirstMove(move)
            true
        }
    }

    fun toggleCandidate(uci: String) {
        val state = _state.value
        if (state.phase != TrainingPhase.CANDIDATES) return
        val existing = state.candidates.firstOrNull { it.move.uci == uci }
        if (existing != null) {
            _state.value = state.copy(candidates = state.candidates.filter { it.move.uci != uci })
            return
        }
        if (state.candidates.size >= 3) return
        val legal = position().legalMoves.firstOrNull { it.uci == uci } ?: return
        val accepted = acceptedByUci[uci]
        val san = rules.toSan(exercise.fen, uci)
        _state.value = state.copy(
            candidates = state.candidates + CandidateChoice(
                move = legal.copy(san = san),
                accepted = accepted != null,
                note = accepted?.note
            )
        )
    }

    fun commitCandidate(uci: String) {
        val state = _state.value
        if (state.phase != TrainingPhase.CANDIDATES) return
        val move = position().legalMoves.firstOrNull { it.uci == uci } ?: return
        commitFirstMove(move)
    }

    fun commitPending() {
        val state = _state.value
        state.pendingMove?.let { commitFirstMove(it) }
    }

    private fun commitFirstMove(move: ChessMove) {
        val state = _state.value
        val san = rules.toSan(exercise.fen, move.uci) ?: move.uci
        val moveWithSan = move.copy(san = san)
        val fenAfter = rules.applyUci(exercise.fen, move.uci)?.fen ?: return
        val accepted = acceptedByUci[move.uci]
        val rejected = rejectedByUci[move.uci]

        if (accepted != null) {
            val phase = if (exercise.type.uppercase() == "CALCULATION") {
                TrainingPhase.CALCULATE
            } else {
                TrainingPhase.REVIEW
            }
            val feedback = if (phase == TrainingPhase.REVIEW) {
                buildFeedback(
                    correct = true,
                    score = if (state.hintsUsed == 0) 1.0 else (1.0 - state.hintsUsed * 0.05).coerceAtLeast(0.4),
                    playedSan = san,
                    accepted = accepted,
                    rejected = null,
                    calculationMatched = null
                )
            } else null
            _state.value = state.copy(
                phase = phase,
                fen = fenAfter,
                selectedSquare = null,
                lastMove = moveWithSan,
                line = listOf(moveWithSan),
                lineSan = listOf(san),
                pendingMove = null,
                feedback = feedback
            )
            return
        }

        val score = if (rejected != null) 0.15 else 0.0
        val feedback = buildFeedback(
            correct = false,
            score = score,
            playedSan = san,
            accepted = null,
            rejected = rejected,
            calculationMatched = null
        )
        _state.value = state.copy(
            phase = TrainingPhase.REVIEW,
            fen = fenAfter,
            selectedSquare = null,
            lastMove = moveWithSan,
            line = listOf(moveWithSan),
            lineSan = listOf(san),
            pendingMove = null,
            feedback = feedback
        )
    }

    /**
     * Adds a move to the current calculation line (both sides are entered on
     * the same board). The line can be checked with [checkCalculation].
     */
    fun extendLine(from: String, to: String, promotion: Char? = null): Boolean {
        val state = _state.value
        if (state.phase != TrainingPhase.CALCULATE) return false
        val move = position().findMove(from, to, promotion) ?: return false
        val san = rules.toSan(state.fen, move.uci) ?: move.uci
        val fenAfter = rules.applyUci(state.fen, move.uci)?.fen ?: return false
        _state.value = state.copy(
            fen = fenAfter,
            lastMove = move.copy(san = san),
            selectedSquare = null,
            line = state.line + move.copy(san = san),
            lineSan = state.lineSan + san
        )
        return true
    }

    fun undoLineMove(): Boolean {
        val state = _state.value
        if (state.phase != TrainingPhase.CALCULATE || state.line.size <= 1) return false
        val remaining = state.line.dropLast(1)
        var fen = exercise.fen
        for (move in remaining) {
            fen = rules.applyUci(fen, move.uci)?.fen ?: return false
        }
        _state.value = state.copy(
            fen = fen,
            lastMove = remaining.lastOrNull(),
            line = remaining,
            lineSan = remaining.mapNotNull { it.san }
        )
        return true
    }

    fun checkCalculation(): TrainingFeedback {
        val state = _state.value
        val accepted = acceptedByUci[state.line.firstOrNull()?.uci] ?: acceptedByUci.values.firstOrNull()
        val playedAfterFirst = state.lineSan.drop(1)
        val expected = accepted?.continuation ?: emptyList()
        val expectedNormalized = expected.map(::normalizeSan)
        val playedNormalized = playedAfterFirst.map(::normalizeSan)
        val matched = when {
            playedNormalized.isEmpty() -> false
            expectedNormalized.isEmpty() -> true
            else -> playedNormalized.size <= expectedNormalized.size &&
                playedNormalized.indices.all { playedNormalized[it] == expectedNormalized[it] }
        }
        val full = matched && expectedNormalized.isNotEmpty() &&
            playedNormalized.size >= expectedNormalized.size
        val prefix = matched && playedNormalized.isNotEmpty()
        val baseScore = when {
            full -> 1.0
            prefix -> 0.8
            state.line.size == 1 -> 0.55 // first move correct, no calculation shown
            else -> 0.4
        }
        val score = (baseScore - state.hintsUsed * 0.05).coerceIn(0.0, 1.0)
        val feedback = buildFeedback(
            correct = prefix || full,
            score = score,
            playedSan = state.lineSan.firstOrNull() ?: "",
            accepted = accepted,
            rejected = rejectedByUci[state.line.firstOrNull()?.uci],
            calculationMatched = full
        )
        _state.value = state.copy(phase = TrainingPhase.REVIEW, feedback = feedback)
        return feedback
    }

    fun requestHint() {
        val state = _state.value
        if (state.isReview) return
        val index = state.hintIndex.coerceAtMost((exercise.hints.size - 1).coerceAtLeast(0))
        val text = when {
            exercise.hints.isEmpty() -> solutionHint()
            state.hintsUsed < exercise.hints.size -> exercise.hints[state.hintsUsed]
            else -> solutionHint()
        }
        _state.value = state.copy(
            hintsUsed = state.hintsUsed + 1,
            hintIndex = (state.hintsUsed + 1).coerceAtMost(exercise.hints.size),
            hintText = text
        )
    }

    fun revealSolution() {
        val state = _state.value
        val accepted = exercise.acceptedMoves.firstOrNull()
        val solutionSan = buildList {
            accepted?.move?.let { add(it) }
            accepted?.continuation?.let { addAll(it) }
        }
        var fen = exercise.fen
        val moves = mutableListOf<ChessMove>()
        for (san in solutionSan) {
            val move = rules.applySan(fen, san) ?: break
            moves += move
            fen = rules.applyUci(fen, move.uci)?.fen ?: break
        }
        val feedback = TrainingFeedback(
            correct = false,
            score = 0.2,
            headline = "Solution",
            whatChanged = exercise.explanation.summary,
            overlooked = exercise.explanation.points.joinToString(" ") { it.detail },
            explanation = exercise.explanation,
            acceptedMoves = exercise.acceptedMoves.map { it.move },
            playedSan = state.lineSan.firstOrNull() ?: "—",
            opponentReply = accepted?.opponentReplies?.firstOrNull()
                ?: accepted?.continuation?.firstOrNull(),
            conceptNames = CoachKnowledge.forIds(exercise.conceptIds).map { it.name }
        )
        _state.value = state.copy(
            phase = TrainingPhase.REVIEW,
            fen = fen,
            lastMove = moves.lastOrNull(),
            line = moves,
            lineSan = moves.mapNotNull { it.san },
            solutionRevealed = true,
            feedback = feedback
        )
    }

    fun skip() {
        val state = _state.value
        if (state.isReview) return
        _state.value = state.copy(
            phase = TrainingPhase.REVIEW,
            feedback = TrainingFeedback(
                correct = false,
                score = 0.0,
                headline = "Skipped",
                whatChanged = exercise.explanation.summary,
                overlooked = exercise.explanation.points.joinToString(" ") { it.detail },
                explanation = exercise.explanation,
                acceptedMoves = exercise.acceptedMoves.map { it.move },
                playedSan = "—",
                opponentReply = exercise.acceptedMoves.firstOrNull()?.opponentReplies?.firstOrNull(),
                conceptNames = CoachKnowledge.forIds(exercise.conceptIds).map { it.name }
            )
        )
    }

    fun reset() {
        _state.value = TrainingState(
            exercise = exercise,
            phase = if (exercise.type.uppercase() == "CANDIDATE_MOVES") TrainingPhase.CANDIDATES else TrainingPhase.OBSERVE,
            fen = exercise.fen
        )
    }

    fun outcome(): TrainingOutcome {
        val state = _state.value
        val score = state.feedback?.score ?: 0.0
        return TrainingOutcome(
            outcome = when {
                score >= 0.8 -> "CORRECT"
                score >= 0.4 -> "PARTIAL"
                else -> "INCORRECT"
            },
            score = score,
            hintsUsed = state.hintsUsed,
            playedMoves = state.lineSan,
            candidates = state.candidates.map { it.move.uci }
        )
    }

    private fun buildFeedback(
        correct: Boolean,
        score: Double,
        playedSan: String,
        accepted: AcceptedMoveDto?,
        rejected: RejectedMoveDto?,
        calculationMatched: Boolean?
    ): TrainingFeedback {
        val explanation = exercise.explanation
        val points = explanation.points
        val headline = when {
            rejected != null -> "That move allows a concrete refutation"
            accepted != null && calculationMatched == true -> "Correct — the full line holds up"
            accepted != null && !correct -> "The first move is right, but the calculation needs work"
            accepted != null -> "Correct — you found the authored idea"
            else -> "This move is not one of the accepted plans"
        }
        val overlooked = buildString {
            if (rejected != null) {
                if (rejected.reason.isNotBlank()) append(rejected.reason).append(' ')
                if (rejected.refutation.isNotEmpty()) {
                    append("The concrete continuation is: ")
                    append(rejected.refutation.joinToString(" "))
                    append('.')
                }
            } else if (accepted != null) {
                if (accepted.note.isNotBlank()) append(accepted.note).append(' ')
                if (accepted.opponentReplies.isNotEmpty()) {
                    append("Check the opponent's strongest reply: ")
                    append(accepted.opponentReplies.joinToString(", "))
                    append('.')
                } else if (accepted.continuation.isNotEmpty()) {
                    append("The main continuation is: ")
                    append(accepted.continuation.joinToString(" "))
                    append('.')
                }
            } else {
                append("Compare the candidate with the accepted plans before committing.")
            }
        }.trim()
        val whatChanged = points.joinToString(" ") { it.detail }.ifBlank { explanation.summary }
        return TrainingFeedback(
            correct = correct,
            score = score,
            headline = headline,
            whatChanged = whatChanged,
            overlooked = overlooked,
            explanation = explanation,
            acceptedMoves = exercise.acceptedMoves.map { it.move },
            playedSan = playedSan,
            opponentReply = accepted?.opponentReplies?.firstOrNull()
                ?: accepted?.continuation?.firstOrNull(),
            conceptNames = CoachKnowledge.forIds(exercise.conceptIds).map { it.name }
        )
    }

    private fun solutionHint(): String {
        val first = exercise.acceptedMoves.firstOrNull()?.move
        val concept = CoachKnowledge.primaryConcept(exercise.conceptIds)?.name
        return when {
            first != null -> "Look at the idea behind $first. What condition makes it work?"
            concept != null -> "Focus on $concept. Which piece or square matters most?"
            else -> "Look for the opponent's most forcing reply before choosing."
        }
    }

    private fun normalizeSan(san: String): String =
        san.trim()
            .replace('0', 'O')
            .replace(Regex("[+#!?]+$"), "")
            .lowercase()
}
