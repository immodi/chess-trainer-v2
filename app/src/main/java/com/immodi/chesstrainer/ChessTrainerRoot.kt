package com.immodi.chesstrainer

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.immodi.chesstrainer.data.repository.UserSettings
import com.immodi.chesstrainer.feature.analyze.AnalyzeScreen
import com.immodi.chesstrainer.feature.analyze.GameReviewScreen
import com.immodi.chesstrainer.feature.diagnostic.DiagnosticScreen
import com.immodi.chesstrainer.feature.home.HomeScreen
import com.immodi.chesstrainer.feature.learn.LearnScreen
import com.immodi.chesstrainer.feature.learn.LessonDetailScreen
import com.immodi.chesstrainer.feature.openings.OpeningDetailScreen
import com.immodi.chesstrainer.feature.openings.OpeningListScreen
import com.immodi.chesstrainer.feature.play.PlayScreen
import com.immodi.chesstrainer.feature.puzzles.PuzzleListScreen
import com.immodi.chesstrainer.feature.puzzles.PuzzleScreen
import com.immodi.chesstrainer.feature.progress.ProgressScreen
import com.immodi.chesstrainer.feature.settings.SettingsScreen
import com.immodi.chesstrainer.feature.train.ExerciseScreen
import com.immodi.chesstrainer.feature.train.TrainScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private data class TopDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val topDestinations = listOf(
    TopDestination("home", "Home", Icons.Filled.Home),
    TopDestination("learn", "Learn", Icons.Filled.School),
    TopDestination("train", "Train", Icons.Filled.FitnessCenter),
    TopDestination("puzzles", "Puzzles", Icons.Filled.Extension),
    TopDestination("analyze", "Analyze", Icons.Filled.Search),
    TopDestination("play", "Play", Icons.Filled.PlayArrow)
)

@Composable
fun ChessTrainerRoot(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = UserSettings()
    )
    val showBottomBar = topDestinations.any { it.route == route }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topDestinations.forEach { item ->
                        NavigationBarItem(
                            selected = route == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(container, onNavigate = { navController.navigate(it) })
            }
            composable("learn") {
                LearnScreen(container, onNavigate = { navController.navigate(it) })
            }
            composable(
                route = "learn/{lessonId}",
                arguments = listOf(navArgument("lessonId") { type = NavType.StringType })
            ) { entry ->
                val lessonId = entry.arguments?.getString("lessonId") ?: return@composable
                LessonDetailScreen(
                    container = container,
                    lessonId = lessonId,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onNavigate = { navController.navigate(it) }
                )
            }
            composable("openings") {
                OpeningListScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onNavigate = { navController.navigate(it) }
                )
            }
            composable(
                route = "openings/{openingId}",
                arguments = listOf(navArgument("openingId") { type = NavType.StringType })
            ) { entry ->
                val openingId = entry.arguments?.getString("openingId") ?: return@composable
                OpeningDetailScreen(
                    container = container,
                    openingId = openingId,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("train") {
                TrainScreen(container, onNavigate = { navController.navigate(it) })
            }
            composable(
                route = "train/exercise/{exerciseId}?transfer={transfer}",
                arguments = listOf(
                    navArgument("exerciseId") { type = NavType.StringType },
                    navArgument("transfer") { type = NavType.BoolType; defaultValue = false }
                )
            ) { entry ->
                val exerciseId = entry.arguments?.getString("exerciseId") ?: return@composable
                val transfer = entry.arguments?.getBoolean("transfer") ?: false
                ExerciseScreen(
                    container = container,
                    exerciseId = exerciseId,
                    isTransfer = transfer,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onTransfer = { id ->
                        navController.navigate("train/exercise/$id?transfer=true")
                    },
                    onDone = { navController.popBackStack("train", false) }
                )
            }
            composable("puzzles") {
                PuzzleListScreen(container, onNavigate = { navController.navigate(it) })
            }
            composable(
                route = "puzzles/{puzzleId}",
                arguments = listOf(navArgument("puzzleId") { type = NavType.StringType })
            ) { entry ->
                val puzzleId = entry.arguments?.getString("puzzleId") ?: return@composable
                PuzzleScreen(
                    container = container,
                    puzzleId = puzzleId,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("analyze") {
                AnalyzeScreen(container, onNavigate = { navController.navigate(it) })
            }
            composable(
                route = "analyze/game/{gameId}",
                arguments = listOf(navArgument("gameId") { type = NavType.StringType })
            ) { entry ->
                val gameId = entry.arguments?.getString("gameId") ?: return@composable
                GameReviewScreen(container, gameId, onBack = { navController.popBackStack() })
            }
            composable("play") {
                PlayScreen(container, settings, onNavigate = { navController.navigate(it) })
            }
            composable(
                route = "play/position?fen={fen}&label={label}",
                arguments = listOf(
                    navArgument("fen") { type = NavType.StringType; defaultValue = "" },
                    navArgument("label") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val fen = entry.arguments?.getString("fen")?.takeIf { it.isNotBlank() }
                val label = entry.arguments?.getString("label")?.takeIf { it.isNotBlank() }
                PlayScreen(
                    container = container,
                    settings = settings,
                    onNavigate = { navController.navigate(it) },
                    initialFen = fen,
                    initialLabel = label
                )
            }
            composable("diagnostic") {
                DiagnosticScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onNavigate = { navController.navigate(it) }
                )
            }
            composable("progress") {
                ProgressScreen(
                    container,
                    onBack = { navController.popBackStack() },
                    onNavigate = { navController.navigate(it) }
                )
            }
            composable("settings") {
                SettingsScreen(container, onBack = { navController.popBackStack() })
            }
        }
    }
}
