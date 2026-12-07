package com.immodi.chesstrainer.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.immodi.chesstrainer.core.chess.BoardArrow
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.Position
import com.immodi.chesstrainer.core.chess.PositionPiece
import com.immodi.chesstrainer.data.repository.BoardTheme
import com.immodi.chesstrainer.data.repository.PieceTheme

data class BoardColors(
    val light: Color,
    val dark: Color,
    val lastMove: Color,
    val selected: Color,
    val legal: Color,
    val check: Color,
    val coordinateLight: Color,
    val coordinateDark: Color,
    val arrow: Color
)

fun boardColors(theme: BoardTheme): BoardColors = when (theme) {
    BoardTheme.GREEN -> BoardColors(
        light = Color(0xFFEFE8D4),
        dark = Color(0xFF6E8F72),
        lastMove = Color(0x99F2C14E),
        selected = Color(0xAA3F7F62),
        legal = Color(0x88324D3D),
        check = Color(0x99C0392B),
        coordinateLight = Color(0xFF3E4C40),
        coordinateDark = Color(0xFFF0EAD8),
        arrow = Color(0xFF2C5B45)
    )
    BoardTheme.BLUE -> BoardColors(
        light = Color(0xFFE6ECF3),
        dark = Color(0xFF6E8FA9),
        lastMove = Color(0x99F0C75E),
        selected = Color(0xAA3A6F97),
        legal = Color(0x88314861),
        check = Color(0x99B23A3A),
        coordinateLight = Color(0xFF344A5E),
        coordinateDark = Color(0xFFF2F6FA),
        arrow = Color(0xFF2C4E6A)
    )
    BoardTheme.BROWN -> BoardColors(
        light = Color(0xFFF0DFC4),
        dark = Color(0xFFA5744D),
        lastMove = Color(0x99E9BE5A),
        selected = Color(0xAA7A4E2D),
        legal = Color(0x885B3A22),
        check = Color(0x99B53A32),
        coordinateLight = Color(0xFF5B3A22),
        coordinateDark = Color(0xFFF8EBD8),
        arrow = Color(0xFF6B4226)
    )
    BoardTheme.SLATE -> BoardColors(
        light = Color(0xFFE4E4E0),
        dark = Color(0xFF737C83),
        lastMove = Color(0x99E4C25A),
        selected = Color(0xAA47545E),
        legal = Color(0x8838414A),
        check = Color(0x99B23A3A),
        coordinateLight = Color(0xFF3B444B),
        coordinateDark = Color(0xFFF4F4F1),
        arrow = Color(0xFF37434D)
    )
}

private data class DragState(
    val from: String,
    val position: Offset,
    val piece: PositionPiece
)

/**
 * The board is a pure visual surface: it never mutates a game or exercise.
 * Gestures report taps and moves; the caller decides whether they are legal in
 * the current training, review, or play context.
 */
@Composable
fun ChessBoard(
    position: Position,
    orientation: ChessSide = ChessSide.WHITE,
    boardTheme: BoardTheme = BoardTheme.GREEN,
    pieceTheme: PieceTheme = PieceTheme.CLASSIC,
    showCoordinates: Boolean = true,
    selectedSquare: String? = null,
    lastMove: ChessMove? = null,
    highlightedSquares: Set<String> = emptySet(),
    arrows: List<BoardArrow> = emptyList(),
    canInteract: Boolean = true,
    onSquareTap: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = remember(boardTheme) { boardColors(boardTheme) }
    val textMeasurer = rememberTextMeasurer()
    val currentOnTap by rememberUpdatedState(onSquareTap)
    var dragState by remember(position.fen, orientation) { mutableStateOf<DragState?>(null) }

    val checkSquare = remember(position) {
        if (position.isCheck) position.kingSquare(position.sideToMove) else null
    }

    val description = remember(position, orientation) {
        buildString {
            append("Chess board. ")
            append(position.sideToMove.displayName()).append(" to move. ")
            if (position.isCheckmate) append("Checkmate. ")
            else if (position.isStalemate) append("Stalemate. ")
            else if (position.isCheck) append("Check. ")
            lastMove?.let { append("Last move ${it.display()}. ") }
            selectedSquare?.let { append("Selected $it. ") }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics {
                contentDescription = description
                role = Role.Image
            }
            .boardGestures(
                position = position,
                orientation = orientation,
                canInteract = canInteract,
                onStartSquare = { square, ownPiece ->
                    if (ownPiece) currentOnTap(square)
                },
                onFinish = { start, target, wasDrag ->
                    if (wasDrag) {
                        if (target != start) currentOnTap(target)
                    } else {
                        val own = position.pieceAt(start)?.side == position.sideToMove
                        if (!own) currentOnTap(target)
                    }
                    dragState = null
                },
                onDrag = { from, offset, piece ->
                    dragState = DragState(from, offset, piece)
                }
            )
    ) {
        drawBoard(
            position = position,
            orientation = orientation,
            colors = colors,
            pieceTheme = pieceTheme,
            showCoordinates = showCoordinates,
            selectedSquare = selectedSquare,
            lastMove = lastMove,
            highlightedSquares = highlightedSquares,
            arrows = arrows,
            checkSquare = checkSquare,
            dragState = dragState,
            textMeasurer = textMeasurer
        )
    }
}

private fun Modifier.boardGestures(
    position: Position,
    orientation: ChessSide,
    canInteract: Boolean,
    onStartSquare: (String, Boolean) -> Unit,
    onFinish: (String, String, Boolean) -> Unit,
    onDrag: (String, Offset, PositionPiece) -> Unit
): Modifier = this.then(
    Modifier.pointerInput(position.fen, orientation, canInteract) {
        if (!canInteract) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startSquare = squareAtForOrientation(down.position, minOf(size.width, size.height).toFloat(), orientation)
            val piece = position.pieceAt(startSquare)
            val ownPiece = piece != null && piece.side == position.sideToMove
            var dragging = false
            var target = startSquare
            onStartSquare(startSquare, ownPiece)
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                target = squareAtForOrientation(change.position, minOf(size.width, size.height).toFloat(), orientation)
                if (ownPiece && (dragging ||
                        change.positionChange().getDistance() > viewConfiguration.touchSlop)
                ) {
                    dragging = true
                    onDrag(startSquare, change.position, piece!!)
                    change.consume()
                }
                if (!change.pressed) break
            }
            onFinish(startSquare, target, dragging)
        }
    }
)

private fun squareAtForOrientation(offset: Offset, side: Float, orientation: ChessSide): String {
    val square = side / 8f
    val col = (offset.x / square).toInt().coerceIn(0, 7)
    val row = (offset.y / square).toInt().coerceIn(0, 7)
    val file = if (orientation == ChessSide.WHITE) col else 7 - col
    val rank = if (orientation == ChessSide.WHITE) 8 - row else row + 1
    return "${'a' + file}$rank"
}

private fun DrawScope.drawBoard(
    position: Position,
    orientation: ChessSide,
    colors: BoardColors,
    pieceTheme: PieceTheme,
    showCoordinates: Boolean,
    selectedSquare: String?,
    lastMove: ChessMove?,
    highlightedSquares: Set<String>,
    arrows: List<BoardArrow>,
    checkSquare: String?,
    dragState: DragState?,
    textMeasurer: TextMeasurer
) {
    val side = size.minDimension
    val square = side / 8f

    for (row in 0 until 8) {
        for (col in 0 until 8) {
            val file = if (orientation == ChessSide.WHITE) col else 7 - col
            val rankIndex = if (orientation == ChessSide.WHITE) 8 - row else row + 1
            val name = "${'a' + file}$rankIndex"
            val isLight = (file + (rankIndex - 1)) % 2 == 1
            val offset = Offset(col * square, row * square)
            drawRect(
                color = if (isLight) colors.light else colors.dark,
                topLeft = offset,
                size = Size(square, square)
            )
            if (name == selectedSquare) {
                drawRect(colors.selected, offset, Size(square, square))
            }
            if (lastMove != null && (name == lastMove.from || name == lastMove.to)) {
                drawRect(colors.lastMove, offset, Size(square, square))
            }
            if (name in highlightedSquares) {
                drawRect(colors.lastMove.copy(alpha = colors.lastMove.alpha * 0.75f), offset, Size(square, square))
            }
            if (name == checkSquare) {
                drawCircle(
                    color = colors.check,
                    radius = square * 0.44f,
                    center = offset + Offset(square / 2f, square / 2f)
                )
            }
        }
    }

    if (selectedSquare != null) {
        position.legalTargetsFrom(selectedSquare).forEach { target ->
            val (col, row) = squareToCell(target, orientation)
            val center = Offset(col * square + square / 2f, row * square + square / 2f)
            if (position.pieceAt(target) != null) {
                drawCircle(
                    color = colors.legal,
                    radius = square * 0.42f,
                    center = center,
                    style = Stroke(width = square * 0.07f)
                )
            } else {
                drawCircle(color = colors.legal, radius = square * 0.12f, center = center)
            }
        }
    }

    for (piece in position.pieces) {
        if (dragState?.from == piece.square) continue
        val (col, row) = squareToCell(piece.square, orientation)
        drawPiece(piece, col, row, square, pieceTheme, textMeasurer)
    }

    dragState?.let { drag ->
        val x = drag.position.x - square / 2f
        val y = drag.position.y - square / 2f
        drawPieceAt(drag.piece, Offset(x, y), square, pieceTheme, textMeasurer)
    }

    if (showCoordinates) {
        drawCoordinates(orientation, square, colors, textMeasurer)
    }

    for (arrow in arrows) {
        val (fromCol, fromRow) = squareToCell(arrow.from, orientation)
        val (toCol, toRow) = squareToCell(arrow.to, orientation)
        val start = Offset(fromCol * square + square / 2f, fromRow * square + square / 2f)
        val end = Offset(toCol * square + square / 2f, toRow * square + square / 2f)
        drawArrow(start, end, square, parseColor(arrow.color) ?: colors.arrow)
    }
}

private fun parseColor(value: Long?): Color? =
    value?.let { Color(it.toULong()) }

private fun squareToCell(square: String, orientation: ChessSide): Pair<Int, Int> {
    if (square.length < 2) return 0 to 0
    val file = square[0] - 'a'
    val rank = square[1] - '1'
    return if (orientation == ChessSide.WHITE) {
        file to (7 - rank)
    } else {
        (7 - file) to rank
    }
}

private fun DrawScope.drawPiece(
    piece: PositionPiece,
    col: Int,
    row: Int,
    square: Float,
    pieceTheme: PieceTheme,
    textMeasurer: TextMeasurer
) {
    drawPieceAt(piece, Offset(col * square, row * square), square, pieceTheme, textMeasurer)
}

private fun DrawScope.drawPieceAt(
    piece: PositionPiece,
    topLeft: Offset,
    square: Float,
    pieceTheme: PieceTheme,
    textMeasurer: TextMeasurer
) {
    val glyph = when (pieceTheme) {
        PieceTheme.CLASSIC -> piece.displaySymbol
        PieceTheme.SOLID -> filledGlyph(piece)
    }
    val fill = if (piece.side == ChessSide.WHITE) Color(0xFFFBF7EA) else Color(0xFF20241F)
    val shadowColor = if (piece.side == ChessSide.WHITE) Color(0xAA1D241E) else Color(0x88F7F2E4)
    val style = TextStyle(
        color = fill,
        fontSize = (square * 0.72f).toSp(),
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        shadow = Shadow(
            color = shadowColor,
            offset = Offset(square * 0.018f, square * 0.018f),
            blurRadius = square * 0.035f
        )
    )
    val layout = textMeasurer.measure(glyph, style)
    val x = topLeft.x + (square - layout.size.width) / 2f
    val y = topLeft.y + (square - layout.size.height) / 2f
    drawText(layout, topLeft = Offset(x, y))
}

private fun filledGlyph(piece: PositionPiece): String = when (piece.type) {
    com.immodi.chesstrainer.core.chess.PieceType.KING -> "\u265A"
    com.immodi.chesstrainer.core.chess.PieceType.QUEEN -> "\u265B"
    com.immodi.chesstrainer.core.chess.PieceType.ROOK -> "\u265C"
    com.immodi.chesstrainer.core.chess.PieceType.BISHOP -> "\u265D"
    com.immodi.chesstrainer.core.chess.PieceType.KNIGHT -> "\u265E"
    com.immodi.chesstrainer.core.chess.PieceType.PAWN -> "\u265F"
}

private fun DrawScope.drawCoordinates(
    orientation: ChessSide,
    square: Float,
    colors: BoardColors,
    textMeasurer: TextMeasurer
) {
    val styleLight = TextStyle(
        color = colors.coordinateLight,
        fontSize = (square * 0.18f).toSp(),
        fontWeight = FontWeight.SemiBold
    )
    val styleDark = TextStyle(
        color = colors.coordinateDark,
        fontSize = (square * 0.18f).toSp(),
        fontWeight = FontWeight.SemiBold
    )
    for (i in 0 until 8) {
        val file = if (orientation == ChessSide.WHITE) i else 7 - i
        val rank = if (orientation == ChessSide.WHITE) 8 - i else i + 1
        val fileChar = 'a' + file
        val bottomStyle = if ((file + 0) % 2 == 0) styleDark else styleLight
        textMeasurer.measure(fileChar.toString(), bottomStyle).let { layout ->
            drawText(
                layout,
                topLeft = Offset(i * square + square * 0.78f, 7 * square + square * 0.78f)
            )
        }
        val rankStyle = if ((rank - 1) % 2 == 0) styleDark else styleLight
        textMeasurer.measure(rank.toString(), rankStyle).let { layout ->
            drawText(layout, topLeft = Offset(square * 0.04f, i * square + square * 0.04f))
        }
    }
}

private fun DrawScope.drawArrow(start: Offset, end: Offset, square: Float, color: Color) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = kotlin.math.sqrt(dx * dx + dy * dy)
    if (length < 1f) return
    val ux = dx / length
    val uy = dy / length
    val head = square * 0.28f
    val shaftEnd = Offset(end.x - ux * head * 0.8f, end.y - uy * head * 0.8f)
    drawLine(
        color = color.copy(alpha = 0.8f),
        start = start,
        end = shaftEnd,
        strokeWidth = square * 0.11f,
        cap = StrokeCap.Round
    )
    val perp = Offset(-uy, ux)
    val left = Offset(end.x - ux * head + perp.x * head * 0.45f, end.y - uy * head + perp.y * head * 0.45f)
    val right = Offset(end.x - ux * head - perp.x * head * 0.45f, end.y - uy * head - perp.y * head * 0.45f)
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path, color = color.copy(alpha = 0.8f))
}
