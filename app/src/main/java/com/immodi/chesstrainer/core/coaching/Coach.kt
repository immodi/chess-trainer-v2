package com.immodi.chesstrainer.core.coaching

import com.immodi.chesstrainer.core.analysis.CoachExplanation
import com.immodi.chesstrainer.core.analysis.ExplanationConfidence
import com.immodi.chesstrainer.core.analysis.MoveClassification
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.PositionFacts

data class ExplanationInput(
    val fenBefore: String,
    val fenAfter: String,
    val playedMove: ChessMove,
    val playedSan: String,
    val bestMove: ChessMove?,
    val bestSan: String?,
    val bestLineSan: List<String>,
    val playedContinuationSan: List<String>,
    val factsBefore: PositionFacts,
    val factsAfter: PositionFacts,
    val lossCp: Int?,
    val classification: MoveClassification?,
    val confidence: ExplanationConfidence
)

/**
 * Builds educational interpretation from structured evidence. It never
 * decides legality itself: every cited line is replayed through [ChessRules],
 * and a claim that cannot be grounded is downgraded to cautious language.
 */
class Coach(private val rules: ChessRules) {

    fun explain(input: ExplanationInput): CoachExplanation {
        val mover = input.factsBefore.sideToMove
        val opponent = mover.opposite()
        val allCreatedHanging = input.factsAfter.hanging.filter { h ->
            h.piece.side == mover && input.factsBefore.hanging.none { it.square == h.square }
        }
        val problemMove = input.classification == null ||
            input.classification == MoveClassification.INACCURACY ||
            input.classification == MoveClassification.MISTAKE ||
            input.classification == MoveClassification.BLUNDER ||
            input.classification == MoveClassification.WORTH_REVIEW ||
            input.classification == MoveClassification.MISSED_OPPORTUNITY
        val createdHanging = if (problemMove) allCreatedHanging else emptyList()
        val soundMove = input.classification == MoveClassification.EXCELLENT ||
            input.classification == MoveClassification.GOOD
        val opponentHangingBefore = input.factsBefore.hanging.filter { it.piece.side == opponent }
        val capturedSquare = input.playedMove.to
        val capturedPiece = input.factsBefore.pieceAt(capturedSquare)?.takeIf { it.side == opponent }

        val bestLineLegal = input.bestLineSan.isNotEmpty() && lineIsLegal(input.fenBefore, input.bestLineSan)
        val consequenceLegal = input.playedContinuationSan.isNotEmpty() &&
            lineIsLegal(input.fenAfter, input.playedContinuationSan)
        val validated = (input.bestLineSan.isEmpty() || bestLineLegal) &&
            (input.playedContinuationSan.isEmpty() || consequenceLegal)

        val conceptIds = buildList {
            createdHanging.forEach { add("hanging-piece"); add("threat-awareness") }
            if (input.factsAfter.checks.isNotEmpty()) { add("king-safety"); add("forcing-moves") }
            if (input.factsBefore.checks.isNotEmpty() || input.factsBefore.captures.isNotEmpty()) {
                add("checks-captures-threats")
            }
            if (input.classification == MoveClassification.MISSED_OPPORTUNITY) add("candidate-moves")
            if (input.classification == MoveClassification.BLUNDER ||
                input.classification == MoveClassification.MISTAKE
            ) add("opponent-reply")
            if (input.bestLineSan.any { it.contains('#') || it.contains('+') }) add("mating-pattern")
            input.factsBefore.facts.sortedByDescending { it.importance }
                .take(3)
                .forEach { addAll(it.conceptIds) }
            if (input.playedMove.isPromotion) add("passed-pawn")
            if (input.classification == MoveClassification.INACCURACY) add("candidate-moves")
            if (!problemMove) {
                input.bestLineSan.takeIf { it.isNotEmpty() }?.let { add("forcing-moves") }
                if (input.factsAfter.checks.isNotEmpty()) add("king-safety")
            }
            if (isEmpty()) add("candidate-moves")
        }.distinct()

        val primary = CoachKnowledge.primaryConcept(conceptIds)
            ?: CoachKnowledge.concept("candidate-moves")
        val confidence = when {
            !validated -> ExplanationConfidence.TENTATIVE_INTERPRETATION
            input.confidence == ExplanationConfidence.VERIFIED_TACTICAL && !bestLineLegal -> {
                if (createdHanging.isNotEmpty() || input.factsAfter.checks.isNotEmpty()) {
                    ExplanationConfidence.STRONG_ENGINE_SUPPORTED
                } else {
                    ExplanationConfidence.TENTATIVE_INTERPRETATION
                }
            }
            else -> input.confidence
        }

        val headline = when {
            input.classification == MoveClassification.EXCELLENT ->
                "A strong move with a concrete point"
            input.classification == MoveClassification.GOOD &&
                !problemMove -> "A sound decision"
            createdHanging.isNotEmpty() -> {
                val h = createdHanging.first()
                "The ${h.piece.name.lowercase()} on ${h.square} is left loose"
            }
            input.classification == MoveClassification.MISSED_OPPORTUNITY ->
                "A concrete opportunity was missed"
            input.classification == MoveClassification.INACCURACY ||
                input.classification == MoveClassification.MISTAKE ||
                input.classification == MoveClassification.BLUNDER ->
                "There was a more effective move"
            input.classification == MoveClassification.EXCELLENT ->
                "A strong move that creates a concrete problem"
            else -> "A decision worth examining"
        }

        val whatChanged = buildString {
            if (soundMove && consequenceLegal) {
                append("The move is sound. The verified continuation begins with ")
                append(input.playedContinuationSan.first()).append(", and the position remains favourable.")
            } else if (createdHanging.isNotEmpty()) {
                val h = createdHanging.first()
                append("After ${input.playedSan}, ${opponent.displayName().lowercase()} can attack the ")
                append(h.piece.name.lowercase()).append(" on ").append(h.square)
                append(if (h.defenders.isEmpty()) ", which has no defender." else ", and the defence is insufficient.")
            } else if (consequenceLegal) {
                val first = input.playedContinuationSan.first()
                append("${opponent.displayName()} now has a concrete reply: $first. ")
                append("The resulting sequence changes the position in the opponent's favour.")
            } else if (capturedPiece != null) {
                append("The move captures the ${capturedPiece.name.lowercase()} on $capturedSquare, ")
                append("but the resulting position still needs to be checked for the opponent's strongest reply.")
            } else {
                val beforeMaterial = materialFor(input.factsBefore, mover)
                val afterMaterial = materialFor(input.factsAfter, opponent)
                if (beforeMaterial != afterMaterial) {
                    val difference = afterMaterial - beforeMaterial
                    append("Material changes by ${if (difference > 0) "+" else ""}$difference from ${mover.displayName()}'s point of view. ")
                }
                append("The move does not address the most urgent feature of the position.")
            }
        }

        val overlooked = buildString {
            if (soundMove) {
                append("There is no concrete refutation. The useful question is whether the follow-up plan is sound.")
            } else if (createdHanging.isNotEmpty()) {
                val h = createdHanging.first()
                append("The loose ${h.piece.name.lowercase()} on ${h.square}. ")
                if (h.attackers.isNotEmpty()) {
                    append("${h.attackers.first().name} can attack it, and ")
                }
                append("there is no reliable way to defend it without making another concession.")
            } else if (input.classification == MoveClassification.MISSED_OPPORTUNITY) {
                append(opponentHangingBefore.firstOrNull()?.let {
                    "There was an undefended ${it.piece.name.lowercase()} on ${it.square}. "
                } ?: "")
                append("The forcing continuation was available but not chosen.")
            } else if (input.factsAfter.checks.isNotEmpty()) {
                append("The opponent's checking resources. A check limits your replies and can win the initiative.")
            } else if (input.bestMove != null && input.bestMove.uci != input.playedMove.uci) {
                append("A more concrete resource in the position. The engine's alternative starts with ")
                append(input.bestSan ?: input.bestMove.uci).append('.')
            } else {
                append("The opponent's most forcing reply. The position was assessed before that reply was checked.")
            }
        }

        val whyItMatters = primary?.principle
            ?: "The move has to be judged by the opponent's best reply, not only by the idea behind it."

        val alternative = when {
            input.bestMove == null || input.bestMove.uci == input.playedMove.uci ->
                "The move matches the engine's first choice. The remaining question is whether the follow-up plan is sound."
            bestLineLegal -> {
                val line = input.bestLineSan.take(6).joinToString(" ")
                "A stronger move was ${input.bestSan ?: input.bestMove.uci}. A legal sample line is: $line."
            }
            else ->
                "A stronger move was ${input.bestSan ?: input.bestMove.uci}, but the continuation is complex enough that it should be checked on the board before drawing a firm conclusion."
        }

        val remember = primary?.remember
            ?: "Before committing, identify the opponent's most forcing reply."

        val cautious = if (confidence == ExplanationConfidence.TENTATIVE_INTERPRETATION) {
            " One interpretation is that this feature matters here; the position is complex enough that the difference should be treated cautiously."
        } else ""

        return CoachExplanation(
            headline = headline,
            whatChanged = whatChanged.trim() + cautious,
            overlooked = overlooked.trim(),
            whyItMatters = whyItMatters,
            alternative = alternative,
            remember = remember,
            confidence = confidence,
            citedLineSan = (if (bestLineLegal) input.bestLineSan.take(6) else emptyList()) +
                (if (consequenceLegal) input.playedContinuationSan.take(6) else emptyList()),
            conceptIds = conceptIds,
            validated = validated
        )
    }

    fun lineIsLegal(fen: String, sanLine: List<String>): Boolean {
        var current = fen
        for (san in sanLine) {
            val move = rules.applySan(current, san) ?: return false
            current = rules.applyUci(current, move.uci)?.fen ?: return false
        }
        return true
    }

    private fun materialFor(facts: PositionFacts, side: ChessSide): Int =
        facts.material[side] ?: 0
}
