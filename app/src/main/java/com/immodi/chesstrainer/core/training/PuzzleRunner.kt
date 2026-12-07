package com.immodi.chesstrainer.core.training

import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.content.PuzzleDto
import com.immodi.chesstrainer.core.content.PuzzleSolutionDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

enum class PuzzleStatus {
    PLAYER_TURN,
    SOLVED,
    FAILED,
    REVEALED
}

data class PuzzleState(
    val puzzle: PuzzleDto,
    val fen: String,
    val lineSan: List<String> = emptyList(),
    val lineUci: List<String> = emptyList(),
    val status: PuzzleStatus = PuzzleStatus.PLAYER_TURN,
    val hintsUsed: Int = 0,
    val hintText: String? = null,
    val message: String? = null,
    val opponentReplySan: String? = null,
    val solutionIndex: Int = 0,
    val selectedSolution: Int = 0,
    val attemptId: String = UUID.randomUUID().toString()
) {
    val isTerminal: Boolean
        get() = status == PuzzleStatus.SOLVED ||
            status == PuzzleStatus.FAILED ||
            status == PuzzleStatus.REVEALED
    val canInteract: Boolean get() = status == PuzzleStatus.PLAYER_TURN
}

class PuzzleRunner(
    private val rules: ChessRules,
    val puzzle: PuzzleDto
) {
    private val _state = MutableStateFlow(
        PuzzleState(puzzle = puzzle, fen = puzzle.fen)
    )
    val state: StateFlow<PuzzleState> = _state.asStateFlow()

    fun playMove(from: String, to: String, promotion: Char? = null): Boolean {
        val state = _state.value
        if (!state.canInteract) return false
        val position = rules.position(state.fen)
        val move = position.findMove(from, to, promotion) ?: return false
        val san = rules.toSan(state.fen, move.uci) ?: move.uci

        val solution = if (state.lineSan.isEmpty()) {
            puzzle.solutions.firstOrNull { solution ->
                solution.moves.firstOrNull()?.let { first ->
                    matches(first, san, move.uci)
                } == true
            }
        } else {
            puzzle.solutions.getOrNull(state.selectedSolution)
        }
        if (solution == null) {
            fail("That move is legal, but it is not the puzzle's forcing idea.", state)
            return true
        }
        val expected = solution.moves.getOrNull(state.solutionIndex)
            ?: return finishSolved(state)
        if (!matches(expected, san, move.uci)) {
            fail("That is not the puzzle move. The key idea starts with ${solution.moves.first()}.", state)
            return true
        }
        return applyAndContinue(state, solution, move, san, state.solutionIndex)
    }

    private fun applyAndContinue(
        state: PuzzleState,
        solution: PuzzleSolutionDto,
        move: ChessMove,
        san: String,
        index: Int
    ): Boolean {
        val after = rules.applyUci(state.fen, move.uci) ?: return false
        var nextFen = after.fen
        val lineSan = state.lineSan + san
        val lineUci = state.lineUci + move.uci
        var cursor = index + 1
        var opponentSan: String? = null
        var opponentUci: String? = null
        if (cursor < solution.moves.size) {
            val replySan = solution.moves[cursor]
            val reply = rules.applySan(nextFen, replySan)
            if (reply == null) {
                fail("The stored puzzle line is invalid. Please report this puzzle.", state)
                return true
            }
            val replyAfter = rules.applyUci(nextFen, reply.uci) ?: return false
            opponentSan = replySan
            opponentUci = reply.uci
            nextFen = replyAfter.fen
            cursor++
        }
        val status = if (cursor >= solution.moves.size) PuzzleStatus.SOLVED else PuzzleStatus.PLAYER_TURN
        _state.value = state.copy(
            fen = nextFen,
            lineSan = lineSan + listOfNotNull(opponentSan),
            lineUci = lineUci + listOfNotNull(opponentUci),
            status = status,
            solutionIndex = cursor,
            selectedSolution = if (state.lineSan.isEmpty()) {
                puzzle.solutions.indexOf(solution).coerceAtLeast(0)
            } else state.selectedSolution,
            opponentReplySan = opponentSan,
            message = if (status == PuzzleStatus.SOLVED) {
                "Solved."
            } else if (opponentSan != null) {
                "Correct. The opponent replies $opponentSan — find the next move."
            } else {
                "Correct."
            }
        )
        return true
    }

    private fun finishSolved(state: PuzzleState): Boolean {
        _state.value = state.copy(status = PuzzleStatus.SOLVED, message = "Solved.")
        return true
    }

    private fun fail(message: String, state: PuzzleState) {
        _state.value = state.copy(
            status = PuzzleStatus.FAILED,
            message = message
        )
    }

    fun requestHint() {
        val state = _state.value
        if (state.isTerminal) return
        val index = state.hintsUsed
        val text = puzzle.hints.getOrNull(index)
            ?: "The key move starts with ${puzzle.solutions.firstOrNull()?.moves?.firstOrNull() ?: "the forcing move"}."
        _state.value = state.copy(
            hintsUsed = state.hintsUsed + 1,
            hintText = text
        )
    }

    fun revealSolution() {
        val state = _state.value
        if (state.isTerminal) return
        val solution = puzzle.solutions.getOrNull(state.selectedSolution)
            ?: puzzle.solutions.firstOrNull()
            ?: return
        var fen = state.fen
        val sans = mutableListOf<String>()
        val ucis = mutableListOf<String>()
        for (san in solution.moves.drop(state.solutionIndex)) {
            val move = rules.applySan(fen, san) ?: break
            sans += san
            ucis += move.uci
            fen = rules.applyUci(fen, move.uci)?.fen ?: break
        }
        _state.value = state.copy(
            fen = fen,
            lineSan = state.lineSan + sans,
            lineUci = state.lineUci + ucis,
            status = PuzzleStatus.REVEALED,
            solutionIndex = solution.moves.size,
            message = "Solution: ${solution.moves.joinToString(" ")}"
        )
    }

    fun reset() {
        _state.value = PuzzleState(
            puzzle = puzzle,
            fen = puzzle.fen,
            attemptId = UUID.randomUUID().toString()
        )
    }

    fun outcome(): PuzzleOutcome {
        val state = _state.value
        val score = when (state.status) {
            PuzzleStatus.SOLVED -> (1.0 - state.hintsUsed * 0.1).coerceAtLeast(0.3)
            PuzzleStatus.REVEALED -> 0.2
            else -> 0.0
        }
        return PuzzleOutcome(
            solved = state.status == PuzzleStatus.SOLVED,
            revealed = state.status == PuzzleStatus.REVEALED,
            score = score,
            hintsUsed = state.hintsUsed,
            moves = state.lineSan
        )
    }

    private fun matches(expectedSan: String, playedSan: String, playedUci: String): Boolean {
        val expectedMove = rules.applySan(_state.value.fen, expectedSan)
        if (expectedMove != null) return expectedMove.uci == playedUci
        return normalize(expectedSan) == normalize(playedSan)
    }

    private fun normalize(san: String): String =
        san.replace('0', 'O').replace(Regex("[+#!?]+$"), "").lowercase()
}

data class PuzzleOutcome(
    val solved: Boolean,
    val revealed: Boolean,
    val score: Double,
    val hintsUsed: Int,
    val moves: List<String>
)
