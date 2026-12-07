package com.immodi.chesstrainer.feature.openings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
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
import com.immodi.chesstrainer.core.chess.START_FEN
import com.immodi.chesstrainer.data.repository.UserSettings
import com.immodi.chesstrainer.ui.components.BoardWithControls
import com.immodi.chesstrainer.ui.components.ConceptChip
import com.immodi.chesstrainer.ui.components.DifficultyDots
import com.immodi.chesstrainer.ui.components.EmptyState
import com.immodi.chesstrainer.ui.components.SectionCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningListScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val vm: OpeningListViewModel = viewModel(factory = viewModelFactory {
        initializer { OpeningListViewModel(container) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Opening explorer") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionCard(
                    title = "Structures, plans, and ideas",
                    subtitle = "Openings are shown through the resulting position, not as a memorization test."
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.repertoireOnly,
                            onClick = { vm.setRepertoireOnly(false) },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = state.repertoireOnly,
                            onClick = { vm.setRepertoireOnly(true) },
                            label = { Text("My repertoire (${state.savedCount})") }
                        )
                    }
                }
            }
            if (state.items.isEmpty() && !state.loading) {
                item { EmptyState("No saved openings", "Open an opening and save it to your repertoire.") }
            }
            items(state.items) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    onClick = { onNavigate("openings/${item.opening.id}") }
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${item.opening.eco} · ${item.opening.name}",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (item.saved) {
                                Icon(Icons.Filled.Bookmark, contentDescription = "In repertoire", modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            DifficultyDots(item.opening.difficulty)
                        }
                        Text(
                            item.opening.structure,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            item.opening.moves.joinToString(" "),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item.opening.ideas.take(3).forEach { ConceptChip(it) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningDetailScreen(
    container: AppContainer,
    openingId: String,
    settings: UserSettings,
    onBack: () -> Unit
) {
    val vm: OpeningDetailViewModel = viewModel(factory = viewModelFactory {
        initializer { OpeningDetailViewModel(container, openingId) }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.opening?.name ?: "Opening") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = vm::toggleSaved) {
                        Icon(
                            if (state.saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (state.saved) "Remove from repertoire" else "Save to repertoire"
                        )
                    }
                }
            )
        }
    ) { padding ->
        val opening = state.opening
        if (opening == null) {
            EmptyState("Opening unavailable", state.error ?: "Loading…", Modifier.padding(padding))
            return@Scaffold
        }
        val frames = remember(opening.id) {
            val result = mutableListOf<Pair<ChessMove?, String>>(null to START_FEN)
            var current = START_FEN
            for (san in opening.moves) {
                val move = container.chessRules.applySan(current, san) ?: break
                current = container.chessRules.applyUci(current, move.uci)?.fen ?: break
                result += move.copy(san = san) to current
            }
            result
        }
        var ply by remember(opening.id) { mutableIntStateOf(0) }
        val index = ply.coerceIn(0, frames.lastIndex)
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BoardWithControls(
                    position = container.chessRules.position(frames[index].second),
                    orientation = ChessSide.WHITE,
                    boardTheme = settings.boardTheme,
                    pieceTheme = settings.pieceTheme,
                    showCoordinates = settings.showCoordinates,
                    lastMove = frames[index].first,
                    canInteract = false,
                    showControls = true,
                    moveLabel = if (index == 0) "Start" else "${opening.moves[index - 1]} · $index/${frames.lastIndex}",
                    onFirst = { ply = 0 },
                    onPrevious = { if (ply > 0) ply-- },
                    onNext = { if (ply < frames.lastIndex) ply++ },
                    onLast = { ply = frames.lastIndex }
                )
            }
            item {
                SectionCard(title = "Structure") {
                    Text(opening.structure, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        opening.moves.joinToString(" "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SectionCard(title = "Plans") {
                    opening.plans.forEach { plan ->
                        Text("• $plan", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(1.dp))
                    opening.ideas.forEach { idea -> ConceptChip(idea) }
                }
            }
            item {
                OutlinedButton(onClick = vm::toggleSaved, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        if (state.saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.saved) "Saved to repertoire" else "Save to repertoire")
                }
            }
        }
    }
}
