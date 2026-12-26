package com.artemwhite.client.adapters.driving.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.savedstate.read
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.artemwhite.client.core.application.AppDependencies
import com.artemwhite.client.adapters.driving.ui.components.ScanlineOverlay
import com.artemwhite.client.adapters.driving.ui.navigation.Routes
import com.artemwhite.client.adapters.driving.ui.screens.CatalogScreen
import com.artemwhite.client.adapters.driving.ui.screens.FavoritesScreen
import com.artemwhite.client.adapters.driving.ui.screens.LoginScreen
import com.artemwhite.client.adapters.driving.ui.screens.MapScreen
import com.artemwhite.client.adapters.driving.ui.screens.ObjectDetailScreen
import com.artemwhite.client.adapters.driving.ui.screens.ObjectViewerScreen
import com.artemwhite.client.adapters.driving.ui.screens.RegisterScreen
import com.artemwhite.client.adapters.driving.ui.theme.OrbitWatchTheme

/** Корневой композабл приложения: тема + навигация + CRT-оверлей. */
@Composable
fun App(container: AppDependencies) {
    OrbitWatchTheme {
        val navController = rememberNavController()
        Box(Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = Routes.CATALOG) {
                composable(Routes.CATALOG) {
                    CatalogScreen(
                        container = container,
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenFavorites = { navController.navigate(Routes.FAVORITES) },
                        onOpenLogin = { navController.navigate(Routes.LOGIN) },
                        onOpenMap = { navController.navigate(Routes.MAP) },
                        onOpenLocalEarth = { navController.navigate(Routes.LOCAL_EARTH) },
                    )
                }
                composable(Routes.MAP) {
                    MapScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenLocalEarth = { navController.navigate(Routes.LOCAL_EARTH) },
                    )
                }
                composable(
                    route = Routes.MAP_AT,
                    arguments = listOf(navArgument(Routes.ARG_OBJECT_ID) { type = NavType.StringType }),
                ) { entry ->
                    val objectId = entry.arguments?.read { getStringOrNull(Routes.ARG_OBJECT_ID) }.orEmpty()
                    MapScreen(
                        container = container,
                        focusObjectId = objectId,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenLocalEarth = { navController.navigate(Routes.LOCAL_EARTH) },
                    )
                }
                composable(Routes.LOCAL_EARTH) {
                    MapScreen(
                        container = container,
                        localEarth = true,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    )
                }
                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument(Routes.ARG_OBJECT_ID) { type = NavType.StringType }),
                ) { entry ->
                    val objectId = entry.arguments?.read { getStringOrNull(Routes.ARG_OBJECT_ID) }.orEmpty()
                    ObjectDetailScreen(
                        objectId = objectId,
                        container = container,
                        onBack = { navController.popBackStack() },
                        // Земля из избранного/поиска приходит сюда (у Favorite нет sourceId) и
                        // заменяет страницу на локальную карту — «Назад» вернёт к источнику.
                        onOpenLocalEarth = {
                            navController.popBackStack()
                            navController.navigate(Routes.LOCAL_EARTH)
                        },
                        onOpenFullscreenViewer = { id -> navController.navigate(Routes.viewer(id)) },
                        onOpenMapAt = { id -> navController.navigate(Routes.map(id)) },
                    )
                }
                composable(
                    route = Routes.VIEWER,
                    arguments = listOf(navArgument(Routes.ARG_OBJECT_ID) { type = NavType.StringType }),
                ) { entry ->
                    val objectId = entry.arguments?.read { getStringOrNull(Routes.ARG_OBJECT_ID) }.orEmpty()
                    ObjectViewerScreen(
                        objectId = objectId,
                        container = container,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.LOGIN) {
                    LoginScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onSuccess = { navController.popBackStack() },
                        onOpenRegister = { navController.navigate(Routes.REGISTER) },
                    )
                }
                composable(Routes.REGISTER) {
                    RegisterScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onSuccess = { navController.popBackStack() },
                        onOpenLogin = { navController.popBackStack() },
                    )
                }
                composable(Routes.FAVORITES) {
                    FavoritesScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenLogin = { navController.navigate(Routes.LOGIN) },
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                    )
                }
            }
            ScanlineOverlay(Modifier.fillMaxSize())
        }
    }
}
