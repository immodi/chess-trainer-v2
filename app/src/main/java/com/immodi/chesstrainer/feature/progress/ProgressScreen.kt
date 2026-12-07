package com.immodi.chesstrainer.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.data.repository.MasteryState
import com.immodi.chesstrainer.ui.components.ConfidenceRow
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.MasteryBadge
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.ui.components.StatTile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val vm: ProgressViewModel = viewModel(factory = viewModelFactory {
        initializer { ProgressViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Progress") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "Separate abilities, not a single invented rating.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("${state.completedAttempts}", "sessions", Modifier.weight(1f))
                    StatTile("${state.reliableCount}", "reliable", Modifier.weight(1f))
                    StatTile("${state.reviewedGames}", "games", Modifier.weight(1f))
                }
            }
            item {
                SectionCard(title = "Skill profile", subtitle = "Confidence grows with repeated, varied evidence.") {
                    if (state.skills.all { it.evidenceCount == 0 }) {
                        EmptyState(
                            "No evidence yet",
                            "Complete a guided exercise or review a game to begin the profile."
                        )
                    } else {
                        state.skills.take(14).forEach { skill ->
                            SkillRowView(skill, onPractice = {
                                skill.practiceExerciseId?.let { onNavigate("train/exercise/$it") }
                            })
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Recent attempts") {
                    if (state.attempts.isEmpty()) {
                        Text(
                            "No attempts recorded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.attempts.forEach { attempt ->
                            AttemptRow(attempt, state.exerciseTitles[attempt.exerciseId])
                        }
                    }
                }
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("What the states mean", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Learning: introduced, inconsistent. Developing: often recognized with support. " +
                                "Reliable: varied positions without much help. In games: also seen in your own reviews.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkillRowView(skill: SkillRow, onPractice: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(skill.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                MasteryBadge(skill.mastery)
            }
            Text(
                "${skill.evidenceCount} observation${if (skill.evidenceCount == 1) "" else "s"} · ${skill.correctCount} correct" +
                    (skill.nextReviewAt?.let { " · review ${formatDate(it)}" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ConfidenceRow(skill.confidence)
            if (skill.practiceExerciseId != null && skill.mastery != MasteryState.RELIABLE &&
                skill.mastery != MasteryState.DEMONSTRATED_IN_GAMES
            ) {
                Button(onClick = onPractice) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.width(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Practice")
                }
            }
        }
    }
}

@Composable
private fun AttemptRow(attempt: com.immodi.chesstrainer.data.local.TrainingAttemptEntity, title: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title ?: attempt.exerciseId, style = MaterialTheme.typography.bodyMedium)
            Text(
                listOfNotNull(
                    attempt.outcome.lowercase(),
                    "${(attempt.score * 100).toInt()}%",
                    "hints ${attempt.hintsUsed}"
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        attempt.completedAt?.let {
            Text(formatDate(it), style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun formatDate(epoch: Long): String =
    SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(epoch))
