package com.immodi.chesstrainer.core.chess

/**
 * The only chess-rules API the rest of the app is allowed to use. The
 * implementation is backed by an established library (Chesslib), but the app
 * depends on this interface so the library can be replaced without touching
 * features.
 */
interface ChessRules {
    fun initialFen(): String = START_FEN

    fun isValidFen(fen: String): Boolean

    fun position(fen: String): Position

    fun legalMoves(fen: String): List<ChessMove>

    fun applyUci(fen: String, uci: String): Position?

    fun applyMove(fen: String, move: ChessMove): Position? = applyUci(fen, move.uci)

    fun applySan(fen: String, san: String): ChessMove?

    fun toSan(fen: String, uci: String): String?

    fun toUci(fen: String, san: String): String? = applySan(fen, san)?.uci

    fun isLegal(fen: String, uci: String): Boolean =
        legalMoves(fen).any { it.uci == uci.lowercase() }

    fun perft(fen: String, depth: Int): Long

    fun fenAfterLine(fen: String, ucis: List<String>): String?

    fun sanLineToUci(fen: String, sans: List<String>): List<String>? {
        var current = fen
        val out = mutableListOf<String>()
        for (san in sans) {
            val move = applySan(current, san) ?: return null
            out += move.uci
            current = applyUci(current, move.uci)?.fen ?: return null
        }
        return out
    }

    fun uciLineToSan(fen: String, ucis: List<String>): List<String>? {
        var current = fen
        val out = mutableListOf<String>()
        for (uci in ucis) {
            val san = toSan(current, uci) ?: return null
            out += san
            current = applyUci(current, uci)?.fen ?: return null
        }
        return out
    }

    fun parsePgn(pgn: String): List<ParsedPgnGame>

    fun exportPgn(game: ParsedPgnGame): String

    fun positionAfterPgnPly(game: ParsedPgnGame, ply: Int): Position =
        position(game.tree.nodeAtPly(ply)?.fen ?: game.startFen)
}

/**
 * Chesslib is a JVM library. It has no Android dependencies and is pure Java,
 * but it is still hidden behind [ChessRules].
 */
class ChesslibRules : ChessRules {

    private fun board(fen: String): com.github.bhlangonijr.chesslib.Board =
        com.github.bhlangonijr.chesslib.Board().apply {
            setEnableEvents(false)
            loadFromFen(fen.trim())
        }

    override fun isValidFen(fen: String): Boolean {
        if (!Fen.isStructurallyValid(fen)) return false
        return runCatching {
            val b = board(fen)
            // Force legal move generation; this catches impossible king/pawn setups.
            b.legalMoves()
            true
        }.getOrDefault(false)
    }

    override fun position(fen: String): Position {
        val b = board(fen)
        val moves = runCatching { b.legalMoves() }.getOrElse { emptyList() }
            .map { ChessMove(it.toString().lowercase()) }
        return Fen.parse(
            fen = fen,
            legalMoves = moves,
            isCheck = runCatching { b.isKingAttacked }.getOrDefault(false),
            isCheckmate = runCatching { b.isMated }.getOrDefault(false),
            isStalemate = runCatching { b.isStaleMate }.getOrDefault(false),
            isDraw = runCatching { b.isDraw }.getOrDefault(false)
        )
    }

    override fun legalMoves(fen: String): List<ChessMove> =
        runCatching {
            board(fen).legalMoves().map { ChessMove(it.toString().lowercase()) }
        }.getOrDefault(emptyList())

    override fun applyUci(fen: String, uci: String): Position? {
        val normalized = uci.trim().lowercase()
        val b = board(fen)
        val move = runCatching {
            b.legalMoves().firstOrNull { it.toString().equals(normalized, ignoreCase = true) }
        }.getOrNull() ?: return null
        if (!b.doMove(move)) return null
        return position(b.getFen())
    }

    override fun applySan(fen: String, san: String): ChessMove? = runCatching {
        val clean = san.trim()
            .replace(Regex("[!?]+$"), "")
            .replace('0', 'O')
        if (clean.isBlank() || clean == "--") return null
        val ml = com.github.bhlangonijr.chesslib.move.MoveList(fen.trim())
        ml.addSanMove(clean, true, true)
        val move = ml.lastOrNull() ?: return null
        ChessMove(move.toString().lowercase(), clean)
    }.getOrNull()

    override fun toSan(fen: String, uci: String): String? = runCatching {
        val b = board(fen)
        val move = b.legalMoves().firstOrNull {
            it.toString().equals(uci.trim(), ignoreCase = true)
        } ?: return null
        val ml = com.github.bhlangonijr.chesslib.move.MoveList(fen.trim())
        ml.add(move)
        ml.toSanArray().lastOrNull()
    }.getOrNull()

    override fun perft(fen: String, depth: Int): Long {
        if (depth < 0) return 0
        if (depth == 0) return 1
        val b = board(fen)
        fun walk(d: Int): Long {
            if (d == 0) return 1
            val moves = b.legalMoves()
            if (d == 1) return moves.size.toLong()
            var nodes = 0L
            for (m in moves) {
                if (b.doMove(m)) {
                    nodes += walk(d - 1)
                    b.undoMove()
                }
            }
            return nodes
        }
        return walk(depth)
    }

    override fun fenAfterLine(fen: String, ucis: List<String>): String? {
        var current = fen
        for (uci in ucis) {
            current = applyUci(current, uci)?.fen ?: return null
        }
        return current
    }

    override fun parsePgn(pgn: String): List<ParsedPgnGame> = PgnParser.parse(pgn, this)

    override fun exportPgn(game: ParsedPgnGame): String = PgnParser.export(game)
}
