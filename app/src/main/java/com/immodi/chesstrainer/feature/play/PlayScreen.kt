package com.immodi.chesstrainer.feature.play

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.data.repository.UserSettings
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.ConfidenceRow
import com.immodi.chesstrainer.ui.components.MoveListPanel
import com.immodi.chesstrainer.ui.components.PageHeader
import com.immodi.chesstrainer.ui.components.SectionCard
import com.immodi.chesstrainer.core.chess.GameNode

@Composable
fun PlayScreen(
    container: AppContainer,
    settings: UserSettings,
    onNavigate: (String) -> Unit,
    initialFen: String? = null,
    initialLabel: String? = null
) {
    val vm: PlayViewModel = viewModel(factory = viewModelFactory {
        initializer { PlayViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()

    when (state.phase) {
        PlayPhase.SETUP -> PlaySetup(
            state = state,
            settings = settings,
            initialFen = initialFen,
            initialLabel = initialLabel,
            isValidFen = container.chessRules::isValidFen,
            onColor = vm::setColor,
            onPreset = vm::setPreset,
            onTimeControl = vm::setTimeControl,
            onStart = vm::startGame,
            onStartFen = vm::startFromFen
        )
        PlayPhase.PLAYING, PlayPhase.FINISHED -> PlayGame(
            container = container,
            state = state,
            settings = settings,
            onMove = vm::playMove,
            onPause = vm::pause,
            onResign = vm::resign,
            onTakeback = vm::takeback,
            onRestart = vm::restart,
            onReview = { state.savedGameId?.let { onNavigate("analyze/game/$it") } }
        )
    }
}

@Composable
private fun PlaySetup(
    state: PlayUiState,
    settings: UserSettings,
    initialFen: String?,
    initialLabel: String?,
    isValidFen: (String) -> Boolean,
    onColor: (ColorChoice) -> Unit,
    onPreset: (EnginePreset) -> Unit,
    onTimeControl: (PlayTimeControl) -> Unit,
    onStart: () -> Unit,
    onStartFen: (String, String?) -> Unit
) {
    var fenText by androidx.compose.runtime.remember(initialFen) {
        androidx.compose.runtime.mutableStateOf(initialFen ?: "")
    }
    var fenError by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            PageHeader(
                title = "Play",
                subtitle = "A complete game against Stockfish, with a review waiting at the end."
            )
        }
        item {
            SectionCard(title = "Your side") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorChoice.entries.forEach { choice ->
                        androidx.compose.material3.FilterChip(
                            selected = state.colorChoice == choice,
                            onClick = { onColor(choice) },
                            label = { Text(choice.label) }
                        )
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Difficulty preset",
                subtitle = "These are engine strength presets, not an exact human rating."
            ) {
                EnginePresets.all.forEach { preset ->
                    Card(
                        onClick = { onPreset(preset) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (state.preset.id == preset.id) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(preset.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                preset.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionCard(
                title = "Start from a position",
                subtitle = initialLabel ?: "Optional: paste a FEN to play from a specific position."
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = fenText,
                    onValueChange = { fenText = it; fenError = null },
                    label = { Text("FEN") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    isError = fenError != null,
                    supportingText = { fenError?.let { Text(it) } }
                )
            }
        }
        item {
            SectionCard(title = "Time control") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlayTimeControl.entries) { control ->
                        androidx.compose.material3.FilterChip(
                            selected = state.timeControl == control,
                            onClick = { onTimeControl(control) },
                            label = { Text(control.label) }
                        )
                    }
                }
                Text(
                    "Untimed games are for practice; takebacks are allowed. Timed games use a simple clock.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Button(
                onClick = {
                    if (fenText.isBlank()) {
                        onStart()
                    } else if (!isValidFen(fenText.trim())) {
                        fenError = "This FEN is not a valid position."
                    } else {
                        onStartFen(fenText.trim(), initialLabel)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (fenText.isBlank()) "Start game" else "Start from position")
            }
        }
        item {
            Text(
                "Every completed game is saved locally and can be reviewed. Stockfish is bundled with the app and runs offline.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlayGame(
    container: AppContainer,
    state: PlayUiState,
    settings: UserSettings,
    onMove: (String, String, Char?) -> Unit,
    onPause: () -> Unit,
    onResign: () -> Unit,
    onTakeback: () -> Unit,
    onRestart: () -> Unit,
    onReview: () -> Unit
) {
    val position = container.chessRules.position(state.fen)
    val sideToMove = position.sideToMove
    val context = LocalContext.current
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        TextToSpeech(context) { status -> ttsReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }
    LaunchedEffect(state.lastMove?.uci, settings.moveAnnouncements, ttsReady) {
        val move = state.lastMove
        if (settings.moveAnnouncements && ttsReady && move != null) {
            tts.speak(move.display(), TextToSpeech.QUEUE_FLUSH, null, "move-${move.uci}")
        }
    }
    val canInteract = state.phase == PlayPhase.PLAYING &&
        !state.thinking && !state.paused && sideToMove == state.playerColor
    val moveNodes = state.moves.mapIndexed { index, move ->
        GameNode(move = move, fen = state.fen)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Play", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${state.preset.name} · ${state.timeControl.label} · you are ${state.playerColor.displayName().lowercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ConceptChip(if (state.thinking) "Thinking…" else if (state.paused) "Paused" else "Your move")
            }
        }

        if (state.timeControl.millis != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClockTile(
                        name = "White",
                        millis = state.whiteTimeMs,
                        active = sideToMove == ChessSide.WHITE && state.phase == PlayPhase.PLAYING,
                        modifier = Modifier.weight(1f)
                    )
                    ClockTile(
                        name = "Black",
                        millis = state.blackTimeMs,
                        active = sideToMove == ChessSide.BLACK && state.phase == PlayPhase.PLAYING,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        state.prompt?.let { prompt ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Coach prompt", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(prompt, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            BoardWithControls(
                position = position,
                orientation = state.orientation,
                boardTheme = settings.boardTheme,
                pieceTheme = settings.pieceTheme,
                showCoordinates = settings.showCoordinates,
                lastMove = state.lastMove,
                canInteract = canInteract,
                showControls = false,
                moveLabel = when {
                    state.thinking -> "Engine is thinking"
                    state.paused -> "Paused"
                    state.phase == PlayPhase.FINISHED -> state.resultReason ?: "Game over"
                    else -> "${sideToMove.displayName()} to move"
                },
                onMove = onMove
            )
        }

        if (state.phase == PlayPhase.FINISHED) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Game over",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${state.result ?: "—"} · ${state.resultReason ?: ""}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            if (state.savedGameId != null) "Saved locally." else "Saving game…",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.savedGameId != null) {
                                Button(onClick = onReview) { Text("Review game") }
                            }
                            OutlinedButton(onClick = onRestart) { Text("New game") }
                        }
                    }
                }
            }
        } else {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onTakeback, enabled = state.moves.size >= 2) {
                        Icon(Icons.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Takeback")
                    }
                    OutlinedButton(onClick = onPause) {
                        Icon(
                            if (state.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.paused) "Resume" else "Pause")
                    }
                    OutlinedButton(onClick = onResign) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resign")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Moves") {
                if (moveNodes.isEmpty()) {
                    Text(
                        "The board starts here. Make your first move.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MoveListPanel(
                        moves = moveNodes,
                        currentPly = state.moves.size,
                        onSelectPly = {}
                    )
                }
            }
        }

        if (state.message != null) {
            item {
                Text(
                    state.message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ClockTile(
    name: String,
    millis: Long?,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val text = millis?.let {
        val totalSeconds = (it.coerceAtLeast(0) + 999) / 1000
        "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    } ?: "—"
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(name, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            Text(
                text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
