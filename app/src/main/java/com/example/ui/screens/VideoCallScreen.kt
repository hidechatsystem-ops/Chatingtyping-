package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.ChatingTypingWordmark
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.components.NeonCircularIconButton
import com.example.ui.components.drawNeonHeart
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.CallEndRedGlow
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import kotlin.math.roundToInt

@Composable
fun VideoCallScreen(
    peerName: String,
    isGroup: Boolean,
    viewModel: MainViewModel
) {
    BackHandler { viewModel.endActiveCall() }

    val palette = LocalChatPalette.current
    val elapsed by viewModel.callElapsedSeconds.collectAsStateWithLifecycle()
    val iceState by viewModel.callIceState.collectAsStateWithLifecycle()
    val localTrack by viewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val isMuted by viewModel.isCallMuted.collectAsStateWithLifecycle()
    val isSpeaker by viewModel.isCallSpeaker.collectAsStateWithLifecycle()
    val isCameraOff by viewModel.isCallCameraOff.collectAsStateWithLifecycle()
    val isBluetooth by viewModel.isCallBluetooth.collectAsStateWithLifecycle()
    val eglContext = viewModel.currentEglContext

    var pipExpanded by remember { mutableStateOf(false) }
    var pipOffsetX by remember { mutableFloatStateOf(0f) }
    var pipOffsetY by remember { mutableFloatStateOf(0f) }
    var floatingBurst by remember { mutableStateOf<String?>(null) }
    var showMoreDialog by remember { mutableStateOf(false) }

    val avPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    LaunchedEffect(Unit) {
        val perms = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        avPermLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(floatingBurst) {
        if (floatingBurst != null) {
            delay(2000L)
            floatingBurst = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.deepBackground)
    ) {
        // 1. Full-Screen 9:16 HD Remote Video (or Ringing HD Backdrop)
        if (remoteTrack != null && eglContext != null) {
            WebRtcVideoSurface(
                videoTrack = remoteTrack!!,
                eglContext = eglContext,
                mirror = false,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1A0836),
                                Color(0xFF0A0318),
                                palette.outgoingStart.copy(alpha = 0.55f),
                                Color(0xFF07020F)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NeonCircleAvatar(
                        name = peerName,
                        photoUrl = null,
                        size = 136.dp,
                        isOnline = true,
                        ringColor = palette.secondaryNeon
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(peerName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isGroup) "Connecting Group HD Video… ($iceState)" else "HD WebRTC Video • $iceState",
                        color = TextSecondaryLavender,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Bottom Neon-Purple Wave & Floating Hearts (Reference Image 3)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val wave = Path().apply {
                        moveTo(-w * 0.1f, h * 0.90f)
                        cubicTo(w * 0.25f, h * 0.80f, w * 0.72f, h * 0.96f, w * 1.1f, h * 0.84f)
                    }
                    val waveStroke = Stroke(width = 6f, cap = StrokeCap.Round)
                    onDrawBehind {
                        drawPath(wave, palette.secondaryNeon.copy(alpha = 0.55f), style = waveStroke)
                        drawNeonHeart(Offset(w * 0.08f, h * 0.94f), w * 0.048f, palette.secondaryNeon)
                        drawNeonHeart(Offset(w * 0.91f, h * 0.94f), w * 0.048f, palette.primaryNeon)
                        drawNeonHeart(Offset(w * 0.91f, h * 0.45f), w * 0.052f, palette.secondaryNeon)
                    }
                }
        )

        // 2. Top Overlay Header + Draggable Floating Selfie PiP + Bottom Controls
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top Overlay Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeonCircularIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = { viewModel.endActiveCall() },
                    buttonSize = 42.dp,
                    modifier = Modifier.testTag("video_call_back_button")
                )

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChatingTypingLogo(size = 32.dp)
                        Spacer(Modifier.width(6.dp))
                        ChatingTypingWordmark(fontSize = 17.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(OnlineGreen))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Video Call • ${formatCallTimer(elapsed)}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("video_call_timer")
                        )
                    }
                }

                NeonCircularIconButton(
                    icon = Icons.Filled.Fullscreen,
                    contentDescription = "Resize selfie view",
                    onClick = { pipExpanded = !pipExpanded },
                    buttonSize = 40.dp
                )
                Spacer(Modifier.width(6.dp))
                NeonCircularIconButton(
                    icon = Icons.Filled.MoreVert,
                    contentDescription = "More",
                    onClick = { showMoreDialog = true },
                    buttonSize = 40.dp
                )
            }

            // Floating Draggable Selfie Camera PiP (Top-Right, Reference Image 3)
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val pipW = if (pipExpanded) 138.dp else 112.dp
                val pipH = if (pipExpanded) 196.dp else 160.dp

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp)
                        .offset { IntOffset(pipOffsetX.roundToInt(), pipOffsetY.roundToInt()) }
                        .size(width = pipW, height = pipH)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF140826))
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(Color.White, palette.secondaryNeon, palette.primaryNeon)),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                pipOffsetX += dragAmount.x
                                pipOffsetY += dragAmount.y
                            }
                        }
                        .testTag("selfie_pip_card")
                ) {
                    if (localTrack != null && !isCameraOff && eglContext != null) {
                        WebRtcVideoSurface(
                            videoTrack = localTrack!!,
                            eglContext = eglContext,
                            mirror = true,
                            isOverlay = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (isCameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                                    contentDescription = "Selfie camera",
                                    tint = palette.secondaryNeon,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isCameraOff) "Camera Off" else "Selfie Ready",
                                    color = Color.White,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    // Bottom-right Flip Camera button inside PiP
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xAA000000))
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .clickable { viewModel.switchCallCamera() }
                            .testTag("flip_camera_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Flip camera",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Live Emoji / Gift Burst Animation
                androidx.compose.animation.AnimatedVisibility(
                    visible = floatingBurst != null,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Surface(
                        color = Color(0xCC1A0836),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.border(1.5.dp, palette.secondaryNeon, RoundedCornerShape(24.dp))
                    ) {
                        Text(
                            text = floatingBurst ?: "",
                            fontSize = 44.sp,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                        )
                    }
                }

                // Left & Right Floating Reaction / Gift Buttons (Reference Image 3)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    NeonCircularIconButton(
                        icon = Icons.Filled.SentimentSatisfiedAlt,
                        contentDescription = "Send call reaction",
                        onClick = { floatingBurst = "💜😍✨" },
                        buttonSize = 48.dp,
                        modifier = Modifier.testTag("video_reaction_button")
                    )
                    NeonCircularIconButton(
                        icon = Icons.Filled.CardGiftcard,
                        contentDescription = "Send call gift",
                        onClick = { floatingBurst = "🎁👑🌹" },
                        buttonSize = 48.dp,
                        modifier = Modifier.testTag("video_gift_button")
                    )
                }
            }

            // 5 Control Buttons Row (Mute, Speaker, Camera Off, Bluetooth, More)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CallControlCircle(
                    icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = if (isMuted) "Unmute" else "Mute",
                    active = isMuted,
                    onClick = { viewModel.toggleCallMute() },
                    tag = "video_mute_btn"
                )
                CallControlCircle(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    label = "Speaker",
                    active = isSpeaker,
                    onClick = { viewModel.toggleCallSpeaker() },
                    tag = "video_speaker_btn"
                )
                CallControlCircle(
                    icon = if (isCameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                    label = if (isCameraOff) "Camera On" else "Camera Off",
                    active = isCameraOff,
                    onClick = { viewModel.toggleCallCamera() },
                    tag = "video_camera_btn"
                )
                CallControlCircle(
                    icon = Icons.Filled.Bluetooth,
                    label = "Bluetooth",
                    active = isBluetooth,
                    onClick = { viewModel.toggleCallBluetooth() },
                    tag = "video_bluetooth_btn"
                )
                CallControlCircle(
                    icon = Icons.Filled.MoreHoriz,
                    label = "More",
                    active = false,
                    onClick = { showMoreDialog = true },
                    tag = "video_more_btn"
                )
            }

            Spacer(Modifier.height(18.dp))

            // Glowing Red End Call Button
            Column(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .border(1.2.dp, palette.secondaryNeon.copy(alpha = 0.45f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(CallEndRedGlow, CallEndRed)))
                            .border(2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                            .clickable { viewModel.endActiveCall() }
                            .testTag("video_end_call_button"),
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
                Spacer(Modifier.height(5.dp))
                Text("End Call", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

    if (showMoreDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDialog = false },
            containerColor = Color(0xFF16092B),
            titleContentColor = Color.White,
            title = { Text("HD Video Call Info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WebRTC ICE State: $iceState", color = TextSecondaryLavender)
                    Text("Resolution: 720x1280 @ 30fps", color = TextSecondaryLavender)
                    Text("Drag the floating selfie window anywhere on screen.", color = OnlineGreen)
                }
            },
            confirmButton = { TextButton(onClick = { showMoreDialog = false }) { Text("Done") } }
        )
    }
}

@Composable
private fun WebRtcVideoSurface(
    videoTrack: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean = false,
    modifier: Modifier = Modifier
) {
    var rendererRef by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(videoTrack, rendererRef) {
        val renderer = rendererRef
        if (renderer != null) {
            try {
                videoTrack.addSink(renderer)
            } catch (_: Exception) {}
        }
        onDispose {
            if (renderer != null) {
                try {
                    videoTrack.removeSink(renderer)
                } catch (_: Exception) {}
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(eglContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setMirror(mirror)
                setEnableHardwareScaler(true)
                if (isOverlay) setZOrderMediaOverlay(true)
                rendererRef = this
            }
        },
        onRelease = { renderer ->
            try {
                videoTrack.removeSink(renderer)
                renderer.release()
            } catch (_: Exception) {}
        },
        modifier = modifier
    )
}
