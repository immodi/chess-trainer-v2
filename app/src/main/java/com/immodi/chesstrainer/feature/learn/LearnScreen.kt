package com.immodi.chesstrainer.feature.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.content.LessonDto
import com.immodi.chesstrainer.core.content.LessonSectionDto
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.PageHeader
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.data.repository.BoardTheme
import com.immodi.chesstrainer.data.repository.PieceTheme
import com.immodi.chesstrainer.data.repository.UserSettings

@Composable
fun LearnScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val vm: LearnViewModel = viewModel(factory = viewModelFactory {
        initializer { LearnViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeader(
                title = "Learn",
                subtitle = "Concepts, examples, and the plans behind them."
            )
        }
        item {
            Card(
                onClick = { onNavigate("openings") },
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Opening explorer", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Structures, typical plans, and a saved repertoire. Learn the position, not just the move order.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
        item {
            SectionCard(
                title = "How to study a lesson",
                subtitle = "Read the idea, play through the example, then answer the question before revealing it."
            ) {
                Text(
                    "The goal is not to memorize a move. It is to recognize the position feature that makes the move work.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (state.lessons.isEmpty() && !state.loading) {
            item { EmptyState("No lessons found", "The installed curriculum could not be loaded.") }
        }
        items(state.lessons) { lesson ->
            LessonCard(lesson, state.concepts, onClick = { onNavigate("learn/${lesson.id}") })
        }
    }
}

@Composable
private fun LessonCard(
    lesson: LessonDto,
    concepts: Map<String, com.immodi.chesstrainer.core.content.ConceptDto>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        onClick = onClick
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(lesson.title, style = MaterialTheme.typography.titleLarge)
            Text(
                lesson.objective,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(lesson.relatedConcepts.take(4)) { id ->
                    ConceptChip(concepts[id]?.name ?: id.replace('-', ' '))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${lesson.sections.size} sections",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonDetailScreen(
    container: AppContainer,
    lessonId: String,
    settings: UserSettings,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val vm: LessonDetailViewModel = viewModel(factory = viewModelFactory {
        initializer { LessonDetailViewModel(container, lessonId) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.lesson?.title ?: "Lesson") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.lesson == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (state.error != null) {
                    EmptyState("Lesson unavailable", state.error ?: "Unknown error")
                } else {
                    Text("Loading lesson…")
                }
            }
            return@Scaffold
        }
        val lesson = state.lesson ?: return@Scaffold
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(lesson.objective, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(lesson.relatedConcepts.take(5)) { id ->
                        ConceptChip(state.concepts[id]?.name ?: id.replace('-', ' '))
                    }
                }
            }
            items(lesson.sections) { section ->
                LessonSectionCard(
                    section = section,
                    container = container,
                    settings = settings
                )
            }
            state.practiceExercise?.let { exercise ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Practice this idea", style = MaterialTheme.typography.titleLarge)
                            Text(
                                exercise.objective,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = { onNavigate("train/exercise/${exercise.id}") }
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Start exercise")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonSectionCard(
    section: LessonSectionDto,
    container: AppContainer,
    settings: UserSettings
) {
    SectionCard(title = section.title) {
        Text(section.body, style = MaterialTheme.typography.bodyLarge)
        if (section.fen != null) {
            LessonBoard(
                container = container,
                section = section,
                settings = settings
            )
        }
        if (section.question != null && section.answer != null) {
            var revealed by remember(section.title) { mutableIntStateOf(0) }
            if (revealed == 0) {
                Button(onClick = { revealed = 1 }) { Text("Reveal answer") }
            } else {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    )
                ) {
                    Text(
                        section.answer,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonBoard(
    container: AppContainer,
    section: LessonSectionDto,
    settings: UserSettings
) {
    val rules = container.chessRules
    val startFen = section.fen ?: return
    val frames = remember(startFen, section.line) {
        val result = mutableListOf<Pair<ChessMove?, String>>(null to startFen)
        var current = startFen
        for (san in section.line) {
            val move = rules.applySan(current, san) ?: break
            current = rules.applyUci(current, move.uci)?.fen ?: break
            result += move.copy(san = san) to current
        }
        result
    }
    var ply by remember(startFen) { mutableIntStateOf(0) }
    val index = ply.coerceIn(0, frames.lastIndex)
    val position = rules.position(frames[index].second)
    val lastMove = frames[index].first
    BoardWithControls(
        position = position,
        orientation = ChessSide.WHITE,
        boardTheme = settings.boardTheme,
        pieceTheme = settings.pieceTheme,
        showCoordinates = settings.showCoordinates,
        lastMove = lastMove,
        highlightedSquares = if (index == 0) section.highlights.toSet() else emptySet(),
        canInteract = false,
        showControls = frames.size > 1,
        moveLabel = when {
            index == 0 -> "Start"
            else -> "${section.line.getOrNull(index - 1) ?: lastMove?.display()} · ${index}/${frames.lastIndex}"
        },
        onFirst = { ply = 0 },
        onPrevious = { if (ply > 0) ply-- },
        onNext = { if (ply < frames.lastIndex) ply++ },
        onLast = { ply = frames.lastIndex }
    )
}
