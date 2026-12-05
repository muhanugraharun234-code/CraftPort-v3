package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.CreeperExplosionOverlay
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PortingScreen
import com.example.ui.screens.SkinStudioScreen
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.ModPorterViewModel
import com.example.ui.viewmodel.SkinStudioViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object PortingRoute

@Serializable
data object SkinStudioRoute

@Serializable
data object LibraryRoute

private data class TopDestination(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topDestinations = listOf(
    TopDestination(
        route = PortingRoute,
        labelRes = R.string.nav_porter,
        selectedIcon = Icons.Filled.AutoFixHigh,
        unselectedIcon = Icons.Outlined.AutoFixHigh,
        testTag = "nav_porting"
    ),
    TopDestination(
        route = SkinStudioRoute,
        labelRes = R.string.nav_skin_studio,
        selectedIcon = Icons.Filled.Face,
        unselectedIcon = Icons.Outlined.Face,
        testTag = "nav_skin_studio"
    ),
    TopDestination(
        route = LibraryRoute,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2,
        testTag = "nav_library"
    )
)

@Composable
fun BedrockForgeApp() {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val porterViewModel: ModPorterViewModel = viewModel()
    val skinViewModel: SkinStudioViewModel = viewModel()
    val libraryViewModel: LibraryViewModel = viewModel()

    val activeExplosionTarget by libraryViewModel.activeExplosionTarget.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val showMessage: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            topDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                val label = stringResource(dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail {
                            topDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                val label = stringResource(dest.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = PortingRoute,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<PortingRoute> {
                            PortingScreen(
                                viewModel = porterViewModel,
                                onShowSnackbar = showMessage
                            )
                        }
                        composable<SkinStudioRoute> {
                            SkinStudioScreen(
                                viewModel = skinViewModel,
                                onShowSnackbar = showMessage
                            )
                        }
                        composable<LibraryRoute> {
                            LibraryScreen(
                                viewModel = libraryViewModel,
                                onEditSkinInStudio = { skin ->
                                    skinViewModel.loadSavedSkinFile(skin)
                                    navigateToTab(SkinStudioRoute)
                                },
                                onShowSnackbar = showMessage
                            )
                        }
                    }
                }
            }
        }

        // Signature Minecraft Creeper Approach + Fuse + Pixel Explosion Overlay
        activeExplosionTarget?.let { target ->
            CreeperExplosionOverlay(
                targetTitle = target.displayTitle,
                onDetonated = { libraryViewModel.executeExplosionDeletion() },
                onCancelled = { libraryViewModel.cancelCreeperDelete() },
                onFinished = {
                    val deletedTitle = target.displayTitle
                    libraryViewModel.finishExplosionAnimation()
                    showMessage("BOOM! $deletedTitle berhasil dihapus.")
                }
            )
        }
    }
}
