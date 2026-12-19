package com.devson.netmeter

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.devson.netmeter.core.navigation.AppNavigation
import com.devson.netmeter.core.navigation.Screen
import com.devson.netmeter.core.permission.UsagePermissionViewModel
import com.devson.netmeter.core.ui.UnifiedTopBar
import com.devson.netmeter.features.settings.SettingsViewModel

@Composable
fun NetMeterApp(
    settingsViewModel: SettingsViewModel,
    permissionViewModel: UsagePermissionViewModel,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Dashboard.route

    val isTopLevelRoute = currentRoute == Screen.Dashboard.route ||
            currentRoute == Screen.AppInspector.route ||
            currentRoute == Screen.SpeedTest.route ||
            currentRoute == Screen.ApkAnalyzer.route

    val navigateToTopLevel: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Scaffold(
        topBar = {
            UnifiedTopBar(
                currentRoute = currentRoute,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route) {
                        launchSingleTop = true
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            AppNavigation(
                navController = navController,
                settingsViewModel = settingsViewModel,
                permissionViewModel = permissionViewModel,
                modifier = Modifier.fillMaxSize()
            )

            AnimatedVisibility(
                visible = isTopLevelRoute,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = tween(220)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(180)
                ) + fadeOut(animationSpec = tween(180))
            ) {
                ExpressiveSplitBottomBar(
                    currentRoute = currentRoute,
                    onSelectTab = navigateToTopLevel
                )
            }
        }
    }
}

@Composable
private fun ExpressiveSplitBottomBar(
    currentRoute: String,
    onSelectTab: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Main Navigation Capsule (Home, App Inspector, Speed Test)
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(62.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Screen.mainCapsuleScreens.forEach { screen ->
                    val selected = currentRoute == screen.route
                    val label = if (screen == Screen.Dashboard) "Home" else screen.title

                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(220),
                        label = "capsulePillColor"
                    )
                    val pillWidth by animateDpAsState(
                        targetValue = if (selected) 56.dp else 36.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "capsulePillWidth"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "capsuleIconTint"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelectTab(screen.route) }
                            )
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = pillWidth, height = 28.dp)
                                .background(
                                    color = pillColor,
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (screen == Screen.SpeedTest && selected) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_speed_filled),
                                    contentDescription = label,
                                    modifier = Modifier.size(21.dp),
                                    tint = iconTint
                                )
                            } else {
                                val icon = when (screen) {
                                    Screen.Dashboard -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    Screen.AppInspector -> Icons.Default.Search
                                    Screen.SpeedTest -> Icons.Outlined.Speed
                                    else -> screen.icon
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    modifier = Modifier.size(21.dp),
                                    tint = iconTint
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Detached APK Analyzer Action Button
        val isApkSelected = currentRoute == Screen.ApkAnalyzer.route
        val detachedBg by animateColorAsState(
            targetValue = if (isApkSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
            },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "apkButtonBg"
        )
        val detachedIconTint by animateColorAsState(
            targetValue = if (isApkSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            animationSpec = tween(200),
            label = "apkButtonTint"
        )
        val detachedBorderColor by animateColorAsState(
            targetValue = if (isApkSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
            animationSpec = tween(200),
            label = "apkButtonBorder"
        )
        val detachedScale by animateFloatAsState(
            targetValue = if (isApkSelected) 1.06f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "apkButtonScale"
        )

        Surface(
            modifier = Modifier
                .size(62.dp)
                .scale(detachedScale),
            shape = CircleShape,
            color = detachedBg,
            tonalElevation = if (isApkSelected) 8.dp else 6.dp,
            shadowElevation = if (isApkSelected) 10.dp else 8.dp,
            border = BorderStroke(
                width = if (isApkSelected) 1.5.dp else 1.dp,
                color = detachedBorderColor
            ),
            onClick = { onSelectTab(Screen.ApkAnalyzer.route) }
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isApkSelected) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                    contentDescription = Screen.ApkAnalyzer.title,
                    modifier = Modifier.size(28.dp),
                    tint = detachedIconTint
                )
            }
        }
    }
}
