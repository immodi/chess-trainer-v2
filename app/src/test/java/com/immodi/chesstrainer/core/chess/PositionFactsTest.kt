package com.immodi.chesstrainer.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionFactsTest {
    private val rules = ChesslibRules()
    private val extractor = PositionFactExtractor(rules)

    @Test
    fun `extracts facts from the starting position without crashing`() {
        val facts = extractor.extract(START_FEN)
        assertEquals(ChessSide.WHITE, facts.sideToMove)
        assertEquals(39, facts.material[ChessSide.WHITE])
        assertEquals(39, facts.material[ChessSide.BLACK])
        assertNotNull(facts.facts)
    }

    @Test
    fun `extracts facts when a pawn break touches an empty square`() {
        val facts = extractor.extract("r1bqk2r/pp3ppp/2n1pn2/2bp4/8/1PN1PN2/PBPP1PPP/R2QKB1R w KQkq - 0 6")
        assertTrue(facts.facts.any { it.id == "pawn-breaks" })
    }

    @Test
    fun `finds a loose piece and a passed pawn`() {
        val loose = extractor.extract("4k3/8/8/3q4/8/8/8/3QK3 w - - 0 1")
        assertTrue(loose.hanging.any { it.square == "d5" })

        val passed = extractor.extract("8/8/1k6/1P6/8/8/8/4K3 w - - 0 1")
        assertTrue(passed.passedPawns[ChessSide.WHITE]?.contains("b5") == true)
    }
}
