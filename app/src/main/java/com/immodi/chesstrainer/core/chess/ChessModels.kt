package com.immodi.chesstrainer.core.chess

import kotlinx.serialization.Serializable

/** The side to move, from White's point of view. */
enum class ChessSide {
    WHITE,
    BLACK;

    fun opposite(): ChessSide = if (this == WHITE) BLACK else WHITE
    fun fenLetter(): String = if (this == WHITE) "w" else "b"
    fun displayName(): String = if (this == WHITE) "White" else "Black"

    companion object {
        fun fromFenLetter(letter: String): ChessSide =
            if (letter.equals("b", ignoreCase = true)) BLACK else WHITE
    }
}

enum class PieceType {
    PAWN, KNIGHT, BISHOP, ROOK, QUEEN, KING;

    val value: Int
        get() = when (this) {
            PAWN -> 1
            KNIGHT, BISHOP -> 3
            ROOK -> 5
            QUEEN -> 9
            KING -> 0
        }

    val sanLetter: String
        get() = when (this) {
            PAWN -> ""
            KNIGHT -> "N"
            BISHOP -> "B"
            ROOK -> "R"
            QUEEN -> "Q"
            KING -> "K"
        }

    val fenLetter: String
        get() = when (this) {
            PAWN -> "p"
            KNIGHT -> "n"
            BISHOP -> "b"
            ROOK -> "r"
            QUEEN -> "q"
            KING -> "k"
        }
}

@Serializable
data class PositionPiece(
    val square: String,
    val type: PieceType,
    val side: ChessSide
) {
    val fenLetter: String
        get() = if (side == ChessSide.WHITE) type.fenLetter.uppercase() else type.fenLetter

    val displaySymbol: String
        get() = when (type) {
            PieceType.KING -> if (side == ChessSide.WHITE) "\u2654" else "\u265A"
            PieceType.QUEEN -> if (side == ChessSide.WHITE) "\u2655" else "\u265B"
            PieceType.ROOK -> if (side == ChessSide.WHITE) "\u2656" else "\u265C"
            PieceType.BISHOP -> if (side == ChessSide.WHITE) "\u2657" else "\u265D"
            PieceType.KNIGHT -> if (side == ChessSide.WHITE) "\u2658" else "\u265E"
            PieceType.PAWN -> if (side == ChessSide.WHITE) "\u2659" else "\u265F"
        }

    val name: String
        get() = type.name.lowercase().replaceFirstChar { it.uppercase() }
}

@Serializable
data class ChessMove(
    /** Long algebraic / UCI form, e.g. e2e4 or e7e8q. */
    val uci: String,
    /** Standard algebraic notation, when it has been derived. */
    val san: String? = null
) {
    val from: String get() = uci.take(2).lowercase()
    val to: String get() = uci.drop(2).take(2).lowercase()
    val promotion: Char? get() = if (uci.length >= 5) uci[4].lowercaseChar() else null
    val isPromotion: Boolean get() = promotion != null
    val isCastle: Boolean
        get() = (from == "e1" && (to == "g1" || to == "c1")) ||
            (from == "e8" && (to == "g8" || to == "c8"))

    fun display(): String = san ?: uci
    override fun toString(): String = display()
}

@Serializable
data class Position(
    val fen: String,
    val sideToMove: ChessSide,
    val pieces: List<PositionPiece>,
    val legalMoves: List<ChessMove>,
    val isCheck: Boolean,
    val isCheckmate: Boolean,
    val isStalemate: Boolean,
    val isDraw: Boolean,
    val castling: String,
    val enPassant: String?,
    val halfmoveClock: Int,
    val fullmoveNumber: Int
) {
    val pieceMap: Map<String, PositionPiece> by lazy { pieces.associateBy { it.square } }

    fun pieceAt(square: String): PositionPiece? = pieceMap[square.lowercase()]

    fun legalMovesFrom(square: String): List<ChessMove> =
        legalMoves.filter { it.from == square.lowercase() }

    fun legalTargetsFrom(square: String): Set<String> =
        legalMovesFrom(square).mapTo(mutableSetOf()) { it.to }

    fun findMove(from: String, to: String, promotion: Char? = null): ChessMove? =
        legalMoves.firstOrNull {
            it.from == from.lowercase() &&
                it.to == to.lowercase() &&
                (promotion == null || it.promotion == promotion.lowercaseChar())
        }

    fun kingSquare(side: ChessSide): String? =
        pieces.firstOrNull { it.type == PieceType.KING && it.side == side }?.square

    companion object {
        fun empty(fen: String = START_FEN): Position = Fen.parse(fen, emptyList(), false, false, false, false)
    }
}

const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

data class ParsedPgnGame(
    val headers: Map<String, String>,
    val startFen: String,
    val result: String,
    val tree: GameTree,
    val rawPgn: String
) {
    val white: String get() = headers["White"]?.takeIf { it.isNotBlank() } ?: "White"
    val black: String get() = headers["Black"]?.takeIf { it.isNotBlank() } ?: "Black"
    val event: String get() = headers["Event"] ?: "Game"
    val date: String? get() = headers["Date"]?.takeIf { it.isNotBlank() && it != "????.??.??" }
    val timeControl: String? get() = headers["TimeControl"]?.takeIf { it.isNotBlank() }
    val termination: String? get() = headers["Termination"]?.takeIf { it.isNotBlank() }
    val plyCount: Int get() = tree.mainline().size
}

/** Root->children tree. The first child is always the mainline continuation. */
@Serializable
data class GameNode(
    val move: ChessMove? = null,
    val fen: String,
    val comment: String? = null,
    val nags: List<String> = emptyList(),
    val children: List<GameNode> = emptyList()
)

@Serializable
data class GameTree(
    val startFen: String = START_FEN,
    val root: GameNode = GameNode(fen = START_FEN)
) {
    fun mainline(): List<GameNode> {
        val out = mutableListOf<GameNode>()
        var node = root.children.firstOrNull()
        while (node != null) {
            out += node
            node = node.children.firstOrNull()
        }
        return out
    }

    fun mainlineWithRoot(): List<GameNode> = listOf(root) + mainline()

    fun nodeAtPly(ply: Int): GameNode? {
        if (ply <= 0) return root
        return mainline().getOrNull(ply - 1)
    }

    fun pathTo(node: GameNode): List<GameNode> {
        // The tree is immutable and node identity is preserved for nodes created by the parser.
        val path = mutableListOf<GameNode>()
        fun walk(current: GameNode): Boolean {
            path += current
            if (current === node || current.move == node.move && current.fen == node.fen && current.comment == node.comment) {
                return true
            }
            for (child in current.children) {
                if (walk(child)) return true
            }
            path.removeAt(path.lastIndex)
            return false
        }
        return if (walk(root)) path else emptyList()
    }

    fun allNodes(): List<GameNode> {
        val out = mutableListOf<GameNode>()
        fun walk(node: GameNode) {
            out += node
            node.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    fun leafCount(): Int = allNodes().count { it.children.isEmpty() }
}

/**
 * Small value object used by the board and exercise runner. It describes a
 * position along a navigable game/variation path.
 */
data class BoardState(
    val position: Position,
    val lastMove: ChessMove? = null,
    val selectedSquare: String? = null,
    val highlightedSquares: Set<String> = emptySet(),
    val arrows: List<BoardArrow> = emptyList(),
    val orientation: ChessSide = ChessSide.WHITE,
    val canInteract: Boolean = true
) {
    val legalTargets: Set<String>
        get() = selectedSquare?.let { position.legalTargetsFrom(it) } ?: emptySet()
}

data class BoardArrow(
    val from: String,
    val to: String,
    val color: Long? = null
)
