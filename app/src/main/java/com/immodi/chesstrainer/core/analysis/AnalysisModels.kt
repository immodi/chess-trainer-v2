package com.immodi.chesstrainer.core.analysis

import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.PositionFacts
import com.immodi.chesstrainer.core.engine.AnalysisSnapshot
import com.immodi.chesstrainer.core.engine.EngineScore
import com.immodi.chesstrainer.core.engine.PvLine
import kotlinx.serialization.Serializable

enum class MoveClassification {
    EXCELLENT,
    GOOD,
    INACCURACY,
    MISTAKE,
    BLUNDER,
    MISSED_OPPORTUNITY,
    WORTH_REVIEW;

    val label: String
        get() = when (this) {
            EXCELLENT -> "Excellent"
            GOOD -> "Good"
            INACCURACY -> "Inaccuracy"
            MISTAKE -> "Mistake"
            BLUNDER -> "Blunder"
            MISSED_OPPORTUNITY -> "Missed opportunity"
            WORTH_REVIEW -> "Worth reviewing"
        }
}

enum class ExplanationConfidence {
    VERIFIED_TACTICAL,
    STRONG_ENGINE_SUPPORTED,
    CURATED_INSTRUCTIONAL,
    TENTATIVE_INTERPRETATION;

    val label: String
        get() = when (this) {
            VERIFIED_TACTICAL -> "Verified tactical line"
            STRONG_ENGINE_SUPPORTED -> "Strong engine support"
            CURATED_INSTRUCTIONAL -> "Curated instruction"
            TENTATIVE_INTERPRETATION -> "Tentative interpretation"
        }
}

@Serializable
data class CoachExplanation(
    val headline: String,
    val whatChanged: String,
    val overlooked: String,
    val whyItMatters: String,
    val alternative: String,
    val remember: String,
    val confidence: ExplanationConfidence,
    val citedLineSan: List<String> = emptyList(),
    val conceptIds: List<String> = emptyList(),
    val validated: Boolean = true
)

data class PositionAnalysis(
    val fen: String,
    val facts: PositionFacts,
    val snapshot: AnalysisSnapshot,
    val lines: List<PvLine>,
    val bestMoveSan: String?,
    val complete: Boolean
)

data class MoveAnalysis(
    val ply: Int,
    val fenBefore: String,
    val fenAfter: String,
    val playedMove: ChessMove,
    val playedSan: String,
    val bestMove: ChessMove?,
    val bestSan: String?,
    val bestLineSan: List<String>,
    val playedContinuationSan: List<String>,
    val bestScore: EngineScore?,
    val playedScore: EngineScore?,
    val searchDepth: Int,
    val lossCp: Int?,
    val classification: MoveClassification?,
    val confidence: ExplanationConfidence,
    val factsBefore: PositionFacts,
    val factsAfter: PositionFacts,
    val explanation: CoachExplanation?,
    val instructionalPriority: Int
)

@Serializable
data class StoredMoment(
    val ply: Int,
    val fenBefore: String,
    val fenAfter: String,
    val playedSan: String,
    val playedUci: String,
    val bestSan: String? = null,
    val bestUci: String? = null,
    val bestLineSan: List<String> = emptyList(),
    val playedContinuationSan: List<String> = emptyList(),
    val lossCp: Int? = null,
    val searchDepth: Int = 0,
    val classification: String? = null,
    val confidence: String,
    val headline: String = "",
    val whatChanged: String = "",
    val overlooked: String = "",
    val whyItMatters: String = "",
    val alternative: String = "",
    val remember: String = "",
    val conceptIds: List<String> = emptyList(),
    val priority: Int = 0
)

@Serializable
data class StoredGameReport(
    val version: Int = 1,
    val gameId: String,
    val engineName: String,
    val depth: Int,
    val analyzedAt: Long,
    val summary: String,
    val moments: List<StoredMoment>,
    val screenedPlies: Int
)

data class GameAnalysisReport(
    val gameId: String,
    val engineName: String,
    val depth: Int,
    val analyzedAt: Long,
    val summary: String,
    val analyses: List<MoveAnalysis>,
    val keyMoments: List<MoveAnalysis>
) {
    fun toStored(): StoredGameReport = StoredGameReport(
        gameId = gameId,
        engineName = engineName,
        depth = depth,
        analyzedAt = analyzedAt,
        summary = summary,
        moments = keyMoments.map { it.toStored() },
        screenedPlies = analyses.size
    )
}

fun MoveAnalysis.toStored(): StoredMoment = StoredMoment(
    ply = ply,
    fenBefore = fenBefore,
    fenAfter = fenAfter,
    playedSan = playedSan,
    playedUci = playedMove.uci,
    bestSan = bestSan,
    bestUci = bestMove?.uci,
    bestLineSan = bestLineSan,
    playedContinuationSan = playedContinuationSan,
    lossCp = lossCp,
    searchDepth = searchDepth,
    classification = classification?.name,
    confidence = confidence.name,
    headline = explanation?.headline ?: "",
    whatChanged = explanation?.whatChanged ?: "",
    overlooked = explanation?.overlooked ?: "",
    whyItMatters = explanation?.whyItMatters ?: "",
    alternative = explanation?.alternative ?: "",
    remember = explanation?.remember ?: "",
    conceptIds = explanation?.conceptIds ?: emptyList(),
    priority = instructionalPriority
)

data class GameAnalysisConfig(
    val screeningLimit: com.immodi.chesstrainer.core.engine.SearchLimit =
        com.immodi.chesstrainer.core.engine.SearchLimit.Time(260),
    val deepLimit: com.immodi.chesstrainer.core.engine.SearchLimit =
        com.immodi.chesstrainer.core.engine.SearchLimit.Depth(16),
    val screeningMultiPv: Int = 3,
    val threads: Int = 2,
    val hashMb: Int = 64,
    val maxKeyMoments: Int = 5,
    val reanalyzeTop: Int = 5,
    val skipOpeningPlies: Int = 0
) {
    fun screeningConfig() = com.immodi.chesstrainer.core.engine.SearchConfig(
        multiPv = screeningMultiPv,
        limit = screeningLimit,
        threads = threads,
        hashMb = hashMb
    )

    fun deepConfig() = com.immodi.chesstrainer.core.engine.SearchConfig(
        multiPv = 2,
        limit = deepLimit,
        threads = threads,
        hashMb = hashMb
    )
}

data class GameAnalysisProgress(
    val completedPlies: Int,
    val totalPlies: Int,
    val phase: String
) {
    val fraction: Float
        get() = if (totalPlies <= 0) 0f else completedPlies.toFloat() / totalPlies
}
