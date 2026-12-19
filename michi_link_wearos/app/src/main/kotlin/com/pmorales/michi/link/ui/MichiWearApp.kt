package com.pmorales.michi.link.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import com.pmorales.michi.link.ui.screens.CatsListScreen
import com.pmorales.michi.link.ui.screens.MapScreen
import com.pmorales.michi.link.ui.screens.NoCollarScreen
import com.pmorales.michi.link.ui.theme.MichiWearTheme
import java.util.Locale

object WearRoutes {
    const val MAP = "map"
    const val CATS_LIST = "cats_list"
}

@Composable
fun MichiWearApp(
    viewModel: MichiWearViewModel,
    hasLocationPermission: Boolean,
    onExitApp: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberSwipeDismissableNavController()

    val context = LocalContext.current
    val locale = remember(uiState.languageCode) { Locale.forLanguageTag(uiState.languageCode) }
    val localizedContext =
        remember(context, locale) {
            val config = Configuration(context.resources.configuration)
            config.setLocale(locale)
            context.createConfigurationContext(config)
        }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
    ) {
        MichiWearTheme {
            if (uiState.collars.isEmpty() || uiState.selectedCollarId == null) {
                NoCollarScreen()
            } else {
                AppScaffold(
                    timeText = {},
                ) {
                    SwipeDismissableNavHost(
                        navController = navController,
                        startDestination = WearRoutes.MAP,
                    ) {
                        composable(WearRoutes.MAP) {
                            MapScreen(
                                collar = uiState.selectedCollar,
                                hasLocationPermission = hasLocationPermission,
                                onOpenCatsList = {
                                    navController.navigate(WearRoutes.CATS_LIST) {
                                        launchSingleTop = true
                                    }
                                },
                                onClose = onExitApp,
                            )
                        }

                        composable(WearRoutes.CATS_LIST) {
                            CatsListScreen(
                                collars = uiState.collars,
                                selectedCollarId = uiState.selectedCollarId,
                                onSelectCollar = { deviceId ->
                                    viewModel.selectCollar(deviceId)
                                    navController.popBackStack()
                                },
                                onRequestSync = {
                                    viewModel.requestPhoneSync()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
