package com.immodi.chesstrainer.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UciProtocolTest {

    @Test
    fun `parses a multi pv info line`() {
        val info = UciProtocol.parseInfo(
            "info depth 18 seldepth 25 multipv 2 score cp -35 nodes 12345 nps 500000 time 789 pv e2e4 e7e5 g1f3"
        )
        assertNotNull(info)
        assertEquals(18, info!!.depth)
        assertEquals(25, info.seldepth)
        assertEquals(2, info.multipv)
        assertEquals(-35, info.score?.cp)
        assertEquals(12_345L, info.nodes)
        assertEquals(789L, info.timeMs)
        assertEquals(listOf("e2e4", "e7e5", "g1f3"), info.pv)
    }

    @Test
    fun `parses the real Stockfish info format with hashfull and tbhits`() {
        val info = UciProtocol.parseInfo(
            "info depth 1 seldepth 2 multipv 1 score cp 17 nodes 20 nps 20000 hashfull 0 tbhits 0 time 1 pv e2e4"
        )
        assertNotNull(info)
        assertEquals(20L, info!!.nodes)
        assertEquals(1L, info.timeMs)
        assertEquals(listOf("e2e4"), info.pv)
    }

    @Test
    fun `parses mate scores`() {
        val info = UciProtocol.parseInfo("info depth 12 multipv 1 score mate 3 pv h5f7 g8h8 h5h7")
        assertEquals(3, info?.score?.mateIn)
        assertTrue(info?.score?.isMate == true)
    }

    @Test
    fun `parses bestmove and ponder`() {
        val best = UciProtocol.parseBestMove("bestmove e2e4 ponder e7e5")
        assertEquals("e2e4", best?.bestMove)
        assertEquals("e7e5", best?.ponder)
    }

    @Test
    fun `parses none bestmove`() {
        val best = UciProtocol.parseBestMove("bestmove (none)")
        assertEquals(null, best?.bestMove)
    }

    @Test
    fun `parses option declarations`() {
        val option = UciProtocol.parseOption("option name Hash type spin default 16 min 1 max 33554432")
        assertNotNull(option)
        assertEquals("Hash", option!!.name)
        assertEquals("spin", option.type)
        assertEquals("16", option.default)
        assertEquals("1", option.min)
        assertEquals("33554432", option.max)
    }

    @Test
    fun `ignores non-info lines`() {
        assertEquals(null, UciProtocol.parseInfo("readyok"))
        assertEquals(null, UciProtocol.parseInfo("option name Hash type spin default 16 min 1 max 32"))
    }

    @Test
    fun `score perspective flips for black`() {
        val score = EngineScore(cp = 50)
        assertEquals(50, score.forWhite(com.immodi.chesstrainer.core.chess.ChessSide.WHITE).cp)
        assertEquals(-50, score.forWhite(com.immodi.chesstrainer.core.chess.ChessSide.BLACK).cp)
        assertFalse(score.isMate)
    }

    @Test
    fun `mate is comparable above ordinary evaluations`() {
        val mate = EngineScore(mateIn = 2).comparableCp(com.immodi.chesstrainer.core.chess.ChessSide.WHITE)
        val normal = EngineScore(cp = 900).comparableCp(com.immodi.chesstrainer.core.chess.ChessSide.WHITE)
        assertTrue(mate > normal)
    }
}
