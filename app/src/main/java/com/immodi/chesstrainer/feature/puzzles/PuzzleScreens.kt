package com.immodi.chesstrainer.feature.puzzles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.training.PuzzleStatus
import com.immodi.chesstrainer.data.repository.UserSettings
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.DifficultyDots
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.PageHeader
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.ui.components.StatTile
import com.immodi.chesstrainer.ui.components.scoreColor

@Composable
fun PuzzleListScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val vm: PuzzleListViewModel = viewModel(factory = viewModelFactory {
        initializer { PuzzleListViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeader(
                title = "Puzzles",
                subtitle = "A small, curated set. Find the idea, calculate the reply, then explain why it works."
            )
        }
        state.daily?.let { daily ->
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "DAILY PUZZLE",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                        )
                        Text(daily.title, style = MaterialTheme.typography.headlineSmall)
                        Text(daily.objective, style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { onNavigate("puzzles/${daily.id}") }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Solve today's puzzle")
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("${state.solvedPuzzles}", "puzzles solved", Modifier.weight(1f))
                StatTile("${state.totalAttempts}", "attempts", Modifier.weight(1f))
                StatTile("${state.allPuzzles.size}", "in set", Modifier.weight(1f))
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = state.difficultyFilter == null, onClick = { vm.setDifficulty(null) }, label = { Text("All") }) }
                items(listOf(1, 2, 3)) { level ->
                    FilterChip(
                        selected = state.difficultyFilter == level,
                        onClick = { vm.setDifficulty(level) },
                        label = { Text(listOf("Easy", "Medium", "Hard")[level - 1]) }
                    )
                }
            }
        }
        if (state.puzzles.isEmpty() && !state.loading) {
            item { EmptyState("No puzzles in this filter", "Try another difficulty or the daily puzzle.") }
        }
        items(state.puzzles) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                onClick = { onNavigate("puzzles/${item.puzzle.id}") }
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (item.solved) Icons.Filled.CheckCircle else Icons.Filled.Extension,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = if (item.solved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(item.puzzle.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        DifficultyDots(item.puzzle.difficulty)
                    }
                    Text(
                        item.puzzle.objective,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(item.puzzle.themes.take(3)) { theme ->
                            ConceptChip(state.concepts[theme]?.name ?: theme.replace('-', ' '))
                        }
                    }
                    Text(
                        when {
                            item.attempts.isEmpty() -> "New"
                            item.solved -> "Solved · best ${(item.bestScore * 100).toInt()}%"
                            else -> "Attempted ${item.attempts.size} time(s)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PuzzleScreen(
    container: AppContainer,
    puzzleId: String,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val vm: PuzzleViewModel = viewModel(factory = viewModelFactory {
        initializer { PuzzleViewModel(container, puzzleId) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val training = state.training

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Puzzle")
                        state.puzzle?.let {
                            Text(
                                it.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = vm::hint, enabled = training?.canInteract == true) {
                        Icon(Icons.Filled.Lightbulb, contentDescription = "Hint")
                    }
                    IconButton(onClick = vm::reveal, enabled = training?.canInteract == true) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Show solution")
                    }
                }
            )
        }
    ) { padding ->
        if (state.error != null) {
            EmptyState("Could not load puzzle", state.error ?: "Unknown error", Modifier.padding(padding))
            return@Scaffold
        }
        val puzzle = state.puzzle
        if (puzzle == null || training == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading puzzle…")
            }
            return@Scaffold
        }
        val position = container.chessRules.position(training.fen)
        val orientation = ChessSide.fromFenLetter(if (puzzle.sideToMove.startsWith("B", true)) "b" else "w")
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BoardWithControls(
                    position = position,
                    orientation = orientation,
                    boardTheme = settings.boardTheme,
                    pieceTheme = settings.pieceTheme,
                    showCoordinates = settings.showCoordinates,
                    canInteract = training.canInteract,
                    showControls = false,
                    moveLabel = when (training.status) {
                        PuzzleStatus.PLAYER_TURN -> "Your move"
                        PuzzleStatus.SOLVED -> "Solved"
                        PuzzleStatus.FAILED -> "Not the puzzle move"
                        PuzzleStatus.REVEALED -> "Solution shown"
                    },
                    onMove = vm::playMove
                )
            }
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Difficulty ${puzzle.difficulty} · rating ${puzzle.rating}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.weight(1f))
                        DifficultyDots(puzzle.difficulty)
                    }
                    Text(puzzle.objective, style = MaterialTheme.typography.bodyLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.concepts.map { it.name }) { ConceptChip(it) }
                    }
                    training.message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (training.status == PuzzleStatus.FAILED) {
                                MaterialTheme.colorScheme.error
                            } else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (training.lineSan.isNotEmpty()) {
                        Text(
                            "Line: ${training.lineSan.joinToString(" ")}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            training.hintText?.let { hint ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Hint ${training.hintsUsed}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(hint, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (training.isTerminal) {
                item {
                    SectionCard(
                        title = when (training.status) {
                            PuzzleStatus.SOLVED -> "Solved"
                            PuzzleStatus.REVEALED -> "Solution"
                            else -> "Not quite"
                        }
                    ) {
                        Text(
                            "Score ${(state.score * 100).toInt()}% · ${if (state.saved) "attempt saved" else "saving…"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = scoreColor(state.score.toFloat())
                        )
                        Text(puzzle.explanation.summary, style = MaterialTheme.typography.bodyLarge)
                        puzzle.explanation.points.forEach { point ->
                            Text(point.fact, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(point.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (puzzle.explanation.lesson.isNotBlank()) {
                            Text("Remember", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(puzzle.explanation.lesson, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = vm::reset) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                            Button(onClick = onBack) { Text("Back to puzzles") }
                        }
                    }
                }
            }
        }
    }
}
