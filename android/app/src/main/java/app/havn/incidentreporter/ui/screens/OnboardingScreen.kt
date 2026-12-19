package app.havn.incidentreporter.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.PhoneCallback
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.havn.incidentreporter.HavnViewModel
import app.havn.incidentreporter.R
import app.havn.incidentreporter.ui.components.expressiveGroupShape
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import kotlinx.coroutines.launch

private const val ONBOARDING_PAGE_COUNT = 5

@Composable
fun OnboardingScreen(
    viewModel: HavnViewModel,
    isReplay: Boolean,
    onComplete: () -> Unit,
    onOpenMyPage: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val semantic = HavnThemeTokens.semantic
    val settings by viewModel.settings.collectAsState()

    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })

    BackHandler(enabled = pagerState.currentPage > 0 || isReplay) {
        if (pagerState.currentPage > 0) {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
        } else if (isReplay) {
            onComplete()
        }
    }

    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }
    var notificationsGranted by remember { mutableStateOf(hasNotificationPermission(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                locationGranted = hasLocationPermission(context)
                notificationsGranted = hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationGranted = granted || hasLocationPermission(context)
        if (locationGranted) {
            viewModel.container.locationService.startUpdates()
            viewModel.refreshTransitNearUser()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted || hasNotificationPermission(context)
    }

    val safetySetupComplete = settings.myPlaces.home != null && settings.myPlaces.contacts.isNotEmpty()

    val activeAccent by animateColorAsState(
        targetValue = when (pagerState.currentPage) {
            1 -> semantic.safe
            2 -> MaterialTheme.colorScheme.primary
            3 -> semantic.partner
            else -> MaterialTheme.colorScheme.primary
        },
        label = "onboardingAccent"
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            activeAccent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.background
                        ),
                        endY = 720f
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = activeAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (pagerState.currentPage < ONBOARDING_PAGE_COUNT - 1 || isReplay) {
                        TextButton(onClick = onComplete) {
                            Text(
                                text = stringResource(if (isReplay) R.string.close else R.string.onboarding_skip),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Pager Content
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    when (page) {
                        0 -> WelcomeOnboardingPage()
                        1 -> SafetyMapOnboardingPage()
                        2 -> SafeRoutesOnboardingPage()
                        3 -> SafetyToolkitOnboardingPage()
                        4 -> QuickSetupOnboardingPage(
                            locationGranted = locationGranted,
                            notificationsGranted = notificationsGranted,
                            safetySetupComplete = safetySetupComplete,
                            onRequestLocation = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            onRequestNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notificationsGranted = true
                                }
                            },
                            onOpenMyPage = {
                                onComplete()
                                onOpenMyPage()
                            }
                        )
                    }
                }

                // Bottom Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OnboardingPageIndicatorRow(
                        pageCount = ONBOARDING_PAGE_COUNT,
                        currentPage = pagerState.currentPage,
                        activeColor = activeAccent
                    )

                    if (pagerState.currentPage < ONBOARDING_PAGE_COUNT - 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedVisibility(
                                visible = pagerState.currentPage > 0,
                                enter = expandHorizontally(tween(200)) + fadeIn(tween(180)),
                                exit = shrinkHorizontally(tween(160)) + fadeOut(tween(140))
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        scope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    },
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.onboarding_previous)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = activeAccent),
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = stringResource(R.string.onboarding_continue),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onComplete,
                                shape = CircleShape,
                                contentPadding = PaddingValues(vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(
                                        if (isReplay) R.string.onboarding_done else R.string.onboarding_start_exploring
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (!safetySetupComplete) {
                                FilledTonalButton(
                                    onClick = {
                                        onComplete()
                                        onOpenMyPage()
                                    },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(vertical = 13.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Home,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.onboarding_setup_home_contacts),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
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

@Composable
private fun WelcomeOnboardingPage() {
    val semantic = HavnThemeTokens.semantic
    OnboardingPageContainer {
        HeroEmblem(
            primaryIcon = Icons.Rounded.Shield,
            primaryColor = MaterialTheme.colorScheme.primary,
            leftBadgeIcon = Icons.Rounded.Map,
            leftBadgeColor = semantic.safe,
            rightBadgeIcon = Icons.AutoMirrored.Rounded.DirectionsWalk,
            rightBadgeColor = semantic.partner
        )

        OnboardingTitleBlock(
            title = stringResource(R.string.onboarding_welcome_title),
            subtitle = stringResource(R.string.onboarding_welcome_subtitle)
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OnboardingFeatureCard(
                icon = Icons.Rounded.VerifiedUser,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = stringResource(R.string.onboarding_welcome_feat1_title),
                subtitle = stringResource(R.string.onboarding_welcome_feat1_sub),
                index = 0,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Lock,
                iconContainer = semantic.safeContainer,
                iconTint = semantic.onSafeContainer,
                title = stringResource(R.string.onboarding_welcome_feat2_title),
                subtitle = stringResource(R.string.onboarding_welcome_feat2_sub),
                index = 1,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Favorite,
                iconContainer = semantic.partnerContainer,
                iconTint = semantic.onPartnerContainer,
                title = stringResource(R.string.onboarding_welcome_feat3_title),
                subtitle = stringResource(R.string.onboarding_welcome_feat3_sub),
                index = 2,
                count = 3
            )
        }
    }
}

@Composable
private fun SafetyMapOnboardingPage() {
    val semantic = HavnThemeTokens.semantic
    OnboardingPageContainer {
        HeroEmblem(
            primaryIcon = Icons.Rounded.Map,
            primaryColor = semantic.safe,
            leftBadgeIcon = Icons.Rounded.Shield,
            leftBadgeColor = semantic.police,
            rightBadgeIcon = Icons.Rounded.Store,
            rightBadgeColor = semantic.safe
        )

        OnboardingTitleBlock(
            title = stringResource(R.string.onboarding_map_title),
            subtitle = stringResource(R.string.onboarding_map_subtitle)
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OnboardingFeatureCard(
                icon = Icons.Rounded.Warning,
                iconContainer = semantic.warningContainer,
                iconTint = semantic.onWarningContainer,
                title = stringResource(R.string.onboarding_map_feat1_title),
                subtitle = stringResource(R.string.onboarding_map_feat1_sub),
                index = 0,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Store,
                iconContainer = semantic.safeContainer,
                iconTint = semantic.onSafeContainer,
                title = stringResource(R.string.onboarding_map_feat2_title),
                subtitle = stringResource(R.string.onboarding_map_feat2_sub),
                index = 1,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.NotificationsActive,
                iconContainer = semantic.dangerContainer,
                iconTint = semantic.onDangerContainer,
                title = stringResource(R.string.onboarding_map_feat3_title),
                subtitle = stringResource(R.string.onboarding_map_feat3_sub),
                index = 2,
                count = 3
            )
        }
    }
}

@Composable
private fun SafeRoutesOnboardingPage() {
    val semantic = HavnThemeTokens.semantic
    OnboardingPageContainer {
        HeroEmblem(
            primaryIcon = Icons.Rounded.Route,
            primaryColor = MaterialTheme.colorScheme.primary,
            leftBadgeIcon = Icons.Rounded.DirectionsTransit,
            leftBadgeColor = MaterialTheme.colorScheme.primary,
            rightBadgeIcon = Icons.Rounded.Home,
            rightBadgeColor = semantic.safe
        )

        OnboardingTitleBlock(
            title = stringResource(R.string.onboarding_routes_title),
            subtitle = stringResource(R.string.onboarding_routes_subtitle)
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OnboardingFeatureCard(
                icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                iconContainer = semantic.safeContainer,
                iconTint = semantic.onSafeContainer,
                title = stringResource(R.string.onboarding_routes_feat1_title),
                subtitle = stringResource(R.string.onboarding_routes_feat1_sub),
                index = 0,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.DirectionsTransit,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = stringResource(R.string.onboarding_routes_feat2_title),
                subtitle = stringResource(R.string.onboarding_routes_feat2_sub),
                index = 1,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Home,
                iconContainer = semantic.partnerContainer,
                iconTint = semantic.onPartnerContainer,
                title = stringResource(R.string.onboarding_routes_feat3_title),
                subtitle = stringResource(R.string.onboarding_routes_feat3_sub),
                index = 2,
                count = 3
            )
        }
    }
}

@Composable
private fun SafetyToolkitOnboardingPage() {
    val semantic = HavnThemeTokens.semantic
    OnboardingPageContainer {
        HeroEmblem(
            primaryIcon = Icons.AutoMirrored.Rounded.DirectionsWalk,
            primaryColor = semantic.partner,
            leftBadgeIcon = Icons.AutoMirrored.Rounded.PhoneCallback,
            leftBadgeColor = semantic.partner,
            rightBadgeIcon = Icons.Rounded.Mic,
            rightBadgeColor = semantic.danger
        )

        OnboardingTitleBlock(
            title = stringResource(R.string.onboarding_tools_title),
            subtitle = stringResource(R.string.onboarding_tools_subtitle)
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            OnboardingFeatureCard(
                icon = Icons.Rounded.Timer,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = stringResource(R.string.onboarding_tools_feat1_title),
                subtitle = stringResource(R.string.onboarding_tools_feat1_sub),
                index = 0,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.AutoMirrored.Rounded.PhoneCallback,
                iconContainer = semantic.partnerContainer,
                iconTint = semantic.onPartnerContainer,
                title = stringResource(R.string.onboarding_tools_feat2_title),
                subtitle = stringResource(R.string.onboarding_tools_feat2_sub),
                index = 1,
                count = 3
            )
            OnboardingFeatureCard(
                icon = Icons.Rounded.Mic,
                iconContainer = semantic.dangerContainer,
                iconTint = semantic.onDangerContainer,
                title = stringResource(R.string.onboarding_tools_feat3_title),
                subtitle = stringResource(R.string.onboarding_tools_feat3_sub),
                index = 2,
                count = 3
            )
        }
    }
}

@Composable
private fun QuickSetupOnboardingPage(
    locationGranted: Boolean,
    notificationsGranted: Boolean,
    safetySetupComplete: Boolean,
    onRequestLocation: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenMyPage: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    OnboardingPageContainer {
        HeroEmblem(
            primaryIcon = Icons.Rounded.VerifiedUser,
            primaryColor = semantic.safe,
            leftBadgeIcon = Icons.Rounded.MyLocation,
            leftBadgeColor = MaterialTheme.colorScheme.primary,
            rightBadgeIcon = Icons.Rounded.NotificationsActive,
            rightBadgeColor = semantic.partner
        )

        OnboardingTitleBlock(
            title = stringResource(R.string.onboarding_setup_title),
            subtitle = stringResource(R.string.onboarding_setup_subtitle)
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OnboardingSetupCard(
                icon = Icons.Rounded.MyLocation,
                tint = MaterialTheme.colorScheme.primary,
                title = stringResource(R.string.onboarding_perm_location_title),
                subtitle = stringResource(R.string.onboarding_perm_location_sub),
                isCompleted = locationGranted,
                actionLabel = stringResource(R.string.onboarding_action_enable),
                completedLabel = stringResource(R.string.onboarding_action_enabled),
                onAction = onRequestLocation
            )

            OnboardingSetupCard(
                icon = Icons.Rounded.NotificationsActive,
                tint = semantic.partner,
                title = stringResource(R.string.onboarding_perm_notifications_title),
                subtitle = stringResource(R.string.onboarding_perm_notifications_sub),
                isCompleted = notificationsGranted,
                actionLabel = stringResource(R.string.onboarding_action_enable),
                completedLabel = stringResource(R.string.onboarding_action_enabled),
                onAction = onRequestNotifications
            )

            OnboardingSetupCard(
                icon = Icons.Rounded.Home,
                tint = semantic.safe,
                title = stringResource(R.string.onboarding_setup_places_title),
                subtitle = stringResource(
                    if (safetySetupComplete) R.string.onboarding_setup_places_ready
                    else R.string.onboarding_setup_places_sub
                ),
                isCompleted = safetySetupComplete,
                actionLabel = stringResource(R.string.onboarding_action_setup),
                completedLabel = stringResource(R.string.onboarding_action_ready),
                onAction = onOpenMyPage
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Phone,
                contentDescription = null,
                tint = semantic.danger,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.onboarding_emergency_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// MARK: - Reusable Onboarding Building Blocks

@Composable
private fun OnboardingPageContainer(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OnboardingTitleBlock(title: String, subtitle: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HeroEmblem(
    primaryIcon: ImageVector,
    primaryColor: Color,
    leftBadgeIcon: ImageVector,
    leftBadgeColor: Color,
    rightBadgeIcon: ImageVector,
    rightBadgeColor: Color
) {
    val floatTransition = rememberInfiniteTransition(label = "heroBadgeFloat")
    val badgeBob by floatTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroBadgeBob"
    )
    Box(
        modifier = Modifier.size(126.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = primaryColor.copy(alpha = 0.14f),
            modifier = Modifier.size(116.dp)
        ) {}

        Surface(
            shape = CircleShape,
            color = primaryColor,
            shadowElevation = 8.dp,
            modifier = Modifier.size(80.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = primaryIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        FloatingHeroBadge(
            icon = leftBadgeIcon,
            tint = leftBadgeColor,
            modifier = Modifier.offset(x = (-46).dp, y = (32f + badgeBob).dp)
        )

        FloatingHeroBadge(
            icon = rightBadgeIcon,
            tint = rightBadgeColor,
            modifier = Modifier.offset(x = 46.dp, y = (-28f - badgeBob).dp)
        )
    }
}

@Composable
private fun FloatingHeroBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    index: Int,
    count: Int
) {
    val semantic = HavnThemeTokens.semantic
    Surface(
        shape = expressiveGroupShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconContainer,
                contentColor = iconTint,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OnboardingSetupCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    isCompleted: Boolean,
    actionLabel: String,
    completedLabel: String,
    onAction: () -> Unit
) {
    val semantic = HavnThemeTokens.semantic
    val activeTint = if (isCompleted) semantic.safe else tint

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = activeTint.copy(alpha = 0.14f),
                contentColor = activeTint,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isCompleted) Icons.Rounded.CheckCircle else icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            if (isCompleted) {
                Surface(
                    shape = CircleShape,
                    color = semantic.safeContainer,
                    contentColor = semantic.onSafeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = completedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = tint),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPageIndicatorRow(
    pageCount: Int,
    currentPage: Int,
    activeColor: Color
) {
    val progressLabel = stringResource(R.string.onboarding_step_progress, currentPage + 1, pageCount)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { contentDescription = progressLabel }
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 8.dp,
                label = "indicatorWidth"
            )
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (selected) activeColor
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                    )
            )
        }
    }
}

private fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

private fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}
