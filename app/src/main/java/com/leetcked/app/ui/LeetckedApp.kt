package com.leetcked.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.leetcked.app.BuildConfig
import com.leetcked.app.domain.DebugScenario
import com.leetcked.app.domain.RestrictionState
import com.leetcked.app.platform.InstalledApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant

private enum class Tab(val route: String, val label: String, val icon: Symbol) {
    HOME("home", "Home", Symbol.Home),
    APPS("apps", "Apps", Symbol.Apps),
    ACTIVITY("activity", "Activity", Symbol.Activity),
    SETTINGS("settings", "Settings", Symbol.Settings),
}

private const val Welcome = "welcome"
private const val Connect = "connect"
private const val SetupApps = "setup-apps"
private const val Permission = "permission"
private const val EditUsername = "edit-username"
private const val Debug = "debug"

@Composable
internal fun LeetckedApp(viewModel: LeetckedViewModel) {
    val state by viewModel.restriction.collectAsStateWithLifecycle()
    val apps by viewModel.installedApps.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val openIntent: (Intent) -> Unit = { intent ->
        if (runCatching { context.startActivity(intent) }.isFailure) {
            scope.launch { snackbar.showSnackbar("No app is available to open this.") }
        }
    }
    val openAccessibilitySettings = { openIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

    LaunchedEffect(viewModel, snackbar) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    LeetckedTheme {
        when {
            !state.ready -> {
                Scaffold(containerColor = Ink, contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                    ScreenFrame(padding) { LoadingScreen() }
                }
            }
            !state.settings.onboardingComplete -> SetupFlow(viewModel, state, apps, snackbar, openAccessibilitySettings)
            else -> MainFlow(
                viewModel = viewModel,
                restrictionState = state,
                apps = apps,
                snackbar = snackbar,
                onOpenAccessibilitySettings = openAccessibilitySettings,
                onOpenLeetCode = {
                    openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://leetcode.com/problemset/")))
                },
                onOpenProblem = { slug ->
                    if (Regex("^[a-z0-9-]+$").matches(slug)) {
                        openIntent(Intent(Intent.ACTION_VIEW, Uri.parse("https://leetcode.com/problems/$slug/")))
                    }
                },
            )
        }
    }
}

@Composable
private fun SetupFlow(
    viewModel: LeetckedViewModel,
    restrictionState: RestrictionState,
    apps: List<InstalledApp>,
    snackbar: SnackbarHostState,
    onAccessibility: () -> Unit,
) {
    val nav = rememberNavController()
    val state by rememberUpdatedState(restrictionState)
    val screenApps by rememberUpdatedState(apps)
    val finishing by viewModel.finishing.collectAsStateWithLifecycle()
    val validation by viewModel.username.collectAsStateWithLifecycle()
    val debugScenario = viewModel.debug?.scenario?.collectAsStateWithLifecycle()?.value
    val simulated = debugScenario != null && debugScenario != DebugScenario.LIVE

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        ScreenFrame(padding) {
            NavHost(
                nav, startDestination = Welcome,
                enterTransition = { slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(200)) },
                exitTransition = { slideOutHorizontally(tween(200)) { -it / 5 } + fadeOut(tween(150)) },
                popEnterTransition = { slideInHorizontally(tween(260)) { -it / 4 } + fadeIn(tween(200)) },
                popExitTransition = { slideOutHorizontally(tween(200)) { it / 5 } + fadeOut(tween(150)) },
            ) {
                composable(Welcome) {
                    WelcomeScreen(onStart = {
                        viewModel.editUsername()
                        nav.navigate(if (state.settings.username == null) Connect else SetupApps)
                    })
                }
                composable(Connect) {
                    LaunchedEffect(validation.saved) {
                        if (validation.saved) {
                            viewModel.editUsername()
                            nav.navigate(SetupApps) { popUpTo(Welcome) }
                        }
                    }
                    SetupPage(1, { nav.popBackStack() }) {
                        ConnectScreen(
                            initialUsername = state.settings.username,
                            changing = false,
                            validation = validation,
                            simulated = simulated,
                            onInput = viewModel::editUsername,
                            onValidate = viewModel::validateUsername,
                            onConnect = viewModel::connectUsername,
                        )
                    }
                }
                composable(SetupApps) {
                    SetupPage(2, { nav.popBackStack() }) {
                        AppPicker(
                            screenApps,
                            state.selectedPackages,
                            viewModel::setSelected,
                            viewModel::selectAll,
                            viewModel::clearSelection,
                            onContinue = { nav.navigate(Permission) },
                        )
                    }
                }
                composable(Permission) {
                    SetupPage(3, { nav.popBackStack() }) {
                        PermissionScreen(
                            state.accessibilityEnabled,
                            state.selectedPackages.isNotEmpty(),
                            finishing,
                            onAccessibility,
                            viewModel::finishSetup,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainFlow(
    viewModel: LeetckedViewModel,
    restrictionState: RestrictionState,
    apps: List<InstalledApp>,
    snackbar: SnackbarHostState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenLeetCode: () -> Unit,
    onOpenProblem: (String) -> Unit,
) {
    val nav = rememberNavController()
    val state by rememberUpdatedState(restrictionState)
    val screenApps by rememberUpdatedState(apps)
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Tab.HOME.route
    val verification by viewModel.verification.collectAsStateWithLifecycle()
    val validation by viewModel.username.collectAsStateWithLifecycle()
    val now by lifecycleTime(viewModel.clock)
    val debugControls = viewModel.debug
    val debugScenario = debugControls?.scenario?.collectAsStateWithLifecycle()?.value
    var showEmergency by rememberSaveable { mutableStateOf(false) }
    val latestRoute by rememberUpdatedState(route)
    val goTo: (Tab) -> Unit = remember(nav) {
        { tab ->
            if (latestRoute != tab.route) {
                nav.navigate(tab.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    Scaffold(
        containerColor = Ink,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (!keyboardVisible() && Tab.entries.any { it.route == route }) {
                NavigationBar(containerColor = Panel, tonalElevation = 0.dp) {
                    Tab.entries.forEach { tab ->
                        val selected = route == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goTo(tab) },
                            icon = { Glyph(tab.icon, tint = if (selected) Orange else Secondary) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = Orange.copy(alpha = .14f),
                                selectedTextColor = Orange,
                                unselectedTextColor = Secondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        ScreenFrame(padding) {
            NavHost(nav, startDestination = Tab.HOME.route) {
                composable(Tab.HOME.route) {
                    HomeScreen(
                        state = state,
                        verification = verification,
                        now = now,
                        simulated = debugScenario != null && debugScenario != DebugScenario.LIVE,
                        onVerify = viewModel::verify,
                        onOpenLeetCode = onOpenLeetCode,
                        onOpenProblem = onOpenProblem,
                        onManageApps = { goTo(Tab.APPS) },
                        onOpenActivity = { goTo(Tab.ACTIVITY) },
                        onOpenSettings = { goTo(Tab.SETTINGS) },
                        onEmergency = { showEmergency = true },
                    )
                }
                composable(Tab.APPS.route) {
                    AppPicker(
                        screenApps,
                        state.selectedPackages,
                        viewModel::setSelected,
                        viewModel::selectAll,
                        viewModel::clearSelection,
                    )
                }
                composable(Tab.ACTIVITY.route) {
                    ActivityScreen(state, onOpenProblem)
                }
                composable(Tab.SETTINGS.route) {
                    SettingsScreen(
                        state = state,
                        now = now,
                        version = BuildConfig.VERSION_NAME,
                        onChangeUsername = {
                            viewModel.editUsername()
                            nav.navigate(EditUsername)
                        },
                        onEnabledChange = viewModel::setEnabled,
                        onAllowance = viewModel::setAllowance,
                        onManageApps = { goTo(Tab.APPS) },
                        onAccessibilitySettings = onOpenAccessibilitySettings,
                        onEmergency = { showEmergency = true },
                        onClearData = viewModel::clearData,
                        onDebug = if (debugControls == null) null else ({ nav.navigate(Debug) }),
                    )
                }
                composable(EditUsername) {
                    LaunchedEffect(validation.saved) {
                        if (validation.saved) {
                            viewModel.editUsername()
                            nav.popBackStack()
                        }
                    }
                    SubPage({ nav.popBackStack() }) {
                        ConnectScreen(
                            initialUsername = state.settings.username,
                            changing = state.settings.username != null,
                            validation = validation,
                            simulated = debugScenario != null && debugScenario != DebugScenario.LIVE,
                            onInput = viewModel::editUsername,
                            onValidate = viewModel::validateUsername,
                            onConnect = viewModel::connectUsername,
                        )
                    }
                }
                if (debugControls != null) {
                    composable(Debug) {
                        SubPage({ nav.popBackStack() }) {
                            DebugScreen(debugControls, state, verification, now, viewModel::verify)
                        }
                    }
                }
            }
        }
    }
    if (showEmergency) {
        EmergencyDialog(
            onDismiss = { showEmergency = false },
            onConfirm = {
                showEmergency = false
                viewModel.startBypass()
            },
        )
    }
}

@Composable
private fun ScreenFrame(padding: PaddingValues, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier.widthIn(max = 590.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SetupPage(step: Int, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        SetupHeader(step, onBack)
        Box(Modifier.weight(1f).padding(top = 7.dp)) { content() }
    }
}

@Composable
private fun SubPage(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        IconButton(onClick = onBack) { Glyph(Symbol.ArrowLeft, description = "Back") }
        Box(Modifier.weight(1f).padding(top = 7.dp)) { content() }
    }
}

@Composable
private fun lifecycleTime(clock: Clock): androidx.compose.runtime.State<Instant> {
    val lifecycleOwner = LocalLifecycleOwner.current
    return produceState(clock.instant(), clock, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = clock.instant()
                delay(1000L)
            }
        }
    }
}


@Composable
internal fun keyboardVisible() = WindowInsets.ime.getBottom(LocalDensity.current) > 0
