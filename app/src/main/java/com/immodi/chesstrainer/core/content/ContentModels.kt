package com.immodi.chesstrainer.core.content

import kotlinx.serialization.Serializable

@Serializable
data class CurriculumDto(
    val version: Int = 1,
    val concepts: List<ConceptDto> = emptyList(),
    val lessons: List<LessonDto> = emptyList(),
    val exercises: List<ExerciseDto> = emptyList(),
    val puzzles: List<PuzzleDto> = emptyList(),
    val endgames: List<EndgamePracticeDto> = emptyList(),
    val openings: List<OpeningDto> = emptyList()
)

@Serializable
data class ConceptDto(
    val id: String,
    val name: String,
    val category: String,
    val definition: String,
    val prerequisites: List<String> = emptyList(),
    val related: List<String> = emptyList(),
    val misconceptions: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val examples: List<String> = emptyList(),
    val plans: List<String> = emptyList(),
    val difficulty: Int = 1,
    val version: Int = 1
)

@Serializable
data class LessonDto(
    val id: String,
    val title: String,
    val objective: String,
    val prerequisites: List<String> = emptyList(),
    val relatedConcepts: List<String> = emptyList(),
    val version: Int = 1,
    val sections: List<LessonSectionDto> = emptyList()
)

@Serializable
data class LessonSectionDto(
    val title: String,
    val body: String,
    val fen: String? = null,
    /** SAN line played on the section's board, starting from [fen]. */
    val line: List<String> = emptyList(),
    val highlights: List<String> = emptyList(),
    val arrows: List<ArrowDto> = emptyList(),
    val question: String? = null,
    val answer: String? = null
)

@Serializable
data class ArrowDto(val from: String, val to: String, val color: String? = null)

@Serializable
data class ExerciseDto(
    val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String = "WHITE",
    val type: String = "GUIDED_POSITION",
    val objective: String,
    val conceptIds: List<String> = emptyList(),
    val difficulty: Int = 1,
    val prerequisites: List<String> = emptyList(),
    val acceptedMoves: List<AcceptedMoveDto> = emptyList(),
    val rejectedMoves: List<RejectedMoveDto> = emptyList(),
    val hints: List<String> = emptyList(),
    val explanation: ExplanationDto,
    val transferIds: List<String> = emptyList(),
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED"
)

@Serializable
data class AcceptedMoveDto(
    /** SAN of the first move, e.g. "Nf6" or "Rxe8+". */
    val move: String,
    /** Verified continuation after [move], alternating sides, in SAN. */
    val continuation: List<String> = emptyList(),
    /** Strongest opponent replies to [move]; any listed reply is acceptable. */
    val opponentReplies: List<String> = emptyList(),
    val note: String = ""
)

@Serializable
data class RejectedMoveDto(
    val move: String,
    /** Refutation line after [move], in SAN. */
    val refutation: List<String> = emptyList(),
    val reason: String = ""
)

@Serializable
data class ExplanationDto(
    val summary: String,
    val points: List<ExplanationPointDto> = emptyList(),
    val lesson: String = "",
    val confidence: String = "CURATED_INSTRUCTIONAL",
    val conceptIds: List<String> = emptyList()
)

@Serializable
data class ExplanationPointDto(
    val fact: String,
    val detail: String
)


@Serializable
data class PuzzleDto(
    val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String = "WHITE",
    val themes: List<String> = emptyList(),
    val difficulty: Int = 1,
    val rating: Int = 1200,
    val objective: String,
    /**
     * One or more verified solutions. Each solution alternates sides and starts
     * with the player's move. Multiple entries allow different first moves.
     */
    val solutions: List<PuzzleSolutionDto> = emptyList(),
    val hints: List<String> = emptyList(),
    val explanation: ExplanationDto,
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED"
)

@Serializable
data class PuzzleSolutionDto(
    val moves: List<String> = emptyList(),
    val note: String = ""
)

@Serializable
data class EndgamePracticeDto(
    val id: String,
    val version: Int = 1,
    val title: String,
    val fen: String,
    val sideToMove: String = "WHITE",
    val objective: String,
    val conceptIds: List<String> = emptyList(),
    val difficulty: Int = 1,
    val enginePreset: String = "club",
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED"
)


@Serializable
data class OpeningDto(
    val id: String,
    val version: Int = 1,
    val name: String,
    val eco: String = "",
    val moves: List<String> = emptyList(),
    val structure: String = "",
    val plans: List<String> = emptyList(),
    val ideas: List<String> = emptyList(),
    val difficulty: Int = 1,
    val provenance: String = "",
    val reviewStatus: String = "REVIEWED"
)
