package com.immodi.chesstrainer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM games ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<GameEntity>>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun get(id: String): GameEntity?

    @Query("SELECT * FROM games WHERE id = :id")
    fun observe(id: String): Flow<GameEntity?>

    @Query("SELECT COUNT(*) FROM games")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(game: GameEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(games: List<GameEntity>)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE games SET analysisStatus = :status, reportJson = :report, updatedAt = :now WHERE id = :id")
    suspend fun updateAnalysis(id: String, status: String, report: String?, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM games")
    suspend fun deleteAll()
}

@Dao
interface ContentDao {
    @Query("SELECT * FROM concepts ORDER BY category, name")
    fun observeConcepts(): Flow<List<ChessConceptEntity>>

    @Query("SELECT * FROM concepts WHERE id = :id")
    suspend fun concept(id: String): ChessConceptEntity?

    @Query("SELECT * FROM lessons ORDER BY orderIndex")
    fun observeLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE id = :id")
    suspend fun lesson(id: String): LessonEntity?

    @Query("SELECT * FROM exercises ORDER BY orderIndex")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun exercise(id: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE id IN (:ids)")
    suspend fun exercises(ids: List<String>): List<ExerciseEntity>

    @Query("SELECT * FROM puzzles ORDER BY orderIndex")
    fun observePuzzles(): Flow<List<PuzzleEntity>>

    @Query("SELECT * FROM puzzles WHERE id = :id")
    suspend fun puzzle(id: String): PuzzleEntity?

    @Query("SELECT * FROM endgames ORDER BY orderIndex")
    fun observeEndgames(): Flow<List<EndgameEntity>>

    @Query("SELECT * FROM endgames WHERE id = :id")
    suspend fun endgame(id: String): EndgameEntity?

    @Query("SELECT * FROM openings ORDER BY orderIndex")
    fun observeOpenings(): Flow<List<OpeningEntity>>

    @Query("SELECT * FROM openings WHERE id = :id")
    suspend fun opening(id: String): OpeningEntity?

    @Query("SELECT openingId FROM repertoire")
    fun observeRepertoire(): Flow<List<String>>

    @Query("SELECT * FROM repertoire WHERE openingId = :id")
    suspend fun repertoireEntry(id: String): RepertoireEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRepertoire(entry: RepertoireEntryEntity)

    @Query("DELETE FROM repertoire WHERE openingId = :id")
    suspend fun deleteRepertoire(id: String)

    @Query("SELECT * FROM content_meta WHERE id = 'curriculum'")
    suspend fun contentMeta(): ContentMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConcepts(items: List<ChessConceptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessons(items: List<LessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercises(items: List<ExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPuzzles(items: List<PuzzleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEndgames(items: List<EndgameEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpenings(items: List<OpeningEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: ContentMetaEntity)

    @Query("DELETE FROM concepts")
    suspend fun clearConcepts()

    @Query("DELETE FROM lessons")
    suspend fun clearLessons()

    @Query("DELETE FROM exercises")
    suspend fun clearExercises()

    @Query("DELETE FROM puzzles")
    suspend fun clearPuzzles()

    @Query("DELETE FROM endgames")
    suspend fun clearEndgames()

    @Query("DELETE FROM openings")
    suspend fun clearOpenings()
}

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM annotations WHERE gameId = :gameId ORDER BY ply")
    fun observeForGame(gameId: String): Flow<List<PositionAnnotationEntity>>

    @Query("SELECT * FROM annotations WHERE gameId = :gameId AND ply = :ply LIMIT 1")
    suspend fun forPly(gameId: String, ply: Int): PositionAnnotationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(annotation: PositionAnnotationEntity)

    @Query("DELETE FROM annotations WHERE gameId = :gameId AND ply = :ply")
    suspend fun deleteForPly(gameId: String, ply: Int)

    @Query("DELETE FROM annotations WHERE gameId = :gameId")
    suspend fun deleteForGame(gameId: String)

    @Query("DELETE FROM annotations")
    suspend fun deleteAll()
}

@Dao
interface AnalysisDao {
    @Query("SELECT * FROM engine_analyses WHERE gameId = :gameId ORDER BY createdAt")
    fun observeForGame(gameId: String): Flow<List<EngineAnalysisEntity>>

    @Query("SELECT * FROM engine_analyses WHERE fen = :fen ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestForFen(fen: String): EngineAnalysisEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysis(items: List<EngineAnalysisEntity>)

    @Query("SELECT * FROM move_reviews WHERE gameId = :gameId ORDER BY ply")
    fun observeReviews(gameId: String): Flow<List<MoveReviewEntity>>

    @Query("SELECT * FROM move_reviews WHERE gameId = :gameId ORDER BY instructionalPriority DESC, ply")
    suspend fun reviewsForGame(gameId: String): List<MoveReviewEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviews(items: List<MoveReviewEntity>)

    @Query("DELETE FROM engine_analyses WHERE gameId = :gameId")
    suspend fun clearAnalyses(gameId: String)

    @Query("DELETE FROM move_reviews WHERE gameId = :gameId")
    suspend fun clearReviews(gameId: String)

    @Query("DELETE FROM engine_analyses")
    suspend fun clearAllAnalyses()

    @Query("DELETE FROM move_reviews")
    suspend fun clearAllReviews()
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM concept_progress")
    fun observeProgress(): Flow<List<UserConceptProgressEntity>>

    @Query("SELECT * FROM concept_progress WHERE conceptId = :conceptId")
    suspend fun progress(conceptId: String): UserConceptProgressEntity?

    @Query("SELECT * FROM concept_progress")
    suspend fun allProgress(): List<UserConceptProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: UserConceptProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressAll(progress: List<UserConceptProgressEntity>)

    @Query("SELECT * FROM concept_evidence WHERE conceptId = :conceptId ORDER BY timestamp DESC")
    suspend fun evidenceFor(conceptId: String): List<ConceptEvidenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvidence(evidence: ConceptEvidenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvidenceAll(evidence: List<ConceptEvidenceEntity>)

    @Query("DELETE FROM concept_evidence WHERE sourceType = 'GAME_REVIEW' AND sourceId = :sourceId")
    suspend fun clearGameEvidence(sourceId: String)

    @Query("SELECT * FROM training_attempts WHERE id = :id")
    suspend fun attempt(id: String): TrainingAttemptEntity?

    @Query("SELECT * FROM training_attempts ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentAttempts(limit: Int): Flow<List<TrainingAttemptEntity>>

    @Query("SELECT * FROM training_attempts WHERE exerciseId = :exerciseId ORDER BY startedAt DESC")
    suspend fun attemptsForExercise(exerciseId: String): List<TrainingAttemptEntity>

    @Query("SELECT * FROM training_attempts ORDER BY startedAt DESC")
    fun observeAllAttempts(): Flow<List<TrainingAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttempt(attempt: TrainingAttemptEntity)

    @Query("SELECT COUNT(*) FROM training_attempts WHERE completedAt IS NOT NULL AND completedAt >= :since")
    fun observeCompletedSince(since: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM training_attempts WHERE completedAt IS NOT NULL")
    fun observeCompletedCount(): Flow<Int>

    @Query("DELETE FROM training_attempts")
    suspend fun clearAttempts()

    @Query("DELETE FROM concept_evidence")
    suspend fun clearEvidence()

    @Query("DELETE FROM concept_progress")
    suspend fun clearProgress()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 'local'")
    fun observe(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 'local'")
    suspend fun get(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface PositionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(position: PositionRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(positions: List<PositionRecordEntity>)

    @Query("SELECT * FROM positions WHERE gameId = :gameId ORDER BY ply")
    suspend fun forGame(gameId: String): List<PositionRecordEntity>
}
