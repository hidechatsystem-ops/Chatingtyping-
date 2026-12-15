package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallType
import com.example.data.model.PrivacyVisibility
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun FutureFeaturesScreen(
    viewModel: MainViewModel,
    onOpenCreateGroup: () -> Unit,
    onOpenAddStory: () -> Unit
) {
    val palette = LocalChatPalette.current
    val context = LocalContext.current
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val directory by viewModel.directoryUsers.collectAsStateWithLifecycle()

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            AnimatedVisibility(
                visible = appeared,
                enter = fadeIn(tween(320)) + slideInVertically { -24 }
            ) {
                Surface(
                    color = Color(0xCC1B0A35),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            Brush.linearGradient(listOf(palette.secondaryNeon, palette.primaryNeon)),
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "CHATINGTYPING Pro Hub",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Groups, Group WebRTC Calls, 24h Stories, Privacy, Disappearing Messages, Cloud Backup & Live Themes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondaryLavender
                        )
                    }
                }
            }
        }

        // 1. Group Chat & Group Audio/Video Calls
        item {
            FeatureCard(
                icon = Icons.Filled.Groups,
                title = "Group Chat & Group WebRTC Calls",
                subtitle = "Create multi-member rooms and start group audio or HD video conferences."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenCreateGroup,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("feature_create_group")
                    ) {
                        Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Group Chat", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val memberIds = directory.map { it.userId }.distinct()
                            viewModel.startOutgoingCall(
                                context = context,
                                conversationId = "group_call_${viewModel.currentUserId.take(20)}",
                                peerName = "Neon Squad (${memberIds.size.coerceAtLeast(1)})",
                                participantUids = memberIds,
                                callType = CallType.GROUP_VIDEO
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28124D)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("feature_group_video_call")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Group Video", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val memberIds = directory.map { it.userId }.distinct()
                        viewModel.startOutgoingCall(
                            context = context,
                            conversationId = "group_audio_${viewModel.currentUserId.take(20)}",
                            peerName = "Neon Voice Room",
                            participantUids = memberIds,
                            callType = CallType.GROUP_AUDIO
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF210F3F)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feature_group_audio_call")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start Group Audio Call", fontSize = 13.sp)
                }
            }
        }

        // 2. Stories & Status + Message Actions
        item {
            FeatureCard(
                icon = Icons.Filled.SlowMotionVideo,
                title = "Stories, Status & Rich Messaging",
                subtitle = "24-hour disappearing stories, reactions, reply threads, message edit & delete."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenAddStory,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("feature_post_story")
                    ) {
                        Text("Post Story", fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            viewModel.selectHomeTab(0)
                            viewModel.navigateBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF28124D)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("View Stories", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = palette.secondaryNeon, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Long-press any bubble in Chat to React ❤️, Reply ↩️, Edit ✏️, or Delete 🗑️.",
                        color = TextSecondaryLavender,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // 3. Chat Themes
        item {
            FeatureCard(
                icon = Icons.Filled.Palette,
                title = "Chat Themes (3D Neon)",
                subtitle = "Instantly re-skin cosmic backgrounds, borders, and glowing chat bubbles."
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ChatThemePalette.entries) { theme ->
                        val isSelected = (profile?.chatTheme ?: "NEON_PURPLE") == theme.key
                        Surface(
                            color = theme.surfaceDark,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) Color.White else theme.primaryNeon,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { viewModel.setChatTheme(theme.key) }
                                .testTag("theme_chip_${theme.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(theme.outgoingStart, theme.outgoingEnd))
                                        )
                                )
                                Text(theme.displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (isSelected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = OnlineGreen, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Disappearing Messages
        item {
            val activeHours = profile?.defaultDisappearingHours ?: 0L
            FeatureCard(
                icon = Icons.Filled.Timer,
                title = "Disappearing Messages",
                subtitle = "Default auto-expiry timer for new conversations (also configurable per chat)."
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0L to "Off", 24L to "24h", 168L to "7 Days", 2160L to "90 Days").forEach { (hours, label) ->
                        val selected = activeHours == hours
                        Surface(
                            color = if (selected) palette.primaryNeon else Color(0xFF28124D),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updatePrivacyAndPrivacySafe(defaultDisappearingHours = hours) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // 5. Privacy Controls
        item {
            FeatureCard(
                icon = Icons.Filled.Security,
                title = "Privacy & Security Controls",
                subtitle = "Control Read Receipts, Last Seen visibility, and App Lock."
            ) {
                val readReceipts = profile?.privacyReadReceipts ?: true
                val appLock = profile?.privacyAppLock ?: false
                val lastSeen = PrivacyVisibility.fromRaw(profile?.privacyLastSeen)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Read Receipts (Cyan Ticks)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Show blue/cyan double ticks when read", color = TextSecondaryLavender, fontSize = 12.sp)
                    }
                    Switch(
                        checked = readReceipts,
                        onCheckedChange = { viewModel.updatePrivacyAndProfile(privacyReadReceipts = it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.primaryNeon)
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Biometric / App Lock", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Protect private chats on launch", color = TextSecondaryLavender, fontSize = 12.sp)
                    }
                    Switch(
                        checked = appLock,
                        onCheckedChange = { viewModel.updatePrivacyAndProfile(privacyAppLock = it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.primaryNeon)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text("Last Seen & Online Visibility", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrivacyVisibility.entries.forEach { vis ->
                        val selected = lastSeen == vis
                        Surface(
                            color = if (selected) palette.primaryNeon else Color(0xFF28124D),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.updatePrivacyAndProfile(privacyLastSeen = vis.name) }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(vis.label, color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // 6. Cloud Backup
        item {
            FeatureCard(
                icon = Icons.Filled.Backup,
                title = "Firebase Cloud Backup",
                subtitle = "Create encrypted snapshots of your chats, themes, and preferences."
            ) {
                val latest = backups.firstOrNull()
                if (latest != null) {
                    val formatted = latest.createdAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
                    } ?: "Just now"
                    Text(
                        text = "Last backup: $formatted • ${latest.chatCount} chats, ${latest.messageCount} msgs",
                        color = OnlineGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = { viewModel.createCloudBackup() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("create_cloud_backup_button")
                ) {
                    Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Back Up Now to Firebase Cloud", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun MainViewModel.updatePrivacyAndPrivacySafe(defaultDisappearingHours: Long) {
    updatePrivacyAndProfile(defaultDisappearingHours = defaultDisappearingHours)
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val palette = LocalChatPalette.current
    Surface(
        color = Color(0xCC140826),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.incomingBorder.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.primaryNeon.copy(alpha = 0.25f))
                        .border(1.dp, palette.secondaryNeon, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = palette.secondaryNeon, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(subtitle, color = TextSecondaryLavender, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
