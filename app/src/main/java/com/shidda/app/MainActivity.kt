package com.shidda.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shidda.app.data.repository.ShiddaRepository
import com.shidda.app.ui.library.EquipmentScreen
import com.shidda.app.ui.library.EquipmentViewModel
import com.shidda.app.ui.library.ExerciseDetailScreen
import com.shidda.app.ui.library.ExerciseEditorScreen
import com.shidda.app.ui.library.ExerciseEditorViewModel
import com.shidda.app.ui.navigation.LibraryRoutes
import com.shidda.app.ui.home.HomeScreen
import com.shidda.app.ui.home.HomeViewModel
import com.shidda.app.ui.library.LibraryScreen
import com.shidda.app.ui.library.LibraryViewModel
import com.shidda.app.ui.library.MuscleTreeScreen
import com.shidda.app.ui.library.MuscleTreeViewModel
import com.shidda.app.ui.navigation.RoutineRoutes
import com.shidda.app.ui.navigation.ShiddaDestination
import com.shidda.app.ui.routines.RoutineDetailScreen
import com.shidda.app.ui.routines.RoutineDetailViewModel
import com.shidda.app.ui.routines.RoutinesScreen
import com.shidda.app.ui.routines.RoutinesViewModel
import com.shidda.app.data.settings.SettingsRepository
import com.shidda.app.ui.session.SessionScreen
import com.shidda.app.ui.session.SessionViewModel
import com.shidda.app.ui.reminders.RemindersScreen
import com.shidda.app.ui.reminders.RemindersViewModel
import com.shidda.app.ui.settings.BackupScreen
import com.shidda.app.ui.settings.BackupViewModel
import com.shidda.app.ui.settings.SettingsScreen
import com.shidda.app.ui.settings.SettingsViewModel
import com.shidda.app.ui.stats.StatsScreen
import com.shidda.app.ui.stats.StatsViewModel
import com.shidda.app.ui.theme.ShiddaTheme
import kotlinx.coroutines.launch

/**
 * Phase 0 shell + Phase 2 library graph.
 * Native Arabic RTL forced for the whole UI, Tajawal theme, bottom
 * navigation with the five approved destinations. The Library tab is
 * fully built in Phase 2; Home / Routines / Stats / Settings are still
 * placeholders until their phases land.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Force RTL regardless of device language: Shidda is Arabic-first.
            // Phase 5: theme follows the user's dark-mode setting.
            val context = LocalContext.current
            val settings = remember { SettingsRepository(context.applicationContext) }
            val darkMode by settings.darkMode.collectAsState(initial = true)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ShiddaTheme(darkTheme = darkMode) {
                    ShiddaShell()
                }
            }
        }
    }
}

@Composable
private fun ShiddaShell() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as ShiddaApplication
    val repository = remember { ShiddaRepository(app.database) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ShiddaDestination.Home.route
    // Library sub-routes keep the Library tab highlighted.
    val selectedTab = when {
        currentRoute == ShiddaDestination.Home.route -> ShiddaDestination.Home
        currentRoute.startsWith("library") -> ShiddaDestination.Library
        currentRoute.startsWith("routines") || currentRoute.startsWith("session") -> ShiddaDestination.Routines
        currentRoute == ShiddaDestination.Stats.route -> ShiddaDestination.Stats
        currentRoute == ShiddaDestination.Settings.route -> ShiddaDestination.Settings
        else -> ShiddaDestination.Home
    }
    val scope = rememberCoroutineScope()

    // Phase 4 (point 3) — active-session protection: if the app was
    // closed mid-workout, the unfinished session is in the database,
    // so reopening the app jumps straight back into it. Runs once per
    // launch (key Unit), not on every navigation.
    LaunchedEffect(Unit) {
        val active = repository.getActiveSession()
        if (active != null) {
            navController.navigate(RoutineRoutes.session(active.id))
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                ShiddaDestination.all.forEach { dest ->
                    NavigationBarItem(
                        selected = selectedTab == dest,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(ShiddaDestination.Home.route)
                                launchSingleTop = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = null) },
                        label = { Text(stringResource(dest.labelRes)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = ShiddaDestination.Home.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(ShiddaDestination.Home.route) {
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(repository),
                )
                HomeScreen(
                    viewModel = homeViewModel,
                    onResumeSession = { sessionId ->
                        navController.navigate(RoutineRoutes.session(sessionId))
                    },
                    onOpenRoutines = {
                        navController.navigate(ShiddaDestination.Routines.route)
                    },
                )
            }
            composable(ShiddaDestination.Library.route) {
                val libraryViewModel: LibraryViewModel = viewModel(
                    factory = LibraryViewModel.Factory(repository),
                )
                LibraryScreen(
                    viewModel = libraryViewModel,
                    onAddExercise = { navController.navigate(LibraryRoutes.exerciseEditor(0L)) },
                    onEditExercise = { id -> navController.navigate(LibraryRoutes.exerciseEditor(id)) },
                    onOpenExercise = { id -> navController.navigate(LibraryRoutes.exerciseDetail(id)) },
                    onOpenMuscleTree = { navController.navigate(LibraryRoutes.MUSCLE_TREE) },
                    onOpenEquipment = { navController.navigate(LibraryRoutes.EQUIPMENT) },
                )
            }
            composable(
                route = LibraryRoutes.EXERCISE_EDITOR,
                arguments = listOf(navArgument("exerciseId") { type = NavType.LongType }),
            ) { entry ->
                val exerciseId = entry.arguments?.getLong("exerciseId") ?: 0L
                val editorViewModel: ExerciseEditorViewModel = viewModel(
                    factory = ExerciseEditorViewModel.Factory(repository, exerciseId),
                )
                ExerciseEditorScreen(
                    viewModel = editorViewModel,
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = LibraryRoutes.EXERCISE_DETAIL,
                arguments = listOf(navArgument("exerciseId") { type = NavType.LongType }),
            ) { entry ->
                val exerciseId = entry.arguments?.getLong("exerciseId") ?: 0L
                ExerciseDetailScreen(
                    repository = repository,
                    exerciseId = exerciseId,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(LibraryRoutes.exerciseEditor(id)) },
                    onArchivedOrRestored = { navController.popBackStack() },
                )
            }
            composable(LibraryRoutes.MUSCLE_TREE) {
                val treeViewModel: MuscleTreeViewModel = viewModel(
                    factory = MuscleTreeViewModel.Factory(repository),
                )
                MuscleTreeScreen(
                    viewModel = treeViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(LibraryRoutes.EQUIPMENT) {
                val equipmentViewModel: EquipmentViewModel = viewModel(
                    factory = EquipmentViewModel.Factory(repository),
                )
                EquipmentScreen(
                    viewModel = equipmentViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(ShiddaDestination.Routines.route) {
                val routinesViewModel: RoutinesViewModel = viewModel(
                    factory = RoutinesViewModel.Factory(repository),
                )
                RoutinesScreen(
                    viewModel = routinesViewModel,
                    onOpenRoutine = { id -> navController.navigate(RoutineRoutes.detail(id)) },
                    onStartFreeWorkout = {
                        scope.launch {
                            val sessionId = repository.startFreeSession("جلسة حرة")
                            navController.navigate(RoutineRoutes.session(sessionId))
                        }
                    },
                    onResumeSession = { id -> navController.navigate(RoutineRoutes.session(id)) },
                )
            }
            composable(
                route = RoutineRoutes.DETAIL,
                arguments = listOf(navArgument("routineId") { type = NavType.LongType }),
            ) { entry ->
                val routineId = entry.arguments?.getLong("routineId") ?: 0L
                val detailViewModel: RoutineDetailViewModel = viewModel(
                    factory = RoutineDetailViewModel.Factory(repository, routineId),
                )
                RoutineDetailScreen(
                    viewModel = detailViewModel,
                    onBack = { navController.popBackStack() },
                    onStartDay = { rId, dayId, dayName ->
                        scope.launch {
                            val sessionId = repository.startSessionFromDay(rId, dayId, dayName)
                            navController.navigate(RoutineRoutes.session(sessionId))
                        }
                    },
                )
            }
            composable(
                route = RoutineRoutes.SESSION,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
                val sessionViewModel: SessionViewModel = viewModel(
                    factory = SessionViewModel.Factory(app, repository, sessionId),
                )
                SessionScreen(
                    viewModel = sessionViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenRoutine = { id -> navController.navigate(RoutineRoutes.detail(id)) },
                )
            }
            composable(ShiddaDestination.Stats.route) {
                val statsViewModel: StatsViewModel = viewModel(
                    factory = StatsViewModel.Factory(app, repository),
                )
                StatsScreen(viewModel = statsViewModel)
            }
            composable(ShiddaDestination.Settings.route) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(app),
                )
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onManagePhrases = { navController.navigate("settings/reminders") },
                    onOpenBackup = { navController.navigate("settings/backup") },
                )
            }
            composable("settings/backup") {
                val backupViewModel: BackupViewModel = viewModel(
                    factory = BackupViewModel.Factory(app),
                )
                BackupScreen(
                    viewModel = backupViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("settings/reminders") {
                val remindersViewModel: RemindersViewModel = viewModel(
                    factory = RemindersViewModel.Factory(repository),
                )
                RemindersScreen(
                    viewModel = remindersViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
