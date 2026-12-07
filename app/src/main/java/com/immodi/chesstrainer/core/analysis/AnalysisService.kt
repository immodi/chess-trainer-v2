package com.immodi.chesstrainer.core.analysis

import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.PositionFactExtractor
import com.immodi.chesstrainer.core.chess.PositionFacts
import com.immodi.chesstrainer.core.coaching.Coach
import com.immodi.chesstrainer.core.coaching.ExplanationInput
import com.immodi.chesstrainer.core.engine.EngineClient
import com.immodi.chesstrainer.core.engine.EngineScore
import com.immodi.chesstrainer.core.engine.PvLine
import com.immodi.chesstrainer.core.engine.SearchConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.math.abs

class AnalysisService(
    private val engine: EngineClient,
    private val rules: ChessRules,
    private val factExtractor: PositionFactExtractor,
    private val coach: Coach
) {

    fun analyzePosition(
        fen: String,
        config: SearchConfig
    ): Flow<PositionAnalysis> {
        val facts = factExtractor.extract(fen)
        return engine.analyze(fen, emptyList(), config).map { snapshot ->
            val lines = snapshot.lines
                .sortedBy { it.rank }
                .map { line ->
                    line.copy(
                        pvSan = rules.uciLineToSan(fen, line.pvUci) ?: emptyList()
                    )
                }
            PositionAnalysis(
                fen = fen,
                facts = facts,
                snapshot = snapshot,
                lines = lines,
                bestMoveSan = lines.firstOrNull()?.pvSan?.firstOrNull()
                    ?: snapshot.bestMoveUci?.let { rules.toSan(fen, it) },
                complete = snapshot.complete
            )
        }.flowOn(Dispatchers.Default)
    }

    /**
     * Compares the played move with the engine's best continuation and, where
     * the evidence supports it, attaches a validated coaching explanation.
     */
    suspend fun analyzeMove(
        ply: Int,
        fenBefore: String,
        playedUci: String,
        config: SearchConfig
    ): MoveAnalysis? = withContext(Dispatchers.Default) {
        val beforePosition = rules.position(fenBefore)
        val playedMove = beforePosition.legalMoves.firstOrNull {
            it.uci.equals(playedUci, ignoreCase = true)
        } ?: return@withContext null
        val playedSan = rules.toSan(fenBefore, playedMove.uci) ?: playedMove.uci
        val afterFen = rules.applyUci(fenBefore, playedMove.uci)?.fen ?: return@withContext null
        val factsBefore = factExtractor.extract(fenBefore)
        val factsAfter = factExtractor.extract(afterFen)

        val beforeAnalysis = runCatching {
            analyzePosition(fenBefore, config).last()
        }.getOrNull() ?: return@withContext null
        val afterAnalysis = runCatching {
            analyzePosition(afterFen, config.copy(multiPv = 1)).last()
        }.getOrNull() ?: return@withContext null

        val bestLine = beforeAnalysis.lines.minByOrNull { it.rank }
        val afterLine = afterAnalysis.lines.minByOrNull { it.rank }
        val bestScore = bestLine?.score
        val playedScore = afterLine?.score
        val mover = beforePosition.sideToMove
        val opponent = mover.opposite()

        val bestWhite = bestScore?.let { whiteComparable(it, mover) }
        val playedWhite = playedScore?.let { whiteComparable(it, opponent) }
        val rawLoss = if (bestWhite != null && playedWhite != null) {
            if (mover == ChessSide.WHITE) bestWhite - playedWhite else playedWhite - bestWhite
        } else null
        val lossCp = rawLoss?.coerceAtLeast(0)

        val bestUci = bestLine?.pvUci?.firstOrNull()
        val bestMove = bestUci?.let { uci ->
            beforePosition.legalMoves.firstOrNull { it.uci == uci }
                ?.let { ChessMove(it.uci, bestLine.pvSan.firstOrNull()) }
        }
        // Scores are from the side-to-move's point of view. Convert carefully:
        // before the move, mover == side to move; after the move, side to move
        // is the opponent. A positive White-perspective mate is good for White,
        // not automatically good for the mover.
        val beforeWhiteMate = bestScore?.forWhite(mover)?.mateIn
        val bestMateForMover = when {
            beforeWhiteMate == null -> null
            mover == ChessSide.WHITE -> beforeWhiteMate.takeIf { it > 0 }
            else -> (-beforeWhiteMate).takeIf { it > 0 }
        }
        val afterWhiteMate = playedScore?.forWhite(opponent)?.mateIn
        val moverMateAfter = when {
            afterWhiteMate == null -> null
            mover == ChessSide.WHITE -> afterWhiteMate
            else -> -afterWhiteMate
        }
        val opponentMate = moverMateAfter?.takeIf { it < 0 }?.let { -it }

        val createdHanging = factsAfter.hanging.filter { h ->
            h.piece.side == mover && factsBefore.hanging.none { it.square == h.square }
        }
        val materialLoss = materialFor(factsBefore, mover) - materialFor(factsAfter, mover)
        val concrete = createdHanging.isNotEmpty() ||
            opponentMate != null ||
            (moverMateAfter ?: 0) > 0 ||
            factsAfter.checks.isNotEmpty() ||
            materialLoss > 0
        val classification = MoveClassifier.classify(
            playedUci = playedMove.uci,
            bestUci = bestUci,
            lossCp = lossCp,
            bestMateForMover = bestMateForMover,
            opponentMate = opponentMate,
            concrete = concrete,
            depth = minOf(beforeAnalysis.snapshot.depth, afterAnalysis.snapshot.depth)
        )

        val confidence = when {
            opponentMate != null || bestMateForMover != null || (moverMateAfter ?: 0) > 0 ->
                ExplanationConfidence.VERIFIED_TACTICAL
            (lossCp ?: 0) >= 100 && minOf(beforeAnalysis.snapshot.depth, afterAnalysis.snapshot.depth) >= 10 ->
                ExplanationConfidence.STRONG_ENGINE_SUPPORTED
            classification == MoveClassification.EXCELLENT || classification == MoveClassification.GOOD ->
                ExplanationConfidence.CURATED_INSTRUCTIONAL
            else -> ExplanationConfidence.TENTATIVE_INTERPRETATION
        }

        val bestLineSan = bestLine?.pvSan ?: emptyList()
        val playedContinuationSan = afterLine?.pvSan ?: emptyList()
        val explanation = coach.explain(
            ExplanationInput(
                fenBefore = fenBefore,
                fenAfter = afterFen,
                playedMove = playedMove,
                playedSan = playedSan,
                bestMove = bestMove,
                bestSan = bestLineSan.firstOrNull(),
                bestLineSan = bestLineSan,
                playedContinuationSan = playedContinuationSan,
                factsBefore = factsBefore,
                factsAfter = factsAfter,
                lossCp = lossCp,
                classification = classification,
                confidence = confidence
            )
        )

        val priority = buildPriority(
            classification = classification,
            lossCp = lossCp,
            explainsConcrete = concrete,
            mate = bestMateForMover != null || opponentMate != null,
            createdHanging = createdHanging.size,
            conceptCount = explanation.conceptIds.size
        )

        MoveAnalysis(
            ply = ply,
            fenBefore = fenBefore,
            fenAfter = afterFen,
            playedMove = playedMove,
            playedSan = playedSan,
            bestMove = bestMove,
            bestSan = bestLineSan.firstOrNull(),
            bestLineSan = bestLineSan,
            playedContinuationSan = playedContinuationSan,
            bestScore = bestScore,
            playedScore = playedScore,
            searchDepth = minOf(beforeAnalysis.snapshot.depth, afterAnalysis.snapshot.depth).coerceAtMost(60),
            lossCp = lossCp,
            classification = classification,
            confidence = confidence,
            factsBefore = factsBefore,
            factsAfter = factsAfter,
            explanation = explanation,
            instructionalPriority = priority
        )
    }

    fun whiteScore(score: EngineScore, sideToMove: ChessSide): Int =
        score.comparableCp(sideToMove)

    private fun whiteComparable(score: EngineScore, sideToMove: ChessSide): Int =
        // EngineScore.comparableCp already normalizes to White's perspective.
        score.comparableCp(sideToMove)

    private fun materialFor(facts: PositionFacts, side: ChessSide): Int =
        facts.material[side] ?: 0

    private fun buildPriority(
        classification: MoveClassification?,
        lossCp: Int?,
        explainsConcrete: Boolean,
        mate: Boolean,
        createdHanging: Int,
        conceptCount: Int
    ): Int {
        val classWeight = when (classification) {
            MoveClassification.BLUNDER -> 60
            MoveClassification.MISSED_OPPORTUNITY -> 55
            MoveClassification.MISTAKE -> 45
            MoveClassification.INACCURACY -> 25
            MoveClassification.WORTH_REVIEW -> 15
            MoveClassification.EXCELLENT -> 20
            MoveClassification.GOOD -> 5
            null -> 0
        }
        val lossWeight = ((lossCp ?: 0).coerceAtMost(800) / 20)
        return classWeight + lossWeight +
            (if (explainsConcrete) 20 else 0) +
            (if (mate) 25 else 0) +
            (createdHanging * 8) +
            conceptCount.coerceAtMost(5) * 2
    }
}
