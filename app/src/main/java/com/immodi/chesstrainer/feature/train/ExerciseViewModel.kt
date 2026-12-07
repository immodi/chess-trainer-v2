package com.immodi.chesstrainer.feature.train

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.training.ExerciseRunner
import com.immodi.chesstrainer.core.training.TrainingState
import com.immodi.chesstrainer.data.repository.AttemptResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExerciseUiState(
    val loading: Boolean = true,
    val exercise: ExerciseDto? = null,
    val training: TrainingState? = null,
    val concepts: List<ConceptDto> = emptyList(),
    val error: String? = null,
    val saved: Boolean = false,
    val savedScore: Double? = null
) {
    val isReview: Boolean get() = training?.isReview == true
}

class ExerciseViewModel(
    private val container: AppContainer,
    private val exerciseId: String,
    private val isTransfer: Boolean
) : ViewModel() {
    private val _state = MutableStateFlow(ExerciseUiState())
    val state: StateFlow<ExerciseUiState> = _state.asStateFlow()

    private var runner: ExerciseRunner? = null
    private var saveJobStarted = false

    init {
        viewModelScope.launch {
            runCatching {
                val exercise = container.contentRepository.exercise(exerciseId)
                    ?: error("Exercise not found")
                val concepts = exercise.conceptIds.mapNotNull { container.contentRepository.concept(it) }
                exercise to concepts
            }.onSuccess { (exercise, concepts) ->
                val created = ExerciseRunner(container.chessRules, exercise)
                runner = created
                _state.value = ExerciseUiState(
                    loading = false,
                    exercise = exercise,
                    training = created.state.value,
                    concepts = concepts
                )
                viewModelScope.launch {
                    created.state.collect { training ->
                        _state.value = _state.value.copy(training = training)
                        if (training.isReview && !saveJobStarted) {
                            saveJobStarted = true
                            saveAttempt(created, exercise)
                        }
                    }
                }
            }.onFailure {
                _state.value = ExerciseUiState(false, error = it.message)
            }
        }
    }

    private suspend fun saveAttempt(runner: ExerciseRunner, exercise: ExerciseDto) {
        val outcome = runner.outcome()
        val training = runner.state.value
        container.progressRepository.finishAttempt(
            attemptId = runner.attemptId,
            exercise = exercise,
            playerMoves = outcome.playedMoves,
            candidateMoves = outcome.candidates,
            hintsUsed = outcome.hintsUsed,
            result = AttemptResult(
                outcome = outcome.outcome,
                score = outcome.score,
                hintsUsed = outcome.hintsUsed
            ),
            evidenceSource = if (isTransfer) "TRANSFER" else "EXERCISE"
        )
        _state.value = _state.value.copy(saved = true, savedScore = outcome.score)
    }

    fun playMove(from: String, to: String, promotion: Char?) {
        val current = _state.value.training ?: return
        val active = runner ?: return
        if (current.phase == com.immodi.chesstrainer.core.training.TrainingPhase.CALCULATE) {
            active.extendLine(from, to, promotion)
        } else {
            active.playMove(from, to, promotion)
        }
    }

    fun toggleCandidate(uci: String) {
        runner?.toggleCandidate(uci)
    }

    fun commitCandidate(uci: String) {
        runner?.commitCandidate(uci)
    }

    fun checkCalculation() {
        runner?.checkCalculation()
    }

    fun undo() {
        runner?.undoLineMove()
    }

    fun hint() {
        runner?.requestHint()
    }

    fun revealSolution() {
        runner?.revealSolution()
    }

    fun skip() {
        runner?.skip()
    }

    fun reset() {
        saveJobStarted = true
        runner?.reset()
    }

    fun transferId(): String? = _state.value.exercise?.transferIds?.firstOrNull()

    val transfer: Boolean get() = isTransfer
}
