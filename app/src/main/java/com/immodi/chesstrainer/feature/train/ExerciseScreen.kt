package com.immodi.chesstrainer.feature.train

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.content.ExerciseType
import com.immodi.chesstrainer.core.content.typeEnum
import com.immodi.chesstrainer.core.training.TrainingPhase
import com.immodi.chesstrainer.data.repository.UserSettings
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.DifficultyDots
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.ui.components.scoreColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseScreen(
    container: AppContainer,
    exerciseId: String,
    isTransfer: Boolean,
    settings: UserSettings,
    onBack: () -> Unit,
    onTransfer: (String) -> Unit,
    onDone: () -> Unit
) {
    val vm: ExerciseViewModel = viewModel(factory = viewModelFactory {
        initializer { ExerciseViewModel(container, exerciseId, isTransfer) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val training = state.training

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (isTransfer) "Transfer exercise" else "Guided position")
                        if (state.exercise != null) {
                            Text(
                                state.exercise!!.title,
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
                    IconButton(onClick = vm::hint, enabled = training?.isReview == false) {
                        Icon(Icons.Filled.Lightbulb, contentDescription = "Hint")
                    }
                    IconButton(onClick = vm::revealSolution, enabled = training?.isReview == false) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Show solution")
                    }
                    IconButton(onClick = vm::skip, enabled = training?.isReview == false) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Skip exercise")
                    }
                }
            )
        }
    ) { padding ->
        if (state.error != null) {
            EmptyState(
                "Could not load exercise",
                state.error ?: "Unknown error",
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }
        if (state.exercise == null || training == null) {
            Text("Loading position…", modifier = Modifier.padding(padding).padding(24.dp))
            return@Scaffold
        }

        val exercise = state.exercise!!
        val position = container.chessRules.position(training.fen)
        val boardOrientation = remember(exercise.fen) {
            container.chessRules.position(exercise.fen).sideToMove
        }
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BoardWithControls(
                    position = position,
                    orientation = boardOrientation,
                    boardTheme = settings.boardTheme,
                    pieceTheme = settings.pieceTheme,
                    showCoordinates = settings.showCoordinates,
                    lastMove = training.lastMove,
                    canInteract = !training.isReview,
                    showControls = false,
                    moveLabel = when {
                        training.lineSan.isNotEmpty() -> training.lineSan.takeLast(3).joinToString(" ")
                        position.isCheck -> "Check"
                        else -> "${position.sideToMove.displayName()} to move"
                    },
                    onMove = vm::playMove
                )
            }

            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            typeLabel(exercise.typeEnum),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.weight(1f))
                        DifficultyDots(exercise.difficulty)
                    }
                    Text(exercise.objective, style = MaterialTheme.typography.bodyLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.concepts.map { it.name }) { ConceptChip(it) }
                    }
                    Text(
                        phasePrompt(training.phase),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (training.phase == TrainingPhase.CANDIDATES) {
                item {
                    SectionCard(
                        title = "Candidate moves",
                        subtitle = "Select up to three moves you would seriously consider."
                    ) {
                        if (training.candidates.isEmpty()) {
                            Text(
                                "Tap pieces on the board to add candidates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(training.candidates) { candidate ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            Text(
                                                candidate.move.display(),
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            OutlinedButton(onClick = { vm.commitCandidate(candidate.move.uci) }) {
                                                Text("Choose")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (training.phase == TrainingPhase.CALCULATE) {
                item {
                    SectionCard(
                        title = "Calculate the continuation",
                        subtitle = "Enter both sides' moves. Include the opponent's strongest reply."
                    ) {
                        if (training.lineSan.size <= 1) {
                            Text(
                                "You found the first move. Now show what happens next.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                training.lineSan.joinToString(" "),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = vm::undo, enabled = training.line.size > 1) {
                                Text("Undo")
                            }
                            Button(onClick = vm::checkCalculation) {
                                Text("Check line")
                            }
                        }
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
                            Text(
                                "Hint ${training.hintsUsed}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(hint, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            training.feedback?.let { feedback ->
                item {
                    ReviewCard(
                        feedback = feedback,
                        saved = state.saved,
                        isTransfer = isTransfer,
                        hasTransfer = vm.transferId() != null,
                        onRetry = vm::reset,
                        onTransfer = {
                            vm.transferId()?.let(onTransfer)
                        },
                        onDone = onDone
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    feedback: com.immodi.chesstrainer.core.training.TrainingFeedback,
    saved: Boolean,
    isTransfer: Boolean,
    hasTransfer: Boolean,
    onRetry: () -> Unit,
    onTransfer: () -> Unit,
    onDone: () -> Unit
) {
    SectionCard(
        title = if (feedback.correct) "You found the idea" else "Review the position"
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "${(feedback.score * 100).toInt()}%",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = scoreColor(feedback.score.toFloat())
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(feedback.headline, style = MaterialTheme.typography.titleMedium)
        }
        if (saved) {
            Text(
                "Attempt saved. Your progress uses evidence over time, not one result.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FeedbackBlock("What changed", feedback.whatChanged)
        FeedbackBlock("What you may have overlooked", feedback.overlooked)
        FeedbackBlock("Why it matters", feedback.explanation.lesson.ifBlank { feedback.explanation.summary })
        FeedbackBlock(
            if (feedback.correct) "Verified idea" else "A stronger idea",
            buildString {
                append("Accepted: ")
                append(feedback.acceptedMoves.joinToString(", ").ifBlank { "—" })
                feedback.opponentReply?.let { append(". Check the opponent's reply: $it") }
            }
        )
        FeedbackBlock("Remember", feedback.explanation.summary)
        if (feedback.conceptNames.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(feedback.conceptNames) { ConceptChip(it) }
            }
        }
        Text(
            "Confidence: curated instruction (reviewed content)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRetry) { Text(if (isTransfer) "Try again" else "Retry") }
            if (hasTransfer) {
                Button(onClick = onTransfer) { Text("Test the transfer") }
            } else {
                Button(onClick = onDone) { Text("Back to Train") }
            }
        }
    }
}

@Composable
private fun FeedbackBlock(title: String, body: String) {
    if (body.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun phasePrompt(phase: TrainingPhase): String = when (phase) {
    TrainingPhase.OBSERVE -> "Find the move, then check what the opponent would do about it."
    TrainingPhase.CANDIDATES -> "Select candidates first. A good process is more than one move."
    TrainingPhase.CALCULATE -> "Calculate the continuation and the opponent's best reply."
    TrainingPhase.REVIEW -> "Compare your decision with the verified explanation."
    TrainingPhase.COMPLETE -> "Session complete."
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
