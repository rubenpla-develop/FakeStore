package com.rpla.fakestore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rpla.fakestore.core.ui.theme.FakeStoreTheme
import com.rpla.fakestore.feature.favorites.ui.view.FavoritesRoute
import com.rpla.fakestore.feature.productdetail.ui.view.ProductDetailRoute
import com.rpla.fakestore.feature.products.ui.view.ProductsRoute
import com.rpla.fakestore.feature.profile.ui.view.ProfileRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FakeStoreTheme {
                FakeStoreApp()
            }
        }
    }
}

@Composable
private fun FakeStoreApp() {
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentTabRoute =
        tabRouteOf(
            route = currentDestination?.route,
            origin = navBackStackEntry?.arguments?.getString(FROM_ARG),
        )

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppDestinations.entries.forEach { destination ->
                    val selected = currentTabRoute == destination.route

                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            when {
                                selected -> navController.popBackStack(destination.route, inclusive = false)

                                else ->
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = stringResource(id = destination.labelRes),
                            )
                        },
                        label = { Text(text = stringResource(destination.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AppDestinations.PRODUCTS.route,
        ) {
            composable(AppDestinations.PRODUCTS.route) {
                ProductsRoute(
                    paddingValues = innerPadding,
                    onProductClick = { productId ->
                        navController.navigate(productDetailRoute(productId))
                    },
                )
            }
            composable(
                route = PRODUCT_DETAIL_ROUTE,
                arguments =
                    listOf(
                        navArgument(PRODUCT_ID_ARG) { type = NavType.IntType },
                        navArgument(FROM_ARG) {
                            type = NavType.StringType
                            defaultValue = ProductDetailOrigin.PRODUCTS.value
                        },
                    ),
            ) { backStackEntry ->
                val productId = backStackEntry.arguments?.getInt(PRODUCT_ID_ARG)

                if (productId == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    ProductDetailRoute(
                        productId = productId,
                        onBack = { navController.popBackStack() },
                        paddingValues = innerPadding,
                    )
                }
            }
            composable(AppDestinations.FAVORITES.route) {
                FavoritesRoute(
                    paddingValues = innerPadding,
                    onProductClick = { productId ->
                        navController.navigate(productDetailRoute(productId, ProductDetailOrigin.FAVORITES))
                    },
                )
            }
            composable(AppDestinations.PROFILE.route) {
                ProfileRoute(paddingValues = innerPadding)
            }
        }
    }
}

private enum class AppDestinations(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: String,
) {
    PRODUCTS(R.string.nav_products, Icons.Default.Home, PRODUCTS_ROUTE),
    FAVORITES(R.string.nav_favorites, Icons.Default.Favorite, FAVORITES_ROUTE),
    PROFILE(R.string.nav_profile, Icons.Default.AccountBox, PROFILE_ROUTE),
}

@Preview(showBackground = true)
@Composable
private fun Preview_FakeStoreApp() {
    FakeStoreTheme {
        FakeStoreApp()
    }
}
