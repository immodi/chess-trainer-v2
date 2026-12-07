package com.immodi.chesstrainer.feature.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.BuildConfig
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.data.repository.BoardTheme
import com.immodi.chesstrainer.data.repository.GuidanceLevel
import com.immodi.chesstrainer.data.repository.PieceTheme
import com.immodi.chesstrainer.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { SettingsViewModel(container) }
    })
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }
    var licenseText by remember { mutableStateOf<String?>(null) }
    var cleared by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                SectionCard(title = "Board") {
                    Text("Board theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BoardTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = settings.boardTheme == theme,
                                onClick = { vm.setBoardTheme(theme) },
                                label = { Text(theme.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Pieces", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PieceTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = settings.pieceTheme == theme,
                                onClick = { vm.setPieceTheme(theme) },
                                label = { Text(theme.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text("Default orientation", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ChessSide.WHITE, ChessSide.BLACK).forEach { side ->
                            FilterChip(
                                selected = settings.orientation == side,
                                onClick = { vm.setOrientation(side) },
                                label = { Text(side.displayName()) }
                            )
                        }
                    }
                    SwitchRow("Show coordinates", settings.showCoordinates, vm::setCoordinates)
                    SwitchRow("Move announcements", settings.moveAnnouncements, vm::setAnnouncements)
                }
            }

            item {
                SectionCard(title = "Coaching") {
                    Text("Guidance level", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GuidanceLevel.entries.forEach { level ->
                            FilterChip(
                                selected = settings.guidanceLevel == level,
                                onClick = { vm.setGuidance(level) },
                                label = { Text(level.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Text(
                        "The coach still asks for evidence. Guidance changes how much structure is shown, not whether the chess is verified.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Preferred session length: ${settings.trainingMinutes} min",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = settings.trainingMinutes.toFloat(),
                        onValueChange = { vm.setTrainingMinutes(it.toInt()) },
                        valueRange = 5f..60f,
                        steps = 10
                    )
                }
            }

            item {
                SectionCard(title = "Engine") {
                    Text(
                        "The bundled Stockfish runs offline. Lower thread and hash limits reduce battery use.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Threads: ${settings.engineThreads}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.engineThreads.toFloat(),
                        onValueChange = { vm.setThreads(it.toInt()) },
                        valueRange = 1f..8f,
                        steps = 6
                    )
                    Text("Hash: ${settings.engineHashMb} MB", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.engineHashMb.toFloat(),
                        onValueChange = { vm.setHash(it.toInt()) },
                        valueRange = 16f..512f,
                        steps = 30
                    )
                    Text("Analysis depth: ${settings.engineDepth}", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = settings.engineDepth.toFloat(),
                        onValueChange = { vm.setDepth(it.toInt()) },
                        valueRange = 6f..22f,
                        steps = 15
                    )
                    SwitchRow("Show engine lines while reviewing", settings.showEngineLines, vm::setShowEngineLines)
                    SwitchRow("Coaching prompts during play", settings.coachingPrompts, vm::setCoachingPrompts)
                }
            }

            item {
                SectionCard(title = "Privacy and data") {
                    Text(
                        "Games, PGNs, annotations, and training history stay on this device. There is no account and no cloud upload.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(onClick = { showClearDialog = true }) {
                        Text("Clear games and progress")
                    }
                    if (cleared) {
                        Text(
                            "Local games and progress cleared.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                SectionCard(title = "About and licenses") {
                    Text("Chess Trainer ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Chess rules: Chesslib (Apache License 2.0). Engine: Stockfish 17.1 (GNU GPL v3). " +
                            "The exact Stockfish source used to build the bundled binaries is Stockfish 17.1 from the official repository. " +
                            "A source offer and the full GPL text are included in this app under licenses.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = {
                        licenseText = runCatching {
                            context.assets.open("licenses/stockfish-gplv3.txt").bufferedReader().use { it.readText() } +
                                "\n\n--- Chesslib (Apache 2.0) ---\n\n" +
                                context.assets.open("licenses/chesslib-apache2.txt").bufferedReader().use { it.readText() }
                        }.getOrDefault("License text unavailable.")
                    }) {
                        Text("Read license texts")
                    }
                    Text(
                        "Stockfish project: https://github.com/official-stockfish/Stockfish\n" +
                            "Chesslib project: https://github.com/bhlangonijr/chesslib",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Spacer(Modifier.width(1.dp))
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear local data?") },
            text = {
                Text(
                    "This removes saved games, engine reviews, training attempts, and concept progress from this device. " +
                        "The installed lessons and exercises remain."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    vm.clearAllData {
                        cleared = true
                    }
                }) { Text("Clear data") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    licenseText?.let { text ->
        AlertDialog(
            onDismissRequest = { licenseText = null },
            title = { Text("Open-source licenses") },
            text = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { licenseText = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
