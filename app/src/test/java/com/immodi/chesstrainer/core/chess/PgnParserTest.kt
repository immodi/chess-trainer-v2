package com.immodi.chesstrainer.core.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PgnParserTest {
    private val rules = ChesslibRules()

    @Test
    fun `parses headers comments and variations`() {
        val pgn = """
            [Event "Test"]
            [Site "Local"]
            [Date "2024.01.02"]
            [White "Alice"]
            [Black "Bob"]
            [Result "1-0"]

            1. e4 e5 (1... c5 2. Nf3) 2. Nf3 Nc6 3. Bb5 a6 {A useful comment} 4. Ba4 Nf6 1-0
        """.trimIndent()
        val games = rules.parsePgn(pgn)
        assertEquals(1, games.size)
        val game = games.first()
        assertEquals("Alice", game.white)
        assertEquals("Bob", game.black)
        assertEquals("1-0", game.result)
        assertEquals(8, game.tree.mainline().size)
        assertEquals("e4", game.tree.mainline().first().move?.san)
        val e4 = game.tree.root.children.first()
        assertEquals("e4", e4.move?.san)
        assertEquals(2, e4.children.size)
        assertEquals("e5", e4.children[0].move?.san)
        assertEquals("c5", e4.children[1].move?.san)
        assertEquals("Nf3", e4.children[1].children.first().move?.san)
        val a6 = game.tree.mainline().first { it.move?.san == "a6" }
        assertEquals("A useful comment", a6.comment)
    }

    @Test
    fun `exports a legal pgn that parses again`() {
        val pgn = """
            [Event "Export test"]
            [White "White"]
            [Black "Black"]
            [Result "*"]

            1. d4 d5 2. c4 e6 3. Nc3 Nf6 *
        """.trimIndent()
        val game = rules.parsePgn(pgn).first()
        val exported = rules.exportPgn(game)
        val reparsed = rules.parsePgn(exported).first()
        assertEquals(game.tree.mainline().map { it.move?.uci }, reparsed.tree.mainline().map { it.move?.uci })
        assertTrue(exported.contains("[Event \"Export test\"]"))
        assertTrue(exported.contains("3. Nc3"))
    }

    @Test
    fun `parses a custom starting fen`() {
        val pgn = """
            [Event "FEN test"]
            [FEN "8/P7/8/8/8/8/8/4K2k w - - 0 1"]
            [SetUp "1"]
            [Result "*"]

            1. a8=Q *
        """.trimIndent()
        val game = rules.parsePgn(pgn).first()
        assertEquals("8/P7/8/8/8/8/8/4K2k w - - 0 1", game.startFen)
        val move = game.tree.mainline().first().move
        assertNotNull(move)
        assertEquals("a7a8q", move?.uci)
        val after = rules.applyUci(game.startFen, move!!.uci)
        assertEquals("Q", after?.pieceAt("a8")?.fenLetter)
    }

    @Test(expected = PgnParseException::class)
    fun `rejects an illegal move instead of corrupting the game`() {
        val pgn = """
            [Event "Bad"]
            [Result "*"]

            1. e4 e5 2. Qh5 Qh4 3. Ke3 *
        """.trimIndent()
        rules.parsePgn(pgn)
    }

    @Test
    fun `pgn builder produces a parseable game`() {
        val pgn = PgnBuilder.build(
            headers = mapOf("Event" to "Built", "White" to "A", "Black" to "B"),
            sanMoves = listOf("e4", "e5", "Nf3", "Nc6"),
            result = "*"
        )
        val game = rules.parsePgn(pgn).first()
        assertEquals(listOf("e2e4", "e7e5", "g1f3", "b8c6"), game.tree.mainline().map { it.move?.uci })
    }
}
