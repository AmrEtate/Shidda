package com.shidda.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Bottom-navigation destinations. Phase 0 ships the shell + placeholders;
 *  each screen is built in its own phase (see README / PHASES.md). */
sealed class ShiddaDestination(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
) {
    data object Home : ShiddaDestination("home", com.shidda.app.R.string.nav_home, Icons.Filled.Home)
    data object Library : ShiddaDestination("library", com.shidda.app.R.string.nav_library, Icons.Filled.FitnessCenter)
    data object Routines : ShiddaDestination("routines", com.shidda.app.R.string.nav_routines, Icons.Filled.CalendarMonth)
    data object Stats : ShiddaDestination("stats", com.shidda.app.R.string.nav_stats, Icons.Filled.BarChart)
    data object Settings : ShiddaDestination("settings", com.shidda.app.R.string.nav_settings, Icons.Filled.Settings)

    companion object {
        val all: List<ShiddaDestination> = listOf(Home, Library, Routines, Stats, Settings)
    }
}

/** Phase 3 routes for routines and sessions. */
object RoutineRoutes {
    const val DETAIL = "routines/detail/{routineId}"
    const val SESSION = "session/{sessionId}"

    fun detail(routineId: Long) = "routines/detail/$routineId"
    fun session(sessionId: Long) = "session/$sessionId"
}

/** Phase 2 sub-routes under the Library tab. */
object LibraryRoutes {
    const val EXERCISE_EDITOR = "library/exercise_editor/{exerciseId}"
    const val EXERCISE_DETAIL = "library/exercise_detail/{exerciseId}"
    const val MUSCLE_TREE = "library/muscle_tree"
    const val EQUIPMENT = "library/equipment"

    fun exerciseEditor(exerciseId: Long = 0L) = "library/exercise_editor/$exerciseId"
    fun exerciseDetail(exerciseId: Long) = "library/exercise_detail/$exerciseId"
}
