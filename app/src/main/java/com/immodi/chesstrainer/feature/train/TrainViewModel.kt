package com.immodi.chesstrainer.feature.train

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.EndgamePracticeDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.ExerciseType
import com.immodi.chesstrainer.core.content.typeEnum
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TrainUiState(
    val loading: Boolean = true,
    val exercises: List<ExerciseDto> = emptyList(),
    val allExercises: List<ExerciseDto> = emptyList(),
    val concepts: Map<String, ConceptDto> = emptyMap(),
    val endgames: List<EndgamePracticeDto> = emptyList(),
    val attempts: Map<String, List<TrainingAttemptEntity>> = emptyMap(),
    val filter: ExerciseType? = null,
    val recommendedId: String? = null
)

class TrainViewModel(private val container: AppContainer) : ViewModel() {
    private val filter = MutableStateFlow<ExerciseType?>(null)
    private val _state = MutableStateFlow(TrainUiState())
    val state: StateFlow<TrainUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.contentRepository.observeExercises(),
                container.contentRepository.observeConcepts(),
                container.progressRepository.observeAllAttempts(),
                container.contentRepository.observeEndgames(),
                filter
            ) { exercises, concepts, attempts, endgames, selected ->
                val grouped = attempts.groupBy { it.exerciseId }
                val filtered = if (selected == null) exercises else exercises.filter { it.typeEnum == selected }
                val recommended = exercises.firstOrNull { ex ->
                    grouped[ex.id].isNullOrEmpty()
                } ?: exercises.firstOrNull()
                TrainUiState(
                    loading = exercises.isEmpty() && concepts.isEmpty(),
                    exercises = filtered,
                    allExercises = exercises,
                    concepts = concepts.associateBy { it.id },
                    endgames = endgames,
                    attempts = grouped,
                    filter = selected,
                    recommendedId = recommended?.id
                )
            }.collect { _state.value = it }
        }
    }

    fun setFilter(type: ExerciseType?) {
        filter.value = type
    }
}
