package com.immodi.chesstrainer.data.repository

import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.local.PositionAnnotationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class AnnotationRepository(database: ChessDatabase) {
    private val dao = database.annotationDao()

    fun observe(gameId: String): Flow<List<PositionAnnotationEntity>> =
        dao.observeForGame(gameId)

    suspend fun forPly(gameId: String, ply: Int): PositionAnnotationEntity? =
        withContext(Dispatchers.IO) { dao.forPly(gameId, ply) }

    suspend fun setNote(gameId: String, ply: Int, fen: String, note: String) =
        withContext(Dispatchers.IO) {
            val existing = dao.forPly(gameId, ply)
            dao.upsert(
                PositionAnnotationEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    gameId = gameId,
                    ply = ply,
                    fen = fen,
                    note = note.trim(),
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
        }

    suspend fun remove(gameId: String, ply: Int) = withContext(Dispatchers.IO) {
        dao.deleteForPly(gameId, ply)
    }

    suspend fun clearGame(gameId: String) = withContext(Dispatchers.IO) {
        dao.deleteForGame(gameId)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) { dao.deleteAll() }
}
