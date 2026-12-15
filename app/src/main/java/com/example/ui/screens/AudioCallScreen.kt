package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.ChatingTypingWordmark
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.components.NeonCircularIconButton
import com.example.ui.components.NeonCosmicBackground
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.CallEndRedGlow
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.MainViewModel
import java.util.Locale

@Composable
fun AudioCallScreen(
    peerName: String,
    isGroup: Boolean,
    viewModel: MainViewModel
) {
    BackHandler { viewModel.endActiveCall() }

    val palette = LocalChatPalette.current
    val elapsed by viewModel.callElapsedSeconds.collectAsStateWithLifecycle()
    val audioLevels by viewModel.callAudioLevels.collectAsStateWithLifecycle()
    val iceState by viewModel.callIceState.collectAsStateWithLifecycle()
    val isMuted by viewModel.isCallMuted.collectAsStateWithLifecycle()
    val isSpeaker by viewModel.isCallSpeaker.collectAsStateWithLifecycle()
    val isBluetooth by viewModel.isCallBluetooth.collectAsStateWithLifecycle()
    val directory by viewModel.directoryUsers.collectAsStateWithLifecycle()

    var showAddParticipant by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    LaunchedEffect(Unit) {
        val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        audioPermLauncher.launch(perms.toTypedArray())
    }

    val pulseTransition = rememberInfiniteTransition(label = "audio_rings")
    val ringPulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_pulse"
    )

    NeonCosmicBackground(showHearts = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar (Reference Image 2)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeonCircularIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = { viewModel.endActiveCall() },
                    buttonSize = 44.dp,
                    modifier = Modifier.testTag("audio_call_back_button")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChatingTypingLogo(size = 34.dp, animated = true)
                        Spacer(Modifier.width(6.dp))
                        ChatingTypingWordmark(fontSize = 18.sp)
                    }
                    Text(
                        text = if (isGroup) "Group Audio Call…" else "Audio Call…",
                        color = TextSecondaryLavender,
                        fontSize = 12.sp
                    )
                }

                NeonCircularIconButton(
                    icon = Icons.Filled.PersonAdd,
                    contentDescription = "Add participant",
                    onClick = { showAddParticipant = true },
                    buttonSize = 44.dp,
                    modifier = Modifier.testTag("audio_call_add_person")
                )
            }

            Spacer(Modifier.weight(1f))

            // Large Circular Avatar with Animated Neon-Purple Glow Rings
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(246.dp)
                        .graphicsLayer {
                            scaleX = ringPulse
                            scaleY = ringPulse
                        }
                        .clip(CircleShape)
                        .border(1.5.dp, palette.primaryNeon.copy(alpha = 0.35f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(218.dp)
                        .graphicsLayer {
                            scaleX = ringPulse
                            scaleY = ringPulse
                        }
                        .clip(CircleShape)
                        .border(2.dp, palette.secondaryNeon.copy(alpha = 0.65f), CircleShape)
                )
                NeonCircleAvatar(
                    name = peerName,
                    photoUrl = null,
                    size = 184.dp,
                    ringColor = Color.White,
                    emojiFallback = ""
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-10).dp, y = (-8).dp)
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(palette.primaryNeon, Color(0xFF1A0836)))
                        )
                        .border(2.dp, palette.secondaryNeon, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneInTalk,
                        contentDescription = "Active audio",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Caller Name + Live Timer
            Text(
                text = peerName,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = Color.White
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(OnlineGreen)
                )
                Text(
                    text = "Audio Call • ${formatCallTimer(elapsed)}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("audio_call_timer")
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "WebRTC • $iceState",
                color = palette.secondaryNeon,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(Modifier.height(22.dp))

            // Live Audio Waveform (Reference Image 2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                audioLevels.forEach { level ->
                    val barHeight = (8f + level * 42f).dp
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(barHeight)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White, palette.secondaryNeon, palette.primaryNeon)
                                )
                            )
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // 4 Control Buttons Row (Mute, Speaker, Bluetooth, More)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (isMuted) "Unmute" else "Mute",
                    active = isMuted,
                    onClick = { viewModel.toggleCallMute() },
                    tag = "audio_mute_btn"
                )
                CallControlCircle(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Speaker",
                    active = isSpeaker,
                    onClick = { viewModel.toggleCallSpeaker() },
                    tag = "audio_speaker_btn"
                )
                CallControlCircle(
                    icon = Icons.Filled.Bluetooth,
                    label = "Bluetooth",
                    active = isBluetooth,
                    onClick = { viewModel.toggleCallBluetooth() },
                    tag = "audio_bluetooth_btn"
                )
                CallControlCircle(
                    icon = Icons.Filled.MoreHoriz,
                    label = "More",
                    active = false,
                    onClick = { showMoreDialog = true },
                    tag = "audio_more_btn"
                )
            }

            Spacer(Modifier.height(22.dp))

            // Glowing Red End Call Button
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(102.dp)
                            .graphicsLayer {
                                scaleX = ringPulse
                                scaleY = ringPulse
                            }
                            .clip(CircleShape)
                            .border(1.dp, palette.primaryNeon.copy(alpha = 0.35f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, CallEndRedGlow.copy(alpha = 0.55f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(listOf(CallEndRedGlow, CallEndRed))
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                            .clickable { viewModel.endActiveCall() }
                            .testTag("audio_end_call_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "End Call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("End Call", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showAddParticipant) {
        val others = directory.filter { it.userId != viewModel.currentUserId }
        AlertDialog(
            onDismissRequest = { showAddParticipant = false },
            containerColor = Color(0xFF16092B),
            titleContentColor = Color.White,
            title = { Text("Add to Group Audio Call") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (others.isEmpty()) {
                        Text("No other registered users online right now.", color = TextSecondaryLavender)
                    } else {
                        others.forEach { user ->
                            TextButton(onClick = {
                                showAddParticipant = false
                                viewModel.addParticipantToActiveCall(user.userId)
                            }) {
                                Text("+ Invite ${user.displayName}", color = Color.White)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAddParticipant = false }) { Text("Close") } }
        )
    }

    if (showMoreDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            containerColor = Color(0xFF16092B),
            titleContentColor = Color.White,
            title = { Text("Audio Call Options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WebRTC ICE State: $iceState", color = TextSecondaryLavender)
                    Text("STUN: stun.l.google.com:19302", color = TextSecondaryLavender)
                    Text("Echo Cancellation & Noise Suppression: Enabled", color = OnlineGreen)
                }
            },
            confirmButton = { TextButton(onClick = { showMoreDialog = false }) { Text("Done") } }
        )
    }
}

@Composable
fun CallControlCircle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val palette = LocalChatPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).testTag(tag)
    ) {
        Surface(
            color = if (active) palette.primaryNeon else Color(0xCC120624),
            shape = CircleShape,
            modifier = Modifier
                .size(56.dp)
                .border(
                    1.5.dp,
                    if (active) Color.White else palette.secondaryNeon.copy(alpha = 0.85f),
                    CircleShape
                )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(25.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

fun formatCallTimer(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}
