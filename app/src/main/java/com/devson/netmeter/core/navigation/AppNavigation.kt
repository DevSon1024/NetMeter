package com.devson.netmeter.core.navigation

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.devson.netmeter.core.permission.UsagePermissionViewModel
import com.devson.netmeter.features.appusage.AppUsageScreen
import com.devson.netmeter.features.dashboard.DashboardScreen
import com.devson.netmeter.features.history.HistoryScreen
import com.devson.netmeter.features.settings.AboutScreen
import com.devson.netmeter.features.settings.AppearanceScreen
import com.devson.netmeter.features.settings.AppSettingsScreen
import com.devson.netmeter.features.settings.DataManagementScreen
import com.devson.netmeter.features.settings.SettingsScreen
import com.devson.netmeter.features.settings.SettingsViewModel
import com.devson.netmeter.features.speedtest.SpeedTestScreen

import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.devson.netmeter.features.appinspector.AppDetailScreen
import com.devson.netmeter.features.appinspector.AppInspectorScreen
import com.devson.netmeter.features.apkanalyzer.ui.ApkAnalyzerScreen
import com.devson.netmeter.features.apkanalyzer.ui.ApkDetailsScreen
import com.devson.netmeter.features.apkanalyzer.viewmodel.ApkAnalyzerViewModel

private val bottomNavRoutes = listOf(
    Screen.Dashboard.route,
    Screen.AppInspector.route,
    Screen.SpeedTest.route,
    Screen.ApkAnalyzer.route
)

private fun isBottomNavTransition(initial: String?, target: String?): Boolean {
    return initial in bottomNavRoutes && target in bottomNavRoutes
}

private fun getBottomNavSlideDirection(initial: String?, target: String?): AnimatedContentTransitionScope.SlideDirection {
    val initialIdx = bottomNavRoutes.indexOf(initial)
    val targetIdx = bottomNavRoutes.indexOf(target)
    return if (targetIdx > initialIdx) {
        AnimatedContentTransitionScope.SlideDirection.Start
    } else {
        AnimatedContentTransitionScope.SlideDirection.End
    }
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    settingsViewModel: SettingsViewModel,
    permissionViewModel: UsagePermissionViewModel,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route,
        modifier = modifier,
        enterTransition = {
            val initial = initialState.destination.route
            val target = targetState.destination.route
            if (isBottomNavTransition(initial, target)) {
                val direction = getBottomNavSlideDirection(initial, target)
                slideIntoContainer(
                    towards = direction,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(260))
            } else {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(300))
            }
        },
        exitTransition = {
            val initial = initialState.destination.route
            val target = targetState.destination.route
            if (isBottomNavTransition(initial, target)) {
                val direction = getBottomNavSlideDirection(initial, target)
                slideOutOfContainer(
                    towards = direction,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(260))
            } else {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(300))
            }
        },
        popEnterTransition = {
            val initial = initialState.destination.route
            val target = targetState.destination.route
            if (isBottomNavTransition(initial, target)) {
                val direction = getBottomNavSlideDirection(initial, target)
                slideIntoContainer(
                    towards = direction,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(260))
            } else {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ) + fadeIn(animationSpec = tween(300))
            }
        },
        popExitTransition = {
            val initial = initialState.destination.route
            val target = targetState.destination.route
            if (isBottomNavTransition(initial, target)) {
                val direction = getBottomNavSlideDirection(initial, target)
                slideOutOfContainer(
                    towards = direction,
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(260))
            } else {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.End,
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(300))
            }
        }
    ) {
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                permissionViewModel = permissionViewModel,
                onNavigateToAppUsage = {
                    navController.navigate(Screen.AppUsage.route) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.AppUsage.route) {
            AppUsageScreen(
                permissionViewModel = permissionViewModel,
                onInspectApp = { packageName ->
                    navController.navigate(Screen.AppInspectorDetail.createRoute(packageName))
                },
                onNavigateToHistory = {
                    navController.navigate(Screen.History.route)
                }
            )
        }
        composable(Screen.History.route) {
            HistoryScreen(permissionViewModel = permissionViewModel)
        }
        composable(Screen.SpeedTest.route) {
            SpeedTestScreen()
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateToAppearance = {
                    navController.navigate(Screen.SettingsAppearance.route)
                },
                onNavigateToAppSettings = {
                    navController.navigate(Screen.SettingsApp.route)
                },
                onNavigateToDataManagement = {
                    navController.navigate(Screen.SettingsData.route)
                },
                onNavigateToAbout = {
                    navController.navigate(Screen.SettingsAbout.route)
                }
            )
        }
        composable(Screen.SettingsAppearance.route) {
            AppearanceScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = settingsViewModel
            )
        }
        composable(Screen.SettingsApp.route) {
            AppSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = settingsViewModel
            )
        }
        composable(Screen.SettingsData.route) {
            DataManagementScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = settingsViewModel
            )
        }
        composable(Screen.SettingsAbout.route) {
            AboutScreen(
                onNavigateBack = { navController.popBackStack() },
                viewModel = settingsViewModel
            )
        }
        composable(Screen.ApkAnalyzer.route) { backStackEntry ->
            val apkViewModel: ApkAnalyzerViewModel = viewModel(backStackEntry)
            ApkAnalyzerScreen(
                viewModel = apkViewModel,
                onOpenDetails = {
                    navController.navigate(Screen.ApkDetails.route) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.ApkDetails.route) { backStackEntry ->
            val parentEntry = remember(backStackEntry) {
                runCatching { navController.getBackStackEntry(Screen.ApkAnalyzer.route) }.getOrNull()
            }
            val apkViewModel: ApkAnalyzerViewModel = if (parentEntry != null) {
                viewModel(parentEntry)
            } else {
                viewModel(backStackEntry)
            }
            val uiState by apkViewModel.uiState.collectAsStateWithLifecycle()
            val apkPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    apkViewModel.onApkSelected(uri)
                }
            }

            BackHandler {
                apkViewModel.clearCurrentAnalysis()
                navController.popBackStack()
            }

            val result = uiState.analysisResult
            if (result != null) {
                ApkDetailsScreen(
                    result = result,
                    uiState = uiState,
                    viewModel = apkViewModel,
                    onSelectAnotherApk = {
                        apkViewModel.clearCurrentAnalysis()
                        navController.popBackStack()
                        apkPickerLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                    }
                )
            }
        }
        composable(Screen.AppInspector.route) {
            AppInspectorScreen(
                onAppSelected = { packageName ->
                    navController.navigate(Screen.AppInspectorDetail.createRoute(packageName))
                }
            )
        }
        composable(
            route = Screen.AppInspectorDetail.route,
            arguments = listOf(navArgument("packageName") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedPackageName = backStackEntry.arguments?.getString("packageName").orEmpty()
            val packageName = android.net.Uri.decode(encodedPackageName)
            AppDetailScreen(
                packageName = packageName,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
