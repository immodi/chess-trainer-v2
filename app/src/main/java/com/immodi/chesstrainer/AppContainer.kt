package com.immodi.chesstrainer

import android.content.Context
import com.immodi.chesstrainer.core.analysis.AnalysisService
import com.immodi.chesstrainer.core.analysis.GameAnalyzer
import com.immodi.chesstrainer.core.chess.ChessRules
import com.immodi.chesstrainer.core.chess.ChesslibRules
import com.immodi.chesstrainer.core.chess.PositionFactExtractor
import com.immodi.chesstrainer.core.coaching.Coach
import com.immodi.chesstrainer.core.engine.StockfishEngine
import com.immodi.chesstrainer.data.local.ChessDatabase
import com.immodi.chesstrainer.data.repository.AnalysisRepository
import com.immodi.chesstrainer.data.repository.AnnotationRepository
import com.immodi.chesstrainer.data.repository.ContentRepository
import com.immodi.chesstrainer.data.repository.GameRepository
import com.immodi.chesstrainer.data.repository.ProgressRepository
import com.immodi.chesstrainer.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency injection. The app is still small enough that a container
 * is clearer than a DI framework, and it keeps the engine/runtime lifecycle
 * visible in one place.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val chessRules: ChessRules = ChesslibRules()
    val positionFacts: PositionFactExtractor = PositionFactExtractor(chessRules)
    val coach: Coach = Coach(chessRules)

    val database: ChessDatabase by lazy { ChessDatabase.create(appContext) }
    val engine: StockfishEngine by lazy { StockfishEngine(appContext) }
    val analysisService: AnalysisService by lazy {
        AnalysisService(engine, chessRules, positionFacts, coach)
    }
    val gameAnalyzer: GameAnalyzer by lazy {
        GameAnalyzer(analysisService) { engine.state.value }
    }

    val contentRepository: ContentRepository by lazy {
        ContentRepository(appContext, database, chessRules)
    }
    val gameRepository: GameRepository by lazy {
        GameRepository(appContext, database, chessRules)
    }
    val progressRepository: ProgressRepository by lazy {
        ProgressRepository(database)
    }
    val analysisRepository: AnalysisRepository by lazy {
        AnalysisRepository(database)
    }
    val annotationRepository: AnnotationRepository by lazy {
        AnnotationRepository(database)
    }
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    init {
        applicationScope.launch {
            contentRepository.seedIfNeeded()
        }
    }
}
