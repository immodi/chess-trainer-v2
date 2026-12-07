package com.immodi.chesstrainer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.engine.EngineScore
import com.immodi.chesstrainer.core.engine.PvLine
import com.immodi.chesstrainer.core.chess.GameNode

@Composable
fun EngineEvalBar(
    score: EngineScore?,
    sideToMove: ChessSide,
    modifier: Modifier = Modifier
) {
    val cp = score?.forWhite(sideToMove)?.let { white ->
        if (white.mateIn != null) {
            if (white.mateIn > 0) 1000 else -1000
        } else {
            white.cp ?: 0
        }
    } ?: 0
    val whiteShare = (0.5f + (cp.coerceIn(-800, 800) / 1600f)).coerceIn(0.04f, 0.96f)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF2B2B2B))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(whiteShare)
                    .height(12.dp)
                    .background(Color(0xFFF2EEE1))
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(12.dp)
                    .background(Color(0xFF2B2B2B))
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("White", style = MaterialTheme.typography.labelMedium)
            Text(
                score?.forWhite(sideToMove)?.display() ?: "—",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text("Black", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun EngineLinesPanel(
    lines: List<PvLine>,
    sideToMove: ChessSide,
    depth: Int,
    engineName: String,
    searching: Boolean,
    onStop: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Engine", style = MaterialTheme.typography.titleMedium)
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Text(
                    "$engineName · depth $depth",
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (searching) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.weight(1f))
            if (searching && onStop != null) {
                IconButton(onClick = onStop, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop analysis", modifier = Modifier.size(20.dp))
                }
            }
        }
        EngineEvalBar(lines.firstOrNull()?.score, sideToMove)
        if (lines.isEmpty()) {
            Text(
                if (searching) "Searching…" else "No engine lines yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            lines.take(3).forEach { line ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (line.rank == 1) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else Color.Transparent
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        line.score.display(sideToMove),
                        modifier = Modifier.width(62.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        line.pvSan.take(10).joinToString(" ").ifBlank { line.pvUci.take(10).joinToString(" ") },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun AnalysisProgressStrip(
    label: String,
    progress: Float?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
fun MoveListPanel(
    moves: List<GameNode>,
    currentPly: Int,
    classifications: Map<Int, String> = emptyMap(),
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = moves.chunked(2)
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(rows.size) { rowIndex ->
            val white = rows[rowIndex].getOrNull(0)
            val black = rows[rowIndex].getOrNull(1)
            val whitePly = rowIndex * 2 + 1
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${rowIndex + 1}.",
                    modifier = Modifier.width(34.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                MoveCell(white, whitePly, currentPly, classifications[whitePly], onSelectPly, Modifier.weight(1f))
                MoveCell(black, whitePly + 1, currentPly, classifications[whitePly + 1], onSelectPly, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MoveCell(
    node: GameNode?,
    ply: Int,
    currentPly: Int,
    classification: String?,
    onSelectPly: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (node?.move == null) {
        Spacer(modifier)
        return
    }
    val selected = ply == currentPly
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent)
            .clickable { onSelectPly(ply) }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            node.move.san ?: node.move.uci,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (!classification.isNullOrBlank()) {
            Spacer(Modifier.width(5.dp))
            Text(
                classification.take(3),
                style = MaterialTheme.typography.labelMedium,
                color = when (classification) {
                    "BLUNDER" -> MaterialTheme.colorScheme.error
                    "MISTAKE" -> MaterialTheme.colorScheme.secondary
                    "MISSED_OPPORTUNITY" -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
fun TagRow(text: String, modifier: Modifier = Modifier) {
    AssistChip(
        onClick = {},
        label = { Text(text, style = MaterialTheme.typography.labelMedium) },
        modifier = modifier,
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    )
}
