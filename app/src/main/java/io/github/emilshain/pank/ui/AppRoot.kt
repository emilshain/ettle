package io.github.emilshain.pank.ui

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.navigation.compose.composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import io.github.emilshain.pank.AppContainer
import io.github.emilshain.pank.data.local.AppearancePalette
import io.github.emilshain.pank.data.local.ThemeChoice
import io.github.emilshain.pank.ui.group.GroupScreen
import io.github.emilshain.pank.ui.groups.GroupsListScreen
import io.github.emilshain.pank.ui.settings.SettingsScreen
import io.github.emilshain.pank.ui.theme.SpliitMotion
import io.github.emilshain.pank.ui.theme.SpliitTheme

private const val GROUPS = "groups"
private const val SETTINGS = "settings"
private const val GROUP_DETAIL = "group/{groupId}?settings={settings}"

@Composable
fun SpliitApp(container: AppContainer) {
    val choice by container.appearance.theme.collectAsState(initial = ThemeChoice.System)
    val dynamicColor by container.appearance.dynamicColor.collectAsState(initial = true)
    val palette by container.appearance.palette.collectAsState(initial = AppearancePalette.Spliit)
    val dark = when (choice) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Light -> false
        ThemeChoice.Dark -> true
    }

    SpliitTheme(dark = dark, dynamicColor = dynamicColor, palette = palette) {
        val background = MaterialTheme.colorScheme.background
        val context = LocalContext.current

        // The window paints the first frame, and every frame between two screens while one is
        // sliding, before Compose has drawn anything. Left at the platform's light default it
        // flashes white behind a dark app — so it is given the page's own colour, and the bars
        // are told which way the app reads.
        SideEffect {
            val window = (context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(background.toArgb()))
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }

        val navController = rememberNavController()

        // A push is a push: the new screen slides in from the trailing edge while the one behind
        // it shifts a quarter of the way. Nothing fades, so no frame ever shows the window
        // between the two screens. Which of the two is drawn on top is a depth, set per
        // destination below, and never the order the transitions happen to be composed in: with
        // rapid pushes and pops that order is not stable, and the screens trade places mid-slide.
        NavHost(
            navController = navController,
            startDestination = GROUPS,
            modifier = Modifier.fillMaxSize().background(background),
            enterTransition = { SpliitMotion.pageEnter(forward = true) },
            exitTransition = { SpliitMotion.pageExit(forward = true) },
            popEnterTransition = { SpliitMotion.pageEnter(forward = false) },
            popExitTransition = { SpliitMotion.pageExit(forward = false) },
        ) {
            composable(GROUPS) {
                // The home list is the floor of the stack.
                Box(modifier = Modifier.fillMaxSize().zIndex(0f)) {
                    GroupsListScreen(
                        container = container,
                        onOpenGroup = { groupId ->
                            // The standard push, deliberately: the group screen is deeper in, not
                            // an expansion of the row. `launchSingleTop` because a group tapped
                            // twice before the first push has landed used to put the same screen
                            // on the stack twice, and back then only peeled one of them off.
                            navController.navigate("group/${Uri.encode(groupId)}") {
                                launchSingleTop = true
                            }
                        },
                        // Editing a group from the home list opens the group on its settings
                        // page: what a group is gets changed where the rest of it lives.
                        onEditGroup = { groupId ->
                            navController.navigate("group/${Uri.encode(groupId)}?settings=true") {
                                launchSingleTop = true
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(SETTINGS) { launchSingleTop = true }
                        },
                    )
                }
            }

            composable(SETTINGS) {
                // One layer above the list it was opened from, whether it is arriving or leaving.
                Box(modifier = Modifier.fillMaxSize().zIndex(1f)) {
                    SettingsScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            composable(
                route = GROUP_DETAIL,
                arguments = listOf(
                    navArgument("groupId") { type = NavType.StringType },
                    navArgument("settings") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                ),
            ) { entry ->
                Box(modifier = Modifier.fillMaxSize().zIndex(1f)) {
                    GroupScreen(
                        container = container,
                        groupId = entry.arguments?.getString("groupId").orEmpty(),
                        openSettings = entry.arguments?.getBoolean("settings") == true,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
