package com.immodi.chesstrainer.core.engine

import com.immodi.chesstrainer.core.chess.ChessSide
import kotlin.math.abs

/** UCI scores are always reported from the side-to-move's point of view. */
data class EngineScore(
    val cp: Int? = null,
    val mateIn: Int? = null,
    val lowerBound: Boolean = false,
    val upperBound: Boolean = false
) {
    val isMate: Boolean get() = mateIn != null

    fun forWhite(sideToMove: ChessSide): EngineScore =
        if (sideToMove == ChessSide.WHITE) this else EngineScore(
            cp = cp?.let { -it },
            mateIn = mateIn?.let { -it },
            lowerBound = lowerBound,
            upperBound = upperBound
        )

    /** A single comparable number. Mates dominate ordinary evaluations. */
    fun comparableCp(sideToMove: ChessSide): Int {
        val white = forWhite(sideToMove)
        if (white.mateIn != null) {
            val sign = if (white.mateIn >= 0) 1 else -1
            return sign * (100_000 - abs(white.mateIn) * 100)
        }
        return white.cp ?: 0
    }

    fun display(sideToMove: ChessSide? = null): String {
        val score = sideToMove?.let { forWhite(it) } ?: this
        return if (score.mateIn != null) {
            when {
                score.mateIn > 0 -> "M${score.mateIn}"
                score.mateIn < 0 -> "-M${abs(score.mateIn)}"
                else -> "#"
            }
        } else {
            val pawns = (score.cp ?: 0) / 100.0
            when {
                pawns > 0 -> "+%.2f".format(pawns)
                pawns < 0 -> "%.2f".format(pawns)
                else -> "0.00"
            }
        }
    }
}

data class PvLine(
    val rank: Int = 1,
    val depth: Int = 0,
    val score: EngineScore = EngineScore(),
    val pvUci: List<String> = emptyList(),
    val pvSan: List<String> = emptyList(),
    val nodes: Long? = null,
    val timeMs: Long? = null
)

data class AnalysisSnapshot(
    val fen: String,
    val depth: Int = 0,
    val lines: List<PvLine> = emptyList(),
    val bestMoveUci: String? = null,
    val ponderUci: String? = null,
    val complete: Boolean = false,
    val nodes: Long? = null,
    val timeMs: Long? = null,
    val engineName: String? = null
) {
    val bestLine: PvLine? get() = lines.minByOrNull { it.rank }
}

data class EngineBestMove(
    val uci: String?,
    val ponderUci: String? = null
)

data class EngineOption(
    val name: String,
    val type: String,
    val default: String? = null,
    val min: String? = null,
    val max: String? = null,
    val values: List<String> = emptyList()
)

sealed interface EngineState {
    data object Idle : EngineState
    data object Starting : EngineState
    data class Ready(
        val name: String,
        val options: Map<String, EngineOption>
    ) : EngineState
    data class Searching(val fen: String) : EngineState
    data class Failed(val message: String, val cause: Throwable? = null) : EngineState
    data object Closed : EngineState
}

sealed interface SearchLimit {
    data class Depth(val depth: Int) : SearchLimit
    data class Time(val millis: Long) : SearchLimit
    data class Nodes(val nodes: Long) : SearchLimit
    data object Infinite : SearchLimit

    fun uci(): String = when (this) {
        is Depth -> "depth $depth"
        is Time -> "movetime $millis"
        is Nodes -> "nodes $nodes"
        Infinite -> "infinite"
    }
}

data class SearchConfig(
    val multiPv: Int = 1,
    val limit: SearchLimit = SearchLimit.Depth(14),
    val searchMoves: List<String> = emptyList(),
    val threads: Int = 2,
    val hashMb: Int = 64,
    /** Safety timeout for the whole search. A time-limited search gets extra slack. */
    val timeoutMs: Long? = null
) {
    fun effectiveTimeoutMs(): Long = timeoutMs ?: when (val l = limit) {
        is SearchLimit.Time -> l.millis + 10_000
        is SearchLimit.Depth -> 60_000
        is SearchLimit.Nodes -> 60_000
        SearchLimit.Infinite -> 120_000
    }
}

class EngineException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** App-facing engine interface. Implementations own exactly one engine process. */
interface EngineClient {
    val state: kotlinx.coroutines.flow.StateFlow<EngineState>

    suspend fun start(): Boolean

    suspend fun setOption(name: String, value: String)

    fun analyze(fen: String, moves: List<String>, config: SearchConfig): kotlinx.coroutines.flow.Flow<AnalysisSnapshot>

    suspend fun stop()

    suspend fun close()
}
