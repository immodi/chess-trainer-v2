package com.immodi.chesstrainer.core.analysis

import com.immodi.chesstrainer.core.chess.ParsedPgnGame
import com.immodi.chesstrainer.core.coaching.CoachKnowledge
import com.immodi.chesstrainer.core.engine.EngineState
import kotlinx.coroutines.yield

class GameAnalyzer(
    private val analysisService: AnalysisService,
    private val engineStateProvider: () -> EngineState = { EngineState.Idle }
) {

    suspend fun analyze(
        gameId: String,
        game: ParsedPgnGame,
        config: GameAnalysisConfig = GameAnalysisConfig(),
        onProgress: (GameAnalysisProgress) -> Unit = {}
    ): GameAnalysisReport {
        val mainline = game.tree.mainline().filter { it.move != null }
        val total = mainline.size + config.reanalyzeTop.coerceAtMost(mainline.size)
        var completed = 0
        var lastFen = game.startFen
        val analyses = mutableListOf<MoveAnalysis>()

        for ((index, node) in mainline.withIndex()) {
            val move = node.move ?: continue
            onProgress(GameAnalysisProgress(completed, total, "Screening move ${index + 1} of ${mainline.size}"))
            val analysis = analysisService.analyzeMove(
                ply = index + 1,
                fenBefore = lastFen,
                playedUci = move.uci,
                config = config.screeningConfig()
            )
            if (analysis != null) analyses += analysis
            completed++
            lastFen = analysis?.fenAfter ?: node.fen
            yield()
        }

        // Re-check the most instructive positions with a deeper, narrower search.
        val candidates = analyses
            .filter { it.instructionalPriority >= 25 }
            .sortedByDescending { it.instructionalPriority }
            .take(config.reanalyzeTop)
        val byPly = analyses.associateBy { it.ply }.toMutableMap()
        for ((index, candidate) in candidates.withIndex()) {
            onProgress(
                GameAnalysisProgress(
                    completed,
                    total,
                    "Re-checking critical position ${index + 1} of ${candidates.size}"
                )
            )
            val deeper = analysisService.analyzeMove(
                ply = candidate.ply,
                fenBefore = candidate.fenBefore,
                playedUci = candidate.playedMove.uci,
                config = config.deepConfig()
            )
            if (deeper != null) byPly[candidate.ply] = deeper
            completed++
            yield()
        }

        val finalAnalyses = byPly.values.sortedBy { it.ply }
        val keyMoments = selectKeyMoments(finalAnalyses, config.maxKeyMoments)
        val engineName = (engineStateProvider() as? EngineState.Ready)?.name ?: "Stockfish"
        val depth = finalAnalyses.map { it.searchDepth }.filter { it in 1..40 }.maxOrNull() ?: 0
        return GameAnalysisReport(
            gameId = gameId,
            engineName = engineName,
            depth = depth,
            analyzedAt = System.currentTimeMillis(),
            summary = buildSummary(finalAnalyses, keyMoments),
            analyses = finalAnalyses,
            keyMoments = keyMoments
        )
    }

    private fun selectKeyMoments(
        analyses: List<MoveAnalysis>,
        max: Int
    ): List<MoveAnalysis> {
        val instructive = analyses.filter {
            it.classification == MoveClassification.BLUNDER ||
                it.classification == MoveClassification.MISTAKE ||
                it.classification == MoveClassification.INACCURACY ||
                it.classification == MoveClassification.MISSED_OPPORTUNITY ||
                (it.classification == MoveClassification.WORTH_REVIEW && it.instructionalPriority >= 35)
        }.sortedByDescending { it.instructionalPriority }

        val selected = mutableListOf<MoveAnalysis>()
        val perConcept = mutableMapOf<String, Int>()
        for (analysis in instructive) {
            val concept = analysis.explanation?.conceptIds?.firstOrNull() ?: "candidate-moves"
            if ((perConcept[concept] ?: 0) >= 2) continue
            selected += analysis
            perConcept[concept] = (perConcept[concept] ?: 0) + 1
            if (selected.size >= max) break
        }
        return selected
    }

    private fun buildSummary(
        analyses: List<MoveAnalysis>,
        keyMoments: List<MoveAnalysis>
    ): String {
        if (keyMoments.isEmpty()) {
            return if (analyses.isEmpty()) {
                "The game could not be analyzed. Try again with a legal PGN and the engine running."
            } else {
                "The engine did not find a clear, explainable mistake at this search depth. " +
                    "A deeper review may reveal smaller improvements, but there is no reason to invent a critical moment."
            }
        }
        val themes = keyMoments
            .flatMap { it.explanation?.conceptIds ?: emptyList() }
            .distinct()
            .mapNotNull { CoachKnowledge.concept(it)?.name }
            .distinct()
            .take(3)
        val first = keyMoments.first()
        val firstDescription = buildString {
            append("Move ${first.ply} (${first.playedSan})")
            first.explanation?.headline?.takeIf { it.isNotBlank() }?.let { append(": ").append(it) }
        }
        return buildString {
            append("Found ${keyMoments.size} instructional moment")
            if (keyMoments.size != 1) append('s')
            append(". Start with $firstDescription.")
            if (themes.isNotEmpty()) {
                append(" The main themes were ")
                append(themes.joinToString(", "))
                append('.')
            }
            append(" These are the positions where a concrete improvement can be shown, not every small engine preference.")
        }
    }
}
