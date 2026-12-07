package com.immodi.chesstrainer.feature.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.PgnBuilder
import com.immodi.chesstrainer.core.chess.START_FEN
import com.immodi.chesstrainer.core.engine.SearchConfig
import com.immodi.chesstrainer.core.engine.SearchLimit
import com.immodi.chesstrainer.data.repository.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

enum class PlayPhase { SETUP, PLAYING, FINISHED }

enum class ColorChoice(val label: String) {
    WHITE("White"),
    BLACK("Black"),
    RANDOM("Random")
}

enum class PlayTimeControl(val label: String, val millis: Long?) {
    UNTIMED("Untimed", null),
    BLITZ_5("5 min", 5 * 60_000L),
    RAPID_10("10 min", 10 * 60_000L),
    CLASSICAL_15("15 min", 15 * 60_000L)
}

data class EnginePreset(
    val id: String,
    val name: String,
    val description: String,
    val skillLevel: Int,
    val limitStrength: Boolean,
    val elo: Int?,
    val thinkMs: Long
)

object EnginePresets {
    val all = listOf(
        EnginePreset(
            "beginner", "Beginner",
            "Makes frequent mistakes. Useful for practicing simple plans and basic tactics.",
            skillLevel = 0, limitStrength = true, elo = 800, thinkMs = 250
        ),
        EnginePreset(
            "casual", "Casual",
            "Punishes obvious blunders but leaves room for ideas. A good default for learning.",
            skillLevel = 3, limitStrength = true, elo = 1100, thinkMs = 350
        ),
        EnginePreset(
            "club", "Club",
            "Consistent tactics and fewer free moves. Expect to calculate.",
            skillLevel = 6, limitStrength = true, elo = 1500, thinkMs = 500
        ),
        EnginePreset(
            "strong", "Strong",
            "A demanding opponent. Use it when you want the position to be tested.",
            skillLevel = 10, limitStrength = true, elo = 2000, thinkMs = 700
        ),
        EnginePreset(
            "full", "Full strength",
            "No strength limit. Stockfish will play the best move it can find in the time available.",
            skillLevel = 20, limitStrength = false, elo = null, thinkMs = 900
        )
    )

    fun byId(id: String): EnginePreset = all.firstOrNull { it.id == id } ?: all[2]
}

data class PlayUiState(
    val phase: PlayPhase = PlayPhase.SETUP,
    val colorChoice: ColorChoice = ColorChoice.WHITE,
    val preset: EnginePreset = EnginePresets.byId("club"),
    val timeControl: PlayTimeControl = PlayTimeControl.UNTIMED,
    val playerColor: ChessSide = ChessSide.WHITE,
    val orientation: ChessSide = ChessSide.WHITE,
    val startFen: String = START_FEN,
    val positionLabel: String? = null,
    val fen: String = START_FEN,
    val moves: List<ChessMove> = emptyList(),
    val moveSan: List<String> = emptyList(),
    val lastMove: ChessMove? = null,
    val whiteTimeMs: Long? = null,
    val blackTimeMs: Long? = null,
    val paused: Boolean = false,
    val thinking: Boolean = false,
    val result: String? = null,
    val resultReason: String? = null,
    val savedGameId: String? = null,
    val message: String? = null,
    val prompt: String? = null,
    val settings: UserSettings = UserSettings()
) {
    val playerTurn: Boolean
        get() = fen.split(Regex("\\s+")).getOrNull(1) == playerColor.fenLetter()
}

class PlayViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(PlayUiState())
    val state: StateFlow<PlayUiState> = _state.asStateFlow()

    private var engineJob: Job? = null
    private var clockJob: Job? = null
    private var settings: UserSettings = UserSettings()

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collect {
                settings = it
                _state.value = _state.value.copy(settings = it)
            }
        }
    }

    fun setColor(choice: ColorChoice) {
        _state.value = _state.value.copy(colorChoice = choice)
    }

    fun setPreset(preset: EnginePreset) {
        _state.value = _state.value.copy(preset = preset)
    }

    fun setTimeControl(control: PlayTimeControl) {
        _state.value = _state.value.copy(timeControl = control)
    }

    fun startGame() {
        val state = _state.value
        val color = when (state.colorChoice) {
            ColorChoice.WHITE -> ChessSide.WHITE
            ColorChoice.BLACK -> ChessSide.BLACK
            ColorChoice.RANDOM -> if (Random.nextBoolean()) ChessSide.WHITE else ChessSide.BLACK
        }
        startFrom(state.startFen, color)
    }

    fun startFromFen(fen: String, label: String? = null) {
        val state = _state.value
        val color = when (state.colorChoice) {
            ColorChoice.WHITE -> ChessSide.WHITE
            ColorChoice.BLACK -> ChessSide.BLACK
            ColorChoice.RANDOM -> if (Random.nextBoolean()) ChessSide.WHITE else ChessSide.BLACK
        }
        startFrom(fen, color, label)
    }

    fun startFrom(fen: String, color: ChessSide, label: String? = null) {
        if (!container.chessRules.isValidFen(fen)) {
            _state.value = _state.value.copy(message = "That FEN is not a valid chess position.")
            return
        }
        val state = _state.value
        val clock = state.timeControl.millis
        engineJob?.cancel()
        clockJob?.cancel()
        _state.value = state.copy(
            phase = PlayPhase.PLAYING,
            playerColor = color,
            orientation = color,
            startFen = fen,
            positionLabel = label,
            fen = fen,
            moves = emptyList(),
            moveSan = emptyList(),
            lastMove = null,
            whiteTimeMs = clock,
            blackTimeMs = clock,
            paused = false,
            thinking = false,
            result = null,
            resultReason = null,
            savedGameId = null,
            message = null
        )
        startClock()
        val sideToMove = container.chessRules.position(fen).sideToMove
        if (sideToMove != color) {
            engineMove()
        } else if (state.settings.coachingPrompts) {
            _state.value = _state.value.copy(
                prompt = container.positionFacts.extract(fen).facts
                    .firstOrNull { it.importance >= 3 }?.text
            )
        }
    }

    fun playMove(from: String, to: String, promotion: Char?) {
        val state = _state.value
        if (state.phase != PlayPhase.PLAYING || state.paused || state.thinking) return
        val position = container.chessRules.position(state.fen)
        if (position.sideToMove != state.playerColor) return
        val move = position.findMove(from, to, promotion) ?: return
        applyMove(move)
        if (_state.value.phase == PlayPhase.PLAYING && _state.value.fen
                .split(Regex("\\s+")).getOrNull(1) != state.playerColor.fenLetter()
        ) {
            engineMove()
        }
    }

    private fun applyMove(move: ChessMove) {
        val state = _state.value
        val after = container.chessRules.applyUci(state.fen, move.uci) ?: return
        val san = container.chessRules.toSan(state.fen, move.uci) ?: move.uci
        val newMove = move.copy(san = san)
        val moves = state.moves + newMove
        val sans = state.moveSan + san
        val newState = state.copy(
            fen = after.fen,
            moves = moves,
            moveSan = sans,
            lastMove = newMove
        )
        val prompt = if (newState.settings.coachingPrompts) {
            container.positionFacts.extract(after.fen).facts
                .firstOrNull { it.importance >= 3 }?.text
        } else null
        _state.value = newState.copy(prompt = prompt)
        checkGameOver(after)
    }

    private fun checkGameOver(position: com.immodi.chesstrainer.core.chess.Position) {
        val state = _state.value
        val result: String?
        val reason: String?
        when {
            position.isCheckmate -> {
                val winner = position.sideToMove.opposite()
                result = if (winner == ChessSide.WHITE) "1-0" else "0-1"
                reason = "Checkmate"
            }
            position.isStalemate -> {
                result = "1/2-1/2"
                reason = "Stalemate"
            }
            position.isDraw -> {
                result = "1/2-1/2"
                reason = "Draw"
            }
            else -> {
                result = null
                reason = null
            }
        }
        if (result != null) {
            _state.value = state.copy(
                phase = PlayPhase.FINISHED,
                thinking = false,
                result = result,
                resultReason = reason
            )
            engineJob?.cancel()
            clockJob?.cancel()
            saveGame(result, reason ?: "")
        }
    }

    private fun engineMove() {
        val state = _state.value
        if (state.phase != PlayPhase.PLAYING) return
        engineJob?.cancel()
        engineJob = viewModelScope.launch {
            _state.value = _state.value.copy(thinking = true, message = null)
            try {
                container.engine.start()
                val preset = _state.value.preset
                runCatching { container.engine.setOption("Skill Level", preset.skillLevel.toString()) }
                runCatching { container.engine.setOption("UCI_LimitStrength", preset.limitStrength.toString()) }
                preset.elo?.let { elo ->
                    runCatching { container.engine.setOption("UCI_Elo", elo.toString()) }
                }
                val current = _state.value
                val thinkMs = current.timeControl.millis?.let { remaining ->
                    val left = if (current.playerColor == ChessSide.WHITE) current.blackTimeMs else current.whiteTimeMs
                    ((left ?: remaining) / 40).coerceIn(120L, 1_500L)
                } ?: preset.thinkMs
                val snapshot = container.engine.analyze(
                    fen = current.fen,
                    moves = emptyList(),
                    config = SearchConfig(
                        multiPv = 1,
                        limit = SearchLimit.Time(thinkMs),
                        threads = settings.engineThreads,
                        hashMb = settings.engineHashMb
                    )
                ).last()
                val best = snapshot.bestMoveUci
                if (best == null) {
                    _state.value = _state.value.copy(thinking = false, message = "The engine returned no move.")
                    return@launch
                }
                val move = container.chessRules.position(_state.value.fen).legalMoves
                    .firstOrNull { it.uci == best }
                _state.value = _state.value.copy(thinking = false)
                if (move != null) {
                    applyMove(move)
                    if (_state.value.phase == PlayPhase.PLAYING) {
                        // After the engine's reply it is the player's turn again.
                        _state.value = _state.value.copy(thinking = false)
                    }
                }
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    thinking = false,
                    message = t.message ?: "Engine move failed"
                )
            }
        }
    }

    private fun startClock() {
        clockJob?.cancel()
        if (_state.value.timeControl.millis == null) return
        clockJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                val state = _state.value
                if (state.phase != PlayPhase.PLAYING || state.paused) continue
                val white = state.fen.split(Regex("\\s+")).getOrNull(1) == "w"
                val updated = if (white) {
                    state.copy(whiteTimeMs = (state.whiteTimeMs ?: 0) - 1_000)
                } else {
                    state.copy(blackTimeMs = (state.blackTimeMs ?: 0) - 1_000)
                }
                _state.value = updated
                val current = if (white) updated.whiteTimeMs ?: 0 else updated.blackTimeMs ?: 0
                if (current <= 0) {
                    val result = if (white) "0-1" else "1-0"
                    _state.value = updated.copy(
                        phase = PlayPhase.FINISHED,
                        result = result,
                        resultReason = "Time out",
                        thinking = false
                    )
                    clockJob?.cancel()
                    engineJob?.cancel()
                    saveGame(result, "Time out")
                    break
                }
            }
        }
    }

    fun pause() {
        _state.value = _state.value.copy(paused = !_state.value.paused)
    }

    fun resign() {
        val state = _state.value
        if (state.phase != PlayPhase.PLAYING) return
        val result = if (state.playerColor == ChessSide.WHITE) "0-1" else "1-0"
        _state.value = state.copy(
            phase = PlayPhase.FINISHED,
            result = result,
            resultReason = "Resignation",
            thinking = false
        )
        engineJob?.cancel()
        clockJob?.cancel()
        saveGame(result, "Resignation")
    }

    fun takeback() {
        val state = _state.value
        if (state.moves.size < 2) return
        engineJob?.cancel()
        var moves = state.moves.dropLast(2)
        var fen = state.startFen
        val accepted = mutableListOf<ChessMove>()
        for (move in moves) {
            val after = container.chessRules.applyUci(fen, move.uci) ?: break
            accepted += move
            fen = after.fen
        }
        if (fen.split(Regex("\\s+")).getOrNull(1) != state.playerColor.fenLetter() && accepted.isNotEmpty()) {
            accepted.removeAt(accepted.lastIndex)
            fen = state.startFen
            for (move in accepted) fen = container.chessRules.applyUci(fen, move.uci)?.fen ?: fen
        }
        _state.value = state.copy(
            phase = PlayPhase.PLAYING,
            fen = fen,
            moves = accepted,
            moveSan = accepted.mapNotNull { it.san },
            lastMove = accepted.lastOrNull(),
            result = null,
            resultReason = null,
            savedGameId = null,
            thinking = false,
            paused = false
        )
        if (fen.split(Regex("\\s+")).getOrNull(1) != state.playerColor.fenLetter()) engineMove()
    }

    fun restart() {
        engineJob?.cancel()
        clockJob?.cancel()
        _state.value = PlayUiState(
            colorChoice = _state.value.colorChoice,
            preset = _state.value.preset,
            timeControl = _state.value.timeControl,
            settings = settings
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    private fun saveGame(result: String, reason: String) {
        viewModelScope.launch {
            val state = _state.value
            val sans = container.chessRules.uciLineToSan(state.startFen, state.moves.map { it.uci })
                ?: return@launch
            val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
            val white = if (state.playerColor == ChessSide.WHITE) "You" else "Chess Trainer (${state.preset.name})"
            val black = if (state.playerColor == ChessSide.BLACK) "You" else "Chess Trainer (${state.preset.name})"
            val pgn = PgnBuilder.build(
                headers = mapOf(
                    "Event" to "Chess Trainer game",
                    "Site" to "Local device",
                    "Date" to date,
                    "White" to white,
                    "Black" to black,
                    "TimeControl" to state.timeControl.label,
                    "Termination" to reason
                ),
                startFen = state.startFen,
                sanMoves = sans,
                result = result
            )
            val id = container.gameRepository.savePlayedGame(
                white = white,
                black = black,
                result = result,
                pgn = pgn,
                startFen = state.startFen,
                timeControl = state.timeControl.label
            )
            _state.value = _state.value.copy(savedGameId = id)
        }
    }

    override fun onCleared() {
        engineJob?.cancel()
        clockJob?.cancel()
        container.applicationScope.launch { runCatching { container.engine.stop() } }
        super.onCleared()
    }
}
