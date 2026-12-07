package com.immodi.chesstrainer.data.repository

import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.PuzzleDto
import com.immodi.chesstrainer.core.training.PuzzleOutcome
import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.local.ConceptEvidenceEntity
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import com.immodi.chesstrainer.data.local.UserConceptProgressEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

enum class MasteryState {
    UNSEEN,
    LEARNING,
    DEVELOPING,
    RELIABLE,
    DEMONSTRATED_IN_GAMES
}

data class ConceptProgressView(
    val conceptId: String,
    val mastery: MasteryState,
    val evidenceCount: Int,
    val correctCount: Int,
    val confidence: Double,
    val lastPracticedAt: Long?,
    val nextReviewAt: Long?
) {
    val isDue: Boolean get() = nextReviewAt != null && nextReviewAt <= System.currentTimeMillis()
}

data class AttemptResult(
    val outcome: String,
    val score: Double,
    val hintsUsed: Int,
    val feedbackJson: String? = null
)

class ProgressRepository(
    private val database: ChessDatabase
) {
    private val dao = database.progressDao()

    fun observeProgress(): Flow<List<UserConceptProgressEntity>> = dao.observeProgress()

    fun observeAttempts(limit: Int = 20): Flow<List<TrainingAttemptEntity>> =
        dao.observeRecentAttempts(limit)

    fun observeAllAttempts(): Flow<List<TrainingAttemptEntity>> = dao.observeAllAttempts()

    fun observeCompletedCount(): Flow<Int> = dao.observeCompletedCount()

    fun observeCompletedSince(since: Long): Flow<Int> = dao.observeCompletedSince(since)

    suspend fun progress(conceptId: String): ConceptProgressView? = withContext(Dispatchers.IO) {
        dao.progress(conceptId)?.toView()
    }

    suspend fun allProgress(): List<UserConceptProgressEntity> = withContext(Dispatchers.IO) {
        dao.allProgress()
    }

    suspend fun startAttempt(exercise: ExerciseDto): TrainingAttemptEntity =
        withContext(Dispatchers.IO) {
            val entity = TrainingAttemptEntity(
                id = UUID.randomUUID().toString(),
                exerciseId = exercise.id,
                startedAt = System.currentTimeMillis()
            )
            dao.upsertAttempt(entity)
            entity
        }

    suspend fun finishAttempt(
        attemptId: String,
        exercise: ExerciseDto,
        playerMoves: List<String>,
        candidateMoves: List<String>,
        hintsUsed: Int,
        result: AttemptResult,
        evidenceSource: String = "EXERCISE"
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val existing = dao.attempt(attemptId)
        val attempt = (existing ?: TrainingAttemptEntity(
            id = attemptId,
            exerciseId = exercise.id,
            startedAt = now
        )).copy(
            completedAt = now,
            playerMovesJson = playerMoves.toJsonString(),
            candidateMovesJson = candidateMoves.toJsonString(),
            hintsUsed = hintsUsed,
            outcome = result.outcome,
            score = result.score,
            feedbackJson = result.feedbackJson
        )
        dao.upsertAttempt(attempt)

        val evidenceResult = when {
            result.score >= 0.8 -> "CORRECT"
            result.score >= 0.4 -> "PARTIAL"
            else -> "INCORRECT"
        }
        val support = (result.score * (1.0 - (hintsUsed.coerceIn(0, 4) * 0.1))).coerceIn(0.0, 1.0)
        val evidence = exercise.conceptIds.map { conceptId ->
            ConceptEvidenceEntity(
                id = UUID.randomUUID().toString(),
                conceptId = conceptId,
                sourceType = evidenceSource,
                sourceId = exercise.id,
                result = evidenceResult,
                supportLevel = support,
                timestamp = now
            )
        }
        if (evidence.isNotEmpty()) {
            dao.insertEvidenceAll(evidence)
            exercise.conceptIds.distinct().forEach { refreshConcept(it) }
        }
    }

    suspend fun recordPuzzleAttempt(puzzle: PuzzleDto, outcome: PuzzleOutcome) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val attempt = TrainingAttemptEntity(
                id = UUID.randomUUID().toString(),
                exerciseId = "puzzle:${puzzle.id}",
                startedAt = now,
                completedAt = now,
                playerMovesJson = outcome.moves.toJsonString(),
                hintsUsed = outcome.hintsUsed,
                outcome = when {
                    outcome.solved -> "SOLVED"
                    outcome.revealed -> "REVEALED"
                    else -> "FAILED"
                },
                score = outcome.score
            )
            dao.upsertAttempt(attempt)
            val evidence = puzzle.themes.distinct().map { conceptId ->
                ConceptEvidenceEntity(
                    id = UUID.randomUUID().toString(),
                    conceptId = conceptId,
                    sourceType = "PUZZLE",
                    sourceId = puzzle.id,
                    result = if (outcome.solved) "CORRECT" else "INCORRECT",
                    supportLevel = outcome.score.coerceIn(0.0, 1.0),
                    timestamp = now
                )
            }
            if (evidence.isNotEmpty()) {
                dao.insertEvidenceAll(evidence)
                puzzle.themes.distinct().forEach { refreshConcept(it) }
            }
        }

    suspend fun recordGameEvidence(
        conceptIds: List<String>,
        sourceId: String,
        correct: Boolean,
        support: Double = 1.0,
        sourceType: String = "GAME_REVIEW"
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.clearGameEvidence(sourceId)
        val evidence = conceptIds.distinct().map { conceptId ->
            ConceptEvidenceEntity(
                id = UUID.randomUUID().toString(),
                conceptId = conceptId,
                sourceType = sourceType,
                sourceId = sourceId,
                result = if (correct) "CORRECT" else "INCORRECT",
                supportLevel = support,
                timestamp = now
            )
        }
        if (evidence.isNotEmpty()) {
            dao.insertEvidenceAll(evidence)
            conceptIds.distinct().forEach { refreshConcept(it) }
        }
    }

    suspend fun refreshAll() = withContext(Dispatchers.IO) {
        dao.allProgress().map { it.conceptId }.forEach { refreshConcept(it) }
    }

    private suspend fun refreshConcept(conceptId: String) {
        val evidence = dao.evidenceFor(conceptId)
        val previous = dao.progress(conceptId)
        val computed = computeProgress(conceptId, evidence, previous)
        dao.upsertProgress(computed)
    }

    private fun computeProgress(
        conceptId: String,
        evidence: List<ConceptEvidenceEntity>,
        previous: UserConceptProgressEntity?
    ): UserConceptProgressEntity {
        if (evidence.isEmpty()) {
            return UserConceptProgressEntity(conceptId = conceptId)
        }
        val total = evidence.size
        val correct = evidence.count { it.result == "CORRECT" }
        val recent = evidence.take(8)
        val recentAccuracy = if (recent.isEmpty()) 0.0 else
            recent.count { it.result == "CORRECT" } / recent.size.toDouble()
        val weighted = evidence.sumOf {
            when (it.result) {
                "CORRECT" -> it.supportLevel.coerceIn(0.0, 1.0)
                "PARTIAL" -> 0.5 * it.supportLevel
                else -> 0.0
            }
        } / total
        val hasGame = evidence.any { it.sourceType == "GAME_REVIEW" && it.result == "CORRECT" }
        val hasTransfer = evidence.any { it.sourceType == "TRANSFER" && it.result == "CORRECT" }
        val mastery = when {
            hasGame && total >= 5 && weighted >= 0.65 -> MasteryState.DEMONSTRATED_IN_GAMES
            total >= 5 && recentAccuracy >= 0.75 && hasTransfer && weighted >= 0.7 -> MasteryState.RELIABLE
            total >= 3 && (recentAccuracy >= 0.5 || weighted >= 0.5) -> MasteryState.DEVELOPING
            else -> MasteryState.LEARNING
        }
        val confidence = (minOf(1.0, total / 8.0) * (0.4 + 0.6 * weighted))
            .coerceIn(0.0, 1.0)
        val intervalDays = when {
            mastery == MasteryState.RELIABLE || mastery == MasteryState.DEMONSTRATED_IN_GAMES -> 21
            mastery == MasteryState.DEVELOPING -> 7
            mastery == MasteryState.LEARNING -> 2
            else -> 1
        }
        val adjustedDays = (intervalDays * (0.5 + weighted)).toLong().coerceAtLeast(1)
        val last = evidence.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
        return UserConceptProgressEntity(
            conceptId = conceptId,
            mastery = mastery.name,
            evidenceCount = total,
            correctCount = correct,
            confidence = confidence,
            lastPracticedAt = last,
            nextReviewAt = last + adjustedDays * 24L * 60L * 60L * 1000L
        )
    }

    private fun UserConceptProgressEntity.toView() = ConceptProgressView(
        conceptId = conceptId,
        mastery = runCatching { MasteryState.valueOf(mastery) }.getOrDefault(MasteryState.UNSEEN),
        evidenceCount = evidenceCount,
        correctCount = correctCount,
        confidence = confidence,
        lastPracticedAt = lastPracticedAt,
        nextReviewAt = nextReviewAt
    )

    private fun List<String>.toJsonString(): String =
        joinToString(prefix = "[", postfix = "]") { "\"${it.replace("\\", "\\\\").replace("\"", "\\\"")}\"" }

    suspend fun clearProgress() = withContext(Dispatchers.IO) {
        dao.clearAttempts()
        dao.clearEvidence()
        dao.clearProgress()
    }
}
