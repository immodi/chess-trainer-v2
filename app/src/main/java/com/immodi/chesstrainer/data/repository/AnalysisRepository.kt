package com.immodi.chesstrainer.data.repository

import androidx.room.withTransaction
import com.immodi.chesstrainer.core.analysis.GameAnalysisReport
import com.immodi.chesstrainer.core.analysis.MoveAnalysis
import com.immodi.chesstrainer.core.analysis.StoredGameReport
import com.immodi.chesstrainer.core.analysis.StoredMoment
import com.immodi.chesstrainer.core.analysis.toStored
import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.local.EngineAnalysisEntity
import com.immodi.chesstrainer.data.local.MoveReviewEntity
import com.immodi.chesstrainer.data.local.PositionRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
data class StoredEngineLine(
    val rank: Int = 1,
    val depth: Int = 0,
    val cp: Int? = null,
    val mateIn: Int? = null,
    val san: List<String> = emptyList()
)

class AnalysisRepository(
    private val database: ChessDatabase
) {
    private val analysisDao = database.analysisDao()
    private val gameDao = database.gameDao()
    private val positionDao = database.positionDao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    fun observeReviews(gameId: String): Flow<List<MoveReviewEntity>> =
        analysisDao.observeReviews(gameId)

    suspend fun reviews(gameId: String): List<MoveReviewEntity> =
        withContext(Dispatchers.IO) { analysisDao.reviewsForGame(gameId) }

    suspend fun storedReport(gameId: String): StoredGameReport? = withContext(Dispatchers.IO) {
        val text = gameDao.get(gameId)?.reportJson ?: return@withContext null
        runCatching { json.decodeFromString(StoredGameReport.serializer(), text) }.getOrNull()
    }

    suspend fun saveReport(report: GameAnalysisReport): Unit = withContext(Dispatchers.IO) {
        database.withTransaction {
            analysisDao.clearAnalyses(report.gameId)
            analysisDao.clearReviews(report.gameId)

            val analyses = report.analyses.map { it.toEntity(report) }
            analysisDao.upsertAnalysis(analyses)
            analysisDao.upsertReviews(report.keyMoments.map { it.toReview(report) })
            val positions = report.analyses.map { analysis ->
                PositionRecordEntity(
                    id = "${report.gameId}-${analysis.ply}",
                    gameId = report.gameId,
                    ply = analysis.ply,
                    fen = analysis.fenBefore,
                    positionHash = analysis.fenBefore.hashCode().toString(),
                    sideToMove = analysis.factsBefore.sideToMove.name
                )
            }
            positionDao.upsertAll(positions)

            val stored = report.toStored()
            gameDao.updateAnalysis(
                id = report.gameId,
                status = "COMPLETE",
                report = json.encodeToString(StoredGameReport.serializer(), stored)
            )
        }
    }

    suspend fun clearForGame(gameId: String) = withContext(Dispatchers.IO) {
        analysisDao.clearAnalyses(gameId)
        analysisDao.clearReviews(gameId)
        gameDao.updateAnalysis(gameId, "NOT_ANALYZED", null)
    }

    private fun MoveAnalysis.toEntity(report: GameAnalysisReport): EngineAnalysisEntity {
        val lines = listOfNotNull(
            bestScore?.let { score ->
                StoredEngineLine(
                    rank = 1,
                    depth = searchDepth,
                    cp = score.cp,
                    mateIn = score.mateIn,
                    san = bestLineSan
                )
            },
            playedScore?.let { score ->
                StoredEngineLine(
                    rank = 2,
                    depth = searchDepth,
                    cp = score.cp,
                    mateIn = score.mateIn,
                    san = playedContinuationSan
                )
            }
        )
        return EngineAnalysisEntity(
            id = "${report.gameId}-${ply}",
            gameId = report.gameId,
            fen = fenBefore,
            sideToMove = factsBefore.sideToMove.name,
            engineName = report.engineName,
            engineVersion = "17.1",
            searchConfigJson = """{"depth":${report.depth},"multiPv":2}""",
            depth = searchDepth,
            multiPv = 2,
            linesJson = json.encodeToString(ListSerializer(StoredEngineLine.serializer()), lines),
            bestMove = bestMove?.uci,
            complete = true
        )
    }

    private fun MoveAnalysis.toReview(report: GameAnalysisReport): MoveReviewEntity {
        val stored: StoredMoment = toStored()
        return MoveReviewEntity(
            id = "${report.gameId}-${ply}",
            gameId = report.gameId,
            ply = ply,
            fen = fenBefore,
            playedMoveUci = playedMove.uci,
            playedMoveSan = playedSan,
            classification = classification?.name,
            alternativeMovesJson = json.encodeToString(
                ListSerializer(String.serializer()),
                listOfNotNull(bestMove?.uci)
            ),
            evidenceJson = json.encodeToString(
                ListSerializer(String.serializer()),
                explanation?.conceptIds ?: emptyList()
            ),
            explanationJson = json.encodeToString(StoredMoment.serializer(), stored),
            instructionalPriority = instructionalPriority
        )
    }
}
