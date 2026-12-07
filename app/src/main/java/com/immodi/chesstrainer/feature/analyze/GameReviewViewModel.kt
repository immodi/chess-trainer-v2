package com.immodi.chesstrainer.feature.analyze

import android.util.Log
import com.immodi.chesstrainer.AppContainer
import com.immodi.chesstrainer.core.analysis.GameAnalysisConfig
import com.immodi.chesstrainer.core.analysis.GameAnalysisProgress
import com.immodi.chesstrainer.core.analysis.StoredGameReport
import com.immodi.chesstrainer.core.analysis.StoredMoment
import com.immodi.chesstrainer.core.chess.ChessMove
import com.immodi.chesstrainer.core.chess.ChessSide
import com.immodi.chesstrainer.core.chess.GameNode
import com.immodi.chesstrainer.core.chess.ParsedPgnGame
import com.immodi.chesstrainer.core.chess.START_FEN
import com.immodi.chesstrainer.core.engine.AnalysisSnapshot
import com.immodi.chesstrainer.core.engine.SearchConfig
import com.immodi.chesstrainer.core.engine.SearchLimit
import com.immodi.chesstrainer.data.local.GameEntity
import com.immodi.chesstrainer.data.repository.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

data class GameReviewUiState(
    val loading: Boolean = true,
    val game: ParsedPgnGame? = null,
    val entity: GameEntity? = null,
    val path: List<GameNode> = emptyList(),
    val mainline: List<GameNode> = emptyList(),
    val explore: List<GameNode> = emptyList(),
    val redoExplore: List<GameNode> = emptyList(),
    val orientation: ChessSide = ChessSide.WHITE,
    val live: AnalysisSnapshot? = null,
    val liveSearching: Boolean = false,
    val analysisRunning: Boolean = false,
    val progress: GameAnalysisProgress? = null,
    val report: StoredGameReport? = null,
    val selectedMoment: StoredMoment? = null,
    val error: String? = null,
    val message: String? = null,
    val markedPlies: Set<Int> = emptySet(),
    val annotations: Map<Int, String> = emptyMap(),
    val settings: UserSettings = UserSettings()
) {
    val currentFen: String
        get() = explore.lastOrNull()?.fen
            ?: path.lastOrNull()?.fen
            ?: game?.startFen
            ?: START_FEN

    val currentPly: Int get() = (path.size - 1).coerceAtLeast(0)
    val exploring: Boolean get() = explore.isNotEmpty()
    val lastMove: ChessMove? get() = explore.lastOrNull()?.move ?: path.lastOrNull()?.move
    val currentNode: GameNode? get() = path.lastOrNull()
    val siblings: List<GameNode>
        get() = path.dropLast(1).lastOrNull()?.children ?: emptyList()
    val siblingIndex: Int
        get() {
            val parent = path.dropLast(1).lastOrNull() ?: return -1
            val current = path.lastOrNull() ?: return -1
            return parent.children.indexOfFirst { it === current }
        }
}

class GameReviewViewModel(
    private val container: AppContainer,
    private val gameId: String
) : ViewModel() {
    private val _state = MutableStateFlow(GameReviewUiState())
    val state: StateFlow<GameReviewUiState> = _state.asStateFlow()

    private var liveJob: Job? = null
    private var analysisJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching {
                val settings = container.settingsRepository.settings.first()
                val entity = container.gameRepository.getGame(gameId) ?: error("Game not found")
                val parsed = container.gameRepository.parsedGame(gameId)
                    ?: error("This game could not be parsed")
                val report = container.analysisRepository.storedReport(gameId)
                Triple(settings, entity, parsed to report)
            }.onSuccess { (settings, entity, data) ->
                val (parsed, report) = data
                _state.value = GameReviewUiState(
                    loading = false,
                    game = parsed,
                    entity = entity,
                    path = listOf(parsed.tree.root),
                    mainline = parsed.tree.mainline(),
                    report = report,
                    settings = settings
                )
                viewModelScope.launch {
                    container.annotationRepository.observe(gameId).collect { annotations ->
                        _state.value = _state.value.copy(
                            markedPlies = annotations.map { it.ply }.toSet(),
                            annotations = annotations.associate { it.ply to it.note }
                        )
                    }
                }
                restartLiveAnalysis()
            }.onFailure {
                _state.value = GameReviewUiState(loading = false, error = it.message)
            }
        }
    }

    fun goToPly(ply: Int) {
        val game = _state.value.game ?: return
        val index = ply.coerceIn(0, _state.value.mainline.size)
        val path = listOf(game.tree.root) + _state.value.mainline.take(index)
        _state.value = _state.value.copy(
            path = path,
            explore = emptyList(),
            selectedMoment = null
        )
        restartLiveAnalysis()
    }

    fun next() {
        val current = _state.value.path.lastOrNull() ?: return
        val child = current.children.firstOrNull() ?: return
        _state.value = _state.value.copy(
            path = _state.value.path + child,
            explore = emptyList()
        )
        restartLiveAnalysis()
    }

    fun previous() {
        if (_state.value.path.size <= 1) return
        _state.value = _state.value.copy(
            path = _state.value.path.dropLast(1),
            explore = emptyList()
        )
        restartLiveAnalysis()
    }

    fun goToStart() = goToPly(0)

    fun goToEnd() = goToPly(_state.value.mainline.size)

    fun chooseSibling(index: Int) {
        val parent = _state.value.path.dropLast(1).lastOrNull() ?: return
        val child = parent.children.getOrNull(index) ?: return
        _state.value = _state.value.copy(
            path = _state.value.path.dropLast(1) + child,
            explore = emptyList()
        )
        restartLiveAnalysis()
    }

    fun exploreMove(from: String, to: String, promotion: Char?) {
        val state = _state.value
        val position = container.chessRules.position(state.currentFen)
        val move = position.findMove(from, to, promotion) ?: return
        val after = container.chessRules.applyUci(state.currentFen, move.uci) ?: return
        val san = container.chessRules.toSan(state.currentFen, move.uci) ?: move.uci
        val node = GameNode(move = move.copy(san = san), fen = after.fen)
        _state.value = state.copy(explore = state.explore + node, redoExplore = emptyList())
        restartLiveAnalysis()
    }

    fun undoExplore() {
        val state = _state.value
        val last = state.explore.lastOrNull() ?: return
        _state.value = state.copy(
            explore = state.explore.dropLast(1),
            redoExplore = state.redoExplore + last
        )
        restartLiveAnalysis()
    }

    fun redoExplore() {
        val state = _state.value
        val next = state.redoExplore.lastOrNull() ?: return
        _state.value = state.copy(
            explore = state.explore + next,
            redoExplore = state.redoExplore.dropLast(1)
        )
        restartLiveAnalysis()
    }

    fun backToGame() {
        _state.value = _state.value.copy(explore = emptyList(), redoExplore = emptyList())
        restartLiveAnalysis()
    }

    fun flip() {
        _state.value = _state.value.copy(orientation = _state.value.orientation.opposite())
    }

    fun markCurrent() {
        val state = _state.value
        val ply = state.currentPly
        viewModelScope.launch {
            if (ply in state.markedPlies) {
                container.annotationRepository.remove(gameId, ply)
            } else {
                container.annotationRepository.setNote(gameId, ply, state.currentFen, "")
            }
        }
    }

    fun setNote(note: String) {
        val state = _state.value
        val ply = state.currentPly
        viewModelScope.launch {
            if (note.isBlank() && ply !in state.markedPlies) {
                container.annotationRepository.remove(gameId, ply)
            } else {
                container.annotationRepository.setNote(gameId, ply, state.currentFen, note)
            }
        }
    }

    fun selectMoment(moment: StoredMoment) {
        goToPly(moment.ply)
        _state.value = _state.value.copy(selectedMoment = moment)
    }

    fun dismissMoment() {
        _state.value = _state.value.copy(selectedMoment = null)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun runAnalysis() {
        val game = _state.value.game ?: return
        if (_state.value.analysisRunning) return
        val settings = _state.value.settings
        stopLive()
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _state.value = _state.value.copy(analysisRunning = true, progress = null, message = null)
            try {
                val report = container.gameAnalyzer.analyze(
                    gameId = gameId,
                    game = game,
                    config = GameAnalysisConfig(
                        screeningLimit = SearchLimit.Time(260),
                        deepLimit = SearchLimit.Depth(settings.engineDepth),
                        threads = settings.engineThreads,
                        hashMb = settings.engineHashMb,
                        maxKeyMoments = 4,
                        reanalyzeTop = 5
                    ),
                    onProgress = { progress ->
                        _state.value = _state.value.copy(progress = progress)
                    }
                )
                container.analysisRepository.saveReport(report)
                recordPlayerGameEvidence(report)
                _state.value = _state.value.copy(
                    analysisRunning = false,
                    progress = null,
                    report = report.toStored(),
                    message = report.summary
                )
                restartLiveAnalysis()
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    analysisRunning = false,
                    progress = null,
                    message = t.message ?: "Analysis failed"
                )
            }
        }
    }

    private suspend fun recordPlayerGameEvidence(
        report: com.immodi.chesstrainer.core.analysis.GameAnalysisReport
    ) {
        val entity = _state.value.entity ?: return
        val playerSide = when {
            entity.white == "You" -> ChessSide.WHITE
            entity.black == "You" -> ChessSide.BLACK
            else -> return
        }
        val concepts = report.keyMoments
            .filter { it.factsBefore.sideToMove == playerSide }
            .flatMap { it.explanation?.conceptIds ?: emptyList() }
            .distinct()
        container.progressRepository.recordGameEvidence(
            conceptIds = concepts,
            sourceId = gameId,
            correct = false,
            support = 0.5,
            sourceType = "GAME_REVIEW"
        )
        container.progressRepository.refreshAll()
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        _state.value = _state.value.copy(
            analysisRunning = false,
            progress = null,
            message = "Analysis cancelled. No review was saved."
        )
        restartLiveAnalysis()
    }

    fun restartLiveAnalysis() {
        if (_state.value.analysisRunning || _state.value.game == null) return
        liveJob?.cancel()
        val fen = _state.value.currentFen
        val settings = _state.value.settings
        liveJob = viewModelScope.launch {
            try {
                delay(120)
                container.engine.start()
                _state.value = _state.value.copy(liveSearching = true)
                container.analysisService.analyzePosition(
                    fen = fen,
                    config = SearchConfig(
                        multiPv = 3,
                        limit = SearchLimit.Depth(settings.engineDepth),
                        threads = settings.engineThreads,
                        hashMb = settings.engineHashMb
                    )
                ).collect { analysis ->
                    if (_state.value.currentFen == fen) {
                        _state.value = _state.value.copy(
                            live = analysis.snapshot.copy(lines = analysis.lines),
                            liveSearching = !analysis.complete
                        )
                    }
                }
            } catch (t: Throwable) {
                Log.e("GameReview", "Live analysis failed", t)
                if (_state.value.currentFen == fen) {
                    _state.value = _state.value.copy(liveSearching = false)
                }
            }
        }
    }

    fun stopLive() {
        liveJob?.cancel()
        liveJob = null
        _state.value = _state.value.copy(liveSearching = false)
        viewModelScope.launch { runCatching { container.engine.stop() } }
    }

    override fun onCleared() {
        liveJob?.cancel()
        analysisJob?.cancel()
        container.applicationScope.launch { runCatching { container.engine.stop() } }
        super.onCleared()
    }
}
