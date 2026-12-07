package com.immodi.chesstrainer.feature.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import com.immodi.chesstrainer.data.repository.MasteryState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class SkillRow(
    val conceptId: String,
    val name: String,
    val mastery: MasteryState,
    val confidence: Double,
    val evidenceCount: Int,
    val correctCount: Int,
    val nextReviewAt: Long?,
    val practiceExerciseId: String?
)

data class ProgressUiState(
    val loading: Boolean = true,
    val skills: List<SkillRow> = emptyList(),
    val attempts: List<TrainingAttemptEntity> = emptyList(),
    val exerciseTitles: Map<String, String> = emptyMap(),
    val completedAttempts: Int = 0,
    val reliableCount: Int = 0,
    val reviewedGames: Int = 0,
    val averageConfidence: Double = 0.0
)

class ProgressViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ProgressUiState())
    val state: StateFlow<ProgressUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val contentFlow = kotlinx.coroutines.flow.combine(
                container.contentRepository.observeExercises(),
                container.contentRepository.observePuzzles()
            ) { exercises, puzzles -> exercises to puzzles }
            combine(
                container.progressRepository.observeProgress(),
                container.contentRepository.observeConcepts(),
                contentFlow,
                container.progressRepository.observeAllAttempts(),
                container.gameRepository.observeGames()
            ) { progress, concepts, content, attempts, games ->
                val (exercises, puzzles) = content
                val conceptById = concepts.associateBy { it.id }
                val skills = concepts.map { concept ->
                    val p = progress.firstOrNull { it.conceptId == concept.id }
                    SkillRow(
                        conceptId = concept.id,
                        name = concept.name,
                        mastery = runCatching {
                            MasteryState.valueOf(p?.mastery ?: MasteryState.UNSEEN.name)
                        }.getOrDefault(MasteryState.UNSEEN),
                        confidence = p?.confidence ?: 0.0,
                        evidenceCount = p?.evidenceCount ?: 0,
                        correctCount = p?.correctCount ?: 0,
                        nextReviewAt = p?.nextReviewAt,
                        practiceExerciseId = exercises.firstOrNull { concept.id in it.conceptIds }?.id
                    )
                }.sortedWith(
                    compareBy<SkillRow> { masteryRank(it.mastery) }
                        .thenByDescending { it.evidenceCount }
                        .thenBy { it.name }
                )
                ProgressUiState(
                    loading = false,
                    skills = skills,
                    attempts = attempts.take(12),
                    exerciseTitles = exercises.associate { it.id to it.title } +
                        puzzles.associate { "puzzle:${it.id}" to "Puzzle: ${it.title}" },
                    completedAttempts = attempts.count { it.completedAt != null },
                    reliableCount = progress.count {
                        it.mastery == MasteryState.RELIABLE.name ||
                            it.mastery == MasteryState.DEMONSTRATED_IN_GAMES.name
                    },
                    reviewedGames = games.count { it.analysisStatus == "COMPLETE" },
                    averageConfidence = progress.filter { it.evidenceCount > 0 }
                        .map { it.confidence }
                        .takeIf { it.isNotEmpty() }
                        ?.average() ?: 0.0
                )
            }.collect { _state.value = it }
        }
    }

    private fun masteryRank(state: MasteryState): Int = when (state) {
        MasteryState.UNSEEN -> 0
        MasteryState.LEARNING -> 1
        MasteryState.DEVELOPING -> 2
        MasteryState.RELIABLE -> 3
        MasteryState.DEMONSTRATED_IN_GAMES -> 4
    }
}
