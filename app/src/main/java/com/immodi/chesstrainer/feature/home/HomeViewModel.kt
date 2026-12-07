package com.immodi.chesstrainer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ConceptDto
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.data.local.GameEntity
import com.immodi.chesstrainer.data.local.TrainingAttemptEntity
import com.immodi.chesstrainer.data.local.UserConceptProgressEntity
import com.immodi.chesstrainer.data.repository.MasteryState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalTime

data class Recommendation(
    val title: String,
    val reason: String,
    val actionLabel: String,
    val route: String
)

data class PriorityItem(
    val conceptId: String,
    val name: String,
    val mastery: MasteryState,
    val confidence: Double,
    val evidenceCount: Int
)

data class RecentConcept(
    val conceptId: String,
    val name: String,
    val mastery: MasteryState
)

data class HomeUiState(
    val loading: Boolean = true,
    val greeting: String = "Welcome back",
    val recommendation: Recommendation? = null,
    val priorities: List<PriorityItem> = emptyList(),
    val recentConcepts: List<RecentConcept> = emptyList(),
    val recentGames: List<GameEntity> = emptyList(),
    val weeklySessions: Int = 0,
    val reviewedGames: Int = 0,
    val developingConcepts: Int = 0,
    val reliableConcepts: Int = 0
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                container.progressRepository.observeProgress(),
                container.gameRepository.observeRecent(6),
                container.contentRepository.observeExercises(),
                container.contentRepository.observeConcepts(),
                container.progressRepository.observeAllAttempts()
            ) { progress, games, exercises, concepts, attempts ->
                build(progress, games, exercises, concepts, attempts)
            }.collect { _state.value = it }
        }
    }

    private fun build(
        progress: List<UserConceptProgressEntity>,
        games: List<GameEntity>,
        exercises: List<ExerciseDto>,
        concepts: List<ConceptDto>,
        attempts: List<TrainingAttemptEntity>
    ): HomeUiState {
        val conceptById = concepts.associateBy { it.id }
        val progressView = progress.map { p ->
            PriorityItem(
                conceptId = p.conceptId,
                name = conceptById[p.conceptId]?.name ?: p.conceptId.replace('-', ' '),
                mastery = runCatching { MasteryState.valueOf(p.mastery) }.getOrDefault(MasteryState.UNSEEN),
                confidence = p.confidence,
                evidenceCount = p.evidenceCount
            )
        }
        val priorities = progressView.sortedWith(
            compareBy<PriorityItem> { masteryRank(it.mastery) }
                .thenBy { it.confidence }
        ).take(3)
        val recentConcepts = progress.sortedByDescending { it.lastPracticedAt ?: 0 }
            .take(4)
            .mapNotNull { p ->
                conceptById[p.conceptId]?.let {
                    RecentConcept(
                        conceptId = p.conceptId,
                        name = it.name,
                        mastery = runCatching { MasteryState.valueOf(p.mastery) }
                            .getOrDefault(MasteryState.UNSEEN)
                    )
                }
            }

        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24 * 60 * 60 * 1000
        val weekly = attempts.count { (it.completedAt ?: 0) >= weekAgo }
        val reviewed = games.count { it.analysisStatus == "COMPLETE" }
        val developing = progress.count {
            it.mastery == MasteryState.DEVELOPING.name || it.mastery == MasteryState.LEARNING.name
        }
        val reliable = progress.count {
            it.mastery == MasteryState.RELIABLE.name || it.mastery == MasteryState.DEMONSTRATED_IN_GAMES.name
        }

        val unreviewedGame = games.firstOrNull { it.analysisStatus != "COMPLETE" }
        val due = progress.filter { (it.nextReviewAt ?: Long.MAX_VALUE) <= now }
            .minByOrNull { it.confidence }
        val weakest = progress.minWithOrNull(
            compareBy<UserConceptProgressEntity> {
                masteryRank(runCatching { MasteryState.valueOf(it.mastery) }.getOrDefault(MasteryState.UNSEEN))
            }.thenBy { it.confidence }
        )
        val target = due ?: weakest
        val targetConcept = target?.let { conceptById[it.conceptId] }
        val targetExercise = exercises.firstOrNull { ex ->
            targetConcept != null && targetConcept.id in ex.conceptIds
        } ?: exercises.firstOrNull()

        val recommendation = when {
            unreviewedGame != null && unreviewedGame.source == "IMPORTED" -> Recommendation(
                title = "Review your latest imported game",
                reason = "${unreviewedGame.white} – ${unreviewedGame.black} has not been reviewed yet. " +
                    "A short review will show whether a recurring idea is costing you.",
                actionLabel = "Open game",
                route = "analyze/game/${unreviewedGame.id}"
            )
            targetConcept != null && targetExercise != null -> Recommendation(
                title = "Work on ${targetConcept.name.lowercase()}",
                reason = when {
                    (target?.nextReviewAt ?: Long.MAX_VALUE) <= now ->
                        "This idea is due for review. You have ${target?.evidenceCount ?: 0} recorded observations."
                    (target?.evidenceCount ?: 0) == 0 ->
                        "A short guided position will introduce this idea and give the coach evidence to work with."
                    else -> {
                        val count = target?.evidenceCount ?: 0
                        "Across $count observation${if (count == 1) "" else "s"}, this is one of your least settled skills. " +
                            "The next step is a new position, not the same one again."
                    }
                },
                actionLabel = "Start exercise",
                route = "train/exercise/${targetExercise.id}"
            )
            targetExercise != null -> Recommendation(
                title = "Start with a guided position",
                reason = "A short exercise is the quickest way to give the coach evidence about how you evaluate and calculate.",
                actionLabel = "Start exercise",
                route = "train/exercise/${targetExercise.id}"
            )
            else -> null
        }

        return HomeUiState(
            loading = false,
            greeting = greetingForNow(),
            recommendation = recommendation,
            priorities = priorities,
            recentConcepts = recentConcepts,
            recentGames = games.take(3),
            weeklySessions = weekly,
            reviewedGames = reviewed,
            developingConcepts = developing,
            reliableConcepts = reliable
        )
    }

    private fun masteryRank(state: MasteryState): Int = when (state) {
        MasteryState.UNSEEN -> 0
        MasteryState.LEARNING -> 1
        MasteryState.DEVELOPING -> 2
        MasteryState.RELIABLE -> 3
        MasteryState.DEMONSTRATED_IN_GAMES -> 4
    }

    private fun greetingForNow(): String {
        val hour = LocalTime.now().hour
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
}
