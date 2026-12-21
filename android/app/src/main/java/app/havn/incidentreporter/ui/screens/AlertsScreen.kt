package app.havn.incidentreporter.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.HavnViewModel
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentTimeFilter
import app.havn.incidentreporter.ui.components.IncidentListCard
import app.havn.incidentreporter.ui.sheets.IncidentDetailSheet
import app.havn.incidentreporter.ui.theme.HavnThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    viewModel: HavnViewModel,
    modifier: Modifier = Modifier
) {
    val semantic = HavnThemeTokens.semantic
    val allIncidents by viewModel.allIncidents.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Community, 1 = Police
    var searchQuery by remember { mutableStateOf("") }
    var selectedIncident by remember { mutableStateOf<Incident?>(null) }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val filtered = remember(allIncidents, selectedTab, searchQuery, settings.timeFilter) {
        val cutoffMs = System.currentTimeMillis() - settings.timeFilter.hours * 3_600_000L
        val q = searchQuery.trim().lowercase()
        allIncidents.filter { inc ->
            inc.timestampEpochMs >= cutoffMs &&
                (if (selectedTab == 0) !inc.isPoliceReport else inc.isPoliceReport) &&
                (q.isEmpty() || inc.title.lowercase().contains(q) ||
                    inc.details.lowercase().contains(q) ||
                    inc.categoryRaw.lowercase().contains(q))
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(stringResource(R.string.nav_alerts))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            AnimatedContent(
                                targetState = filtered.size,
                                transitionSpec = {
                                    if (targetState > initialState) {
                                        (slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(180))) togetherWith
                                            (slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(140)))
                                    } else {
                                        (slideInVertically(tween(200)) { -it / 2 } + fadeIn(tween(180))) togetherWith
                                            (slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(140)))
                                    }
                                },
                                label = "alertCount"
                            ) { count ->
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = isSyncing,
            onRefresh = { viewModel.syncAllSources(force = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "search_bar", contentType = "search_bar") {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, semantic.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_alerts_hint),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AnimatedVisibility(
                                visible = searchQuery.isNotEmpty(),
                                enter = scaleIn(tween(160)) + fadeIn(tween(160)),
                                exit = scaleOut(tween(120)) + fadeOut(tween(120))
                            ) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Clear",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "source_tabs", contentType = "source_tabs") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text(stringResource(R.string.community)) }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text(stringResource(R.string.police)) }
                    }
                }

                item(key = "time_filters", contentType = "time_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IncidentTimeFilter.entries.forEach { filter ->
                            item(key = filter.name) {
                                FilterChip(
                                    selected = settings.timeFilter == filter,
                                    onClick = { viewModel.setTimeFilter(filter) },
                                    shape = CircleShape,
                                    label = { Text(stringResource(filter.labelRes)) }
                                )
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item(key = "empty_state", contentType = "empty_state") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillParentMaxHeight(0.55f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(stringResource(R.string.no_alerts_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = stringResource(R.string.no_alerts_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filtered,
                        key = { _, item -> item.id },
                        contentType = { _, _ -> "incident_card" }
                    ) { _, incident ->
                        val dist = userLocation?.distanceMetersTo(incident.coordinate)?.toInt()
                        IncidentListCard(
                            incident = incident,
                            distanceMeters = dist,
                            isIgnored = incident.ignoreKey in settings.ignoredIncidentKeys,
                            onClick = { selectedIncident = incident },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    selectedIncident?.let { inc ->
        val voiceMemoState by viewModel.voiceMemoState.collectAsState()
        var userVote by remember(inc.id) { mutableStateOf<String?>(null) }
        LaunchedEffect(inc.id) {
            userVote = viewModel.container.prefs.getIncidentVote(inc.id)
        }
        val latest = allIncidents.firstOrNull { it.id == inc.id } ?: inc
        IncidentDetailSheet(
            incident = latest,
            isIgnored = latest.ignoreKey in settings.ignoredIncidentKeys,
            userVote = userVote,
            isPlayingMemo = voiceMemoState.isPlaying && voiceMemoState.playingSource == latest.audioFileName,
            onVoteStillThere = {
                userVote = "still_there"
                viewModel.voteOnIncident(latest, "still_there")
            },
            onVoteSafeNow = {
                userVote = "safe_now"
                viewModel.voteOnIncident(latest, "safe_now")
            },
            onTogglePlayMemo = {
                latest.audioFileName?.let { viewModel.container.voiceMemoService.togglePlayback(it) }
            },
            onToggleIgnore = { viewModel.toggleIgnore(latest.ignoreKey) },
            onDismiss = {
                viewModel.container.voiceMemoService.stopPlayback()
                selectedIncident = null
            }
        )
    }
}
