package com.immodi.chesstrainer.core.engine

import android.content.Context
import android.util.Log
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.TreeMap

/**
 * A single Stockfish process speaking UCI. Commands are serialized through
 * [writeMutex], searches are serialized through [searchGate], and the reader
 * coroutine is the only place that mutates analysis state. Stale output from an
 * old position is therefore discarded when a new [SearchSession] is installed.
 */
class StockfishEngine(
    private val context: Context,
    private val binaryOverride: File? = null
) : EngineClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val writeMutex = Mutex()
    private val startMutex = Mutex()
    private val searchGate = Mutex()

    @Volatile private var process: Process? = null
    @Volatile private var readerJob: Job? = null
    @Volatile private var activeSession: SearchSession? = null
    @Volatile private var closed = false
    @Volatile private var ready = false

    private var uciOk = CompletableDeferred<Unit>()
    private var readyOk = CompletableDeferred<Unit>()
    @Volatile private var engineName = "Stockfish"
    private val options = LinkedHashMap<String, EngineOption>()

    private var configuredMultiPv = 1
    private var configuredThreads = 2
    private var configuredHash = 64

    override suspend fun start(): Boolean = startMutex.withLock {
        if (ready && process?.isAlive == true) return true
        _state.value = EngineState.Starting
        try {
            val binary = binaryOverride ?: locateBinary()
                ?: throw EngineException(
                    "Stockfish binary not found. Expected libstockfish.so in the app's native library directory."
                )
            if (!binary.exists()) throw EngineException("Engine binary does not exist: ${binary.absolutePath}")
            if (!binary.canExecute()) binary.setExecutable(true)
            if (!binary.canExecute()) {
                throw EngineException("Engine binary is not executable: ${binary.absolutePath}")
            }

            Log.d(TAG, "Starting engine binary: ${binary.absolutePath}")
            val p = ProcessBuilder(binary.absolutePath)
                .directory(context.filesDir)
                .redirectErrorStream(true)
                .start()
            process = p
            closed = false
            readerJob = scope.launch { readLoop(p) }

            uciOk = CompletableDeferred()
            send("uci")
            withTimeout(10_000) { uciOk.await() }

            readyOk = CompletableDeferred()
            send("isready")
            withTimeout(10_000) { readyOk.await() }

            // Conservative defaults for a phone. WorkManager is not used for
            // live searches, and every screen stops analysis when it leaves.
            setOptionInternal("Threads", configuredThreads.toString())
            setOptionInternal("Hash", configuredHash.toString())
            setOptionInternal("MultiPV", configuredMultiPv.toString())
            ready = true
            Log.d(TAG, "Engine ready: $engineName")
            _state.value = EngineState.Ready(engineName, options.toMap())
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Engine failed to start", t)
            ready = false
            _state.value = EngineState.Failed(t.message ?: "Engine failed to start", t)
            runCatching { process?.destroy() }
            process = null
            false
        }
    }

    override suspend fun setOption(name: String, value: String) {
        if (!ready) start()
        if (!ready) throw EngineException("Engine is not ready")
        setOptionInternal(name, value)
    }

    private suspend fun setOptionInternal(name: String, value: String) {
        val safeName = name.replace('\n', ' ').replace('\r', ' ')
        val safeValue = value.replace('\n', ' ').replace('\r', ' ')
        send("setoption name $safeName value $safeValue")
        awaitReady()
        when (name.lowercase()) {
            "threads" -> configuredThreads = value.toIntOrNull() ?: configuredThreads
            "hash" -> configuredHash = value.toIntOrNull() ?: configuredHash
            "multipv" -> configuredMultiPv = value.toIntOrNull() ?: configuredMultiPv
        }
    }

    private suspend fun configure(config: SearchConfig) {
        if (config.threads != configuredThreads) setOptionInternal("Threads", config.threads.toString())
        if (config.hashMb != configuredHash) setOptionInternal("Hash", config.hashMb.toString())
        val mpv = config.multiPv.coerceIn(1, 5)
        if (mpv != configuredMultiPv) setOptionInternal("MultiPV", mpv.toString())
    }

    override fun analyze(
        fen: String,
        moves: List<String>,
        config: SearchConfig
    ): Flow<AnalysisSnapshot> = channelFlow {
        val session = SearchSession(fen)
        val producer = launch {
            try {
                runSearch(session, fen, moves, config)
            } finally {
                session.close()
            }
        }
        try {
            for (snapshot in session.snapshots) send(snapshot)
        } finally {
            producer.cancel()
            stopSession(session)
        }
    }

    private suspend fun runSearch(
        session: SearchSession,
        fen: String,
        moves: List<String>,
        config: SearchConfig
    ) {
        try {
            searchGate.withLock {
                stopActiveInternal()
                if (!ready) start()
                if (!ready) throw EngineException("Engine is not ready")
                configure(config)

                activeSession = session
                _state.value = EngineState.Searching(fen)

                val position = buildString {
                    append("position fen ").append(fen.trim())
                    if (moves.isNotEmpty()) {
                        append(" moves ").append(moves.joinToString(" ") { it.lowercase() })
                    }
                }
                send(position)
                val go = buildString {
                    append("go ").append(config.limit.uci())
                    if (config.searchMoves.isNotEmpty()) {
                        append(" searchmoves ").append(config.searchMoves.joinToString(" ") { it.lowercase() })
                    }
                }
                send(go)

                val best = withTimeoutOrNull(config.effectiveTimeoutMs()) { session.bestMove.await() }
                if (best == null) {
                    send("stop")
                    withTimeoutOrNull(3_000) { session.bestMove.await() }
                }
                session.emit(session.snapshot(complete = true))
                activeSession = null
                ready = true
                _state.value = EngineState.Ready(engineName, options.toMap())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Search failed", t)
            session.fail(t)
            activeSession = null
            _state.value = EngineState.Failed(t.message ?: "Search failed", t)
        }
    }

    private suspend fun stopSession(session: SearchSession) {
        if (activeSession !== session) return
        sendSafe("stop")
        withTimeoutOrNull(3_000) { session.bestMove.await() }
        if (activeSession === session) activeSession = null
        sendSafe("isready")
        withTimeoutOrNull(2_000) { readyOk.await() }
    }

    private suspend fun stopActiveInternal() {
        val session = activeSession ?: return
        if (session.bestMove.isCompleted) {
            activeSession = null
            return
        }
        sendSafe("stop")
        withTimeoutOrNull(3_000) { session.bestMove.await() }
        activeSession = null
        awaitReady()
    }

    override suspend fun stop() = withContext(Dispatchers.IO) {
        if (activeSession == null) return@withContext
        stopActiveInternal()
    }

    override suspend fun close() {
        closed = true
        ready = false
        activeSession?.let { runCatching { it.bestMove.cancel() } }
        sendSafe("quit")
        delay(150)
        runCatching { process?.destroy() }
        process = null
        readerJob?.cancel()
        scope.cancel()
        _state.value = EngineState.Closed
    }

    private suspend fun send(command: String) {
        val p = process ?: throw EngineException("Engine process is not running")
        writeMutex.withLock {
            try {
                p.outputStream.bufferedWriter().let {
                    it.write(command)
                    it.write("\n")
                    it.flush()
                }
            } catch (t: Throwable) {
                throw EngineException("Could not write to engine: $command", t)
            }
        }
    }

    private suspend fun sendSafe(command: String) {
        runCatching { send(command) }
    }

    private suspend fun awaitReady() {
        readyOk = CompletableDeferred()
        send("isready")
        withTimeout(10_000) { readyOk.await() }
    }

    private fun readLoop(p: Process) {
        try {
            p.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { raw ->
                    val line = raw.trim()
                    when {
                        line == "uciok" -> if (!uciOk.isCompleted) uciOk.complete(Unit)
                        line == "readyok" -> if (!readyOk.isCompleted) readyOk.complete(Unit)
                        line.startsWith("id name ") -> engineName = line.removePrefix("id name ").trim()
                        line.startsWith("option ") -> UciProtocol.parseOption(line)?.let {
                            synchronized(options) { options[it.name] = it }
                        }
                        line.startsWith("info ") -> handleInfo(line)
                        line.startsWith("bestmove") -> handleBestMove(line)
                    }
                }
            }
        } catch (t: Throwable) {
            if (!closed) {
                ready = false
                _state.value = EngineState.Failed(t.message ?: "Engine output failed", t)
                activeSession?.fail(t)
            }
        } finally {
            if (!closed) {
                ready = false
                if (_state.value !is EngineState.Closed) {
                    _state.value = EngineState.Failed("Engine process exited")
                }
                activeSession?.let {
                    it.fail(EngineException("Engine process exited"))
                }
                activeSession = null
            }
        }
    }

    private fun handleInfo(line: String) {
        val session = activeSession ?: return
        val info = UciProtocol.parseInfo(line)
        if (info == null) return
        if (info.pv.isEmpty() && info.score == null) return
        synchronized(session) {
            val previous = session.lines[info.multipv]
            val rank = info.multipv.coerceAtLeast(1)
            val updated = PvLine(
                rank = rank,
                depth = info.depth ?: previous?.depth ?: 0,
                score = info.score ?: previous?.score ?: EngineScore(),
                pvUci = info.pv.ifEmpty { previous?.pvUci ?: emptyList() },
                nodes = info.nodes ?: previous?.nodes,
                timeMs = info.timeMs ?: previous?.timeMs
            )
            session.lines[rank] = updated
            session.depth = maxOf(session.depth, updated.depth)
            session.nodes = info.nodes ?: session.nodes
            session.timeMs = info.timeMs ?: session.timeMs
        }
        session.emit(session.snapshot(complete = false))
    }

    private fun handleBestMove(line: String) {
        val session = activeSession ?: return
        val best = UciProtocol.parseBestMove(line) ?: return
        session.lastBestMove = best.bestMove
        session.emit(session.snapshot(complete = true))
        if (!session.bestMove.isCompleted) {
            session.bestMove.complete(EngineBestMove(best.bestMove, best.ponder))
        }
    }

    private fun locateBinary(): File? {
        val native = File(context.applicationInfo.nativeLibraryDir, "libstockfish.so")
        if (native.exists()) return native

        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "x86_64"
        val assetCandidates = listOf("engine/$abi/stockfish", "engine/stockfish")
        for (asset in assetCandidates) {
            val exists = runCatching { context.assets.open(asset).use { true } }.getOrDefault(false)
            if (!exists) continue
            val out = File(context.filesDir, "engine/stockfish")
            out.parentFile?.mkdirs()
            runCatching {
                context.assets.open(asset).use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
                out.setExecutable(true)
                out
            }.getOrNull()?.let { return it }
        }
        return null
    }

    companion object {
        private const val TAG = "StockfishEngine"
    }

    private class SearchSession(val fen: String) {
        // A conflated channel keeps the newest analysis state without letting a
        // slow UI build a backlog of old depths.
        val snapshots = Channel<AnalysisSnapshot>(capacity = Channel.CONFLATED)
        val bestMove = CompletableDeferred<EngineBestMove>()
        val lines = TreeMap<Int, PvLine>()
        var depth = 0
        var nodes: Long? = null
        var timeMs: Long? = null
        var lastBestMove: String? = null

        @Synchronized
        fun snapshot(complete: Boolean = false): AnalysisSnapshot = AnalysisSnapshot(
            fen = fen,
            depth = depth,
            lines = lines.values.toList(),
            bestMoveUci = lastBestMove,
            complete = complete,
            nodes = nodes,
            timeMs = timeMs
        )

        fun emit(snapshot: AnalysisSnapshot) {
            snapshots.trySend(snapshot)
        }

        fun fail(t: Throwable) {
            if (!bestMove.isCompleted) bestMove.completeExceptionally(t)
            snapshots.trySend(snapshot(complete = true))
        }

        fun close() {
            snapshots.trySend(snapshot(complete = true))
            snapshots.close()
        }
    }
}
