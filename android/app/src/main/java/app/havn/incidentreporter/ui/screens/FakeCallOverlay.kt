package app.havn.incidentreporter.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.havn.incidentreporter.R
import app.havn.incidentreporter.service.FakeCallPhase
import app.havn.incidentreporter.service.FakeCallState

@Composable
fun FakeCallOverlay(
    state: FakeCallState,
    onAccept: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0B1120))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 36.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                val isRinging = state.phase == FakeCallPhase.RINGING
                val ringPulse = rememberInfiniteTransition(label = "callRingPulse")
                val haloScale by ringPulse.animateFloat(
                    initialValue = 1.0f,
                    targetValue = if (isRinging) 1.42f else 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "callHaloScale"
                )
                val haloAlpha by ringPulse.animateFloat(
                    initialValue = if (isRinging) 0.45f else 0f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "callHaloAlpha"
                )
                Box(contentAlignment = Alignment.Center) {
                    if (isRinging) {
                        Surface(
                            color = Color(0xFF60A5FA),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(104.dp)
                                .scale(haloScale)
                                .alpha(haloAlpha)
                        ) {}
                    }
                    Surface(
                        color = Color(0xFF334155),
                        shape = CircleShape,
                        modifier = Modifier.size(104.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = state.callerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isRinging) {
                        stringResource(R.string.incoming_call)
                    } else {
                        state.formattedDuration
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFCBD5E1)
                )
            }

            AnimatedContent(
                targetState = state.phase == FakeCallPhase.RINGING,
                transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 6 }) togetherWith
                        (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 6 })
                },
                label = "fakeCallControls"
            ) { ringing ->
                if (ringing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FloatingActionButton(
                                onClick = onDeclineOrEnd,
                                shape = CircleShape,
                                containerColor = Color(0xFFDC2626),
                                contentColor = Color.White,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = stringResource(R.string.decline_call), modifier = Modifier.size(30.dp))
                            }
                            Text(stringResource(R.string.decline_call), color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FloatingActionButton(
                                onClick = onAccept,
                                shape = CircleShape,
                                containerColor = Color(0xFF16A34A),
                                contentColor = Color.White,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.accept_call), modifier = Modifier.size(30.dp))
                            }
                            Text(stringResource(R.string.accept_call), color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(28.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            CallToggleAction(Icons.Rounded.MicOff, "Mute", state.isMuted, onToggleMute)
                            CallToggleAction(Icons.Rounded.Dialpad, "Keypad", false, {})
                            CallToggleAction(Icons.AutoMirrored.Rounded.VolumeUp, "Speaker", state.isSpeakerOn, onToggleSpeaker)
                        }
                        FloatingActionButton(
                            onClick = onDeclineOrEnd,
                            shape = CircleShape,
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = stringResource(R.string.end_call), modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallToggleAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color.White else Color(0xFF334155),
            contentColor = if (active) Color(0xFF0F172A) else Color.White,
            modifier = Modifier.size(58.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label)
            }
        }
        Text(label, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.labelSmall)
    }
}
