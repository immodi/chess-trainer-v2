package com.immodi.chesstrainer.feature.puzzles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.PuzzleDto
import com.immodi.chesstrainer.core.training.PuzzleRunner
import com.immodi.chesstrainer.core.training.PuzzleState
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate

data class PuzzleItem(
    val puzzle: PuzzleDto,
    val attempts: List<TrainingAttemptEntity>
) {
    val solvedCount: Int get() = attempts.count { it.outcome == "SOLVED" }
    val bestScore: Double get() = attempts.maxOfOrNull { it.score } ?: 0.0
    val solved: Boolean get() = solvedCount > 0
}

data class PuzzleListUiState(
    val loading: Boolean = true,
    val puzzles: List<PuzzleItem> = emptyList(),
    val allPuzzles: List<PuzzleItem> = emptyList(),
    val concepts: Map<String, ConceptDto> = emptyMap(),
    val daily: PuzzleDto? = null,
    val difficultyFilter: Int? = null,
    val solvedPuzzles: Int = 0,
    val totalAttempts: Int = 0
)

class PuzzleListViewModel(private val container: AppContainer) : ViewModel() {
    private val filter = MutableStateFlow<Int?>(null)
    private val _state = MutableStateFlow(PuzzleListUiState())
    val state: StateFlow<PuzzleListUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.contentRepository.observePuzzles(),
                container.contentRepository.observeConcepts(),
                container.progressRepository.observeAllAttempts(),
                filter
            ) { puzzles, concepts, attempts, difficulty ->
                val byId = attempts.filter { it.exerciseId.startsWith("puzzle:") }
                    .groupBy { it.exerciseId.removePrefix("puzzle:") }
                val items = puzzles.map { puzzle -> PuzzleItem(puzzle, byId[puzzle.id].orEmpty()) }
                val dailyIndex = if (items.isEmpty()) 0 else
                    (LocalDate.now().dayOfYear - 1).mod(items.size)
                PuzzleListUiState(
                    loading = puzzles.isEmpty() && concepts.isEmpty(),
                    puzzles = if (difficulty == null) items else items.filter { it.puzzle.difficulty == difficulty },
                    allPuzzles = items,
                    concepts = concepts.associateBy { it.id },
                    daily = items.getOrNull(dailyIndex)?.puzzle,
                    difficultyFilter = difficulty,
                    solvedPuzzles = items.count { it.solved },
                    totalAttempts = byId.values.sumOf { it.size }
                )
            }.collect { _state.value = it }
        }
    }

    fun setDifficulty(value: Int?) {
        filter.value = value
    }
}

data class PuzzleUiState(
    val loading: Boolean = true,
    val puzzle: PuzzleDto? = null,
    val concepts: List<ConceptDto> = emptyList(),
    val training: PuzzleState? = null,
    val saved: Boolean = false,
    val score: Double = 0.0,
    val error: String? = null
)

class PuzzleViewModel(
    private val container: AppContainer,
    private val puzzleId: String
) : ViewModel() {
    private val _state = MutableStateFlow(PuzzleUiState())
    val state: StateFlow<PuzzleUiState> = _state.asStateFlow()

    private var runner: PuzzleRunner? = null
    private var savedAttemptId: String? = null

    init {
        viewModelScope.launch {
            runCatching {
                val puzzle = container.contentRepository.puzzle(puzzleId)
                    ?: error("Puzzle not found")
                val concepts = puzzle.themes.mapNotNull { container.contentRepository.concept(it) }
                puzzle to concepts
            }.onSuccess { (puzzle, concepts) ->
                val created = PuzzleRunner(container.chessRules, puzzle)
                runner = created
                _state.value = PuzzleUiState(
                    loading = false,
                    puzzle = puzzle,
                    concepts = concepts,
                    training = created.state.value
                )
                viewModelScope.launch {
                    created.state.collect { training ->
                        _state.value = _state.value.copy(training = training)
                        if (training.isTerminal && savedAttemptId != training.attemptId) {
                            savedAttemptId = training.attemptId
                            save(created)
                        }
                    }
                }
            }.onFailure {
                _state.value = PuzzleUiState(loading = false, error = it.message)
            }
        }
    }

    private suspend fun save(runner: PuzzleRunner) {
        val puzzle = _state.value.puzzle ?: return
        val outcome = runner.outcome()
        container.progressRepository.recordPuzzleAttempt(puzzle, outcome)
        _state.value = _state.value.copy(saved = true, score = outcome.score)
    }

    fun playMove(from: String, to: String, promotion: Char?) {
        runner?.playMove(from, to, promotion)
    }

    fun hint() {
        runner?.requestHint()
    }

    fun reveal() {
        runner?.revealSolution()
    }

    fun reset() {
        savedAttemptId = null
        _state.value = _state.value.copy(saved = false, score = 0.0)
        runner?.reset()
    }
}
