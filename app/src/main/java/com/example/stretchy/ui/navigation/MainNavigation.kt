package com.example.stretchy.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.activity.ComponentActivity
import com.example.stretchy.design.components.activityListTopTint
import com.example.stretchy.features.history.TrainingHistoryViewModel
import com.example.stretchy.features.history.currentLocalDate
import com.example.stretchy.ui.screen.MetaTrainingBottomBarScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.stretchy.Screen
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.design.components.StretchingTheme
import com.example.stretchy.design.components.DesignTheme
import com.example.stretchy.design.components.ThemeType
import com.example.stretchy.design.components.TrainingTheme
import com.example.stretchy.features.createtraining.ui.CreateOrEditTrainingViewModel
import com.example.stretchy.features.createtraining.ui.composable.NewTrainingEditScreen
import com.example.stretchy.features.executetraining.sound.SoundPlayer
import com.example.stretchy.features.executetraining.ui.ExecuteTrainingViewModel
import com.example.stretchy.features.executetraining.ui.composable.ExecuteTrainingScreen
import com.example.stretchy.features.traininglist.ui.TrainingListViewModel
import com.example.stretchy.features.traininglist.ui.composable.TrainingListScreen
import com.example.stretchy.navigation.BottomNavScreen
import com.example.stretchy.navigation.HandleNavigationEvents
import com.example.stretchy.navigation.NavigationViewModel
import com.example.stretchy.permission.StoragePermissionState

/**
 * Main Navigation Component
 *
 * Single NavHost architecture that handles:
 * - Bottom navigation tabs with state preservation
 * - Full-screen routes (exercise creator, execute training)
 * - Automatic bottom bar visibility management
 * - Proper theme switching per route
 *
 * Replaces the old double NavHost anti-pattern
 */
@Composable
fun MainNavigation(
    storagePermissionState: StoragePermissionState,
    soundPlayer: SoundPlayer,
    screens: List<BottomNavScreen>,
    activity: ComponentActivity
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val historyViewModel: TrainingHistoryViewModel = hiltViewModel()
    val history by historyViewModel.history.collectAsState(initial = emptyList())
    val today = currentLocalDate(activity.lifecycle)

    // Centralized navigation handler
    val navigationViewModel: NavigationViewModel = viewModel()
    HandleNavigationEvents(
        navEvents = navigationViewModel.navEvents,
        navController = navController
    )

    // Handle bottom bar visibility based on current route
    val shouldShowBottomBar = when (currentRoute) {
        Screen.ExerciseCreatorScreen.route, Screen.ExecuteTrainingScreen.route -> false
        else -> true
    }

    val contentUI: @Composable () -> Unit = {
        val colors = MaterialTheme.colorScheme
        val topColor = when (currentRoute) {
            Screen.StretchingListScreen.route, null ->
                activityListTopTint(TrainingType.STRETCH).compositeOver(colors.background)
            Screen.TrainingListScreen.route ->
                activityListTopTint(TrainingType.BODYWEIGHT).compositeOver(colors.background)
            Screen.ExerciseCreatorScreen.route -> colors.surface
            else -> colors.background
        }
        val view = LocalView.current
        SideEffect {
            WindowCompat.getInsetsController(activity.window, view)
                .isAppearanceLightStatusBars = topColor.luminance() > 0.179f
        }
        Scaffold(
            containerColor = topColor,
            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
            bottomBar = {
                AppBottomBar(
                    shouldShowBottomBar = shouldShowBottomBar,
                    screens = screens,
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.StretchingListScreen.route,
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                composable(Screen.StretchingListScreen.route) { entry ->
                    val vm: TrainingListViewModel = hiltViewModel()
                    val saved by entry.savedStateHandle.getStateFlow("routineSaved", false).collectAsState()
                    LaunchedEffect(saved) {
                        vm.setTrainingType(TrainingType.STRETCH, refresh = saved)
                        if (saved) entry.savedStateHandle["routineSaved"] = false
                    }
                    StretchingTheme {
                        TrainingListScreen(
                            viewModel = vm,
                            navigationViewModel = navigationViewModel,
                            onExportClick = { storagePermissionState.requestWrite() },
                            onImportClick = { storagePermissionState.requestRead() },
                            trainingType = TrainingType.STRETCH,
                            history = history,
                            today = today
                        )
                    }
                }

                composable(Screen.TrainingListScreen.route) { entry ->
                    val vm: TrainingListViewModel = hiltViewModel()
                    val saved by entry.savedStateHandle.getStateFlow("routineSaved", false).collectAsState()
                    LaunchedEffect(saved) {
                        vm.setTrainingType(TrainingType.BODYWEIGHT, refresh = saved)
                        if (saved) entry.savedStateHandle["routineSaved"] = false
                    }
                    TrainingTheme {
                        TrainingListScreen(
                            viewModel = vm,
                            navigationViewModel = navigationViewModel,
                            onExportClick = { storagePermissionState.requestWrite() },
                            onImportClick = { storagePermissionState.requestRead() },
                            trainingType = TrainingType.BODYWEIGHT,
                            history = history,
                            today = today
                        )
                    }
                }

                composable(Screen.MetaTrainingScreen.route) {
                    MetaTrainingBottomBarScreen(history, today)
                }

                // Full-screen Routes (no bottom bar)
                composable(
                    route = Screen.ExerciseCreatorScreen.route,
                    arguments = listOf(
                        navArgument("id") { defaultValue = "-1" },
                        navArgument("trainingType") { defaultValue = "STRETCH" }
                    )
                ) {
                    val vm: CreateOrEditTrainingViewModel = hiltViewModel()
                    StretchingTheme {
                        NewTrainingEditScreen(
                            navController = navController,
                            viewModel = vm,
                            onSaved = {
                                navController.previousBackStackEntry?.savedStateHandle?.set("routineSaved", true)
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(
                    route = Screen.ExecuteTrainingScreen.route,
                    arguments = listOf(navArgument("id") { defaultValue = "-1" })
                ) {
                    val vm: ExecuteTrainingViewModel = hiltViewModel()
                    ExecuteTrainingScreen(
                        vm,
                        soundPlayer,
                        navController
                    )
                }
            }
        }
    }

    DesignTheme(
        themeType = if (currentRoute == Screen.TrainingListScreen.route) ThemeType.TRAINING else ThemeType.STRETCHING,
        content = contentUI
    )
}
