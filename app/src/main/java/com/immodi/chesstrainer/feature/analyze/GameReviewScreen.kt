package com.immodi.chesstrainer.feature.analyze

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.immodi.chesstrainer.core.analysis.StoredMoment
import com.immodi.chesstrainer.core.chess.BoardArrow
import com.immodi.chesstrainer.core.engine.EngineState
import com.immodi.chesstrainer.ui.components.AnalysisProgressStrip
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.EngineLinesPanel
import com.immodi.chesstrainer.ui.components.MoveListPanel
import com.immodi.chesstrainer.ui.components.SectionCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameReviewScreen(
    container: AppContainer,
    gameId: String,
    onBack: () -> Unit
) {
    val vm: GameReviewViewModel = viewModel(factory = viewModelFactory {
        initializer { GameReviewViewModel(container, gameId) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var exportName by remember { mutableStateOf("game.pgn") }
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-chess-pgn")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = container.gameRepository.exportToUri(gameId, uri)
                snackbar.showSnackbar(if (result.isSuccess) "PGN exported." else "Export failed.")
            }
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Game review")
                        state.game?.let {
                            Text(
                                "${it.white} – ${it.black}",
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
                    IconButton(onClick = vm::markCurrent) {
                        Icon(
                            if (state.currentPly in state.markedPlies) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Mark position"
                        )
                    }
                    IconButton(onClick = {
                        noteText = state.annotations[state.currentPly] ?: ""
                        showNoteDialog = true
                    }) {
                        Icon(Icons.Filled.EditNote, contentDescription = "Add note")
                    }
                    IconButton(onClick = {
                        exportName = "chess_trainer_${System.currentTimeMillis()}.pgn"
                        exportLauncher.launch(exportName)
                    }) {
                        Icon(Icons.Filled.IosShare, contentDescription = "Export PGN")
                    }
                    IconButton(onClick = vm::flip) {
                        Icon(Icons.Filled.FlipCameraAndroid, contentDescription = "Flip board")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (state.error != null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(state.error ?: "Could not load game")
            }
            return@Scaffold
        }
        if (state.game == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading game…")
            }
            return@Scaffold
        }

        val position = container.chessRules.position(state.currentFen)
        val liveBestMove = state.live?.bestMoveUci
        val arrows = if (liveBestMove != null && !state.exploring) {
            listOf(
                BoardArrow(liveBestMove.take(2), liveBestMove.drop(2).take(2))
            )
        } else emptyList()

        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BoardWithControls(
                    position = position,
                    orientation = state.orientation,
                    boardTheme = state.settings.boardTheme,
                    pieceTheme = state.settings.pieceTheme,
                    showCoordinates = state.settings.showCoordinates,
                    lastMove = state.lastMove,
                    arrows = arrows,
                    highlightedSquares = if (state.currentPly in state.markedPlies) {
                        listOfNotNull(position.kingSquare(position.sideToMove)).toSet()
                    } else emptySet(),
                    canInteract = true,
                    moveLabel = if (state.exploring) {
                        "Exploration · ${state.explore.size} move(s)"
                    } else {
                        "Move ${state.currentPly} / ${state.mainline.size}"
                    },
                    onMove = vm::exploreMove,
                    onFirst = vm::goToStart,
                    onPrevious = {
                        if (state.exploring) vm.undoExplore() else vm.previous()
                    },
                    onRedo = if (state.exploring) vm::redoExplore else null,
                    onNext = { if (!state.exploring) vm.next() },
                    onLast = vm::goToEnd,
                    onFlip = vm::flip
                )
            }

            state.annotations[state.currentPly]?.takeIf { it.isNotBlank() }?.let { note ->
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Your note", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            if (state.exploring) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Exploring a variation. The saved game is unchanged.",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = vm::backToGame) {
                                Icon(Icons.Filled.Close, contentDescription = "Back to game")
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Moves") {
                    MoveListPanel(
                        moves = state.mainline,
                        currentPly = state.currentPly,
                        classifications = state.report?.moments
                            ?.mapNotNull { m -> m.classification?.let { m.ply to it } }
                            ?.toMap() ?: emptyMap(),
                        onSelectPly = vm::goToPly
                    )
                    if (state.siblings.size > 1) {
                        Text(
                            "Alternative line",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.siblings.size) { index ->
                                val node = state.siblings[index]
                                ConceptChip(
                                    "${index + 1}. ${node.move?.san ?: node.move?.uci ?: "..."}",
                                    selected = index == state.siblingIndex,
                                    modifier = Modifier
                                        .padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard {
                    EngineLinesPanel(
                        lines = state.live?.lines ?: emptyList(),
                        sideToMove = position.sideToMove,
                        depth = state.live?.depth ?: 0,
                        engineName = (container.engine.state.value as? EngineState.Ready)?.name ?: "Stockfish",
                        searching = state.liveSearching,
                        onStop = vm::stopLive
                    )
                }
            }

            if (state.analysisRunning) {
                item {
                    SectionCard(title = "Reviewing the whole game") {
                        AnalysisProgressStrip(
                            label = state.progress?.phase ?: "Preparing engine…",
                            progress = state.progress?.fraction
                        )
                        Text(
                            "Screening every move, then re-checking the most instructive positions at a deeper search. You can cancel at any time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = vm::cancelAnalysis) { Text("Cancel analysis") }
                    }
                }
            } else if (state.report == null) {
                item {
                    SectionCard(
                        title = "Instructive game review",
                        subtitle = "A small set of positions, not a verdict on every move."
                    ) {
                        Text(
                            "The review screens each move, checks the played continuation, and only reports moments with a legal, concrete difference. A large evaluation swing alone is not enough to call a move a blunder.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = vm::runAnalysis) { Text("Analyze this game") }
                    }
                }
            } else {
                val report = state.report!!
                item {
                    SectionCard(title = "Review summary") {
                        Text(report.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Engine: ${report.engineName} · depth ${report.depth} · ${report.screenedPlies} plies screened",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = vm::runAnalysis) {
                            Text("Re-run analysis")
                        }
                        if (report.moments.isEmpty()) {
                            Text(
                                "No moment met the evidence threshold. That is a valid result; the app will not invent a mistake.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (report.moments.isNotEmpty()) {
                    item {
                        SectionCard(title = "Moments worth reviewing") {
                            report.moments.forEach { moment ->
                                MomentRow(
                                    moment = moment,
                                    onClick = { vm.selectMoment(moment) }
                                )
                            }
                        }
                    }
                }
            }

            state.selectedMoment?.let { moment ->
                item {
                    MomentExplanationCard(
                        moment = moment,
                        onBack = vm::dismissMoment
                    )
                }
            }
        }
    }

    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Position note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("What do you want to remember here?") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setNote(noteText)
                    showNoteDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MomentRow(moment: StoredMoment, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Move ${moment.ply}", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(8.dp))
                Text(moment.playedSan, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                moment.classification?.let {
                    Text(
                        it.lowercase().replace('_', ' '),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Text(
                moment.headline.ifBlank { "Position worth examining" },
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun MomentExplanationCard(moment: StoredMoment, onBack: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Move ${moment.ply} · ${moment.playedSan}",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.Close, contentDescription = "Close explanation")
            }
        }
        moment.classification?.let {
            Text(
                it.lowercase().replace('_', ' '),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error
            )
        }
        if (moment.whatChanged.isNotBlank()) {
            ExplanationRow("What changed", moment.whatChanged)
        }
        if (moment.overlooked.isNotBlank()) {
            ExplanationRow("What you may have overlooked", moment.overlooked)
        }
        if (moment.whyItMatters.isNotBlank()) {
            ExplanationRow("Why it matters", moment.whyItMatters)
        }
        if (moment.alternative.isNotBlank()) {
            ExplanationRow("A stronger idea", moment.alternative)
        }
        if (moment.remember.isNotBlank()) {
            ExplanationRow("Remember", moment.remember)
        }
        if (moment.bestLineSan.isNotEmpty()) {
            ExplanationRow("Verified line", moment.bestLineSan.joinToString(" "))
        }
        if (moment.playedContinuationSan.isNotEmpty()) {
            ExplanationRow("Consequence", moment.playedContinuationSan.joinToString(" "))
        }
        Text(
            "Confidence: ${moment.confidence.lowercase().replace('_', ' ')}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (moment.conceptIds.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(moment.conceptIds) { id -> ConceptChip(id.replace('-', ' ')) }
            }
        }
    }
}

@Composable
private fun ExplanationRow(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodyMedium)
    }
}
