package com.immodi.chesstrainer.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessRulesTest {
    private val rules = ChesslibRules()

    @Test
    fun `perft from the starting position`() {
        assertEquals(20, rules.perft(START_FEN, 1))
        assertEquals(400, rules.perft(START_FEN, 2))
        assertEquals(8_902, rules.perft(START_FEN, 3))
        assertEquals(197_281, rules.perft(START_FEN, 4))
    }

    @Test
    fun `perft kiwipete`() {
        val fen = "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"
        assertEquals(48, rules.perft(fen, 1))
        assertEquals(2_039, rules.perft(fen, 2))
        assertEquals(97_862, rules.perft(fen, 3))
    }

    @Test
    fun `fen round trip and side to move`() {
        val fen = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3"
        val position = rules.position(fen)
        assertEquals(ChessSide.WHITE, position.sideToMove)
        assertEquals(fen, position.fen)
        assertEquals("e1", position.kingSquare(ChessSide.WHITE))
        assertEquals("e8", position.kingSquare(ChessSide.BLACK))
    }

    @Test
    fun `castling moves and updates the rook`() {
        val fen = "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"
        val moves = rules.legalMoves(fen)
        assertTrue(moves.any { it.uci == "e1g1" })
        assertTrue(moves.any { it.uci == "e1c1" })
        val after = rules.applyUci(fen, "e1g1")
        assertNotNull(after)
        assertEquals("g1", after!!.kingSquare(ChessSide.WHITE))
        assertEquals("f1", after.pieceAt("f1")?.square)
        assertEquals("R", after.pieceAt("f1")?.fenLetter)
    }

    @Test
    fun `en passant is available and removes the captured pawn`() {
        val fen = "rnbqkbnr/ppp1p1pp/8/3pPp2/8/8/PPPP1PPP/RNBQKBNR w KQkq f6 0 3"
        val moves = rules.legalMoves(fen)
        assertTrue(moves.any { it.uci == "e5f6" })
        val after = rules.applyUci(fen, "e5f6")
        assertNotNull(after)
        assertNull(after!!.pieceAt("f5"))
        assertEquals("P", after.pieceAt("f6")?.fenLetter)
    }

    @Test
    fun `promotion requires a piece and changes the material`() {
        val fen = "8/P7/8/8/8/8/8/4K2k w - - 0 1"
        val moves = rules.legalMoves(fen)
        assertTrue(moves.any { it.uci == "a7a8q" })
        assertTrue(moves.any { it.uci == "a7a8n" })
        val after = rules.applyUci(fen, "a7a8q")
        assertNotNull(after)
        assertEquals("Q", after!!.pieceAt("a8")?.fenLetter)
    }

    @Test
    fun `checkmate and stalemate are distinguished`() {
        val mate = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3"
        val matePosition = rules.position(mate)
        assertTrue(matePosition.isCheckmate)
        assertFalse(matePosition.isStalemate)

        val stalemate = "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"
        val stalematePosition = rules.position(stalemate)
        assertTrue(stalematePosition.isStalemate)
        assertFalse(stalematePosition.isCheckmate)
    }

    @Test
    fun `san and uci conversion round trips`() {
        val fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        assertEquals("e4", rules.toSan(fen, "e2e4"))
        assertEquals("e2e4", rules.applySan(fen, "e4")?.uci)
        assertEquals("Nf3", rules.toSan(fen, "g1f3"))
        assertEquals("g1f3", rules.applySan(fen, "Nf3")?.uci)
    }

    @Test
    fun `illegal moves are rejected`() {
        assertFalse(rules.isLegal(START_FEN, "e2e5"))
        assertNull(rules.applyUci(START_FEN, "e2e5"))
        assertNull(rules.applySan(START_FEN, "Qh5"))
    }

    @Test
    fun `invalid fen is rejected`() {
        assertFalse(rules.isValidFen("not a fen"))
        assertFalse(rules.isValidFen("8/8/8/8/8/8/8/8 w - - 0 1"))
        assertTrue(rules.isValidFen(START_FEN))
    }
}
