package com.immodi.chesstrainer.core.content

import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.START_FEN

enum class ExerciseType {
    GUIDED_POSITION,
    CANDIDATE_MOVES,
    CALCULATION,
    TACTICAL_RECOGNITION,
    DEFENSE,
    POSITIONAL_DECISION,
    ENDGAME_PRACTICE,
    PLAY_FROM_POSITION;

    companion object {
        fun from(value: String): ExerciseType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GUIDED_POSITION
    }
}

val ExerciseDto.typeEnum: ExerciseType get() = ExerciseType.from(type)
val ExerciseDto.side: ChessSide get() = ChessSide.fromFenLetter(if (sideToMove.startsWith("B", true)) "b" else "w")

class ContentValidator(private val rules: ChessRules) {

    fun validate(curriculum: CurriculumDto): List<String> {
        val errors = mutableListOf<String>()
        val conceptIds = curriculum.concepts.map { it.id }.toSet()
        val exerciseIds = curriculum.exercises.map { it.id }.toSet()

        if (curriculum.concepts.map { it.id }.size != conceptIds.size) {
            errors += "Duplicate concept ids"
        }
        if (curriculum.exercises.map { it.id }.size != exerciseIds.size) {
            errors += "Duplicate exercise ids"
        }
        if (curriculum.puzzles.map { it.id }.size != curriculum.puzzles.distinctBy { it.id }.size) {
            errors += "Duplicate puzzle ids"
        }
        if (curriculum.endgames.map { it.id }.size != curriculum.endgames.distinctBy { it.id }.size) {
            errors += "Duplicate endgame ids"
        }
        if (curriculum.openings.map { it.id }.size != curriculum.openings.distinctBy { it.id }.size) {
            errors += "Duplicate opening ids"
        }
        if (curriculum.lessons.map { it.id }.size != curriculum.lessons.distinctBy { it.id }.size) {
            errors += "Duplicate lesson ids"
        }

        for (concept in curriculum.concepts) {
            if (concept.id.isBlank()) errors += "Concept with blank id"
            for (prereq in concept.prerequisites) {
                if (prereq !in conceptIds) errors += "Concept ${concept.id} has unknown prerequisite $prereq"
            }
            for (related in concept.related) {
                if (related !in conceptIds) errors += "Concept ${concept.id} has unknown related concept $related"
            }
        }

        for (lesson in curriculum.lessons) {
            for (prereq in lesson.prerequisites) {
                if (prereq !in conceptIds) errors += "Lesson ${lesson.id} has unknown prerequisite $prereq"
            }
            for (concept in lesson.relatedConcepts) {
                if (concept !in conceptIds) errors += "Lesson ${lesson.id} has unknown concept $concept"
            }
            for (section in lesson.sections) {
                val fen = section.fen ?: continue
                if (!rules.isValidFen(fen)) {
                    errors += "Lesson ${lesson.id}, section '${section.title}': invalid FEN"
                    continue
                }
                var current = fen
                for ((index, san) in section.line.withIndex()) {
                    val move = rules.applySan(current, san)
                    if (move == null) {
                        errors += "Lesson ${lesson.id}, section '${section.title}': illegal move $san at line index $index"
                        break
                    }
                    current = rules.applyUci(current, move.uci)?.fen ?: break
                }
                for (square in section.highlights) {
                    if (!square.matches(Regex("[a-h][1-8]"))) {
                        errors += "Lesson ${lesson.id}, section '${section.title}': bad highlight $square"
                    }
                }
            }
        }

        for (opening in curriculum.openings) {
            val label = "Opening ${opening.id}"
            if (opening.name.isBlank()) errors += "$label: blank name"
            var current = START_FEN
            for ((index, san) in opening.moves.withIndex()) {
                val move = rules.applySan(current, san)
                if (move == null) {
                    errors += "$label: illegal opening move '$san' at index $index"
                    break
                }
                current = rules.applyUci(current, move.uci)?.fen ?: break
            }
        }

        for (puzzle in curriculum.puzzles) {
            val label = "Puzzle ${puzzle.id}"
            if (!rules.isValidFen(puzzle.fen)) {
                errors += "$label: invalid FEN"
                continue
            }
            val position = rules.position(puzzle.fen)
            if (puzzle.sideToMove.startsWith("B", true) && position.sideToMove != ChessSide.BLACK) {
                errors += "$label: sideToMove says Black but FEN says ${position.sideToMove}"
            }
            if (puzzle.sideToMove.startsWith("W", true) && position.sideToMove != ChessSide.WHITE) {
                errors += "$label: sideToMove says White but FEN says ${position.sideToMove}"
            }
            if (puzzle.solutions.isEmpty()) errors += "$label: no solution"
            for (theme in puzzle.themes) {
                if (theme !in conceptIds) errors += "$label: unknown theme $theme"
            }
            for (solution in puzzle.solutions) {
                if (solution.moves.isEmpty()) {
                    errors += "$label: empty solution"
                    continue
                }
                var current = puzzle.fen
                for ((index, san) in solution.moves.withIndex()) {
                    val move = rules.applySan(current, san)
                    if (move == null) {
                        errors += "$label: illegal solution move '$san' at index $index"
                        break
                    }
                    current = rules.applyUci(current, move.uci)?.fen ?: break
                }
            }
            if (puzzle.hints.isEmpty()) errors += "$label: no hints"
            if (puzzle.explanation.summary.isBlank()) errors += "$label: no explanation"
        }

        for (endgame in curriculum.endgames) {
            val label = "Endgame ${endgame.id}"
            if (!rules.isValidFen(endgame.fen)) {
                errors += "$label: invalid FEN"
                continue
            }
            val position = rules.position(endgame.fen)
            if (endgame.sideToMove.startsWith("B", true) && position.sideToMove != ChessSide.BLACK) {
                errors += "$label: sideToMove says Black but FEN says ${position.sideToMove}"
            }
            if (endgame.sideToMove.startsWith("W", true) && position.sideToMove != ChessSide.WHITE) {
                errors += "$label: sideToMove says White but FEN says ${position.sideToMove}"
            }
            for (concept in endgame.conceptIds) {
                if (concept !in conceptIds) errors += "$label: unknown concept $concept"
            }
        }

        for (exercise in curriculum.exercises) {
            val label = "Exercise ${exercise.id}"
            if (!rules.isValidFen(exercise.fen)) {
                errors += "$label: invalid FEN"
                continue
            }
            val position = rules.position(exercise.fen)
            if (exercise.sideToMove.startsWith("B", true) && position.sideToMove != ChessSide.BLACK) {
                errors += "$label: sideToMove says Black but FEN says ${position.sideToMove}"
            }
            if (exercise.sideToMove.startsWith("W", true) && position.sideToMove != ChessSide.WHITE) {
                errors += "$label: sideToMove says White but FEN says ${position.sideToMove}"
            }
            if (exercise.acceptedMoves.isEmpty() && exercise.typeEnum !in setOf(
                    ExerciseType.POSITIONAL_DECISION, ExerciseType.PLAY_FROM_POSITION, ExerciseType.ENDGAME_PRACTICE
                )
            ) {
                errors += "$label: no accepted moves"
            }
            for (concept in exercise.conceptIds) {
                if (concept !in conceptIds) errors += "$label: unknown concept $concept"
            }
            for (transfer in exercise.transferIds) {
                if (transfer !in exerciseIds) errors += "$label: unknown transfer exercise $transfer"
            }
            for (accepted in exercise.acceptedMoves) {
                val first = rules.applySan(exercise.fen, accepted.move)
                if (first == null) {
                    errors += "$label: accepted move '${accepted.move}' is illegal"
                    continue
                }
                var current = rules.applyUci(exercise.fen, first.uci)?.fen
                if (current == null) {
                    errors += "$label: accepted move '${accepted.move}' cannot be replayed"
                    continue
                }
                for ((index, san) in accepted.continuation.withIndex()) {
                    val currentFen = current ?: break
                    val continuation = rules.applySan(currentFen, san)
                    if (continuation == null) {
                        errors += "$label: illegal continuation '$san' after ${accepted.move} at index $index"
                        break
                    }
                    current = rules.applyUci(currentFen, continuation.uci)?.fen ?: break
                }
                for (reply in accepted.opponentReplies) {
                    val replyMove = rules.applySan(
                        rules.applyUci(exercise.fen, first.uci)?.fen ?: exercise.fen,
                        reply
                    )
                    if (replyMove == null) {
                        errors += "$label: opponent reply '$reply' is illegal after ${accepted.move}"
                    }
                }
            }
            for (rejected in exercise.rejectedMoves) {
                val first = rules.applySan(exercise.fen, rejected.move)
                if (first == null) {
                    errors += "$label: rejected move '${rejected.move}' is illegal"
                    continue
                }
                var current = rules.applyUci(exercise.fen, first.uci)?.fen
                for ((index, san) in rejected.refutation.withIndex()) {
                    if (current == null) break
                    val move = rules.applySan(current, san)
                    if (move == null) {
                        errors += "$label: illegal refutation '$san' after ${rejected.move} at index $index"
                        break
                    }
                    current = rules.applyUci(current, move.uci)?.fen
                }
            }
            if (exercise.hints.isEmpty() && exercise.typeEnum != ExerciseType.PLAY_FROM_POSITION) {
                errors += "$label: no progressive hints"
            }
            if (exercise.explanation.summary.isBlank()) {
                errors += "$label: explanation has no summary"
            }
            for (point in exercise.explanation.points) {
                if (point.fact.isBlank() || point.detail.isBlank()) {
                    errors += "$label: explanation point is incomplete"
                }
            }
        }
        return errors
    }
}
