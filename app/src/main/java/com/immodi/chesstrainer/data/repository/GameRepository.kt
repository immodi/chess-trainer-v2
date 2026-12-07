package com.immodi.chesstrainer.data.repository

import android.content.Context
import android.net.Uri
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.chess.ParsedPgnGame
import com.immodi.chesstrainer.core.chess.START_FEN
import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.local.GameEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

data class ImportResult(
    val ids: List<String>,
    val games: List<ParsedPgnGame>,
    val error: String? = null
) {
    val success: Boolean get() = error == null && ids.isNotEmpty()
}

class GameRepository(
    private val context: Context,
    private val database: ChessDatabase,
    private val rules: ChessRules
) {
    private val dao = database.gameDao()

    fun observeGames(): Flow<List<GameEntity>> = dao.observeAll()

    fun observeRecent(limit: Int = 5): Flow<List<GameEntity>> = dao.observeRecent(limit)

    fun observeCount(): Flow<Int> = dao.observeCount()

    fun observeGame(id: String): Flow<GameEntity?> = dao.observe(id)

    suspend fun getGame(id: String): GameEntity? = dao.get(id)

    suspend fun parsedGame(id: String): ParsedPgnGame? = withContext(Dispatchers.IO) {
        dao.get(id)?.let { entity ->
            runCatching { rules.parsePgn(entity.pgn).firstOrNull() }.getOrNull()
        }
    }

    suspend fun importPgn(text: String, source: String = "IMPORTED"): ImportResult =
        withContext(Dispatchers.IO) {
            val games = try {
                rules.parsePgn(text)
            } catch (t: Throwable) {
                return@withContext ImportResult(
                    ids = emptyList(),
                    games = emptyList(),
                    error = t.message ?: "Could not parse PGN"
                )
            }
            if (games.isEmpty()) {
                return@withContext ImportResult(emptyList(), emptyList(), "No games found in this PGN")
            }
            val entities = games.map { game -> game.toEntity(source) }
            dao.upsertAll(entities)
            ImportResult(entities.map { it.id }, games)
        }

    suspend fun importFromUri(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val text = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        if (text.isNullOrBlank()) {
            ImportResult(emptyList(), emptyList(), "Could not read the selected file")
        } else {
            importPgn(text)
        }
    }

    suspend fun savePlayedGame(
        white: String,
        black: String,
        result: String,
        pgn: String,
        startFen: String = START_FEN,
        timeControl: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val parsed = runCatching { rules.parsePgn(pgn).firstOrNull() }.getOrNull() ?: return@withContext null
        val entity = GameEntity(
            id = UUID.randomUUID().toString(),
            white = white,
            black = black,
            result = result,
            termination = parsed.termination,
            date = parsed.date,
            timeControl = timeControl ?: parsed.timeControl,
            pgn = rules.exportPgn(parsed),
            startFen = startFen,
            source = "PLAYED"
        )
        dao.upsert(entity)
        entity.id
    }

    suspend fun exportPgn(id: String): String? = withContext(Dispatchers.IO) {
        val entity = dao.get(id) ?: return@withContext null
        val parsed = runCatching { rules.parsePgn(entity.pgn).firstOrNull() }.getOrNull()
            ?: return@withContext entity.pgn
        rules.exportPgn(parsed)
    }

    suspend fun exportToUri(id: String, uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pgn = exportPgn(id) ?: error("Game not found")
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(pgn) }
                ?: error("Could not open destination")
        }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        database.analysisDao().clearAnalyses(id)
        database.analysisDao().clearReviews(id)
        database.annotationDao().deleteForGame(id)
        dao.delete(id)
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        database.analysisDao().clearAllAnalyses()
        database.analysisDao().clearAllReviews()
        database.progressDao().clearEvidence()
        database.progressDao().clearProgress()
        database.progressDao().clearAttempts()
        database.annotationDao().deleteAll()
        dao.deleteAll()
    }

    suspend fun markAnalysis(id: String, status: String, reportJson: String? = null) =
        withContext(Dispatchers.IO) { dao.updateAnalysis(id, status, reportJson) }

    private fun ParsedPgnGame.toEntity(source: String): GameEntity = GameEntity(
        id = UUID.randomUUID().toString(),
        white = white,
        black = black,
        result = result,
        termination = termination,
        date = date,
        timeControl = timeControl,
        pgn = rules.exportPgn(this),
        startFen = startFen,
        source = source
    )
}
