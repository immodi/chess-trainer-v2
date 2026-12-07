package com.immodi.chesstrainer.core.chess

object PgnBuilder {
    fun build(
        headers: Map<String, String>,
        startFen: String = START_FEN,
        sanMoves: List<String>,
        result: String = "*"
    ): String {
        val allHeaders = LinkedHashMap(headers)
        allHeaders["Result"] = result
        if (startFen != START_FEN) {
            allHeaders["FEN"] = startFen
            allHeaders["SetUp"] = "1"
        }
        val order = listOf(
            "Event", "Site", "Date", "Round", "White", "Black", "Result",
            "TimeControl", "Termination", "FEN", "SetUp"
        )
        val out = StringBuilder()
        for (key in order) {
            allHeaders[key]?.let { out.append('[').append(key).append(" \"").append(escape(it)).append("\"]\n") }
        }
        for ((key, value) in allHeaders) {
            if (key !in order) out.append('[').append(key).append(" \"").append(escape(value)).append("\"]\n")
        }
        out.append('\n')
        val side = if (startFen.split(Regex("\\s+")).getOrNull(1) == "b") ChessSide.BLACK else ChessSide.WHITE
        if (sanMoves.isNotEmpty()) {
            out.append(PgnParser.lineToString(sanMoves, if (side == ChessSide.BLACK) 1 else 0))
            out.append(' ')
        }
        out.append(result).append('\n')
        return out.toString()
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
