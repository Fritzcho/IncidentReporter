package app.havn.incidentreporter.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.model.Incident
import app.havn.incidentreporter.model.IncidentCategory
import app.havn.incidentreporter.model.IncidentSeverity
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.RouteMode
import app.havn.incidentreporter.model.SafeRoute
import app.havn.incidentreporter.model.SafeRoutePlan
import app.havn.incidentreporter.model.SubscriptionTier
import app.havn.incidentreporter.model.TransitMode
import app.havn.incidentreporter.service.SafetyTimerPhase
import app.havn.incidentreporter.service.SafetyTimerUiState
import app.havn.incidentreporter.ui.components.AccountMembershipCard
import app.havn.incidentreporter.ui.components.ActiveSafetyTimerBanner
import app.havn.incidentreporter.ui.components.CommunityVerificationCard
import app.havn.incidentreporter.ui.components.ExpressiveGroupRow
import app.havn.incidentreporter.ui.components.ExpressiveSectionHeader
import app.havn.incidentreporter.ui.components.HavnFloatingSurface
import app.havn.incidentreporter.ui.components.IncidentListCard
import app.havn.incidentreporter.ui.components.MembershipBadge
import app.havn.incidentreporter.ui.components.PoliceBadge
import app.havn.incidentreporter.ui.components.SafeRouteSummaryCard
import app.havn.incidentreporter.ui.components.SeverityBadge
import app.havn.incidentreporter.ui.components.TransitLineBadge
import app.havn.incidentreporter.ui.components.VoiceMemoBadge
import app.havn.incidentreporter.ui.components.expressiveGroupShape

@Preview(name = "Design System — Light", showBackground = true, widthDp = 390)
@Preview(
    name = "Design System — Dark",
    showBackground = true,
    widthDp = 390,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun HavnDesignSystemPreview() {
    HavnTheme {
        val semantic = HavnThemeTokens.semantic
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Havn Design System",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Plus Jakarta Sans • Nordic Slate Surfaces • Crisp Floating Chrome",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Floating Search Bar
                HavnFloatingSurface(shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Where are you heading safely?",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Semantic Badges
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SeverityBadge(IncidentSeverity.HIGH)
                    SeverityBadge(IncidentSeverity.MEDIUM)
                    PoliceBadge()
                    VoiceMemoBadge()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MembershipBadge(SubscriptionTier.B2B_ORG, "Uppsala Univ.")
                    TransitLineBadge(TransitMode.METRO, "14")
                    TransitLineBadge(TransitMode.BUS, "4")
                }

                // Account Hero Card
                AccountMembershipCard(
                    displayName = "Astrid Lindholm",
                    email = "astrid@havn.app",
                    tier = SubscriptionTier.PRO,
                    organizationName = null,
                    onClick = {}
                )

                // Expressive Grouped Rows
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    ExpressiveSectionHeader("My Places")
                    ExpressiveGroupRow(
                        title = "Home",
                        subtitle = "Götgatan 42, Södermalm",
                        leadingIcon = Icons.Rounded.Home,
                        shape = expressiveGroupShape(0, 2),
                        onClick = {},
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                    ExpressiveGroupRow(
                        title = "Safety Toolkit",
                        subtitle = "Walk timer, fake call & guardian share",
                        leadingIcon = Icons.Rounded.Shield,
                        leadingContainerColor = semantic.safeContainer,
                        leadingContentColor = semantic.onSafeContainer,
                        shape = expressiveGroupShape(1, 2),
                        onClick = {},
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) }
                    )
                }

                // Floating Navigation Dock preview
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HavnFloatingSurface(shape = CircleShape, shadowElevation = 10.dp) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Map", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Outlined.ListAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).size(20.dp)
                            )
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Cards & Banners — Light", showBackground = true, widthDp = 390)
@Preview(
    name = "Cards & Banners — Dark",
    showBackground = true,
    widthDp = 390,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun HavnCardsAndBannersPreview() {
    HavnTheme {
        val sampleIncident = Incident(
            title = "Aggressive group near Medborgarplatsen exit",
            details = "Shouting at passersby near the south metro stairs.",
            latitude = 59.3142,
            longitude = 18.0719,
            categoryRaw = IncidentCategory.HARASSMENT.rawValue,
            severityRaw = IncidentSeverity.HIGH.rawValue,
            isPoliceReport = true,
            audioFileName = "memo.m4a",
            stillThereCount = 4,
            safeNowCount = 1
        )
        val recommendedRoute = SafeRoute(
            polyline = emptyList(),
            travelTimeSeconds = 840.0,
            distanceMeters = 1150.0,
            dangersPassed = emptyList(),
            steps = emptyList(),
            penaltySeconds = 0.0
        )
        val samplePlan = SafeRoutePlan(
            originName = "My location",
            origin = LatLng.STOCKHOLM_CENTER,
            destinationName = "Home • Södermalm",
            destination = LatLng(59.3142, 18.0719),
            recommended = recommendedRoute,
            fastest = recommendedRoute,
            alternatives = emptyList(),
            transitTrips = emptyList()
        )
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActiveSafetyTimerBanner(
                    state = SafetyTimerUiState(
                        phase = SafetyTimerPhase.RUNNING,
                        remainingSeconds = 11 * 60 + 42,
                        totalDurationSeconds = 20 * 60,
                        destinationNote = "Walking home via Götgatan",
                        shareCode = "HAVN-7K2M",
                        isSharingLive = true
                    ),
                    onOpenSheet = {},
                    onAddFiveMinutes = {},
                    onShare = {},
                    onDisarm = {}
                )
                IncidentListCard(
                    incident = sampleIncident,
                    distanceMeters = 240,
                    isIgnored = false,
                    onClick = {}
                )
                SafeRouteSummaryCard(
                    plan = samplePlan,
                    selectedMode = RouteMode.WALK,
                    onOpenDetails = {},
                    onCloseRoute = {}
                )
                CommunityVerificationCard(
                    stillThereCount = 4,
                    safeNowCount = 1,
                    userVote = "still_there",
                    onVoteStillThere = {},
                    onVoteSafeNow = {}
                )
            }
        }
    }
}
