package com.immodi.chesstrainer.core.content

import com.immodi.chesstrainer.core.chess.ChesslibRules
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ContentValidationTest {
    private val rules = ChesslibRules()
    private val curriculum: CurriculumDto = run {
        val file = File("src/main/assets/content/curriculum.json")
        assertTrue("curriculum asset is missing: ${file.absolutePath}", file.exists())
        Json { ignoreUnknownKeys = true }
            .decodeFromString(CurriculumDto.serializer(), file.readText())
    }

    @Test
    fun `every authored line is legal and every transfer exists`() {
        val errors = ContentValidator(rules).validate(curriculum)
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test
    fun `curriculum has the expected instructional breadth`() {
        assertTrue(curriculum.concepts.size >= 30)
        assertTrue(curriculum.lessons.size >= 4)
        assertTrue(curriculum.exercises.size >= 12)
        assertTrue(curriculum.puzzles.size >= 10)
        assertTrue(curriculum.endgames.size >= 3)
        assertTrue(curriculum.openings.size >= 6)
        assertTrue(curriculum.exercises.any { it.typeEnum == ExerciseType.DEFENSE })
        assertTrue(curriculum.exercises.any { it.typeEnum == ExerciseType.POSITIONAL_DECISION })
        assertTrue(curriculum.exercises.any { it.typeEnum == ExerciseType.TACTICAL_RECOGNITION })
        assertTrue(curriculum.exercises.any { it.typeEnum == ExerciseType.ENDGAME_PRACTICE })
    }

    @Test
    fun `every exercise has progressive hints and an explanation`() {
        curriculum.exercises.forEach { exercise ->
            assertTrue(exercise.id, exercise.hints.size >= 2)
            assertTrue(exercise.id, exercise.explanation.summary.isNotBlank())
            assertTrue(exercise.id, exercise.explanation.points.isNotEmpty())
            assertTrue(exercise.id, exercise.conceptIds.isNotEmpty())
            assertEquals(exercise.id, "REVIEWED", exercise.reviewStatus)
        }
    }

    @Test
    fun `every puzzle has a legal solution and every endgame has a valid position`() {
        curriculum.puzzles.forEach { puzzle ->
            assertTrue(puzzle.id, rules.isValidFen(puzzle.fen))
            assertTrue(puzzle.id, puzzle.solutions.isNotEmpty())
            puzzle.solutions.forEach { solution ->
                assertTrue(puzzle.id, solution.moves.isNotEmpty())
            }
        }
        curriculum.endgames.forEach { endgame ->
            assertTrue(endgame.id, rules.isValidFen(endgame.fen))
        }
        curriculum.openings.forEach { opening ->
            assertTrue(opening.id, opening.moves.isNotEmpty())
        }
    }

    @Test
    fun `accepted alternatives are legal from the starting position`() {
        curriculum.exercises.forEach { exercise ->
            exercise.acceptedMoves.forEach { accepted ->
                val move = rules.applySan(exercise.fen, accepted.move)
                assertTrue("${exercise.id}: ${accepted.move}", move != null)
            }
        }
    }
}
