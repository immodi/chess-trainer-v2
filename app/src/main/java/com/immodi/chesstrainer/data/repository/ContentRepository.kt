package com.immodi.chesstrainer.data.repository

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.content.AcceptedMoveDto
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.ContentValidator
import com.immodi.chesstrainer.core.content.CurriculumDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.EndgamePracticeDto
import com.immodi.chesstrainer.core.content.ExplanationDto
import com.immodi.chesstrainer.core.content.LessonDto
import com.immodi.chesstrainer.core.content.LessonSectionDto
import com.immodi.chesstrainer.core.content.PuzzleDto
import com.immodi.chesstrainer.core.content.PuzzleSolutionDto
import com.immodi.chesstrainer.core.content.OpeningDto
import com.immodi.chesstrainer.core.content.RejectedMoveDto
import com.immodi.chesstrainer.data.local.ChessConceptEntity as ConceptEntity
import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.local.ContentMetaEntity
import com.immodi.chesstrainer.data.local.EndgameEntity
import com.immodi.chesstrainer.data.local.ExerciseEntity
import com.immodi.chesstrainer.data.local.LessonEntity
import com.immodi.chesstrainer.data.local.OpeningEntity
import com.immodi.chesstrainer.data.local.PuzzleEntity
import com.immodi.chesstrainer.data.local.RepertoireEntryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class ContentException(message: String) : Exception(message)

class ContentRepository(
    private val context: Context,
    private val database: ChessDatabase,
    private val rules: ChessRules
) {
    private val dao = database.contentDao()
    private val validator = ContentValidator(rules)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    suspend fun seedIfNeeded(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val curriculum = loadAsset()
            val meta = dao.contentMeta()
            if (meta?.version == curriculum.version) return@runCatching
            val errors = validator.validate(curriculum)
            if (errors.isNotEmpty()) {
                Log.e(TAG, "Content validation found ${errors.size} issue(s):\n${errors.joinToString("\n")}")
            }
            database.withTransaction {
                dao.clearConcepts()
                dao.clearLessons()
                dao.clearExercises()
                dao.clearPuzzles()
                dao.clearEndgames()
                dao.clearOpenings()
                dao.upsertConcepts(curriculum.concepts.map { it.toEntity() })
                dao.upsertLessons(curriculum.lessons.mapIndexed { index, lesson -> lesson.toEntity(index) })
                dao.upsertExercises(
                    curriculum.exercises.mapIndexed { index, exercise -> exercise.toEntity(index) }
                )
                dao.upsertPuzzles(curriculum.puzzles.mapIndexed { index, puzzle -> puzzle.toEntity(index) })
                dao.upsertEndgames(curriculum.endgames.mapIndexed { index, endgame -> endgame.toEntity(index) })
                dao.upsertOpenings(curriculum.openings.mapIndexed { index, opening -> opening.toEntity(index) })
                dao.upsertMeta(ContentMetaEntity("curriculum", curriculum.version))
            }
            Log.i(TAG, "Seeded ${curriculum.concepts.size} concepts, ${curriculum.lessons.size} lessons, ${curriculum.exercises.size} exercises, ${curriculum.puzzles.size} puzzles, ${curriculum.endgames.size} endgames")
        }
    }

    private fun loadAsset(): CurriculumDto {
        val text = context.assets.open("content/curriculum.json").bufferedReader().use { it.readText() }
        return json.decodeFromString(CurriculumDto.serializer(), text)
    }

    fun observeConcepts(): Flow<List<ConceptDto>> =
        dao.observeConcepts().map { list -> list.map { it.toDto() } }

    fun observeLessons(): Flow<List<LessonDto>> =
        dao.observeLessons().map { list -> list.map { it.toDto() } }

    fun observeExercises(): Flow<List<ExerciseDto>> =
        dao.observeExercises().map { list -> list.map { it.toDto() } }

    fun observePuzzles(): Flow<List<PuzzleDto>> =
        dao.observePuzzles().map { list -> list.map { it.toDto() } }

    fun observeEndgames(): Flow<List<EndgamePracticeDto>> =
        dao.observeEndgames().map { list -> list.map { it.toDto() } }

    fun observeOpenings(): Flow<List<OpeningDto>> =
        dao.observeOpenings().map { list -> list.map { it.toDto() } }

    fun observeRepertoire(): Flow<Set<String>> =
        dao.observeRepertoire().map { it.toSet() }

    suspend fun opening(id: String): OpeningDto? = dao.opening(id)?.toDto()

    suspend fun setRepertoire(openingId: String, saved: Boolean) {
        if (saved) dao.upsertRepertoire(RepertoireEntryEntity(openingId))
        else dao.deleteRepertoire(openingId)
    }

    suspend fun concept(id: String): ConceptDto? = dao.concept(id)?.toDto()

    suspend fun lesson(id: String): LessonDto? = dao.lesson(id)?.toDto()

    suspend fun exercise(id: String): ExerciseDto? = dao.exercise(id)?.toDto()

    suspend fun puzzle(id: String): PuzzleDto? = dao.puzzle(id)?.toDto()

    suspend fun endgame(id: String): EndgamePracticeDto? = dao.endgame(id)?.toDto()

    suspend fun exercises(ids: List<String>): List<ExerciseDto> =
        if (ids.isEmpty()) emptyList() else dao.exercises(ids).map { it.toDto() }

    fun decodeExplanation(text: String): ExplanationDto? =
        runCatching { json.decodeFromString(ExplanationDto.serializer(), text) }.getOrNull()

    // ------------------------------------------------------------------ mapping

    private fun ConceptDto.toEntity() = ConceptEntity(
        id = id,
        name = name,
        category = category,
        definition = definition,
        prerequisitesJson = encodeList(prerequisites, String.serializer()),
        relatedJson = encodeList(related, String.serializer()),
        misconceptionsJson = encodeList(misconceptions, String.serializer()),
        featuresJson = encodeList(features, String.serializer()),
        examplesJson = encodeList(examples, String.serializer()),
        plansJson = encodeList(plans, String.serializer()),
        difficulty = difficulty,
        version = version
    )

    private fun ConceptEntity.toDto() = ConceptDto(
        id = id,
        name = name,
        category = category,
        definition = definition,
        prerequisites = decodeList(prerequisitesJson, String.serializer()),
        related = decodeList(relatedJson, String.serializer()),
        misconceptions = decodeList(misconceptionsJson, String.serializer()),
        features = decodeList(featuresJson, String.serializer()),
        examples = decodeList(examplesJson, String.serializer()),
        plans = decodeList(plansJson, String.serializer()),
        difficulty = difficulty,
        version = version
    )

    private fun LessonDto.toEntity(order: Int) = LessonEntity(
        id = id,
        title = title,
        objective = objective,
        prerequisitesJson = encodeList(prerequisites, String.serializer()),
        relatedConceptsJson = encodeList(relatedConcepts, String.serializer()),
        sectionsJson = json.encodeToString(ListSerializer(LessonSectionDto.serializer()), sections),
        version = version,
        orderIndex = order
    )

    private fun LessonEntity.toDto() = LessonDto(
        id = id,
        title = title,
        objective = objective,
        prerequisites = decodeList(prerequisitesJson, String.serializer()),
        relatedConcepts = decodeList(relatedConceptsJson, String.serializer()),
        version = version,
        sections = decodeList(sectionsJson, LessonSectionDto.serializer())
    )

    private fun ExerciseDto.toEntity(order: Int) = ExerciseEntity(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove.uppercase(),
        type = type.uppercase(),
        objective = objective,
        conceptIdsJson = encodeList(conceptIds, String.serializer()),
        difficulty = difficulty,
        prerequisitesJson = encodeList(prerequisites, String.serializer()),
        acceptedMovesJson = json.encodeToString(ListSerializer(AcceptedMoveDto.serializer()), acceptedMoves),
        rejectedMovesJson = json.encodeToString(ListSerializer(RejectedMoveDto.serializer()), rejectedMoves),
        hintsJson = encodeList(hints, String.serializer()),
        explanationJson = json.encodeToString(ExplanationDto.serializer(), explanation),
        transferIdsJson = encodeList(transferIds, String.serializer()),
        provenance = provenance,
        reviewStatus = reviewStatus,
        orderIndex = order
    )

    private fun ExerciseEntity.toDto() = ExerciseDto(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove,
        type = type,
        objective = objective,
        conceptIds = decodeList(conceptIdsJson, String.serializer()),
        difficulty = difficulty,
        prerequisites = decodeList(prerequisitesJson, String.serializer()),
        acceptedMoves = decodeList(acceptedMovesJson, AcceptedMoveDto.serializer()),
        rejectedMoves = decodeList(rejectedMovesJson, RejectedMoveDto.serializer()),
        hints = decodeList(hintsJson, String.serializer()),
        explanation = decodeExplanation(explanationJson) ?: ExplanationDto(
            summary = "This position is worth reviewing.",
            confidence = "TENTATIVE_INTERPRETATION"
        ),
        transferIds = decodeList(transferIdsJson, String.serializer()),
        provenance = provenance,
        reviewStatus = reviewStatus
    )

    private fun PuzzleDto.toEntity(order: Int) = PuzzleEntity(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove.uppercase(),
        themesJson = encodeList(themes, String.serializer()),
        difficulty = difficulty,
        rating = rating,
        objective = objective,
        solutionsJson = json.encodeToString(ListSerializer(PuzzleSolutionDto.serializer()), solutions),
        hintsJson = encodeList(hints, String.serializer()),
        explanationJson = json.encodeToString(ExplanationDto.serializer(), explanation),
        provenance = provenance,
        reviewStatus = reviewStatus,
        orderIndex = order
    )

    private fun PuzzleEntity.toDto() = PuzzleDto(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove,
        themes = decodeList(themesJson, String.serializer()),
        difficulty = difficulty,
        rating = rating,
        objective = objective,
        solutions = decodeList(solutionsJson, PuzzleSolutionDto.serializer()),
        hints = decodeList(hintsJson, String.serializer()),
        explanation = decodeExplanation(explanationJson) ?: ExplanationDto(
            summary = "This puzzle is worth reviewing.",
            confidence = "TENTATIVE_INTERPRETATION"
        ),
        provenance = provenance,
        reviewStatus = reviewStatus
    )

    private fun EndgamePracticeDto.toEntity(order: Int) = EndgameEntity(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove.uppercase(),
        objective = objective,
        conceptIdsJson = encodeList(conceptIds, String.serializer()),
        difficulty = difficulty,
        enginePreset = enginePreset,
        provenance = provenance,
        reviewStatus = reviewStatus,
        orderIndex = order
    )

    private fun EndgameEntity.toDto() = EndgamePracticeDto(
        id = id,
        version = version,
        title = title,
        fen = fen,
        sideToMove = sideToMove,
        objective = objective,
        conceptIds = decodeList(conceptIdsJson, String.serializer()),
        difficulty = difficulty,
        enginePreset = enginePreset,
        provenance = provenance,
        reviewStatus = reviewStatus
    )

    private fun OpeningDto.toEntity(order: Int) = OpeningEntity(
        id = id,
        version = version,
        name = name,
        eco = eco,
        movesJson = encodeList(moves, String.serializer()),
        structure = structure,
        plansJson = encodeList(plans, String.serializer()),
        ideasJson = encodeList(ideas, String.serializer()),
        difficulty = difficulty,
        provenance = provenance,
        reviewStatus = reviewStatus,
        orderIndex = order
    )

    private fun OpeningEntity.toDto() = OpeningDto(
        id = id,
        version = version,
        name = name,
        eco = eco,
        moves = decodeList(movesJson, String.serializer()),
        structure = structure,
        plans = decodeList(plansJson, String.serializer()),
        ideas = decodeList(ideasJson, String.serializer()),
        difficulty = difficulty,
        provenance = provenance,
        reviewStatus = reviewStatus
    )

    private fun <T> encodeList(values: List<T>, serializer: KSerializer<T>): String =
        json.encodeToString(ListSerializer(serializer), values)

    private fun <T> decodeList(text: String, serializer: KSerializer<T>): List<T> =
        runCatching { json.decodeFromString(ListSerializer(serializer), text) }.getOrDefault(emptyList())

    companion object {
        private const val TAG = "ContentRepository"
    }
}
