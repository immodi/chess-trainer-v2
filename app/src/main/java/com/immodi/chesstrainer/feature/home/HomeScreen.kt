package com.immodi.chesstrainer.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.immodi.chesstrainer.data.local.GameEntity
import com.immodi.chesstrainer.data.repository.MasteryState
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.MasteryBadge
import com.immodi.chesstrainer.ui.components.PageHeader
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.ui.components.StatTile

@Composable
fun HomeScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val vm: HomeViewModel = viewModel(factory = viewModelFactory {
        initializer { HomeViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeader(
                title = state.greeting,
                subtitle = "What is the most useful thing to do next?"
            ) {
                IconButton(onClick = { onNavigate("progress") }) {
                    Icon(Icons.Filled.Insights, contentDescription = "Progress")
                }
                IconButton(onClick = { onNavigate("settings") }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
        }

        state.recommendation?.let { recommendation ->
            item {
                Card(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "TODAY'S FOCUS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            recommendation.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            recommendation.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = { onNavigate(recommendation.route) },
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(recommendation.actionLabel)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("${state.weeklySessions}", if (state.weeklySessions == 1) "session this week" else "sessions this week", Modifier.weight(1f))
                StatTile("${state.reliableConcepts}", if (state.reliableConcepts == 1) "reliable idea" else "reliable ideas", Modifier.weight(1f))
                StatTile("${state.reviewedGames}", if (state.reviewedGames == 1) "game reviewed" else "games reviewed", Modifier.weight(1f))
            }
        }

        item {
            SectionCard(
                title = "Learning priorities",
                subtitle = if (state.priorities.isEmpty()) {
                    "Practice a position and your priorities will appear here."
                } else {
                    "Based on recorded evidence, not a guessed rating."
                }
            ) {
                if (state.priorities.isEmpty()) {
                    EmptyState(
                        "No priorities yet",
                        "Complete a guided exercise to start building an evidence profile."
                    )
                } else {
                    state.priorities.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${item.evidenceCount} observation${if (item.evidenceCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MasteryBadge(item.mastery)
                        }
                    }
                    OutlinedButton(
                        onClick = { onNavigate("progress") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("See full progress")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        if (state.recentConcepts.isNotEmpty()) {
            item {
                SectionCard(title = "Recently practiced") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.recentConcepts) { concept ->
                            ConceptChip(
                                "${concept.name} · ${concept.mastery.name.lowercase()}"
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard(
                title = "Recent games",
                subtitle = if (state.recentGames.isEmpty()) "Import a PGN or play a game to begin." else null
            ) {
                if (state.recentGames.isEmpty()) {
                    EmptyState(
                        "No games yet",
                        "Analyze lets you import a PGN. Play lets you start a game against the engine."
                    )
                } else {
                    state.recentGames.forEach { game ->
                        GameRow(game, onClick = { onNavigate("analyze/game/${game.id}") })
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("A note on measurement", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Chess Trainer does not claim to calculate your Elo. It tracks separate skills and the evidence behind them, so a good or bad session never defines you.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun GameRow(game: GameEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${game.white} – ${game.black}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                listOfNotNull(game.result, game.date, game.source.lowercase()).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (game.analysisStatus == "COMPLETE") {
            ConceptChip("Reviewed")
        } else {
            OutlinedButton(onClick = onClick) { Text("Review") }
        }
    }
}
