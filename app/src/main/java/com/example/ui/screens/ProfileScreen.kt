package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.signOutUser
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.ChatingTypingWordmark
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.components.NeonCosmicBackground
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.MainViewModel
import com.example.webrtc.NotificationHelper

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onSignedOut: () -> Unit
) {
    BackHandler { viewModel.navigateBack() }

    val palette = LocalChatPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()

    var displayName by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        if (profile != null) {
            if (displayName.isEmpty()) displayName = profile?.displayName ?: ""
            if (statusMsg.isEmpty()) statusMsg = profile?.statusMessage ?: ""
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showBrandedNotification(
                context,
                "CHATINGTYPING Profile",
                "Branded notifications are enabled for ${displayName.ifBlank { "you" }}!"
            )
            viewModel.showToast("Notification sent!")
        }
    }

    NeonCosmicBackground(showHearts = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.navigateBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                ChatingTypingLogo(size = 36.dp)
                Spacer(Modifier.width(8.dp))
                ChatingTypingWordmark(fontSize = 19.sp)
            }

            Spacer(Modifier.height(18.dp))

            NeonCircleAvatar(
                name = profile?.displayName ?: "Me",
                photoUrl = profile?.photoUrl,
                size = 104.dp,
                isOnline = true
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = profile?.email ?: "",
                color = TextSecondaryLavender,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(20.dp))

            Surface(
                color = Color(0xCC140826),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.secondaryNeon.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Profile Settings", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = palette.secondaryNeon,
                            unfocusedBorderColor = palette.incomingBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = statusMsg,
                        onValueChange = { statusMsg = it },
                        label = { Text("Bio / Status") },
                        maxLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = palette.secondaryNeon,
                            unfocusedBorderColor = palette.incomingBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            viewModel.updatePrivacyAndProfile(
                                displayName = displayName,
                                statusMessage = statusMsg
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        NotificationHelper.showBrandedNotification(
                            context,
                            "CHATINGTYPING",
                            "New neon message preview with branded 3D logo!"
                        )
                        viewModel.showToast("Branded notification sent!")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28124D)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Preview Branded Notification")
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onBeforeSignOut = { viewModel.prepareSignOut() },
                        onSignOutComplete = onSignedOut
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = CallEndRed),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }
}
