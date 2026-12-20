package app.havn.incidentreporter

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.havn.incidentreporter.model.ShakeTriggerAction
import app.havn.incidentreporter.service.FakeCallPhase
import app.havn.incidentreporter.service.ShakeDetectorService
import app.havn.incidentreporter.ui.screens.AlertsScreen
import app.havn.incidentreporter.ui.screens.FakeCallOverlay
import app.havn.incidentreporter.ui.screens.MapScreen
import app.havn.incidentreporter.ui.screens.MyPageScreen
import app.havn.incidentreporter.ui.screens.OnboardingScreen
import app.havn.incidentreporter.ui.screens.SafetyPreferencesScreen
import app.havn.incidentreporter.ui.screens.SettingsScreen
import app.havn.incidentreporter.ui.components.HavnFloatingSurface
import app.havn.incidentreporter.ui.theme.HavnTheme

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : AppCompatActivity() {

    private val viewModel: HavnViewModel by viewModels {
        HavnViewModel.Factory((application as HavnApplication).container)
    }

    private lateinit var shakeDetector: ShakeDetectorService
    private val openReportTriggerState = mutableIntStateOf(0)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (grantedLocation) {
            viewModel.container.locationService.startUpdates()
            viewModel.refreshTransitNearUser()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        shakeDetector = ShakeDetectorService(this) {
            handleShakeTrigger()
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            val fakeCall by viewModel.fakeCallState.collectAsState()
            val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsState()
            var isReplayingOnboarding by rememberSaveable { mutableStateOf(false) }
            var openMyPageTrigger by remember { mutableIntStateOf(0) }
            var hasRequestedInitialPermissions by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(hasCompletedOnboarding) {
                if (hasCompletedOnboarding == true && !hasRequestedInitialPermissions) {
                    hasRequestedInitialPermissions = true
                    if (!viewModel.container.locationService.hasLocationPermission()) {
                        requestInitialPermissions()
                    } else {
                        viewModel.container.locationService.startUpdates()
                        viewModel.refreshTransitNearUser()
                    }
                }
            }

            HavnTheme(dynamicColor = settings.dynamicColor) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HavnRootNavigation(
                        viewModel = viewModel,
                        openReportTrigger = openReportTriggerState.intValue,
                        openMyPageTrigger = openMyPageTrigger,
                        onRequestBiometricDisarm = { authenticateAndDisarmTimer() },
                        onReplayOnboarding = { isReplayingOnboarding = true }
                    )

                    AnimatedVisibility(
                        visible = hasCompletedOnboarding == false || isReplayingOnboarding,
                        enter = fadeIn(tween(260)) + slideInVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) { it / 10 },
                        exit = fadeOut(tween(220)) + slideOutVertically(
                            animationSpec = tween(220)
                        ) { it / 8 }
                    ) {
                        OnboardingScreen(
                            viewModel = viewModel,
                            isReplay = isReplayingOnboarding,
                            onComplete = {
                                if (isReplayingOnboarding) {
                                    isReplayingOnboarding = false
                                } else {
                                    viewModel.completeOnboarding()
                                }
                            },
                            onOpenMyPage = {
                                openMyPageTrigger++
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = fakeCall.phase == FakeCallPhase.RINGING || fakeCall.phase == FakeCallPhase.ACTIVE,
                        enter = fadeIn(tween(240)) + slideInVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ) { it / 6 },
                        exit = fadeOut(tween(220)) + slideOutVertically(
                            animationSpec = tween(220)
                        ) { it / 6 }
                    ) {
                        FakeCallOverlay(
                            state = fakeCall,
                            onAccept = { viewModel.container.fakeCallService.acceptCall() },
                            onDeclineOrEnd = { viewModel.container.fakeCallService.cancelOrEndCall() },
                            onToggleMute = { viewModel.container.fakeCallService.toggleMute() },
                            onToggleSpeaker = { viewModel.container.fakeCallService.toggleSpeaker() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        shakeDetector.start()
        if (viewModel.container.locationService.hasLocationPermission()) {
            viewModel.container.locationService.startUpdates()
        }
    }

    override fun onPause() {
        super.onPause()
        shakeDetector.stop()
        viewModel.container.locationService.stopUpdates()
    }

    private fun requestInitialPermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    private fun handleShakeTrigger() {
        val s = viewModel.settings.value
        when (s.shakeAction) {
            ShakeTriggerAction.DISABLED -> Unit
            ShakeTriggerAction.FAKE_CALL -> {
                viewModel.container.fakeCallService.scheduleFakeCall(s.fakeCallerName, 0)
            }
            ShakeTriggerAction.REPORT_DANGER -> {
                openReportTriggerState.intValue++
            }
            ShakeTriggerAction.START_SAFETY_TIMER -> {
                viewModel.container.safetyTimerService.startTimer(
                    durationMinutes = 20,
                    destinationNote = "Home",
                    shareLiveWalk = s.walkLiveSharingEnabled,
                    displayName = s.walkDisplayName,
                    currentCoordinate = viewModel.container.locationService.effectiveLocation
                )
            }
        }
    }

    private fun authenticateAndDisarmTimer() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            viewModel.container.safetyTimerService.disarmSafe()
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.container.safetyTimerService.disarmSafe()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.im_safe_disarm))
            .setSubtitle(getString(R.string.safety_timer_title))
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun HavnRootNavigation(
    viewModel: HavnViewModel,
    openReportTrigger: Int,
    openMyPageTrigger: Int,
    onRequestBiometricDisarm: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val navController = rememberNavController()

    LaunchedEffect(openMyPageTrigger) {
        if (openMyPageTrigger > 0) {
            if (!navController.popBackStack("mypage", inclusive = false)) {
                navController.navigate("mypage") {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                }
            }
        }
    }
    val destinations = remember {
        listOf(
            TopLevelDestination("map", R.string.nav_map, Icons.Rounded.Map, Icons.Outlined.Map),
            TopLevelDestination("alerts", R.string.nav_alerts, Icons.AutoMirrored.Rounded.ListAlt, Icons.AutoMirrored.Outlined.ListAlt),
            TopLevelDestination("mypage", R.string.nav_my_page, Icons.Rounded.Person, Icons.Outlined.Person)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isMapActive = currentDestination == null ||
        currentDestination.hierarchy.any { it.route == "map" }
    val showBottomBar = destinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Keep MapScreen & its MapLibre GL surface mounted across tab switches so switching
        // Map ↔ Alerts ↔ My Page is instant with zero OpenGL teardown or style/tile reloads.
        MapScreen(
            viewModel = viewModel,
            openReportTrigger = openReportTrigger,
            onRequestBiometricDisarm = onRequestBiometricDisarm,
            isMapActive = isMapActive
        )

        NavHost(
            navController = navController,
            startDestination = "map",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) }
        ) {
            composable("map") {
                // Rendered persistently below NavHost
            }
            composable("alerts") {
                AlertsScreen(viewModel = viewModel)
            }
            composable("mypage") {
                MyPageScreen(
                    viewModel = viewModel,
                    onOpenSettings = { navController.navigate("settings") },
                    onOpenSafetyPreferences = { navController.navigate("safety_prefs") }
                )
            }
            composable(
                route = "settings",
                enterTransition = {
                    slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 4 } + fadeIn(tween(200))
                },
                exitTransition = {
                    slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(160))
                },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = {
                    slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180))
                }
            ) {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onReplayOnboarding = onReplayOnboarding
                )
            }
            composable(
                route = "safety_prefs",
                enterTransition = {
                    slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 4 } + fadeIn(tween(200))
                },
                exitTransition = {
                    slideOutHorizontally(tween(180)) { it / 4 } + fadeOut(tween(160))
                },
                popEnterTransition = { fadeIn(tween(180)) },
                popExitTransition = {
                    slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(180))
                }
            ) {
                SafetyPreferencesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // Material 3 Expressive Floating Navigation Dock (lets map & lists flow edge-to-edge behind it)
        AnimatedVisibility(
            visible = showBottomBar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp, start = 20.dp, end = 20.dp),
            enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(150))
        ) {
            HavnFloatingSurface(
                shape = CircleShape,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    destinations.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            animationSpec = tween(220),
                            label = "navPillBg"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(220),
                            label = "navPillContent"
                        )
                        val horizontalPadding by animateDpAsState(
                            targetValue = if (selected) 18.dp else 14.dp,
                            animationSpec = tween(180),
                            label = "navPillPadding"
                        )
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            contentColor = contentColor,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = horizontalPadding,
                                    vertical = 10.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                    modifier = Modifier.size(22.dp)
                                )
                                AnimatedVisibility(
                                    visible = selected,
                                    enter = expandHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(180)),
                                    exit = shrinkHorizontally(tween(160)) + fadeOut(tween(120))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
