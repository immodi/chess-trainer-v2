package com.immodi.chesstrainer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        GameEntity::class,
        PositionRecordEntity::class,
        EngineAnalysisEntity::class,
        MoveReviewEntity::class,
        ChessConceptEntity::class,
        LessonEntity::class,
        ExerciseEntity::class,
        TrainingAttemptEntity::class,
        ConceptEvidenceEntity::class,
        UserConceptProgressEntity::class,
        VariationEntity::class,
        ContentMetaEntity::class,
        PuzzleEntity::class,
        EndgameEntity::class,
        PositionAnnotationEntity::class,
        OpeningEntity::class,
        RepertoireEntryEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class ChessDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun contentDao(): ContentDao
    abstract fun analysisDao(): AnalysisDao
    abstract fun progressDao(): ProgressDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun positionDao(): PositionDao
    abstract fun annotationDao(): AnnotationDao

    companion object {
        fun create(context: Context): ChessDatabase =
            Room.databaseBuilder(context, ChessDatabase::class.java, "chess_trainer.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}
