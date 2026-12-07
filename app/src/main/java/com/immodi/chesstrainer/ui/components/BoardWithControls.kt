package com.immodi.chesstrainer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.immodi.chesstrainer.core.chess.BoardArrow
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.Position
import com.immodi.chesstrainer.data.repository.BoardTheme
import com.immodi.chesstrainer.data.repository.PieceTheme
import com.immodi.chesstrainer.ui.board.ChessBoard

@Composable
fun BoardWithControls(
    position: Position,
    orientation: ChessSide,
    modifier: Modifier = Modifier,
    boardTheme: BoardTheme = BoardTheme.GREEN,
    pieceTheme: PieceTheme = PieceTheme.CLASSIC,
    showCoordinates: Boolean = true,
    lastMove: ChessMove? = null,
    highlightedSquares: Set<String> = emptySet(),
    arrows: List<BoardArrow> = emptyList(),
    canInteract: Boolean = false,
    showControls: Boolean = true,
    moveLabel: String? = null,
    onMove: (String, String, Char?) -> Unit = { _, _, _ -> },
    onFirst: (() -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onLast: (() -> Unit)? = null,
    onFlip: (() -> Unit)? = null
) {
    var selectedSquare by remember(position.fen) { mutableStateOf<String?>(null) }
    var promotionFromTo by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(position.fen) {
        selectedSquare = null
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ChessBoard(
                position = position,
                orientation = orientation,
                boardTheme = boardTheme,
                pieceTheme = pieceTheme,
                showCoordinates = showCoordinates,
                selectedSquare = selectedSquare,
                lastMove = lastMove,
                highlightedSquares = highlightedSquares,
                arrows = arrows,
                canInteract = canInteract,
                modifier = Modifier.widthIn(max = 560.dp),
                onSquareTap = { square ->
                    if (!canInteract) return@ChessBoard
                    val piece = position.pieceAt(square)
                    val selected = selectedSquare
                    when {
                        selected == null -> {
                            if (piece?.side == position.sideToMove) selectedSquare = square
                        }
                        selected == square -> selectedSquare = null
                        else -> {
                            val legal = position.legalMoves.filter {
                                it.from == selected && it.to == square
                            }
                            if (legal.isEmpty()) {
                                selectedSquare = if (piece?.side == position.sideToMove) square else null
                            } else if (legal.any { it.promotion != null }) {
                                promotionFromTo = selected to square
                            } else {
                                onMove(selected, square, null)
                                selectedSquare = null
                            }
                        }
                    }
                }
            )
        }

        if (showControls) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row {
                    NavIcon(Icons.Filled.FirstPage, "Start", onFirst)
                    NavIcon(Icons.Filled.ChevronLeft, "Previous move", onPrevious)
                    NavIcon(Icons.Filled.Redo, "Redo", onRedo)
                    NavIcon(Icons.Filled.ChevronRight, "Next move", onNext)
                    NavIcon(Icons.Filled.LastPage, "End", onLast)
                }
                if (moveLabel != null) {
                    Text(
                        moveLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                NavIcon(Icons.Filled.FlipCameraAndroid, "Flip board", onFlip)
            }
        }
    }

    promotionFromTo?.let { (from, to) ->
        AlertDialog(
            onDismissRequest = { promotionFromTo = null },
            title = { Text("Promote pawn") },
            text = { Text("Choose the piece for ${to.uppercase()}.") },
            confirmButton = {
                TextButton(onClick = {
                    onMove(from, to, 'q')
                    promotionFromTo = null
                    selectedSquare = null
                }) { Text("Queen") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onMove(from, to, 'r')
                        promotionFromTo = null
                        selectedSquare = null
                    }) { Text("Rook") }
                    TextButton(onClick = {
                        onMove(from, to, 'b')
                        promotionFromTo = null
                        selectedSquare = null
                    }) { Text("Bishop") }
                    TextButton(onClick = {
                        onMove(from, to, 'n')
                        promotionFromTo = null
                        selectedSquare = null
                    }) { Text("Knight") }
                }
            }
        )
    }
}

@Composable
private fun NavIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: (() -> Unit)?
) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.size(44.dp)
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(22.dp))
    }
}
