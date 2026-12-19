package app.havn.incidentreporter.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.PersonPinCircle
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sos
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.GuardianTrackState
import app.havn.incidentreporter.R
import app.havn.incidentreporter.model.LatLng
import app.havn.incidentreporter.model.TaxiAction
import app.havn.incidentreporter.model.TaxiProvider
import app.havn.incidentreporter.model.TrustedContact
import app.havn.incidentreporter.service.SafetyTimerPhase
import app.havn.incidentreporter.service.SafetyTimerUiState
import app.havn.incidentreporter.ui.components.GuardianTrackMapCanvas
import app.havn.incidentreporter.ui.components.WalkShareCard
import app.havn.incidentreporter.ui.theme.HavnThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyToolkitSheet(
    onOpenSafetyTimer: () -> Unit,
    onOpenFakeCall: () -> Unit,
    onOpenTaxi: () -> Unit,
    onOpenGuardianTrack: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.safety_toolkit),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.safety_timer_title)) },
                supportingContent = { Text(stringResource(R.string.safety_timer_subtitle)) },
                leadingContent = { Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                modifier = Modifier.fillMaxWidth(),
                trailingContent = { FilledTonalButton(onClick = onOpenSafetyTimer) { Text("Open") } }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.fake_call_title)) },
                supportingContent = { Text(stringResource(R.string.fake_call_subtitle)) },
                leadingContent = { Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { FilledTonalButton(onClick = onOpenFakeCall) { Text("Open") } }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.call_taxi_title)) },
                supportingContent = { Text(stringResource(R.string.call_taxi_subtitle)) },
                leadingContent = { Icon(Icons.Rounded.LocalTaxi, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { FilledTonalButton(onClick = onOpenTaxi) { Text("Open") } }
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.guardian_track_title)) },
                supportingContent = { Text(stringResource(R.string.guardian_track_subtitle)) },
                leadingContent = { Icon(Icons.Rounded.PersonPinCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { FilledTonalButton(onClick = onOpenGuardianTrack) { Text("Open") } }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyTimerSheet(
    state: SafetyTimerUiState,
    defaultDisplayName: String,
    defaultShareLive: Boolean,
    primaryContact: TrustedContact?,
    onStartTimer: (minutes: Int, dest: String, shareLive: Boolean, displayName: String) -> Unit,
    onAddFiveMinutes: () -> Unit,
    onDisarmWithBiometrics: () -> Unit,
    onShareWalkSms: () -> Unit,
    onSendSosSms: () -> Unit,
    onOpenGuardianTrack: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val semantic = HavnThemeTokens.semantic
    val durations = listOf(10, 20, 30, 45)
    var selectedDuration by remember { mutableIntStateOf(20) }
    var destination by remember { mutableStateOf("") }
    var shareLive by remember { mutableStateOf(defaultShareLive) }
    var displayName by remember { mutableStateOf(defaultDisplayName) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.safety_timer_title), style = MaterialTheme.typography.titleLarge)

            AnimatedContent(
                targetState = state.phase == SafetyTimerPhase.IDLE,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                label = "safetyTimerPhase"
            ) { isIdle ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (isIdle) {
                        Text(stringResource(R.string.duration_label), style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            durations.forEach { mins ->
                                FilterChip(
                                    selected = selectedDuration == mins,
                                    onClick = { selectedDuration = mins },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it },
                            label = { Text(stringResource(R.string.destination_note_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.share_live_walk)) },
                            supportingContent = { Text("Generate a HAVN-XXXX guardian code") },
                            trailingContent = { Switch(checked = shareLive, onCheckedChange = { shareLive = it }) }
                        )
                        AnimatedVisibility(
                            visible = shareLive,
                            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                        ) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text(stringResource(R.string.your_display_name)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        primaryContact?.let {
                            Text(
                                text = "Primary emergency contact: ${it.name} (${it.phone})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { onStartTimer(selectedDuration, destination, shareLive, displayName) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.start_walk_timer))
                        }
                        OutlinedButton(onClick = onOpenGuardianTrack, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.guardian_track_title))
                        }
                    } else {
                        val animatedProgress by animateFloatAsState(
                            targetValue = state.progress,
                            animationSpec = tween(450),
                            label = "timerRingProgress"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.size(160.dp),
                                strokeWidth = 10.dp,
                                color = if (state.phase == SafetyTimerPhase.ESCALATED) semantic.danger else MaterialTheme.colorScheme.primary
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (state.phase == SafetyTimerPhase.ESCALATED) "SOS" else state.formattedRemaining,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (state.destinationNote.isNotBlank()) {
                                    Text(state.destinationNote, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        state.shareCode?.let { code ->
                            WalkShareCard(
                                shareCode = code,
                                onCopyCode = { clipboard.setText(AnnotatedString(code)) },
                                onShareSms = onShareWalkSms
                            )
                        }

                        Button(
                            onClick = onDisarmWithBiometrics,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = semantic.safe, contentColor = semantic.onSafe)
                        ) {
                            Text(stringResource(R.string.im_safe_disarm))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(onClick = onAddFiveMinutes, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.add_five_minutes))
                            }
                            FilledTonalButton(
                                onClick = onSendSosSms,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = semantic.dangerContainer,
                                    contentColor = semantic.onDangerContainer
                                )
                            ) {
                                Icon(Icons.Rounded.Sos, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SOS SMS")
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
fun FakeCallLauncherSheet(
    defaultCaller: String,
    onTriggerCall: (caller: String, delaySeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf("Emma", "Dad", "Mom", "Marcus", "Alex")
    val delays = listOf(0, 10, 30)
    var callerName by remember { mutableStateOf(defaultCaller) }
    var selectedDelay by remember { mutableIntStateOf(0) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.fake_call_title), style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = callerName == preset,
                        onClick = { callerName = preset },
                        label = { Text(preset) }
                    )
                }
            }

            OutlinedTextField(
                value = callerName,
                onValueChange = { callerName = it },
                label = { Text(stringResource(R.string.caller_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(stringResource(R.string.delay_label), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                delays.forEachIndexed { idx, sec ->
                    SegmentedButton(
                        selected = selectedDelay == sec,
                        onClick = { selectedDelay = sec },
                        shape = SegmentedButtonDefaults.itemShape(idx, delays.size)
                    ) {
                        Text(if (sec == 0) "Now" else "${sec}s")
                    }
                }
            }

            Button(
                onClick = {
                    onTriggerCall(callerName, selectedDelay)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.trigger_fake_call))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaxiLauncherSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.call_taxi_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
            TaxiProvider.stockholm.forEach { provider ->
                ListItem(
                    headlineContent = { Text(provider.name) },
                    supportingContent = { Text(provider.subtitle) },
                    leadingContent = {
                        Icon(
                            imageVector = if (provider.action is TaxiAction.Phone) Icons.Rounded.Call else Icons.Rounded.LocalTaxi,
                            contentDescription = null,
                            tint = provider.accentColor
                        )
                    },
                    trailingContent = {
                        FilledTonalButton(onClick = {
                            when (val action = provider.action) {
                                is TaxiAction.Phone -> {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${action.e164}")))
                                }
                                is TaxiAction.App -> {
                                    val deepIntent = Intent(Intent.ACTION_VIEW, Uri.parse(action.deepLink))
                                    val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(action.playStoreFallback))
                                    runCatching { context.startActivity(deepIntent) }
                                        .onFailure { runCatching { context.startActivity(fallback) } }
                                }
                            }
                        }) {
                            Text(if (provider.action is TaxiAction.Phone) "Call" else "Open")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianTrackSheet(
    state: GuardianTrackState,
    onStartTracking: (String) -> Unit,
    onStopTracking: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf(state.shareCodeInput) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.guardian_track_title), style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase() },
                    label = { Text("Share code (e.g. HAVN-A7K2)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { onStartTracking(codeInput) }) {
                    Text("Track")
                }
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            val walk = state.walk
            if (walk != null) {
                val loc = if (walk.currentLatitude != null && walk.currentLongitude != null) {
                    LatLng(walk.currentLatitude, walk.currentLongitude)
                } else null

                GuardianTrackMapCanvas(
                    currentLocation = loc,
                    breadcrumbs = state.breadcrumbs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(MaterialTheme.shapes.medium)
                )

                val statusLabel = when (walk.status) {
                    "completed" -> "Arrived Safely"
                    "alarm_escalated" -> "SOS • Timer Expired"
                    else -> "Walking Now"
                }
                Text(
                    text = "${walk.userDisplayName} — $statusLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                walk.destinationNote?.takeIf { it.isNotBlank() }?.let {
                    Text("Destination: $it", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (loc != null) {
                        FilledTonalButton(
                            onClick = {
                                val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(walk.userDisplayName)})")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Open in Maps") }
                    }
                    OutlinedButton(onClick = onStopTracking, modifier = Modifier.weight(1f)) {
                        Text("Stop")
                    }
                }
            }
        }
    }
}
