package com.immodi.chesstrainer.feature.diagnostic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class DiagnosticItem(
    val exercise: ExerciseDto,
    val attempts: List<TrainingAttemptEntity>
) {
    val completed: Boolean get() = attempts.any { it.completedAt != null }
    val bestScore: Double get() = attempts.maxOfOrNull { it.score } ?: 0.0
}

data class DiagnosticUiState(
    val loading: Boolean = true,
    val items: List<DiagnosticItem> = emptyList(),
    val completedCount: Int = 0
)

class DiagnosticViewModel(private val container: AppContainer) : ViewModel() {
    private val ids = listOf(
        "candidate-fork",
        "fork-queen",
        "pin-win",
        "defense-luft",
        "opening-develop",
        "endgame-key-squares"
    )
    private val _state = MutableStateFlow(DiagnosticUiState())
    val state: StateFlow<DiagnosticUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val exercises = container.contentRepository.exercises(ids)
            val ordered = ids.mapNotNull { id -> exercises.firstOrNull { it.id == id } }
            container.progressRepository.observeAllAttempts().map { attempts ->
                val items = ordered.map { exercise ->
                    DiagnosticItem(
                        exercise = exercise,
                        attempts = attempts.filter { it.exerciseId == exercise.id }
                    )
                }
                DiagnosticUiState(
                    loading = false,
                    items = items,
                    completedCount = items.count { it.completed }
                )
            }.collect { _state.value = it }
        }
    }
}
