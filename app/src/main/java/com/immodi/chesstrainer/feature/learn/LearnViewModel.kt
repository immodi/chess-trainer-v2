package com.immodi.chesstrainer.feature.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.LessonDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class LearnUiState(
    val loading: Boolean = true,
    val lessons: List<LessonDto> = emptyList(),
    val concepts: Map<String, ConceptDto> = emptyMap()
)

class LearnViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(LearnUiState())
    val state: StateFlow<LearnUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.contentRepository.observeLessons(),
                container.contentRepository.observeConcepts()
            ) { lessons, concepts ->
                LearnUiState(false, lessons, concepts.associateBy { it.id })
            }.collect { _state.value = it }
        }
    }
}

data class LessonDetailUiState(
    val loading: Boolean = true,
    val lesson: LessonDto? = null,
    val concepts: Map<String, ConceptDto> = emptyMap(),
    val practiceExercise: ExerciseDto? = null,
    val error: String? = null
)

class LessonDetailViewModel(
    private val container: AppContainer,
    private val lessonId: String
) : ViewModel() {
    private val _state = MutableStateFlow(LessonDetailUiState())
    val state: StateFlow<LessonDetailUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching {
                val lesson = container.contentRepository.lesson(lessonId)
                    ?: error("Lesson not found")
                val concepts = container.contentRepository.observeConcepts()
                val exercises = container.contentRepository.observeExercises()
                val (conceptMap, allExercises) = combine(concepts, exercises) { c, e ->
                    c.associateBy { it.id } to e
                }.first()
                val practice = allExercises.firstOrNull { ex ->
                    ex.conceptIds.any { it in lesson.relatedConcepts || it in lesson.prerequisites }
                } ?: allExercises.firstOrNull { ex ->
                    lesson.sections.any { section -> section.body.contains(ex.title, ignoreCase = true) }
                }
                LessonDetailUiState(false, lesson, conceptMap, practice)
            }.onSuccess { _state.value = it }
                .onFailure { _state.value = LessonDetailUiState(false, error = it.message) }
        }
    }
}
