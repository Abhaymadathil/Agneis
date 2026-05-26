package com.example.ui.screens

import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.CallLog
import com.example.ui.theme.WhatsappAccent
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState

// --- Permissions Wrapper ---
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CallPermissionsWrapper(
    onPermissionsGranted: @Composable () -> Unit,
    onPermissionsDenied: @Composable (onRequest: () -> Unit) -> Unit
) {
    val permissionsState = rememberMultiplePermissionsState(
        permissions = listOf(
            android.Manifest.permission.CAMERA,
            android.Manifest.permission.RECORD_AUDIO
        )
    )

    if (permissionsState.allPermissionsGranted) {
        onPermissionsGranted()
    } else {
        onPermissionsDenied {
            permissionsState.launchMultiplePermissionRequest()
        }
    }
}

// --- Dynamic Camera X Preview ---
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    isCameraEnabled: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    if (isCameraEnabled) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val executor = ContextCompat.getMainExecutor(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                    try {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview
                        )
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }, executor)
                previewView
            },
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(Color(0xFF1E2A32)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.VideocamOff,
                    contentDescription = "Camera Disabled",
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Video Paused", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        }
    }
}

// --- Audio Calling View ---
@Composable
fun AudioCallScreen(
    callLog: CallLog,
    callState: String, // "Dialing", "Ringing", "Connected", "Ended"
    callDurationSeconds: Int,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    micWaveformValue: Float,
    onMuteToggle: () -> Unit,
    onSpeakerToggle: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Elegant pulsing animation when connected or ringing
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F172A), // Slate 900
                        Color(0xFF002020)  // Deep minimalist teal
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Content
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Encrypted",
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "END-TO-END ENCRYPTED",
                    color = Color.White.copy(alpha = 0.4f),
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.2.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = callLog.contactName,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (callState == "Connected") formatDuration(callDurationSeconds) else callState,
                    color = if (callState == "Connected") WhatsappAccent else Color.White.copy(alpha = 0.6f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Pulsing Avatar & Equalizer
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(240.dp)
            ) {
                if (callState == "Connected" && !isMuted) {
                    Box(
                        modifier = Modifier
                            .size(200.dp * pulseScale)
                            .clip(CircleShape)
                            .background(Color(0xFF008069).copy(alpha = 0.15f))
                    )
                }

                ContactAvatar(
                    name = callLog.contactName,
                    avatarUrl = callLog.contactAvatarUrl,
                    size = 130.dp,
                    modifier = Modifier.graphicsLayer {
                        shadowElevation = 8f
                    }
                )

                // Equalizer Visualizer Ring
                if (callState == "Connected" && !isMuted) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 12.dp)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(5) { i ->
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(16.dp * (micWaveformValue * (1f - i * 0.15f)).coerceIn(0.2f, 1f))
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(WhatsappAccent)
                            )
                        }
                    }
                }
            }

            // Controls Panel
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Speaker Button
                IconButton(
                    onClick = onSpeakerToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.12f),
                        contentColor = if (isSpeakerOn) Color.Black else Color.White
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                        contentDescription = "Speaker",
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Disconnect Button
                FilledIconButton(
                    onClick = onDisconnect,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Red,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(68.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Hang Up",
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Mute Button
                IconButton(
                    onClick = onMuteToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isMuted) Color.White else Color.White.copy(alpha = 0.12f),
                        contentColor = if (isMuted) Color.Black else Color.White
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mute",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

// --- Video Calling View ---
@Composable
fun VideoCallScreen(
    callLog: CallLog,
    callState: String,
    callDurationSeconds: Int,
    isMuted: Boolean,
    isCameraEnabled: Boolean,
    isSpeakerOn: Boolean,
    onMuteToggle: () -> Unit,
    onCameraToggle: () -> Unit,
    onSpeakerToggle: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Fullscreen Layer: Shows Contact's Screen/Feed when connected, else a loading placeholder
        if (callState == "Connected") {
            // Simulated companion video feed - high quality static model avatar with dynamic overlay tints
            Box(modifier = Modifier.fillMaxSize()) {
                CameraPreview(
                    modifier = Modifier.fillMaxSize(),
                    isCameraEnabled = true // Self view is actual camera, other user is rendered as local feed overlay
                )
                // Backdrop tint to isolate companion avatar
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.15f))
                )
            }
        } else {
            // Pre-connected state: show dial graphic
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B141A)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ContactAvatar(name = callLog.contactName, avatarUrl = callLog.contactAvatarUrl, size = 120.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Calling...", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = callState, color = Color.White.copy(alpha = 0.6f), fontSize = 14.sp)
                }
            }
        }

        // Floating Corner Window: Shows Self camera feed preview (or contact's avatar if camera disabled)
        if (callState == "Connected") {
            Card(
                modifier = Modifier
                    .padding(16.dp)
                    .statusBarsPadding()
                    .size(width = 110.dp, height = 160.dp)
                    .align(Alignment.TopEnd),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (isCameraEnabled) {
                        // Shows contact placeholder representation or active loop
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1E2A32)),
                            contentAlignment = Alignment.Center
                        ) {
                            ContactAvatar(name = callLog.contactName, avatarUrl = callLog.contactAvatarUrl, size = 48.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.3f))
                            )
                        }
                    } else {
                        CameraPreview(modifier = Modifier.fillMaxSize(), isCameraEnabled = false)
                    }
                }
            }
        }

        // Overlay Dashboard Headers
        if (callState == "Connected") {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(24.dp)
                    .statusBarsPadding()
            ) {
                Text(
                    text = callLog.contactName,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.graphicsLayer { shadowElevation = 4f }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(WhatsappAccent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatDuration(callDurationSeconds),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Responsive Floating Control Sheet (Material 3 bottom overlay style)
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .navigationBarsPadding(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.75f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Speaker Switch
                IconButton(
                    onClick = onSpeakerToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.15f),
                        contentColor = if (isSpeakerOn) Color.Black else Color.White
                    ),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                        contentDescription = "Speaker Toggle"
                    )
                }

                // Camera Toggle
                IconButton(
                    onClick = onCameraToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isCameraEnabled) Color.White else Color.White.copy(alpha = 0.15f),
                        contentColor = if (isCameraEnabled) Color.Black else Color.White
                    ),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = if (isCameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = "Camera Toggle"
                    )
                }

                // Mic Mute Toggle
                IconButton(
                    onClick = onMuteToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isMuted) Color.White else Color.White.copy(alpha = 0.15f),
                        contentColor = if (isMuted) Color.Black else Color.White
                    ),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mute Toggle"
                    )
                }

                // RED Disconnect FAB
                FloatingActionButton(
                    onClick = onDisconnect,
                    containerColor = Color.Red,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End Call",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
