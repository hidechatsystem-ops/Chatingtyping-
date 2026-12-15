package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.firebase.signOutUser
import com.example.data.model.CloudBackup
import com.example.data.model.PrivacyVisibility
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateProfile
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import com.example.webrtc.NotificationHelper
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun SettingsTabContent(
    viewModel: MainViewModel,
    profile: UserPrivateProfile?,
    directory: List<UserDirectoryEntry>,
    backups: List<CloudBackup>,
    aiMessageCount: Int,
    onSignedOut: () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val myDirEntry = remember(directory, viewModel.currentUserId) {
        directory.firstOrNull { it.userId == viewModel.currentUserId }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val dataUri = encodeAvatarDataUri(context, uri)
            if (dataUri != null) {
                viewModel.updatePrivacyAndProfile(photoUrl = dataUri)
            } else {
                viewModel.showToast("Could not process selected photo")
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showBrandedNotification(
                context,
                "CHATINGTYPING Alerts",
                "Push notifications are active for ${profile?.displayName ?: "your account"}!"
            )
            viewModel.showToast("Test notification sent!")
        } else {
            viewModel.showToast("Notification permission declined")
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. My Profile Card (Photo Picker, Name Edit, Copy UID)
        item(key = "settings_profile_card") {
            Surface(
                color = if (isDark) Color(0xCC16092B) else Color.White,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.4.dp,
                        Brush.linearGradient(listOf(palette.secondaryNeon, palette.primaryNeon)),
                        RoundedCornerShape(22.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        NeonCircleAvatar(
                            name = profile?.displayName ?: "Me",
                            photoUrl = profile?.photoUrl,
                            size = 66.dp,
                            isOnline = profile?.online ?: true
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(palette.primaryNeon)
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Change profile photo", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }

                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: "ChatingTyping User",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile?.statusMessage ?: "Available on ChatingTyping",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile?.email ?: "",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showEditProfileDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit display name & bio", tint = palette.primaryNeon)
                    }
                }
            }
        }

        // 2. Theme & Dark/Light Mode Settings
        item(key = "settings_appearance") {
            SettingsSectionCard(
                icon = Icons.Filled.Palette,
                title = "Appearance & Themes",
                subtitle = "Switch Dark/Light mode and live neon palettes"
            ) {
                SettingsToggleRow(
                    icon = Icons.Filled.DarkMode,
                    title = "Dark Mode",
                    subtitle = if (profile?.darkMode != false) "Obsidian Black + Neon Purple" else "Clean Light Lavender Mode",
                    checked = profile?.darkMode ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(darkMode = it) },
                    tag = "dark_mode_switch"
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChatThemePalette.entries) { theme ->
                        val isSelected = (profile?.chatTheme ?: "NEON_PURPLE") == theme.key
                        Surface(
                            color = theme.surfaceDark,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color.White else theme.primaryNeon,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { viewModel.setChatTheme(theme.key) }
                                .testTag("settings_theme_${theme.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(theme.outgoingStart, theme.outgoingEnd)))
                                )
                                Text(theme.displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = OnlineGreen, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Account & Privacy Settings
        item(key = "settings_privacy") {
            SettingsSectionCard(
                icon = Icons.Filled.Security,
                title = "Account & Privacy",
                subtitle = "Last seen, online visibility, read receipts & blocked users"
            ) {
                SettingsToggleRow(
                    title = "Online Visibility",
                    subtitle = "Show green online badge to friends",
                    checked = profile?.online ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(onlineVisible = it) }
                )
                SettingsToggleRow(
                    title = "Discoverable in Friends",
                    subtitle = "Let others find you by name or UID",
                    checked = myDirEntry?.discoverable ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(discoverable = it) }
                )
                SettingsToggleRow(
                    title = "Read Receipts (Cyan Ticks)",
                    subtitle = "Show when messages are seen",
                    checked = profile?.privacyReadReceipts ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(privacyReadReceipts = it) }
                )

                Spacer(Modifier.height(6.dp))
                Text("Last Seen Visibility", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(6.dp))
                val lastSeen = PrivacyVisibility.fromRaw(profile?.privacyLastSeen)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrivacyVisibility.entries.forEach { vis ->
                        val selected = lastSeen == vis
                        Surface(
                            color = if (selected) palette.primaryNeon else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updatePrivacyAndProfile(privacyLastSeen = vis.name) }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = vis.label,
                                    fontSize = 12.sp,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val blockedCount = profile?.blockedUids?.size ?: 0
                OutlinedButton(
                    onClick = { showBlockedUsersDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("blocked_users_button")
                ) {
                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Blocked Users ($blockedCount)")
                }
            }
        }

        // 4. Notification & Chat Settings
        item(key = "settings_notifications_chats") {
            SettingsSectionCard(
                icon = Icons.Filled.NotificationsActive,
                title = "Notifications & Chats",
                subtitle = "Message & call alerts, disappearing timer, AI assistant"
            ) {
                SettingsToggleRow(
                    title = "Message Notifications",
                    subtitle = "Receive push alerts for new messages",
                    checked = profile?.notifyMessages ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(notifyMessages = it) }
                )
                SettingsToggleRow(
                    title = "Incoming Call Notifications",
                    subtitle = "Ring alerts for audio & video calls",
                    checked = profile?.notifyCalls ?: true,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(notifyCalls = it) }
                )
                Spacer(Modifier.height(6.dp))
                val activeHours = profile?.defaultDisappearingHours ?: 0L
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = palette.primaryNeon, modifier = Modifier.size(16.dp))
                    Text("Default Disappearing Messages", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0L to "Off", 24L to "24h", 168L to "7d", 2160L to "90d").forEach { (hrs, lbl) ->
                        val selected = activeHours == hrs
                        Surface(
                            color = if (selected) palette.primaryNeon else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updatePrivacyAndProfile(defaultDisappearingHours = hrs) }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text(lbl, fontSize = 12.sp, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                NotificationHelper.showBrandedNotification(
                                    context,
                                    "CHATINGTYPING",
                                    "Branded notifications are active!"
                                )
                                viewModel.showToast("Notification sent!")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test Alert", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(AppRoute.AiChat) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("chatingtypingAI", fontSize = 12.sp)
                    }
                }
            }
        }

        // 5. Storage, Security, Help & About
        item(key = "settings_storage_security_about") {
            SettingsSectionCard(
                icon = Icons.Filled.Storage,
                title = "Storage, Security & Info",
                subtitle = "Cloud backups, cache management, App Lock & support"
            ) {
                SettingsToggleRow(
                    icon = Icons.Filled.Lock,
                    title = "Biometric / App Lock",
                    subtitle = "Extra protection for private chats",
                    checked = profile?.privacyAppLock ?: false,
                    onCheckedChange = { viewModel.updatePrivacyAndProfile(privacyAppLock = it) }
                )
                Spacer(Modifier.height(6.dp))
                SettingsActionRow(
                    icon = Icons.Filled.Star,
                    title = "Starred / Favorite Messages",
                    subtitle = "View & manage saved messages across chats",
                    onClick = { viewModel.navigateTo(AppRoute.StarredMessages) }
                )
                SettingsActionRow(
                    icon = Icons.Filled.Storage,
                    title = "Storage Management & Cloud Backup",
                    subtitle = "${backups.size} backups • $aiMessageCount AI messages",
                    onClick = { showStorageDialog = true }
                )
                SettingsActionRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    title = "Help & Support",
                    subtitle = "App guide & live chatingtypingAI support",
                    onClick = { showHelpDialog = true }
                )
                SettingsActionRow(
                    icon = Icons.Filled.Info,
                    title = "About chatingtyping",
                    subtitle = "Version 2.0 • Firebase & Real-Time Calling",
                    onClick = { showAboutDialog = true }
                )
                SettingsActionRow(
                    icon = Icons.Filled.ContentCopy,
                    title = "Copy My Account UID",
                    subtitle = viewModel.currentUserId,
                    onClick = {
                        clipboard.setText(AnnotatedString(viewModel.currentUserId))
                        viewModel.showToast("UID copied to clipboard!")
                    }
                )
            }
        }

        // 6. Logout Button
        item(key = "settings_logout") {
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
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Logout", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 15.sp)
            }
        }
    }

    if (showEditProfileDialog) {
        var nameInput by remember { mutableStateOf(profile?.displayName ?: "") }
        var bioInput by remember { mutableStateOf(profile?.statusMessage ?: "") }
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Bio / Status") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change Profile Photo")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updatePrivacyAndProfile(displayName = nameInput, statusMessage = bioInput)
                    showEditProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBlockedUsersDialog) {
        val blocked = profile?.blockedUids ?: emptyList()
        AlertDialog(
            onDismissRequest = { showBlockedUsersDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = { Text("Blocked Users (${blocked.size})", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (blocked.isEmpty()) {
                        Text("You haven't blocked any users.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        blocked.forEach { uid ->
                            val userEntry = directory.firstOrNull { it.userId == uid }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NeonCircleAvatar(name = userEntry?.displayName ?: "User", photoUrl = userEntry?.photoUrl, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = userEntry?.displayName ?: uid.take(16),
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = { viewModel.toggleBlockUser(uid, block = false) }) {
                                    Text("Unblock", color = palette.primaryNeon)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedUsersDialog = false }) { Text("Close") }
            }
        )
    }

    if (showStorageDialog) {
        val cacheBytes = remember(showStorageDialog) {
            runCatching { context.cacheDir?.walkTopDown()?.sumOf { it.length() } ?: 0L }.getOrDefault(0L)
        }
        val cacheMb = String.format(Locale.US, "%.2f MB", cacheBytes / (1024f * 1024f))
        val latestBackup = backups.firstOrNull()?.createdAt?.toDate()?.let {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
        } ?: "None yet"

        AlertDialog(
            onDismissRequest = { showStorageDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = { Text("Storage Management", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local Media Cache: $cacheMb")
                    Text("AI Conversation Turns: $aiMessageCount")
                    Text("Cloud Backups: ${backups.size} (Latest: $latestBackup)")
                    Button(
                        onClick = { viewModel.createCloudBackup() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Cloud Backup Now")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.clearLocalMediaCache(context)
                            showStorageDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear Local Media Cache") }
                    OutlinedButton(
                        onClick = {
                            viewModel.clearAiHistory()
                            showStorageDialog = false
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CallEndRed),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Clear AI Chat History") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStorageDialog = false }) { Text("Close") }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = { Text("Help & Support", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Chats: Tap any friend or group to message, share 13+ attachments, react, reply, edit, or delete.")
                    Text("• Calls: Tap Audio or Video Call to launch real-time calling with Mute, Speaker, Bluetooth & Camera Switch.")
                    Text("• Friends: Search registered users by name or UID, send friend requests, follow, or create groups.")
                    Text("• AI Assistant: Ask chatingtypingAI anytime for instant answers or app help!")
                }
            },
            confirmButton = {
                Button(onClick = {
                    showHelpDialog = false
                    viewModel.navigateTo(AppRoute.AiChat)
                }) { Text("Ask chatingtypingAI ✨") }
            },
            dismissButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChatingTypingLogo(size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("CHATINGTYPING", fontWeight = FontWeight.ExtraBold)
                }
            },
            text = {
                Text("Version 2.0\n\nCHATINGTYPING combines WhatsApp-inspired 3D Neon messaging, real-time Firebase sync, WebRTC audio & video calling, Friends social graph, and chatingtypingAI.")
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    Surface(
        color = if (isDark) Color(0xCC140826) else Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.incomingBorder.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.primaryNeon.copy(alpha = 0.18f))
                        .border(1.dp, palette.primaryNeon.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = palette.primaryNeon, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    tag: String? = null
) {
    val palette = LocalChatPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = palette.primaryNeon, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.primaryNeon),
            modifier = if (tag != null) Modifier.testTag(tag) else Modifier
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalChatPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.primaryNeon, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun encodeAvatarDataUri(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
        val raw = BitmapFactory.decodeStream(stream) ?: return@use null
        val maxDim = 256f
        val scale = (maxDim / maxOf(raw.width, raw.height)).coerceAtMost(1f)
        val w = (raw.width * scale).toInt().coerceAtLeast(1)
        val h = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(raw, w, h, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}.getOrNull()
