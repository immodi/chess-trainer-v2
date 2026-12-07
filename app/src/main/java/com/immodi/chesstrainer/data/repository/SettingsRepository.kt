package com.immodi.chesstrainer.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.immodi.chesstrainer.core.chess.ChessSide
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "chess_trainer_settings")

enum class BoardTheme { GREEN, BLUE, BROWN, SLATE }
enum class PieceTheme { CLASSIC, SOLID }
enum class GuidanceLevel { DIRECT, BALANCED, SOCRATIC }

data class UserSettings(
    val orientation: ChessSide = ChessSide.WHITE,
    val boardTheme: BoardTheme = BoardTheme.GREEN,
    val pieceTheme: PieceTheme = PieceTheme.CLASSIC,
    val showCoordinates: Boolean = true,
    val moveAnnouncements: Boolean = false,
    val guidanceLevel: GuidanceLevel = GuidanceLevel.BALANCED,
    val trainingMinutes: Int = 15,
    val engineThreads: Int = 2,
    val engineHashMb: Int = 64,
    val engineDepth: Int = 14,
    val showEngineLines: Boolean = true,
    val coachingPrompts: Boolean = true
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val orientation = stringPreferencesKey("orientation")
        val boardTheme = stringPreferencesKey("board_theme")
        val pieceTheme = stringPreferencesKey("piece_theme")
        val showCoordinates = booleanPreferencesKey("show_coordinates")
        val moveAnnouncements = booleanPreferencesKey("move_announcements")
        val guidance = stringPreferencesKey("guidance")
        val trainingMinutes = intPreferencesKey("training_minutes")
        val engineThreads = intPreferencesKey("engine_threads")
        val engineHash = intPreferencesKey("engine_hash")
        val engineDepth = intPreferencesKey("engine_depth")
        val showEngineLines = booleanPreferencesKey("show_engine_lines")
        val coachingPrompts = booleanPreferencesKey("coaching_prompts")
    }

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            orientation = if (prefs[Keys.orientation] == "BLACK") ChessSide.BLACK else ChessSide.WHITE,
            boardTheme = runCatching { BoardTheme.valueOf(prefs[Keys.boardTheme] ?: "") }
                .getOrDefault(BoardTheme.GREEN),
            pieceTheme = runCatching { PieceTheme.valueOf(prefs[Keys.pieceTheme] ?: "") }
                .getOrDefault(PieceTheme.CLASSIC),
            showCoordinates = prefs[Keys.showCoordinates] ?: true,
            moveAnnouncements = prefs[Keys.moveAnnouncements] ?: false,
            guidanceLevel = runCatching { GuidanceLevel.valueOf(prefs[Keys.guidance] ?: "") }
                .getOrDefault(GuidanceLevel.BALANCED),
            trainingMinutes = prefs[Keys.trainingMinutes] ?: 15,
            engineThreads = prefs[Keys.engineThreads] ?: 2,
            engineHashMb = prefs[Keys.engineHash] ?: 64,
            engineDepth = prefs[Keys.engineDepth] ?: 14,
            showEngineLines = prefs[Keys.showEngineLines] ?: true,
            coachingPrompts = prefs[Keys.coachingPrompts] ?: true
        )
    }

    suspend fun setOrientation(side: ChessSide) = edit { it[Keys.orientation] = side.name }
    suspend fun setBoardTheme(theme: BoardTheme) = edit { it[Keys.boardTheme] = theme.name }
    suspend fun setPieceTheme(theme: PieceTheme) = edit { it[Keys.pieceTheme] = theme.name }
    suspend fun setShowCoordinates(value: Boolean) = edit { it[Keys.showCoordinates] = value }
    suspend fun setMoveAnnouncements(value: Boolean) = edit { it[Keys.moveAnnouncements] = value }
    suspend fun setGuidance(value: GuidanceLevel) = edit { it[Keys.guidance] = value.name }
    suspend fun setTrainingMinutes(value: Int) = edit { it[Keys.trainingMinutes] = value.coerceIn(5, 60) }
    suspend fun setEngineThreads(value: Int) = edit { it[Keys.engineThreads] = value.coerceIn(1, 8) }
    suspend fun setEngineHash(value: Int) = edit { it[Keys.engineHash] = value.coerceIn(16, 512) }
    suspend fun setEngineDepth(value: Int) = edit { it[Keys.engineDepth] = value.coerceIn(6, 24) }
    suspend fun setShowEngineLines(value: Boolean) = edit { it[Keys.showEngineLines] = value }
    suspend fun setCoachingPrompts(value: Boolean) = edit { it[Keys.coachingPrompts] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit { block(it) }
    }
}
