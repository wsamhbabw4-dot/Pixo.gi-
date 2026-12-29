package com.pixoapp.android.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.media3.common.util.UnstableApi
import com.pixoapp.android.ui.screens.HelpFaqScreen
import com.pixoapp.android.ui.screens.HomeScreen
import com.pixoapp.android.ui.screens.PixelAnimationScreen
import com.pixoapp.android.ui.screens.ThreeDStudioScreen

private const val HOME_ROUTE = "home"
private const val DRAW_ROUTE = "pixel_animation"
private const val THREE_D_ROUTE = "studio_3d"
private const val HELP_ROUTE = "help"
private val TABLET_RAIL_WIDTH = 600.dp
private val DESTINATIONS = listOf(
    PixoDestination(HOME_ROUTE, "الرئيسية", "P"),
    PixoDestination(DRAW_ROUTE, "الرسم", "ر"),
    PixoDestination(THREE_D_ROUTE, "استوديو 3D", "3D"),
    PixoDestination(HELP_ROUTE, "المساعدة", "؟"),
)

private data class PixoDestination(
    val route: String,
    val label: String,
    val mark: String,
)

@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun PixoNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: HOME_ROUTE

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= TABLET_RAIL_WIDTH
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            "Pixo",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    actions = {
                        TextButton(onClick = { navigateTo(navController, HELP_ROUTE) }) {
                            Text("المساعدة")
                        }
                    },
                )
            },
            bottomBar = {
                if (!wideLayout) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        DESTINATIONS.forEach { destination ->
                            NavigationBarItem(
                                selected = currentRoute == destination.route,
                                onClick = { navigateTo(navController, destination.route) },
                                icon = { Text(destination.mark) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            },
        ) { contentPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                if (wideLayout) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        DESTINATIONS.forEach { destination ->
                            NavigationRailItem(
                                selected = currentRoute == destination.route,
                                onClick = { navigateTo(navController, destination.route) },
                                icon = { Text(destination.mark) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
                PixoRoutes(
                    navController = navController,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PixoRoutes(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = HOME_ROUTE,
        modifier = modifier,
    ) {
        composable(HOME_ROUTE) {
            HomeScreen(onOpen3dStudio = { navigateTo(navController, THREE_D_ROUTE) })
        }
        composable(DRAW_ROUTE) {
            PixelAnimationScreen()
        }
        composable(THREE_D_ROUTE) {
            ThreeDStudioScreen(onBack = { navigateTo(navController, HOME_ROUTE) })
        }
        composable(HELP_ROUTE) {
            HelpFaqScreen()
        }
    }
}

private fun navigateTo(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
