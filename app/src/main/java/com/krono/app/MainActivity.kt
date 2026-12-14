package com.krono.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.util.Consumer
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.usecase.settings.UpdatePreferencesUseCase
import com.krono.app.ui.navigation.DeepLinkHandler
import com.krono.app.ui.navigation.KronoBottomBar
import com.krono.app.ui.navigation.KronoNavHost
import com.krono.app.ui.navigation.KronoNavigationRail
import com.krono.app.ui.navigation.KronoTopLevelDestination
import com.krono.app.ui.navigation.TaskFilterNavigator
import com.krono.app.ui.navigation.shouldShowKronoBottomBar
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoLayout
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var updatePreferencesUseCase: UpdatePreferencesUseCase

    @Inject
    lateinit var clockProvider: ClockProvider

    @Inject
    lateinit var taskFilterNavigator: TaskFilterNavigator

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val preferences by settingsRepository.preferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (preferences.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> systemDark
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        lightScrim = Color.TRANSPARENT,
                        darkScrim = Color.TRANSPARENT,
                    ) { darkTheme },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose {}
            }

            LifecycleResumeEffect(Unit) {
                clockProvider.refresh()
                onPauseOrDispose {}
            }

            KronoTheme(
                darkTheme = darkTheme,
                dynamicColor = preferences.useDynamicColor,
            ) {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                val previousDestination = navController.previousBackStackEntry?.destination
                val showBottomBar = shouldShowKronoBottomBar(
                    currentDestination = currentDestination,
                    previousDestination = previousDestination,
                )

                val dashboardListState = rememberLazyListState()
                val tasksListState = rememberLazyListState()
                var calendarJumpToTodaySignal by rememberSaveable { mutableIntStateOf(0) }
                var coldStartTasksDeepLinkHandled by rememberSaveable { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                // Handle cold-start `krono://tasks?filter=...` once (krono://task/{id} is handled by NavHost)
                LaunchedEffect(navController) {
                    if (!coldStartTasksDeepLinkHandled && DeepLinkHandler.isTasksDeepLink(intent)) {
                        coldStartTasksDeepLinkHandled = true
                        DeepLinkHandler.handleIntent(
                            intent = intent,
                            navController = navController,
                            taskFilterNavigator = taskFilterNavigator,
                        )
                    }
                }

                // Handle warm-start deep links while MainActivity is already running (launchMode="singleTop")
                DisposableEffect(navController) {
                    val listener = Consumer<Intent> { newIntent ->
                        setIntent(newIntent)
                        DeepLinkHandler.handleIntent(
                            intent = newIntent,
                            navController = navController,
                            taskFilterNavigator = taskFilterNavigator,
                        )
                    }
                    addOnNewIntentListener(listener)
                    onDispose { removeOnNewIntentListener(listener) }
                }

                val useNavigationRail = MaterialTheme.kronoLayout.useNavigationRail
                val onSelectDestination: (KronoTopLevelDestination) -> Unit = { destination ->
                    DeepLinkHandler.navigateToTopLevelTab(
                        navController = navController,
                        route = destination.route,
                    )
                }
                val onReselectDestination: (KronoTopLevelDestination) -> Unit = { destination ->
                    when (destination) {
                        KronoTopLevelDestination.DASHBOARD -> {
                            scope.launch { dashboardListState.animateScrollToItem(0) }
                        }

                        KronoTopLevelDestination.CALENDAR -> {
                            calendarJumpToTodaySignal += 1
                        }

                        KronoTopLevelDestination.TASKS -> {
                            scope.launch { tasksListState.animateScrollToItem(0) }
                        }

                        KronoTopLevelDestination.STATISTICS,
                        KronoTopLevelDestination.SETTINGS,
                        -> Unit
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets(0),
                    bottomBar = {
                        if (!useNavigationRail) {
                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = slideInVertically { it },
                                exit = slideOutVertically { it },
                            ) {
                                KronoBottomBar(
                                    currentDestination = currentDestination,
                                    previousDestination = previousDestination,
                                    onSelectDestination = onSelectDestination,
                                    onReselectDestination = onReselectDestination,
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding),
                    ) {
                        AnimatedVisibility(
                            visible = useNavigationRail && showBottomBar,
                            enter = slideInHorizontally { -it } + fadeIn(),
                            exit = slideOutHorizontally { -it } + fadeOut(),
                        ) {
                            KronoNavigationRail(
                                currentDestination = currentDestination,
                                previousDestination = previousDestination,
                                onSelectDestination = onSelectDestination,
                                onReselectDestination = onReselectDestination,
                            )
                        }

                        KronoNavHost(
                            navController = navController,
                            dashboardListState = dashboardListState,
                            tasksListState = tasksListState,
                            calendarJumpToTodaySignal = calendarJumpToTodaySignal,
                            notificationPermissionAskedOnce = preferences.notificationPermissionAskedOnce,
                            onMarkNotificationPermissionAsked = {
                                scope.launch {
                                    updatePreferencesUseCase.markNotificationPermissionAsked()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
