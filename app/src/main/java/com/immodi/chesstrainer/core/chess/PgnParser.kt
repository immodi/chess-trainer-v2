package com.immodi.chesstrainer.core.chess

import java.util.Locale

class PgnParseException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * A small, dependency-free PGN reader/writer. Chess legality is delegated to
 * [ChessRules]; this class only handles PGN syntax, branching, comments, and
 * NAGs. Every parsed move is validated before it enters the tree.
 */
object PgnParser {

    private val headerRegex = Regex("""^\s*\[(\w+)\s+"((?:[^"\\]|\\.)*)"\]\s*$""")
    private val resultTokens = setOf("1-0", "0-1", "1/2-1/2", "1/2", "0.5-0.5", "*")
    private val moveNumberPrefix = Regex("""^\d+\.(?:\.\.)?""")
    private val trailingNag = Regex("""\s*\$(\d+)\s*$""")

    private class MNode(
        val fen: String,
        val move: ChessMove?,
        val parent: MNode?
    ) {
        val children = mutableListOf<MNode>()
        var comment: String? = null
        val nags = mutableListOf<String>()

        fun immutable(): GameNode = GameNode(
            move = move,
            fen = fen,
            comment = comment,
            nags = nags.toList(),
            children = children.map { it.immutable() }
        )
    }

    fun parse(pgn: String, rules: ChessRules): List<ParsedPgnGame> {
        val normalised = pgn.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalised.isBlank()) return emptyList()
        val chunks = splitGames(normalised)
        val games = mutableListOf<ParsedPgnGame>()
        for ((index, chunk) in chunks.withIndex()) {
            try {
                games += parseOne(chunk, rules)
            } catch (e: PgnParseException) {
                throw PgnParseException("Game ${index + 1}: ${e.message}", e)
            } catch (e: Exception) {
                throw PgnParseException("Game ${index + 1}: ${e.message ?: "invalid PGN"}", e)
            }
        }
        return games
    }

    private fun splitGames(text: String): List<String> {
        val lines = text.lines()
        val chunks = mutableListOf<StringBuilder>()
        var current: StringBuilder? = null
        var movesStarted = false
        for (line in lines) {
            val trimmed = line.trim()
            val isHeader = headerRegex.matches(trimmed)
            if (isHeader) {
                if (current != null && movesStarted) {
                    chunks += current
                    current = StringBuilder()
                }
                if (current == null) current = StringBuilder()
                current.appendLine(line)
                movesStarted = false
            } else {
                if (current == null) current = StringBuilder()
                current.appendLine(line)
                if (trimmed.isNotEmpty()) movesStarted = true
            }
        }
        if (current != null && current.isNotBlank()) chunks += current

        // A PGN without [Event]/headers but with several games separated by a
        // result and a blank line is rare; keep it as one game rather than
        // guessing and corrupting the move tree.
        return chunks.map { it.toString().trim() }.filter { it.isNotBlank() }
    }

    private fun parseOne(chunk: String, rules: ChessRules): ParsedPgnGame {
        val headers = linkedMapOf<String, String>()
        val movetext = StringBuilder()
        for (line in chunk.lines()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                if (movetext.isNotEmpty()) movetext.append(' ')
                continue
            }
            val match = headerRegex.matchEntire(trimmed)
            if (match != null) {
                val key = match.groupValues[1]
                val value = unescape(match.groupValues[2])
                headers[key] = value
            } else {
                movetext.append(line).append(' ')
            }
        }

        val startFen = headers["FEN"]?.takeIf { it.isNotBlank() } ?: START_FEN
        if (!rules.isValidFen(startFen)) {
            throw PgnParseException("Invalid starting FEN: $startFen")
        }

        val root = MNode(startFen, null, null)
        val scanner = Scanner(movetext.toString(), rules)
        var current = root
        val stack = ArrayDeque<MNode>()
        var parsedResult: String? = null
        var tokenCount = 0

        while (true) {
            val token = scanner.next() ?: break
            when (token.kind) {
                TokenKind.EOF -> break
                TokenKind.COMMENT -> {
                    if (current !== root) {
                        current.comment = listOfNotNull(current.comment, token.text.trim())
                            .filter { it.isNotBlank() }
                            .joinToString(" ")
                    }
                }
                TokenKind.NAG -> if (current !== root) current.nags += token.text
                TokenKind.OPEN_VARIATION -> {
                    stack.addLast(current)
                    current = current.parent ?: current
                }
                TokenKind.CLOSE_VARIATION -> {
                    current = stack.removeLastOrNull() ?: root
                }
                TokenKind.RESULT -> {
                    parsedResult = token.text
                    break
                }
                TokenKind.MOVE -> {
                    tokenCount++
                    val san = token.text.trim()
                    if (san.isBlank()) continue
                    val move = rules.applySan(current.fen, san)
                        ?: throw PgnParseException(
                            "Illegal or unreadable move '$san' at ${describeFen(current.fen)}"
                        )
                    val after = rules.applyUci(current.fen, move.uci)
                        ?: throw PgnParseException("Move '${move.uci}' could not be replayed")
                    val normalizedSan = cleanSan(san)
                    val node = MNode(
                        fen = after.fen,
                        move = ChessMove(move.uci, normalizedSan),
                        parent = current
                    )
                    current.children += node
                    current = node
                }
            }
        }

        if (tokenCount == 0 && headers.isEmpty()) {
            throw PgnParseException("No PGN headers or moves found")
        }

        val result = parsedResult
            ?: headers["Result"]?.takeIf { it in resultTokens }
            ?: "*"
        headers["Result"] = result
        return ParsedPgnGame(
            headers = headers,
            startFen = startFen,
            result = result,
            tree = GameTree(startFen, root.immutable()),
            rawPgn = chunk.trim()
        )
    }

    private fun describeFen(fen: String): String = fen.substringBefore(' ')

    private fun cleanSan(raw: String): String =
        raw.trim()
            .replace(Regex("[!?]+$"), "")
            .replace('0', 'O')
            .replace(Regex("\\s*(e\\.p\\.|ep)$", RegexOption.IGNORE_CASE), "")

    private fun unescape(s: String): String =
        s.replace("\\\"", "\"").replace("\\\\", "\\")

    private fun escape(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"")

    private class Token(val kind: TokenKind, val text: String = "")
    private enum class TokenKind { MOVE, COMMENT, NAG, OPEN_VARIATION, CLOSE_VARIATION, RESULT, EOF }

    private class Scanner(private val text: String, private val rules: ChessRules) {
        private var index = 0

        fun next(): Token? {
            skipWhitespace()
            if (index >= text.length) return Token(TokenKind.EOF)
            return when (val ch = text[index]) {
                '{' -> readBraceComment()
                ';' -> readLineComment()
                '(' -> { index++; Token(TokenKind.OPEN_VARIATION) }
                ')' -> { index++; Token(TokenKind.CLOSE_VARIATION) }
                '$' -> readNag()
                else -> readWord(ch)
            }
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index++
        }

        private fun readBraceComment(): Token {
            index++ // skip {
            val start = index
            while (index < text.length && text[index] != '}') index++
            val comment = text.substring(start, index)
            if (index < text.length) index++ // skip }
            return Token(TokenKind.COMMENT, comment)
        }

        private fun readLineComment(): Token {
            index++ // skip ;
            val start = index
            while (index < text.length && text[index] != '\n') index++
            return Token(TokenKind.COMMENT, text.substring(start, index))
        }

        private fun readNag(): Token {
            index++ // skip $
            val start = index
            while (index < text.length && text[index].isDigit()) index++
            return Token(TokenKind.NAG, text.substring(start, index))
        }

        private fun readWord(first: Char): Token {
            val start = index
            while (index < text.length) {
                val c = text[index]
                if (c.isWhitespace() || c == '{' || c == '}' || c == '(' || c == ')' || c == ';') break
                index++
            }
            var word = text.substring(start, index)
            if (word.isEmpty()) {
                index++
                return next() ?: Token(TokenKind.EOF)
            }

            // A move number glued to a move: "1.e4" / "12...Nf6".
            word = word.replace(moveNumberPrefix, "")
            // A NAG glued to a move: "Nf3$1".
            val nagMatch = trailingNag.find(word)
            if (nagMatch != null) {
                // The scanner cannot easily return two tokens; stash the NAG by
                // stripping it here. The NAG is cosmetic, and no chess decision
                // depends on it.
                word = word.substring(0, nagMatch.range.first).trim()
            }
            if (word.isBlank()) return next() ?: Token(TokenKind.EOF)

            if (word in resultTokens) return Token(TokenKind.RESULT, normalizeResult(word))

            val cleaned = cleanSan(word)
            // Skip a stray move number such as "1." or "1..."
            if (cleaned.matches(Regex("""\d+\.*"""))) return next() ?: Token(TokenKind.EOF)

            return Token(TokenKind.MOVE, cleaned)
        }

        private fun normalizeResult(r: String): String = when (r) {
            "1/2", "0.5-0.5" -> "1/2-1/2"
            else -> r
        }
    }

    // ------------------------------------------------------------------ export

    fun export(game: ParsedPgnGame): String {
        val headers = LinkedHashMap(game.headers)
        if (game.startFen != START_FEN) {
            headers["FEN"] = game.startFen
            headers["SetUp"] = "1"
        }
        headers["Result"] = game.result

        val preferredOrder = listOf(
            "Event", "Site", "Date", "Round", "White", "Black", "Result",
            "TimeControl", "Termination", "FEN", "SetUp"
        )
        val ordered = LinkedHashMap<String, String>()
        for (key in preferredOrder) {
            headers[key]?.let { ordered[key] = it }
        }
        for ((key, value) in headers) {
            if (key !in ordered) ordered[key] = value
        }

        val out = StringBuilder()
        for ((key, value) in ordered) {
            out.append('[').append(key).append(" \"").append(escape(value)).append("\"]\n")
        }
        out.append('\n')
        if (game.tree.root.children.isNotEmpty()) {
            out.append(renderLine(game.tree.root, 0, 0, true))
            out.append(' ')
        }
        out.append(game.result).append('\n')
        return out.toString()
    }

    /**
     * Render the line starting at [parent].children[mainIndex], including all
     * alternative siblings as parenthesised variations.
     */
    private fun renderLine(
        parent: GameNode,
        mainIndex: Int,
        startPly: Int,
        lineStart: Boolean
    ): String {
        val out = StringBuilder()
        var currentParent = parent
        var index = mainIndex
        var ply = startPly
        var isLineStart = lineStart

        while (true) {
            val main = currentParent.children.getOrNull(index) ?: break
            appendMove(out, main, ply, isLineStart)

            // Alternatives to [main] are its siblings after it. They are
            // written immediately after the main move, as PGN requires.
            for (altIndex in index + 1 until currentParent.children.size) {
                out.append(" (")
                out.append(renderLine(currentParent, altIndex, ply, true))
                out.append(')')
            }

            currentParent = main
            index = 0
            ply += 1
            isLineStart = false
        }
        return out.toString()
    }

    private fun appendMove(out: StringBuilder, node: GameNode, ply: Int, lineStart: Boolean) {
        val move = node.move ?: return
        val number = ply / 2 + 1
        if (out.isNotEmpty()) out.append(' ')
        if (ply % 2 == 0) {
            out.append(number).append(". ")
        } else if (lineStart) {
            out.append(number).append("... ")
        }
        out.append(move.san ?: move.uci)
        node.comment?.takeIf { it.isNotBlank() }?.let {
            out.append(" {").append(it.replace("}", "]").trim()).append('}')
        }
        for (nag in node.nags) {
            out.append(" $").append(nag.removePrefix("$"))
        }
    }

    fun mainlineSan(game: ParsedPgnGame): List<String> =
        game.tree.mainline().mapNotNull { it.move?.let { m -> m.san ?: m.uci } }

    fun mainlineUci(game: ParsedPgnGame): List<String> =
        game.tree.mainline().mapNotNull { it.move?.uci }

    fun lineToString(line: List<String>, startPly: Int = 0): String {
        val out = StringBuilder()
        line.forEachIndexed { offset, san ->
            val ply = startPly + offset
            if (ply % 2 == 0) {
                if (out.isNotEmpty()) out.append(' ')
                out.append(ply / 2 + 1).append(". ").append(san)
            } else {
                if (out.isNotEmpty()) out.append(' ')
                out.append(san)
            }
        }
        return out.toString()
    }

    fun normaliseResult(result: String): String = result.trim().lowercase(Locale.ROOT).let {
        when (it) {
            "1-0", "0-1", "1/2-1/2", "*" -> it
            "white", "whitewon", "white won" -> "1-0"
            "black", "blackwon", "black won" -> "0-1"
            "draw", "drawn" -> "1/2-1/2"
            else -> "*"
        }
    }
}
