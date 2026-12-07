package com.immodi.chesstrainer.feature.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.content.ExerciseDto
import com.immodi.chesstrainer.core.content.ExerciseType
import com.immodi.chesstrainer.core.content.typeEnum
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.DifficultyDots
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.PageHeader
import com.immodi.chesstrainer.ui.components.SectionCard

@Composable
fun TrainScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val vm: TrainViewModel = viewModel(factory = viewModelFactory {
        initializer { TrainViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeader(
                title = "Train",
                subtitle = "Guided positions that make you explain, calculate, and decide."
            )
        }

        val recommended = state.allExercises.firstOrNull { it.id == state.recommendedId }
        if (recommended != null) {
            item {
                Card(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "SUGGESTED NEXT",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                        )
                        Text(recommended.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            recommended.objective,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = { onNavigate("train/exercise/${recommended.id}") }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start")
                        }
                    }
                }
            }
        }

        item {
            Card(
                onClick = { onNavigate("diagnostic") },
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Short diagnostic assessment", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Six positions across tactics, calculation, defense, positional play, and endgames. Not an Elo estimate.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (state.endgames.isNotEmpty()) {
            item {
                SectionCard(
                    title = "Endgame practice",
                    subtitle = "Play a curated ending against Stockfish and review the result."
                ) {
                    state.endgames.forEach { endgame ->
                        Card(
                            onClick = {
                                onNavigate(
                                    "play/position?fen=${Uri.encode(endgame.fen)}&label=${Uri.encode(endgame.title)}"
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(endgame.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    DifficultyDots(endgame.difficulty)
                                }
                                Text(
                                    endgame.objective,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip("All", state.filter == null) { vm.setFilter(null) }
                }
                items(filterTypes) { type ->
                    FilterChip(typeLabel(type), state.filter == type) { vm.setFilter(type) }
                }
            }
        }

        if (state.loading && state.allExercises.isEmpty()) {
            item {
                Text(
                    "Loading exercises…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (state.exercises.isEmpty()) {
            item { EmptyState("No exercises in this filter", "Try another category or start from the recommended session.") }
        }

        items(state.exercises) { exercise ->
            ExerciseCard(
                exercise = exercise,
                conceptNames = exercise.conceptIds.mapNotNull { state.concepts[it]?.name },
                lastScore = state.attempts[exercise.id]?.firstOrNull()?.score,
                onClick = { onNavigate("train/exercise/${exercise.id}") }
            )
        }
    }
}

private val filterTypes = listOf(
    ExerciseType.CANDIDATE_MOVES,
    ExerciseType.TACTICAL_RECOGNITION,
    ExerciseType.CALCULATION,
    ExerciseType.DEFENSE,
    ExerciseType.POSITIONAL_DECISION,
    ExerciseType.ENDGAME_PRACTICE
)

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) }
    )
}

@Composable
private fun ExerciseCard(
    exercise: ExerciseDto,
    conceptNames: List<String>,
    lastScore: Double?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = onClick
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    typeLabel(exercise.typeEnum),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.weight(1f))
                DifficultyDots(exercise.difficulty)
            }
            Text(exercise.title, style = MaterialTheme.typography.titleLarge)
            Text(
                exercise.objective,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(conceptNames.take(3)) { ConceptChip(it) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        lastScore == null -> "New"
                        lastScore >= 0.8 -> "Completed · ${(lastScore * 100).toInt()}%"
                        else -> "Last attempt ${(lastScore * 100).toInt()}%"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = "Start ${exercise.title}",
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun typeLabel(type: ExerciseType): String = when (type) {
    ExerciseType.TACTICAL_RECOGNITION -> "Tactics"
    ExerciseType.CALCULATION -> "Calculation"
    ExerciseType.DEFENSE -> "Defense"
    ExerciseType.POSITIONAL_DECISION -> "Positional"
    ExerciseType.ENDGAME_PRACTICE -> "Endgame"
    ExerciseType.CANDIDATE_MOVES -> "Candidates"
    ExerciseType.GUIDED_POSITION -> "Guided"
    ExerciseType.PLAY_FROM_POSITION -> "Play"
}
