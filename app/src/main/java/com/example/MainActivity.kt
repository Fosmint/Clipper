package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ClipJobState
import com.example.logging.CrashHandler
import com.example.service.ClipJobCoordinator
import com.example.ui.components.ClipperBottomBar
import com.example.ui.components.ClipperNavItem
import com.example.ui.screens.ClipsScreen
import com.example.ui.screens.CutScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SerialEditorScreen
import com.example.ui.theme.ClipperColors
import com.example.ui.theme.ClipperTheme
import com.example.ui.viewmodel.ClipperViewModel
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.ClipsViewModel
import com.example.ui.viewmodel.SettingsViewModel

object ClipperRoutes {
    const val CUT = "cut"
    const val CLIPS = "clips"
    const val EDITOR = "editor"
    const val SERIAL_EDITOR = "serial_editor"
    const val SETTINGS = "settings"
    const val LOGS = "logs"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            ClipperTheme {
                ClipperAppRoot()
            }
        }
    }
}

@Composable
private fun ClipperAppRoot() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val clipperViewModel: ClipperViewModel = viewModel()
    val clipsViewModel: ClipsViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()
    val editorViewModel: EditorViewModel = viewModel()

    val jobState by ClipJobCoordinator.jobState.collectAsStateWithLifecycle()
    val lastCrash by CrashHandler.lastCrash.collectAsStateWithLifecycle()

    val navItems = listOf(
        ClipperNavItem(
            route = ClipperRoutes.CUT,
            label = stringResource(R.string.nav_clipper),
            icon = Icons.Outlined.ContentCut,
            selectedIcon = Icons.Rounded.ContentCut,
            badgeDot = jobState is ClipJobState.Running
        ),
        ClipperNavItem(
            route = ClipperRoutes.CLIPS,
            label = stringResource(R.string.nav_clips),
            icon = Icons.Outlined.VideoLibrary,
            selectedIcon = Icons.Rounded.VideoLibrary
        ),
        ClipperNavItem(
            route = ClipperRoutes.EDITOR,
            label = "Редактор",
            icon = Icons.Outlined.Edit,
            selectedIcon = Icons.Rounded.Edit
        ),
        ClipperNavItem(
            route = ClipperRoutes.SETTINGS,
            label = stringResource(R.string.nav_settings),
            icon = Icons.Outlined.Settings,
            selectedIcon = Icons.Rounded.Settings
        ),
        ClipperNavItem(
            route = ClipperRoutes.LOGS,
            label = stringResource(R.string.nav_logs),
            icon = Icons.Outlined.Terminal,
            selectedIcon = Icons.Rounded.Terminal,
            badgeDot = !lastCrash.isNullOrBlank()
        )
    )

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = ClipperColors.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            ClipperBottomBar(
                items = navItems,
                currentRoute = currentRoute,
                onNavigate = navigateToTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ClipperRoutes.CUT,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable(ClipperRoutes.CUT) {
                    CutScreen(
                        viewModel = clipperViewModel,
                        onOpenClip = { uri ->
                            clipsViewModel.openClipByUri(uri)
                            navigateToTab(ClipperRoutes.CLIPS)
                        },
                        onNavigateToSettings = { navigateToTab(ClipperRoutes.SETTINGS) },
                        onNavigateToLogs = { navigateToTab(ClipperRoutes.LOGS) }
                    )
                }
                composable(ClipperRoutes.CLIPS) {
                    ClipsScreen(
                        viewModel = clipsViewModel,
                        onNavigateToCut = { navigateToTab(ClipperRoutes.CUT) }
                    )
                }
                composable(ClipperRoutes.EDITOR) {
                    EditorScreen(
                        viewModel = editorViewModel,
                        onOpenSerialMode = { navController.navigate(ClipperRoutes.SERIAL_EDITOR) }
                    )
                }
                composable(ClipperRoutes.SERIAL_EDITOR) {
                    SerialEditorScreen(
                        viewModel = editorViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(ClipperRoutes.SETTINGS) {
                    SettingsScreen(viewModel = settingsViewModel)
                }
                composable(ClipperRoutes.LOGS) {
                    LogsScreen()
                }
            }
        }
    }
}
