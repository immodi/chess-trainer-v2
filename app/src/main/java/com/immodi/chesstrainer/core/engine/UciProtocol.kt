package com.immodi.chesstrainer.core.engine

/** Parsing for the subset of UCI that Stockfish emits. */
object UciProtocol {

    data class InfoUpdate(
        val depth: Int? = null,
        val seldepth: Int? = null,
        val multipv: Int = 1,
        val score: EngineScore? = null,
        val nodes: Long? = null,
        val nps: Long? = null,
        val timeMs: Long? = null,
        val pv: List<String> = emptyList()
    )

    data class BestMoveUpdate(
        val bestMove: String?,
        val ponder: String? = null
    )

    fun parseInfo(line: String): InfoUpdate? {
        if (!line.startsWith("info ")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        var depth: Int? = null
        var seldepth: Int? = null
        var multipv = 1
        var score: EngineScore? = null
        var nodes: Long? = null
        var nps: Long? = null
        var timeMs: Long? = null
        val pv = mutableListOf<String>()

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> depth = tokens.getOrNull(i + 1)?.toIntOrNull()
                "seldepth" -> seldepth = tokens.getOrNull(i + 1)?.toIntOrNull()
                "multipv" -> multipv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 1
                "nodes" -> nodes = tokens.getOrNull(i + 1)?.toLongOrNull()
                "nps" -> nps = tokens.getOrNull(i + 1)?.toLongOrNull()
                "time" -> timeMs = tokens.getOrNull(i + 1)?.toLongOrNull()
                "score" -> {
                    val kind = tokens.getOrNull(i + 1)
                    val value = tokens.getOrNull(i + 2)?.toIntOrNull()
                    var lower = false
                    var upper = false
                    var j = i + 3
                    while (j < tokens.size) {
                        when (tokens[j]) {
                            "lowerbound" -> lower = true
                            "upperbound" -> upper = true
                            else -> break
                        }
                        j++
                    }
                    score = when (kind) {
                        "cp" -> EngineScore(cp = value, lowerBound = lower, upperBound = upper)
                        "mate" -> EngineScore(mateIn = value, lowerBound = lower, upperBound = upper)
                        else -> null
                    }
                    i = j - 1
                }
                "pv" -> {
                    for (j in i + 1 until tokens.size) {
                        val move = tokens[j]
                        if (move == "pv" || move == "bmc") continue
                        if (move.matches(Regex("[a-h][1-8][a-h][1-8][qrbn]?"))) pv += move
                        else break
                    }
                    break
                }
                "currmove", "currmovenumber", "hashfull", "tbhits", "cpuload" -> {
                    // These fields carry one value; skip it and keep parsing
                    // the rest of the info line so the PV is not lost.
                    i++
                }
                "string" -> {
                    // A free-form message has no analysis fields after it.
                    i = tokens.size
                }
                "refutation", "currline" -> {
                    // Rare, non-PV fields. Skip their remainder but never a PV
                    // that appears later in the same line.
                    i = tokens.size
                }
            }
            i++
        }

        if (depth == null && score == null && pv.isEmpty()) return null
        return InfoUpdate(depth, seldepth, multipv, score, nodes, nps, timeMs, pv)
    }

    fun parseBestMove(line: String): BestMoveUpdate? {
        if (!line.startsWith("bestmove")) return null
        val tokens = line.trim().split(Regex("\\s+"))
        val best = tokens.getOrNull(1)?.takeIf { it != "(none)" }
        val ponder = tokens.indexOf("ponder").takeIf { it >= 0 }?.let { tokens.getOrNull(it + 1) }
        return BestMoveUpdate(best, ponder)
    }

    fun parseIdName(line: String): String? =
        if (line.startsWith("id name ")) line.removePrefix("id name ").trim() else null

    fun parseOption(line: String): EngineOption? {
        if (!line.startsWith("option name ")) return null
        val rest = line.removePrefix("option name ")
        val typeIndex = rest.indexOf(" type ")
        if (typeIndex < 0) return null
        val name = rest.substring(0, typeIndex)
        val afterType = rest.substring(typeIndex + " type ".length)
        val type = afterType.substringBefore(' ')
        fun field(key: String): String? {
            val marker = " $key "
            val at = afterType.indexOf(marker)
            if (at < 0) return null
            val start = at + marker.length
            val restAfter = afterType.substring(start)
            val ends = listOf(" default ", " min ", " max ", " var ")
                .mapNotNull { token -> restAfter.indexOf(token).takeIf { it > 0 } }
            val end = ends.minOrNull() ?: restAfter.length
            return restAfter.substring(0, end).trim()
        }
        val values = mutableListOf<String>()
        var idx = 0
        while (true) {
            val at = afterType.indexOf(" var ", idx)
            if (at < 0) break
            val start = at + " var ".length
            val next = afterType.indexOf(" var ", start)
            values += afterType.substring(start, if (next < 0) afterType.length else next).trim()
            idx = if (next < 0) afterType.length else next
        }
        return EngineOption(
            name = name,
            type = type,
            default = field("default"),
            min = field("min"),
            max = field("max"),
            values = values
        )
    }
}
