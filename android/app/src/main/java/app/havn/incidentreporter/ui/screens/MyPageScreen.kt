package app.havn.incidentreporter.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonPinCircle
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.HavnViewModel
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.IncidentTimeFilter
import app.havn.incidentreporter.model.PreferredTravelMode
import app.havn.incidentreporter.model.RouteCaution
import app.havn.incidentreporter.model.ShakeTriggerAction
import app.havn.incidentreporter.ui.components.AccountMembershipCard
import app.havn.incidentreporter.ui.components.ExpressiveGroupRow
import app.havn.incidentreporter.ui.components.ExpressiveSectionHeader
import app.havn.incidentreporter.ui.components.expressiveGroupShape
import app.havn.incidentreporter.ui.sheets.AuthSheet
import app.havn.incidentreporter.ui.sheets.GuardianTrackSheet
import app.havn.incidentreporter.ui.sheets.MembershipSheet
import app.havn.incidentreporter.ui.sheets.PlacePickerSheet
import app.havn.incidentreporter.ui.sheets.TrustedContactSheet
import app.havn.incidentreporter.ui.theme.HavnThemeTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyPageScreen(
    viewModel: HavnViewModel,
    onOpenSettings: () -> Unit,
    onOpenSafetyPreferences: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val semantic = HavnThemeTokens.semantic
    val settings by viewModel.settings.collectAsState()
    val profile by viewModel.userProfile.collectAsState()
    val session by viewModel.authSession.collectAsState()
    val demoOrg by viewModel.demoOrgName.collectAsState()
    val guardianState by viewModel.guardianState.collectAsState()

    val isSignedIn = session?.let { !it.isAnonymous } == true
    val tier = viewModel.container.supabaseService.effectiveTier
    val orgName = profile?.organizationName ?: demoOrg

    var showAuthSheet by remember { mutableStateOf(false) }
    var showMembershipSheet by remember { mutableStateOf(false) }
    var showHomePicker by remember { mutableStateOf(false) }
    var showSavedPlacePicker by remember { mutableStateOf(false) }
    var showContactSheet by remember { mutableStateOf(false) }
    var showGuardianSheet by remember { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.nav_my_page)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "account_card") {
                AccountMembershipCard(
                    displayName = profile?.displayName.orEmpty(),
                    email = session?.email,
                    tier = tier,
                    organizationName = orgName,
                    onClick = { if (isSignedIn) showMembershipSheet = true else showAuthSheet = true }
                )
            }

            item(key = "membership_row") {
                ExpressiveGroupRow(
                    title = stringResource(if (tier.isPremium) R.string.manage_membership else R.string.havn_plus_access),
                    subtitle = if (tier.isPremium) "Active safety benefits" else "Redeem campus or employer code",
                    leadingIcon = Icons.Rounded.WorkspacePremium,
                    leadingContainerColor = semantic.partnerContainer,
                    leadingContentColor = semantic.onPartnerContainer,
                    onClick = { showMembershipSheet = true },
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                )
            }

            // Safety Setup Checklist (Android 16 Expressive Grouped Cards)
            val hasHome = settings.myPlaces.home != null
            val hasContact = settings.myPlaces.contacts.isNotEmpty()
            item(key = "setup_checklist") {
                AnimatedVisibility(
                    visible = !hasHome || !hasContact,
                    enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(220)) + fadeOut(tween(160))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ExpressiveSectionHeader(stringResource(R.string.safety_setup_checklist))
                        ExpressiveGroupRow(
                            title = "Set your Home address",
                            subtitle = if (hasHome) settings.myPlaces.home?.address else "Enables 1-tap Safe Route Home",
                            leadingIcon = if (hasHome) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            leadingContainerColor = if (hasHome) semantic.safeContainer else MaterialTheme.colorScheme.secondaryContainer,
                            leadingContentColor = if (hasHome) semantic.onSafeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = expressiveGroupShape(0, 2),
                            onClick = { showHomePicker = true }
                        )
                        ExpressiveGroupRow(
                            title = "Add a primary Trusted Contact",
                            subtitle = if (hasContact) settings.myPlaces.contacts.first().name else "Used for Walk With Me & SOS SMS",
                            leadingIcon = if (hasContact) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            leadingContainerColor = if (hasContact) semantic.safeContainer else MaterialTheme.colorScheme.secondaryContainer,
                            leadingContentColor = if (hasContact) semantic.onSafeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = expressiveGroupShape(1, 2),
                            onClick = { showContactSheet = true }
                        )
                    }
                }
            }

            // My Places
            item(key = "my_places") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.my_places))
                    val placeRowCount = 1 + settings.myPlaces.places.size + 1
                    ExpressiveGroupRow(
                        title = stringResource(R.string.home),
                        subtitle = settings.myPlaces.home?.address ?: "Tap to set",
                        leadingIcon = Icons.Rounded.Home,
                        shape = expressiveGroupShape(0, placeRowCount),
                        onClick = { showHomePicker = true },
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                    settings.myPlaces.places.forEachIndexed { idx, place ->
                        ExpressiveGroupRow(
                            title = place.label,
                            subtitle = place.address,
                            leadingIcon = Icons.Rounded.Place,
                            leadingContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = expressiveGroupShape(idx + 1, placeRowCount),
                            trailing = {
                                IconButton(onClick = { viewModel.removeSavedPlace(place.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete))
                                }
                            }
                        )
                    }
                    ExpressiveGroupRow(
                        title = stringResource(R.string.add_saved_place),
                        leadingIcon = Icons.Rounded.Add,
                        leadingContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        leadingContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = expressiveGroupShape(placeRowCount - 1, placeRowCount),
                        onClick = { showSavedPlacePicker = true }
                    )
                }
            }

            // Trusted Contacts
            item(key = "trusted_contacts") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.trusted_contacts))
                    val contactRowCount = settings.myPlaces.contacts.size + 1
                    settings.myPlaces.contacts.forEachIndexed { idx, contact ->
                        ExpressiveGroupRow(
                            title = if (idx == 0) "${contact.name} (${stringResource(R.string.primary_contact_badge)})" else contact.name,
                            subtitle = contact.phone,
                            leadingIcon = Icons.Rounded.Person,
                            leadingContainerColor = if (idx == 0) semantic.safeContainer else MaterialTheme.colorScheme.secondaryContainer,
                            leadingContentColor = if (idx == 0) semantic.onSafeContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = expressiveGroupShape(idx, contactRowCount),
                            trailing = {
                                Row {
                                    if (idx > 0) {
                                        IconButton(onClick = { viewModel.promoteContactToPrimary(contact.id) }) {
                                            Icon(Icons.Rounded.Star, contentDescription = "Make primary")
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removeTrustedContact(contact.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete))
                                    }
                                }
                            }
                        )
                    }
                    ExpressiveGroupRow(
                        title = stringResource(R.string.add_trusted_contact),
                        leadingIcon = Icons.Rounded.Add,
                        leadingContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        leadingContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        shape = expressiveGroupShape(contactRowCount - 1, contactRowCount),
                        onClick = { showContactSheet = true }
                    )
                }
            }

            // Safety & Settings
            item(key = "safety_and_system") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader("Safety & System")
                    ExpressiveGroupRow(
                        title = stringResource(R.string.safety_preferences),
                        subtitle = "Routing caution, proximity alerts",
                        leadingIcon = Icons.Rounded.Tune,
                        shape = expressiveGroupShape(0, 3),
                        onClick = onOpenSafetyPreferences,
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                    ExpressiveGroupRow(
                        title = stringResource(R.string.guardian_track_title),
                        subtitle = stringResource(R.string.guardian_track_subtitle),
                        leadingIcon = Icons.Rounded.PersonPinCircle,
                        leadingContainerColor = semantic.safeContainer,
                        leadingContentColor = semantic.onSafeContainer,
                        shape = expressiveGroupShape(1, 3),
                        onClick = { showGuardianSheet = true },
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                    ExpressiveGroupRow(
                        title = stringResource(R.string.settings),
                        subtitle = stringResource(R.string.settings_subtitle),
                        leadingIcon = Icons.Rounded.Settings,
                        leadingContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = expressiveGroupShape(2, 3),
                        onClick = onOpenSettings,
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                }
            }
        }
    }

    if (showAuthSheet) {
        AuthSheet(
            onSignIn = { email, pw -> viewModel.container.supabaseService.signInWithPassword(email, pw).map {} },
            onSignUp = { email, pw, name -> viewModel.container.supabaseService.signUpWithPassword(email, pw, name).map {} },
            onDismiss = { showAuthSheet = false }
        )
    }

    if (showMembershipSheet) {
        MembershipSheet(
            tier = tier,
            organizationName = orgName,
            isSignedIn = isSignedIn,
            onRedeemCode = { code -> viewModel.container.supabaseService.redeemOrganizationCode(code) },
            onSignOut = { scope.launch { viewModel.container.supabaseService.signOut() } },
            onDismiss = { showMembershipSheet = false }
        )
    }

    if (showHomePicker) {
        PlacePickerSheet(
            title = stringResource(R.string.home),
            defaultLabel = stringResource(R.string.home),
            onSearchPlaces = { q -> viewModel.searchPlaces(q) },
            onPicked = viewModel::saveHome,
            onDismiss = { showHomePicker = false }
        )
    }

    if (showSavedPlacePicker) {
        PlacePickerSheet(
            title = stringResource(R.string.add_saved_place),
            defaultLabel = "",
            onSearchPlaces = { q -> viewModel.searchPlaces(q) },
            onPicked = viewModel::addSavedPlace,
            onDismiss = { showSavedPlacePicker = false }
        )
    }

    if (showContactSheet) {
        TrustedContactSheet(
            onSave = viewModel::addTrustedContact,
            onDismiss = { showContactSheet = false }
        )
    }

    if (showGuardianSheet) {
        GuardianTrackSheet(
            state = guardianState,
            onStartTracking = viewModel::startGuardianTracking,
            onStopTracking = viewModel::stopGuardianTracking,
            onDismiss = { showGuardianSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyPreferencesScreen(
    viewModel: HavnViewModel,
    onBack: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val distances = listOf(200.0 to "200 m", 500.0 to "500 m", 1000.0 to "1 km")
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.safety_preferences)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "route_caution") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.route_caution_label))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        RouteCaution.entries.forEachIndexed { idx, caution ->
                            SegmentedButton(
                                selected = settings.routeCaution == caution,
                                onClick = { viewModel.setRouteCaution(caution) },
                                shape = SegmentedButtonDefaults.itemShape(idx, RouteCaution.entries.size)
                            ) { Text(caution.displayName, maxLines = 1) }
                        }
                    }
                }
            }

            item(key = "travel_mode") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.preferred_travel_mode_label))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        PreferredTravelMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.preferredTravelMode == mode,
                                onClick = { viewModel.setPreferredTravelMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, PreferredTravelMode.entries.size)
                            ) { Text(mode.displayName, maxLines = 1) }
                        }
                    }
                }
            }

            item(key = "alerts_monitoring") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader("Alerts & Monitoring")
                    ExpressiveGroupRow(
                        title = stringResource(R.string.proximity_alerts_label),
                        subtitle = "Warn when approaching an active incident zone",
                        shape = expressiveGroupShape(0, 2),
                        trailing = {
                            Switch(
                                checked = settings.proximityAlertsEnabled,
                                onCheckedChange = viewModel::setProximityAlertsEnabled
                            )
                        }
                    )
                    ExpressiveGroupRow(
                        title = stringResource(R.string.route_alerts_label),
                        subtitle = "Notify if a new danger appears on your active route",
                        shape = expressiveGroupShape(1, 2),
                        trailing = {
                            Switch(
                                checked = settings.routeAlertsEnabled,
                                onCheckedChange = viewModel::setRouteAlertsEnabled
                            )
                        }
                    )
                }
            }

            item(key = "proximity_distance") {
                AnimatedVisibility(
                    visible = settings.proximityAlertsEnabled,
                    enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExpressiveSectionHeader(stringResource(R.string.proximity_distance_label))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            distances.forEachIndexed { idx, (meters, label) ->
                                SegmentedButton(
                                    selected = settings.proximityDistanceMeters == meters,
                                    onClick = { viewModel.setProximityDistance(meters) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, distances.size)
                                ) { Text(label) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: HavnViewModel,
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsState()
    val allIncidents by viewModel.allIncidents.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "dynamic_color") {
                ExpressiveGroupRow(
                    title = stringResource(R.string.dynamic_color_label),
                    subtitle = "Blend Havn with your Pixel wallpaper palette",
                    leadingIcon = Icons.Rounded.Palette,
                    trailing = {
                        Switch(checked = settings.dynamicColor, onCheckedChange = viewModel::setDynamicColor)
                    }
                )
            }

            item(key = "shake_action") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.shake_action_label))
                    val actions = ShakeTriggerAction.entries
                    actions.forEachIndexed { idx, action ->
                        ExpressiveGroupRow(
                            title = action.displayName,
                            shape = expressiveGroupShape(idx, actions.size),
                            onClick = { viewModel.setShakeAction(action) },
                            trailing = {
                                AnimatedVisibility(
                                    visible = settings.shakeAction == action,
                                    enter = scaleIn(tween(180)) + fadeIn(tween(160)),
                                    exit = scaleOut(tween(140)) + fadeOut(tween(120))
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        )
                    }
                }
            }

            item(key = "time_window") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.time_window))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        IncidentTimeFilter.entries.forEachIndexed { idx, filter ->
                            SegmentedButton(
                                selected = settings.timeFilter == filter,
                                onClick = { viewModel.setTimeFilter(filter) },
                                shape = SegmentedButtonDefaults.itemShape(idx, IncidentTimeFilter.entries.size)
                            ) { Text(filter.rawValue) }
                        }
                    }
                }
            }

            item(key = "maintenance") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExpressiveSectionHeader("Data & Maintenance")
                    FilledTonalButton(
                        onClick = viewModel::clearExpiredAlerts,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.clear_expired_alerts)) }

                    AnimatedVisibility(
                        visible = settings.ignoredIncidentKeys.isNotEmpty(),
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                    ) {
                        FilledTonalButton(
                            onClick = viewModel::clearAllIgnoredDangers,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${stringResource(R.string.restore_ignored_dangers)} (${settings.ignoredIncidentKeys.size})")
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::reloadStockholmSamples,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.reload_stockholm_samples)) }
                }
            }

            item(key = "help_guide") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.help_and_guide))
                    ExpressiveGroupRow(
                        title = stringResource(R.string.replay_welcome_tutorial),
                        subtitle = stringResource(R.string.replay_welcome_tutorial_subtitle),
                        leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
                        shape = expressiveGroupShape(0, 1),
                        onClick = onReplayOnboarding,
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                }
            }

            item(key = "about") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader(stringResource(R.string.about_havn))
                    ExpressiveGroupRow(
                        title = "Stored Incidents",
                        shape = expressiveGroupShape(0, 2),
                        trailing = { Text("${allIncidents.size}", style = MaterialTheme.typography.titleSmall) }
                    )
                    ExpressiveGroupRow(
                        title = "Version",
                        shape = expressiveGroupShape(1, 2),
                        trailing = { Text("1.0.0 (Material 3 Expressive)", style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
