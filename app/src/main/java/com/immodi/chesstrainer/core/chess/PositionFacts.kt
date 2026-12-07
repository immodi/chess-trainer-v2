package com.immodi.chesstrainer.core.chess

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType as LibPieceType
import com.github.bhlangonijr.chesslib.Side as LibSide
import com.github.bhlangonijr.chesslib.Square

data class HangingPiece(
    val square: String,
    val piece: PositionPiece,
    val attackers: List<PositionPiece>,
    val defenders: List<PositionPiece>,
    val attackedByLowerValue: Boolean
) {
    val isLoose: Boolean get() = defenders.isEmpty() || attackedByLowerValue
}

data class PositionFact(
    val id: String,
    val text: String,
    val conceptIds: List<String>,
    val importance: Int = 1,
    val side: ChessSide? = null,
    val squares: List<String> = emptyList()
)

data class PositionFacts(
    val fen: String,
    val sideToMove: ChessSide,
    val pieces: List<PositionPiece>,
    val material: Map<ChessSide, Int>,
    val hanging: List<HangingPiece>,
    val openFiles: List<Char>,
    val semiOpenFiles: Map<ChessSide, List<Char>>,
    val isolatedPawns: Map<ChessSide, List<Char>>,
    val doubledPawns: Map<ChessSide, List<Char>>,
    val passedPawns: Map<ChessSide, List<String>>,
    val outposts: List<String>,
    val checks: List<ChessMove>,
    val captures: List<ChessMove>,
    val threats: List<ChessMove>,
    val pawnBreaks: List<ChessMove>,
    val facts: List<PositionFact>,
    val whiteKingSafety: KingSafety,
    val blackKingSafety: KingSafety,
    val whiteDevelopment: Int,
    val blackDevelopment: Int,
    val centerControl: Map<ChessSide, Int>
) {
    val materialBalance: Int get() = (material[ChessSide.WHITE] ?: 0) - (material[ChessSide.BLACK] ?: 0)
    fun pieceAt(square: String): PositionPiece? =
        pieces.firstOrNull { it.square.equals(square, ignoreCase = true) }
    fun factsFor(side: ChessSide?): List<PositionFact> =
        if (side == null) facts else facts.filter { it.side == null || it.side == side }
}

data class KingSafety(
    val kingSquare: String?,
    val pawnShield: Int,
    val openFilesNearKing: List<Char>,
    val attackersNearKing: Int,
    val backRankWeak: Boolean
) {
    val score: Int
        get() = pawnShield * 2 - openFilesNearKing.size * 2 - attackersNearKing * 3 - if (backRankWeak) 2 else 0
}

/**
 * Extracts concrete, reproducible facts from a position. It deliberately does
 * not decide whether a feature is bad; that is the coaching layer's job.
 */
class PositionFactExtractor(private val rules: ChessRules) {

    fun extract(fen: String): PositionFacts {
        val position = rules.position(fen)
        val board = Board().apply { setEnableEvents(false); loadFromFen(fen) }
        val legal = position.legalMoves

        val material = mutableMapOf<ChessSide, Int>()
        for (side in ChessSide.values()) {
            material[side] = position.pieces.filter { it.side == side }.sumOf { it.type.value }
        }

        val hanging = mutableListOf<HangingPiece>()
        for (piece in position.pieces) {
            if (piece.type == PieceType.KING) continue
            val sq = squareOf(piece.square) ?: continue
            val opponent = piece.side.opposite()
            val attackers = attackersOf(board, sq, opponent)
            if (attackers.isEmpty()) continue
            val defenders = attackersOf(board, sq, piece.side)
            val lower = attackers.any { it.type.value < piece.type.value }
            if (defenders.isEmpty() || lower) {
                hanging += HangingPiece(piece.square, piece, attackers, defenders, lower)
            }
        }

        val pawnFiles = mutableMapOf<ChessSide, MutableMap<Char, MutableList<String>>>()
        for (side in ChessSide.values()) pawnFiles[side] = mutableMapOf()
        for (piece in position.pieces.filter { it.type == PieceType.PAWN }) {
            pawnFiles.getValue(piece.side).getOrPut(piece.square.first()) { mutableListOf() } += piece.square
        }

        val openFiles = ('a'..'h').filter { file ->
            pawnFiles.getValue(ChessSide.WHITE)[file].isNullOrEmpty() &&
                pawnFiles.getValue(ChessSide.BLACK)[file].isNullOrEmpty()
        }
        val semiOpen = ChessSide.values().associateWith { side ->
            val other = side.opposite()
            ('a'..'h').filter { file ->
                pawnFiles.getValue(side)[file].isNullOrEmpty() &&
                    !pawnFiles.getValue(other)[file].isNullOrEmpty()
            }
        }

        val isolated = ChessSide.values().associateWith { side ->
            val files = pawnFiles.getValue(side)
            files.keys.filter { file ->
                val left = files[(file - 1)]
                val right = files[(file + 1)]
                left.isNullOrEmpty() && right.isNullOrEmpty()
            }.sorted()
        }
        val doubled = ChessSide.values().associateWith { side ->
            pawnFiles.getValue(side).filterValues { it.size > 1 }.keys.sorted()
        }
        val passed = ChessSide.values().associateWith { side ->
            val own = pawnFiles.getValue(side)
            val enemy = pawnFiles.getValue(side.opposite())
            val result = mutableListOf<String>()
            for ((file, squares) in own) {
                for (sq in squares) {
                    val rank = sq.drop(1).toInt()
                    val ahead = if (side == ChessSide.WHITE) {
                        (rank + 1..8)
                    } else {
                        (1 until rank)
                    }
                    val blocked = listOf(file - 1, file, file + 1).any { f ->
                        enemy[f]?.any { p -> p.drop(1).toInt() in ahead } == true
                    }
                    if (!blocked) result += sq
                }
            }
            result.sorted()
        }

        val outposts = position.pieces
            .filter { it.type == PieceType.KNIGHT || it.type == PieceType.BISHOP }
            .filter { it.square.first() !in listOf('a', 'h') }
            .filter { piece ->
                val sq = squareOf(piece.square) ?: return@filter false
                val defendedByOwnPawn = board.squareAttackedByPieceType(
                    sq, libSide(piece.side), LibPieceType.PAWN
                ) != 0L
                val attackedByEnemyPawn = board.squareAttackedByPieceType(
                    sq, libSide(piece.side.opposite()), LibPieceType.PAWN
                ) != 0L
                defendedByOwnPawn && !attackedByEnemyPawn
            }
            .map { it.square }

        val checks = mutableListOf<ChessMove>()
        val captures = mutableListOf<ChessMove>()
        val threats = mutableListOf<ChessMove>()
        val pawnBreaks = mutableListOf<ChessMove>()
        for (move in legal) {
            val target = board.getPiece(squareOf(move.to) ?: continue)
            if (target != Piece.NONE) captures += move
            val moving = board.getPiece(squareOf(move.from) ?: continue)
            val movingType = moving.type
            if (movingType == PieceType.PAWN) {
                if (move.to.first() != move.from.first()) {
                    pawnBreaks += move
                } else {
                    val rank = move.to.drop(1).toInt()
                    val enemyRank = if (position.sideToMove == ChessSide.WHITE) rank + 1 else rank - 1
                    if (enemyRank in 1..8 && move.to.first() in 'b'..'g') {
                        val left = "${move.to.first() - 1}$enemyRank"
                        val right = "${move.to.first() + 1}$enemyRank"
                        val enemyPawn = listOf(left, right).any {
                            val enemy = board.getPiece(squareOf(it) ?: return@any false)
                            enemy != Piece.NONE && enemy.type == PieceType.PAWN
                        }
                        if (enemyPawn) pawnBreaks += move
                    } else if (enemyRank in 1..8) {
                        val left = if (move.to.first() > 'a') "${move.to.first() - 1}$enemyRank" else null
                        val right = if (move.to.first() < 'h') "${move.to.first() + 1}$enemyRank" else null
                        val enemyPawn = listOfNotNull(left, right).any {
                            val enemy = board.getPiece(squareOf(it) ?: return@any false)
                            enemy != Piece.NONE && enemy.type == PieceType.PAWN
                        }
                        if (enemyPawn) pawnBreaks += move
                    }
                }
            }

            val movingSquare = squareOf(move.from)
            val moved = movingSquare != null && board.doMove(
                com.github.bhlangonijr.chesslib.move.Move(
                    movingSquare,
                    squareOf(move.to) ?: movingSquare
                )
            )
            if (moved) {
                if (board.isKingAttacked) checks += move
                val moverSide = position.sideToMove
                val opponent = moverSide.opposite()
                for (p in position.pieces.filter { it.side == opponent && it.type != PieceType.KING }) {
                    val psq = squareOf(p.square) ?: continue
                    if (board.squareAttackedBy(psq, libSide(moverSide)) != 0L &&
                        p.type.value > movingType.value
                    ) {
                        // Keep only the first threat per move; this is evidence,
                        // not an exhaustive search.
                        if (threats.none { it.uci == move.uci }) threats += move
                        break
                    }
                }
                board.undoMove()
            }
        }

        val whiteKS = kingSafety(board, position, ChessSide.WHITE)
        val blackKS = kingSafety(board, position, ChessSide.BLACK)
        val development = mapOf(
            ChessSide.WHITE to developmentCount(position, ChessSide.WHITE),
            ChessSide.BLACK to developmentCount(position, ChessSide.BLACK)
        )
        val center = mapOf(
            ChessSide.WHITE to centerControl(board, ChessSide.WHITE),
            ChessSide.BLACK to centerControl(board, ChessSide.BLACK)
        )

        val facts = buildFacts(
            position, material, hanging, openFiles, semiOpen, isolated, doubled,
            passed, outposts, checks, captures, threats, pawnBreaks, whiteKS, blackKS,
            development, center
        )

        return PositionFacts(
            fen = fen,
            sideToMove = position.sideToMove,
            pieces = position.pieces,
            material = material,
            hanging = hanging,
            openFiles = openFiles,
            semiOpenFiles = semiOpen,
            isolatedPawns = isolated,
            doubledPawns = doubled,
            passedPawns = passed,
            outposts = outposts,
            checks = checks,
            captures = captures,
            threats = threats,
            pawnBreaks = pawnBreaks,
            facts = facts,
            whiteKingSafety = whiteKS,
            blackKingSafety = blackKS,
            whiteDevelopment = development.getValue(ChessSide.WHITE),
            blackDevelopment = development.getValue(ChessSide.BLACK),
            centerControl = center
        )
    }

    private fun buildFacts(
        position: Position,
        material: Map<ChessSide, Int>,
        hanging: List<HangingPiece>,
        openFiles: List<Char>,
        semiOpen: Map<ChessSide, List<Char>>,
        isolated: Map<ChessSide, List<Char>>,
        doubled: Map<ChessSide, List<Char>>,
        passed: Map<ChessSide, List<String>>,
        outposts: List<String>,
        checks: List<ChessMove>,
        captures: List<ChessMove>,
        threats: List<ChessMove>,
        pawnBreaks: List<ChessMove>,
        whiteKS: KingSafety,
        blackKS: KingSafety,
        development: Map<ChessSide, Int>,
        center: Map<ChessSide, Int>
    ): List<PositionFact> {
        val facts = mutableListOf<PositionFact>()
        val diff = (material[ChessSide.WHITE] ?: 0) - (material[ChessSide.BLACK] ?: 0)
        if (diff != 0) {
            val side = if (diff > 0) ChessSide.WHITE else ChessSide.BLACK
            facts += PositionFact(
                id = "material",
                text = "${side.displayName()} is ahead by ${kotlin.math.abs(diff)} point${if (kotlin.math.abs(diff) == 1) "" else "s"} of material.",
                conceptIds = listOf("material-imbalance"),
                importance = 3,
                side = side
            )
        } else if (position.fullmoveNumber > 8) {
            facts += PositionFact(
                id = "material-equal",
                text = "Material is level.",
                conceptIds = listOf("material-imbalance"),
                importance = 1
            )
        }

        for (h in hanging) {
            val defenders = if (h.defenders.isEmpty()) "no defender" else
                "${h.defenders.size} defender(s)"
            val reason = if (h.attackedByLowerValue) "attacked by a less valuable piece" else "insufficiently defended"
            facts += PositionFact(
                id = "hanging-${h.piece.side.name.lowercase()}-${h.square}",
                text = "${h.piece.side.displayName()}'s ${h.piece.name.lowercase()} on ${h.square} is $reason ($defenders).",
                conceptIds = listOf("hanging-piece", "loose-piece", "tactical-awareness"),
                importance = 4,
                side = h.piece.side,
                squares = listOf(h.square)
            )
        }

        for (file in openFiles) {
            facts += PositionFact(
                id = "open-file-$file",
                text = "The $file-file is open.",
                conceptIds = listOf("open-file", "rook-activity"),
                importance = 2,
                squares = listOf("${file}1", "${file}8")
            )
        }
        for ((side, files) in semiOpen) {
            if (files.isEmpty()) continue
            facts += PositionFact(
                id = "semi-open-${side.name.lowercase()}",
                text = "${side.displayName()} has a semi-open file on ${files.joinToString(", ")}.",
                conceptIds = listOf("open-file", "rook-activity"),
                importance = 1,
                side = side
            )
        }
        for ((side, files) in isolated) {
            if (files.isEmpty()) continue
            facts += PositionFact(
                id = "isolated-${side.name.lowercase()}",
                text = "${side.displayName()} has isolated pawn(s) on ${files.joinToString(", ")}-file.",
                conceptIds = listOf("isolated-pawn", "pawn-structure"),
                importance = 2,
                side = side
            )
        }
        for ((side, files) in doubled) {
            if (files.isEmpty()) continue
            facts += PositionFact(
                id = "doubled-${side.name.lowercase()}",
                text = "${side.displayName()} has doubled pawn(s) on ${files.joinToString(", ")}-file.",
                conceptIds = listOf("doubled-pawns", "pawn-structure"),
                importance = 2,
                side = side
            )
        }
        for ((side, squares) in passed) {
            if (squares.isEmpty()) continue
            facts += PositionFact(
                id = "passed-${side.name.lowercase()}",
                text = "${side.displayName()} has a passed pawn on ${squares.joinToString(", ")}.",
                conceptIds = listOf("passed-pawn", "pawn-structure"),
                importance = 3,
                side = side,
                squares = squares
            )
        }
        for (square in outposts) {
            val piece = position.pieceAt(square) ?: continue
            facts += PositionFact(
                id = "outpost-$square",
                text = "${piece.name} on $square is on an outpost: protected by a pawn and not challengeable by an enemy pawn.",
                conceptIds = listOf("outpost", "knight-outpost", "weak-square"),
                importance = 2,
                side = piece.side,
                squares = listOf(square)
            )
        }

        if (checks.isNotEmpty()) {
            facts += PositionFact(
                id = "checks",
                text = "There ${if (checks.size == 1) "is" else "are"} ${checks.size} checking move(s) available.",
                conceptIds = listOf("forcing-moves", "checks-captures-threats"),
                importance = 3,
                side = position.sideToMove
            )
        }
        if (captures.isNotEmpty()) {
            facts += PositionFact(
                id = "captures",
                text = "There ${if (captures.size == 1) "is" else "are"} ${captures.size} capture(s) available.",
                conceptIds = listOf("forcing-moves", "checks-captures-threats"),
                importance = 2,
                side = position.sideToMove
            )
        }
        if (threats.isNotEmpty()) {
            facts += PositionFact(
                id = "threats",
                text = "Some candidate moves create a threat against a more valuable piece.",
                conceptIds = listOf("threat-awareness", "forcing-moves"),
                importance = 2,
                side = position.sideToMove
            )
        }
        if (pawnBreaks.isNotEmpty()) {
            facts += PositionFact(
                id = "pawn-breaks",
                text = "A pawn break is available on ${pawnBreaks.joinToString(", ") { it.to }}.",
                conceptIds = listOf("pawn-break", "pawn-structure"),
                importance = 2,
                side = position.sideToMove
            )
        }

        for ((side, ks) in listOf(ChessSide.WHITE to whiteKS, ChessSide.BLACK to blackKS)) {
            if (ks.kingSquare == null) continue
            if (ks.pawnShield <= 1) {
                facts += PositionFact(
                    id = "king-shield-${side.name.lowercase()}",
                    text = "${side.displayName()}'s king on ${ks.kingSquare} has little pawn cover.",
                    conceptIds = listOf("king-safety", "pawn-shield"),
                    importance = 3,
                    side = side,
                    squares = listOfNotNull(ks.kingSquare)
                )
            }
            if (ks.openFilesNearKing.isNotEmpty()) {
                facts += PositionFact(
                    id = "king-open-files-${side.name.lowercase()}",
                    text = "The ${ks.openFilesNearKing.joinToString(", ")}-file(s) near ${side.displayName()}'s king are open.",
                    conceptIds = listOf("king-safety", "open-file"),
                    importance = 3,
                    side = side
                )
            }
            if (ks.backRankWeak) {
                facts += PositionFact(
                    id = "back-rank-${side.name.lowercase()}",
                    text = "${side.displayName()}'s back rank is cramped.",
                    conceptIds = listOf("back-rank-weakness", "king-safety"),
                    importance = 2,
                    side = side
                )
            }
        }

        for ((side, dev) in development) {
            if (position.fullmoveNumber >= 10 && dev <= 1) {
                facts += PositionFact(
                    id = "development-${side.name.lowercase()}",
                    text = "${side.displayName()} is underdeveloped.",
                    conceptIds = listOf("development", "piece-activity"),
                    importance = 2,
                    side = side
                )
            }
        }
        val centerWinner = when {
            (center[ChessSide.WHITE] ?: 0) > (center[ChessSide.BLACK] ?: 0) + 3 -> ChessSide.WHITE
            (center[ChessSide.BLACK] ?: 0) > (center[ChessSide.WHITE] ?: 0) + 3 -> ChessSide.BLACK
            else -> null
        }
        if (centerWinner != null) {
            facts += PositionFact(
                id = "center-control",
                text = "${centerWinner.displayName()} controls more central squares.",
                conceptIds = listOf("central-control", "space"),
                importance = 1,
                side = centerWinner
            )
        }
        return facts
    }

    private fun kingSafety(board: Board, position: Position, side: ChessSide): KingSafety {
        val king = position.kingSquare(side) ?: return KingSafety(null, 0, emptyList(), 0, false)
        val kingSq = squareOf(king) ?: return KingSafety(null, 0, emptyList(), 0, false)
        val rank = king.drop(1).toInt()
        val file = king.first()
        val forward = if (side == ChessSide.WHITE) 1 else -1
        val shieldSquares = buildList {
            for (df in -1..1) {
                val f = file + df
                if (f in 'a'..'h') {
                    val r = rank + forward
                    if (r in 1..8) add("$f$r")
                }
            }
        }
        val shield = shieldSquares.count { sq ->
            position.pieceAt(sq)?.let { it.side == side && it.type == PieceType.PAWN } == true
        }
        val nearFiles = listOf(file - 1, file, file + 1).filter { it in 'a'..'h' }
        val openNear = nearFiles.filter { f ->
            position.pieces.none { it.type == PieceType.PAWN && it.square.first() == f }
        }
        val attackersNear = Square.values().filter { it != Square.NONE }.count { sq ->
            val s = sq.value().lowercase()
            if (s.first() !in nearFiles) return@count false
            if (kotlin.math.abs(s.drop(1).toInt() - rank) > 2) return@count false
            board.squareAttackedBy(sq, libSide(side.opposite())) != 0L
        }
        val homeRank = if (side == ChessSide.WHITE) 1 else 8
        val backRankWeak = rank == homeRank && shield == 0
        return KingSafety(king, shield, openNear, attackersNear, backRankWeak)
    }

    private fun developmentCount(position: Position, side: ChessSide): Int {
        val home = if (side == ChessSide.WHITE) {
            mapOf(
                "b1" to PieceType.KNIGHT, "g1" to PieceType.KNIGHT,
                "c1" to PieceType.BISHOP, "f1" to PieceType.BISHOP
            )
        } else {
            mapOf(
                "b8" to PieceType.KNIGHT, "g8" to PieceType.KNIGHT,
                "c8" to PieceType.BISHOP, "f8" to PieceType.BISHOP
            )
        }
        return home.count { (square, type) ->
            position.pieceAt(square)?.let { it.side != side || it.type != type } ?: true
        }
    }

    private fun centerControl(board: Board, side: ChessSide): Int {
        val squares = listOf("d4", "e4", "d5", "e5")
        return squares.sumOf { name ->
            val sq = squareOf(name) ?: return@sumOf 0
            java.lang.Long.bitCount(board.squareAttackedBy(sq, libSide(side)))
        }
    }

    private fun attackersOf(board: Board, square: Square, side: ChessSide): List<PositionPiece> {
        val bb = board.squareAttackedBy(square, libSide(side))
        if (bb == 0L) return emptyList()
        val out = mutableListOf<PositionPiece>()
        for (sq in Square.values()) {
            if (sq == Square.NONE) continue
            if ((bb and sq.bitboard) == 0L) continue
            val piece = board.getPiece(sq)
            if (piece == Piece.NONE) continue
            out += PositionPiece(sq.value().lowercase(), piece.type, side)
        }
        return out
    }

    private fun squareOf(name: String): Square? = runCatching {
        Square.valueOf(name.trim().uppercase())
    }.getOrNull()

    private fun libSide(side: ChessSide): LibSide =
        if (side == ChessSide.WHITE) LibSide.WHITE else LibSide.BLACK

    private fun PieceType.toLib(): LibPieceType = when (this) {
        PieceType.PAWN -> LibPieceType.PAWN
        PieceType.KNIGHT -> LibPieceType.KNIGHT
        PieceType.BISHOP -> LibPieceType.BISHOP
        PieceType.ROOK -> LibPieceType.ROOK
        PieceType.QUEEN -> LibPieceType.QUEEN
        PieceType.KING -> LibPieceType.KING
    }

    private val Piece.type: PieceType
        get() = when (pieceType) {
            LibPieceType.PAWN -> PieceType.PAWN
            LibPieceType.KNIGHT -> PieceType.KNIGHT
            LibPieceType.BISHOP -> PieceType.BISHOP
            LibPieceType.ROOK -> PieceType.ROOK
            LibPieceType.QUEEN -> PieceType.QUEEN
            LibPieceType.KING -> PieceType.KING
            LibPieceType.NONE -> error("Not a piece")
        }
}
