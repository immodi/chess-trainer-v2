package com.immodi.chesstrainer.core.chess

/** FEN parsing kept independent of the third-party rules library. */
object Fen {
    private val fenRegex = Regex(
        "^\\s*([rnbqkpRNBQKP1-8/]+)\\s+([wb])\\s+(-|K?Q?k?q?)\\s+(-|[a-h][36])\\s+(\\d+)\\s+(\\d+)\\s*$"
    )

    fun isStructurallyValid(fen: String): Boolean {
        val match = fenRegex.matchEntire(fen) ?: return false
        val board = match.groupValues[1]
        val ranks = board.split('/')
        if (ranks.size != 8) return false
        for (rank in ranks) {
            var files = 0
            for (ch in rank) {
                if (ch.isDigit()) {
                    val n = ch.digitToInt()
                    if (n !in 1..8) return false
                    files += n
                } else {
                    if (ch.lowercaseChar() !in "pnbrqk") return false
                    files += 1
                }
            }
            if (files != 8) return false
        }
        // Exactly one king per side.
        if (board.count { it == 'K' } != 1 || board.count { it == 'k' } != 1) return false
        return true
    }

    fun parse(
        fen: String,
        legalMoves: List<ChessMove>,
        isCheck: Boolean,
        isCheckmate: Boolean,
        isStalemate: Boolean,
        isDraw: Boolean
    ): Position {
        val match = fenRegex.matchEntire(fen)
            ?: throw IllegalArgumentException("Malformed FEN: $fen")
        val boardPart = match.groupValues[1]
        val side = ChessSide.fromFenLetter(match.groupValues[2])
        val castling = match.groupValues[3]
        val ep = match.groupValues[4].let { if (it == "-") null else it }
        val halfmove = match.groupValues[5].toIntOrNull() ?: 0
        val fullmove = match.groupValues[6].toIntOrNull() ?: 1

        val pieces = mutableListOf<PositionPiece>()
        val ranks = boardPart.split('/')
        ranks.forEachIndexed { rankIndex, rankText ->
            val rank = 8 - rankIndex
            var fileIndex = 0
            for (ch in rankText) {
                if (ch.isDigit()) {
                    fileIndex += ch.digitToInt()
                } else {
                    val type = when (ch.lowercaseChar()) {
                        'p' -> PieceType.PAWN
                        'n' -> PieceType.KNIGHT
                        'b' -> PieceType.BISHOP
                        'r' -> PieceType.ROOK
                        'q' -> PieceType.QUEEN
                        'k' -> PieceType.KING
                        else -> error("Bad FEN piece: $ch")
                    }
                    val pieceSide = if (ch.isUpperCase()) ChessSide.WHITE else ChessSide.BLACK
                    val file = ('a' + fileIndex)
                    pieces += PositionPiece("$file$rank", type, pieceSide)
                    fileIndex += 1
                }
            }
        }

        return Position(
            fen = fen.trim(),
            sideToMove = side,
            pieces = pieces,
            legalMoves = legalMoves,
            isCheck = isCheck,
            isCheckmate = isCheckmate,
            isStalemate = isStalemate,
            isDraw = isDraw,
            castling = castling,
            enPassant = ep,
            halfmoveClock = halfmove,
            fullmoveNumber = fullmove
        )
    }

    fun boardPart(fen: String): String = fen.trim().split(Regex("\\s+")).firstOrNull() ?: ""

    /** Rebuild a FEN from a board map plus the metadata in [position]. */
    fun compose(pieces: Collection<PositionPiece>, template: Position): String {
        val bySquare = pieces.associateBy { it.square }
        val sb = StringBuilder()
        for (rank in 8 downTo 1) {
            var empty = 0
            for (file in 'a'..'h') {
                val piece = bySquare["$file$rank"]
                if (piece == null) {
                    empty++
                } else {
                    if (empty > 0) {
                        sb.append(empty)
                        empty = 0
                    }
                    sb.append(piece.fenLetter)
                }
            }
            if (empty > 0) sb.append(empty)
            if (rank > 1) sb.append('/')
        }
        return "$sb ${template.sideToMove.fenLetter()} ${template.castling} " +
            "${template.enPassant ?: "-"} ${template.halfmoveClock} ${template.fullmoveNumber}"
    }
}
