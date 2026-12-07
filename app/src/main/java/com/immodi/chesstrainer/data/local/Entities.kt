package com.immodi.chesstrainer.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.immodi.chesstrainer.core.chess.START_FEN

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: String = "local",
    val createdAt: Long = System.currentTimeMillis(),
    val orientation: String = "WHITE",
    val boardTheme: String = "GREEN",
    val pieceTheme: String = "CLASSIC",
    val showCoordinates: Boolean = true,
    val moveAnnouncements: Boolean = false,
    val guidanceLevel: String = "BALANCED",
    val trainingMinutes: Int = 15
)

@Entity(tableName = "games", indices = [Index("createdAt"), Index("source")])
data class GameEntity(
    @PrimaryKey val id: String,
    val white: String,
    val black: String,
    val result: String,
    val termination: String? = null,
    val date: String? = null,
    val timeControl: String? = null,
    val pgn: String,
    val startFen: String = START_FEN,
    val source: String = "IMPORTED",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val analysisStatus: String = "NOT_ANALYZED",
    val reportJson: String? = null
)

@Entity(tableName = "positions", indices = [Index("gameId"), Index("fen")])
data class PositionRecordEntity(
    @PrimaryKey val id: String,
    val gameId: String? = null,
    val exerciseId: String? = null,
    val ply: Int,
    val fen: String,
    val positionHash: String,
    val sideToMove: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "engine_analyses", indices = [Index("gameId"), Index("fen")])
data class EngineAnalysisEntity(
    @PrimaryKey val id: String,
    val gameId: String? = null,
    val positionId: String? = null,
    val fen: String,
    val sideToMove: String,
    val engineName: String,
    val engineVersion: String,
    val searchConfigJson: String,
    val depth: Int,
    val nodes: Long? = null,
    val multiPv: Int,
    val linesJson: String,
    val bestMove: String? = null,
    val complete: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "move_reviews", indices = [Index("gameId")])
data class MoveReviewEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val ply: Int,
    val fen: String,
    val playedMoveUci: String,
    val playedMoveSan: String? = null,
    val classification: String? = null,
    val alternativeMovesJson: String = "[]",
    val evidenceJson: String = "[]",
    val explanationJson: String? = null,
    val instructionalPriority: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "concepts")
data class ChessConceptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val definition: String,
    val prerequisitesJson: String = "[]",
    val relatedJson: String = "[]",
    val misconceptionsJson: String = "[]",
    val featuresJson: String = "[]",
    val examplesJson: String = "[]",
    val plansJson: String = "[]",
    val difficulty: Int = 1,
    val version: Int = 1
)

@Entity(tableName = "lessons")
data class LessonEntity(
    @PrimaryKey val id: String,
    val title: String,
    val objective: String,
    val prerequisitesJson: String = "[]",
    val relatedConceptsJson: String = "[]",
    val sectionsJson: String,
    val version: Int = 1,
    val orderIndex: Int = 0
)

@Entity(tableName = "exercises", indices = [Index("type"), Index("difficulty")])
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String,
    val type: String,
    val objective: String,
    val conceptIdsJson: String,
    val difficulty: Int,
    val prerequisitesJson: String = "[]",
    val acceptedMovesJson: String = "[]",
    val rejectedMovesJson: String = "[]",
    val hintsJson: String = "[]",
    val explanationJson: String,
    val transferIdsJson: String = "[]",
    val provenance: String = "",
    val reviewStatus: String = "DRAFT",
    val orderIndex: Int = 0
)

@Entity(tableName = "training_attempts", indices = [Index("exerciseId"), Index("startedAt")])
data class TrainingAttemptEntity(
    @PrimaryKey val id: String,
    val exerciseId: String,
    val startedAt: Long,
    val completedAt: Long? = null,
    val playerMovesJson: String = "[]",
    val candidateMovesJson: String = "[]",
    val hintsUsed: Int = 0,
    val outcome: String = "IN_PROGRESS",
    val score: Double = 0.0,
    val feedbackJson: String? = null
)

@Entity(tableName = "concept_evidence", indices = [Index("conceptId"), Index("timestamp")])
data class ConceptEvidenceEntity(
    @PrimaryKey val id: String,
    val conceptId: String,
    val sourceType: String,
    val sourceId: String? = null,
    val result: String,
    val supportLevel: Double = 1.0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "concept_progress")
data class UserConceptProgressEntity(
    @PrimaryKey val conceptId: String,
    val mastery: String = "UNSEEN",
    val evidenceCount: Int = 0,
    val correctCount: Int = 0,
    val confidence: Double = 0.0,
    val lastPracticedAt: Long? = null,
    val nextReviewAt: Long? = null
)

@Entity(tableName = "variations")
data class VariationEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val parentVariationId: String? = null,
    val startingPly: Int,
    val startFen: String,
    val movesJson: String,
    val comment: String? = null
)

@Entity(tableName = "content_meta")
data class ContentMetaEntity(
    @PrimaryKey val id: String,
    val version: Int,
    val seededAt: Long = System.currentTimeMillis()
)


@Entity(tableName = "puzzles", indices = [Index("difficulty")])
data class PuzzleEntity(
    @PrimaryKey val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String,
    val themesJson: String = "[]",
    val difficulty: Int = 1,
    val rating: Int = 1200,
    val objective: String,
    val solutionsJson: String = "[]",
    val hintsJson: String = "[]",
    val explanationJson: String,
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED",
    val orderIndex: Int = 0
)

@Entity(tableName = "endgames", indices = [Index("difficulty")])
data class EndgameEntity(
    @PrimaryKey val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String,
    val objective: String,
    val conceptIdsJson: String = "[]",
    val difficulty: Int = 1,
    val enginePreset: String = "club",
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED",
    val orderIndex: Int = 0
)

@Entity(tableName = "annotations", indices = [Index("gameId"), Index("ply")])
data class PositionAnnotationEntity(
    @PrimaryKey val id: String,
    val gameId: String,
    val ply: Int,
    val fen: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)


@Entity(tableName = "openings", indices = [Index("name")])
data class OpeningEntity(
    @PrimaryKey val id: String,
    val version: Int = 1,
    val name: String,
    val eco: String = "",
    val movesJson: String = "[]",
    val structure: String = "",
    val plansJson: String = "[]",
    val ideasJson: String = "[]",
    val difficulty: Int = 1,
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED",
    val orderIndex: Int = 0
)

@Entity(tableName = "repertoire")
data class RepertoireEntryEntity(
    @PrimaryKey val openingId: String,
    val addedAt: Long = System.currentTimeMillis()
)
