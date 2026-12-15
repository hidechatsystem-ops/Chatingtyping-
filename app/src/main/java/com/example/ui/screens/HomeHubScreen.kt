package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.FriendRequestStatus
import com.example.data.model.StoryItem
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.ChatingTypingWordmark
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.components.NeonCircularIconButton
import com.example.ui.components.NeonCosmicBackground
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.example.webrtc.NotificationHelper
import kotlinx.coroutines.delay

private data class HomeNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun HomeHubScreen(
    viewModel: MainViewModel,
    onSignedOut: () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current

    val selectedTab by viewModel.selectedHomeTab.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val directory by viewModel.directoryUsers.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val calls by viewModel.callHistory.collectAsStateWithLifecycle()
    val friendRequests by viewModel.friendRequests.collectAsStateWithLifecycle()
    val follows by viewModel.follows.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()

    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showNewStoryDialog by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }

    BackHandler(enabled = selectedTab != 0) {
        viewModel.selectHomeTab(0)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationHelper.showBrandedNotification(
                context,
                "ChatingTyping Alerts Active",
                "You'll receive neon message & WebRTC call alerts."
            )
            viewModel.showToast("Notification alert sent!")
        } else {
            viewModel.showToast("Notification permission declined")
        }
    }

    val autoNotifPromptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                autoNotifPromptLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val incomingRingingCall = remember(calls, viewModel.currentUserId) {
        calls.firstOrNull {
            it.statusEnum == CallStatus.RINGING && it.callerId != viewModel.currentUserId
        }
    }

    val totalUnread = remember(conversationsState, viewModel.currentUserId) {
        val convs = (conversationsState as? UiState.Success)?.data ?: emptyList()
        convs.sumOf { (it.unreadCounts?.get(viewModel.currentUserId) ?: 0L).toInt() }
    }

    val pendingIncomingRequests = remember(friendRequests, viewModel.currentUserId) {
        friendRequests.count {
            it.statusEnum == FriendRequestStatus.PENDING && it.toUid == viewModel.currentUserId
        }
    }

    val navItems = listOf(
        HomeNavTab("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, totalUnread),
        HomeNavTab("Calls", Icons.Filled.Call, Icons.Outlined.Call),
        HomeNavTab("Friends", Icons.Filled.People, Icons.Outlined.People, pendingIncomingRequests),
        HomeNavTab("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    val topBarBg = if (isDark) Color(0xC2080312) else Color(0xEBFFFFFF)
    val bottomBarBg = if (isDark) Color(0xFA0B0614) else Color(0xFAFFFFFF)
    val inactiveColor = if (isDark) Color(0xFF9E9AA8) else Color(0xFF6B657A)
    val iconTint = if (isDark) Color.White else Color(0xFF1A102C)
    val blockedUids = userProfile?.blockedUids ?: emptyList()

    NeonCosmicBackground(showHearts = isDark) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = bottomBarBg,
                        contentColor = iconTint,
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        ChatingTypingLogo(size = 40.dp)
                        Spacer(Modifier.height(20.dp))
                        navItems.forEachIndexed { idx, item ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { viewModel.selectHomeTab(idx) },
                                icon = {
                                    NavTabIconWithBadge(
                                        icon = if (selectedTab == idx) item.selectedIcon else item.unselectedIcon,
                                        label = item.label,
                                        badgeCount = item.badgeCount,
                                        selected = selectedTab == idx,
                                        activeColor = palette.secondaryNeon,
                                        inactiveColor = inactiveColor
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.label,
                                        color = if (selectedTab == idx) palette.secondaryNeon else inactiveColor,
                                        fontWeight = if (selectedTab == idx) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(topBarBg)
                                .statusBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatingTypingLogo(
                                    size = 38.dp,
                                    modifier = Modifier.clickable { viewModel.selectHomeTab(3) }
                                )
                                Spacer(Modifier.width(10.dp))
                                ChatingTypingWordmark(fontSize = 20.sp, modifier = Modifier.weight(1f))

                                if (selectedTab != 3) {
                                    IconButton(
                                        onClick = { showSearch = !showSearch },
                                        modifier = Modifier.testTag("home_search_button")
                                    ) {
                                        Icon(
                                            imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                                            contentDescription = "Search",
                                            tint = iconTint
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            NotificationHelper.showBrandedNotification(
                                                context,
                                                "ChatingTyping",
                                                "Your 3D neon chat & WebRTC lines are online!"
                                            )
                                            viewModel.showToast("Branded notification sent!")
                                        }
                                    },
                                    modifier = Modifier.testTag("home_notification_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.NotificationsActive,
                                        contentDescription = "Test notification",
                                        tint = palette.secondaryNeon
                                    )
                                }

                                Spacer(Modifier.width(4.dp))
                                NeonCircleAvatar(
                                    name = userProfile?.displayName ?: "Me",
                                    photoUrl = userProfile?.photoUrl,
                                    size = 36.dp,
                                    isOnline = userProfile?.online ?: true,
                                    onClick = { viewModel.navigateTo(AppRoute.Profile) }
                                )
                            }

                            AnimatedVisibility(visible = showSearch && selectedTab != 3) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = {
                                        val hint = when (selectedTab) {
                                            1 -> "Search call history…"
                                            2 -> "Search friends by name or UID…"
                                            else -> "Search chats, groups, or contacts…"
                                        }
                                        Text(hint, color = inactiveColor)
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(22.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = palette.secondaryNeon,
                                        unfocusedBorderColor = palette.incomingBorder.copy(alpha = 0.6f),
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        focusedContainerColor = if (isDark) Color(0xAA16092B) else Color(0xFFF3EEFC),
                                        unfocusedContainerColor = if (isDark) Color(0xAA16092B) else Color(0xFFF3EEFC)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }

                            if (incomingRingingCall != null) {
                                IncomingCallBanner(
                                    call = incomingRingingCall,
                                    onAccept = { viewModel.answerIncomingCall(context, incomingRingingCall) },
                                    onDecline = { viewModel.declineIncomingCall(incomingRingingCall) }
                                )
                            }
                        }
                    },
                    bottomBar = {
                        if (!isWideScreen) {
                            ChatingTypingBottomNavBar(
                                items = navItems,
                                selectedTab = selectedTab,
                                containerColor = bottomBarBg,
                                activeColor = palette.secondaryNeon,
                                inactiveColor = inactiveColor,
                                onSelectTab = { viewModel.selectHomeTab(it) }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (selectedTab == 0) {
                            FloatingActionButton(
                                onClick = { showNewChatDialog = true },
                                containerColor = palette.primaryNeon,
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier
                                    .testTag("new_chat_fab")
                                    .border(1.5.dp, palette.secondaryNeon, CircleShape)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "New chat or group")
                            }
                        } else if (selectedTab == 2) {
                            FloatingActionButton(
                                onClick = { showNewGroupDialog = true },
                                containerColor = palette.primaryNeon,
                                contentColor = Color.White,
                                shape = CircleShape,
                                modifier = Modifier
                                    .testTag("friends_create_group_fab")
                                    .border(1.5.dp, palette.secondaryNeon, CircleShape)
                            ) {
                                Icon(Icons.Filled.GroupAdd, contentDescription = "Create group")
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                            label = "home_tab_transition"
                        ) { tab ->
                            when (tab) {
                                0 -> ChatsTabContent(
                                    viewModel = viewModel,
                                    conversationsState = conversationsState,
                                    directory = directory,
                                    stories = stories,
                                    currentUserName = userProfile?.displayName ?: "Me",
                                    currentUserPhoto = userProfile?.photoUrl,
                                    blockedUids = blockedUids,
                                    searchQuery = searchQuery,
                                    onOpenNewChat = { showNewChatDialog = true },
                                    onOpenNewGroup = { showNewGroupDialog = true },
                                    onAddStory = { showNewStoryDialog = true },
                                    onOpenStory = { story ->
                                        viewModel.markStoryViewed(story)
                                        viewingStory = story
                                    }
                                )
                                1 -> CallsTabContent(
                                    viewModel = viewModel,
                                    calls = calls,
                                    directory = directory,
                                    blockedUids = blockedUids,
                                    searchQuery = searchQuery
                                )
                                2 -> FriendsTabContent(
                                    viewModel = viewModel,
                                    directory = directory,
                                    friendRequests = friendRequests,
                                    follows = follows,
                                    blockedUids = blockedUids,
                                    externalSearchQuery = searchQuery,
                                    onOpenNewGroup = { showNewGroupDialog = true }
                                )
                                else -> SettingsTabContent(
                                    viewModel = viewModel,
                                    profile = userProfile,
                                    directory = directory,
                                    backups = backups,
                                    aiMessageCount = aiMessages.size,
                                    onSignedOut = onSignedOut
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = viewingStory != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                viewingStory?.let { story ->
                    StoryViewerOverlay(
                        story = story,
                        onDismiss = { viewingStory = null }
                    )
                }
            }
        }
    }

    if (showNewChatDialog) {
        NewChatDialog(
            currentUserId = viewModel.currentUserId,
            directory = directory,
            onDismiss = { showNewChatDialog = false },
            onStartDirect = { uid, name ->
                showNewChatDialog = false
                viewModel.openOrCreateDirectChat(uid, name)
            },
            onCreateGroup = {
                showNewChatDialog = false
                showNewGroupDialog = true
            }
        )
    }

    if (showNewGroupDialog) {
        CreateGroupDialog(
            currentUserId = viewModel.currentUserId,
            directory = directory,
            onDismiss = { showNewGroupDialog = false },
            onConfirm = { title, memberIds, emoji ->
                showNewGroupDialog = false
                viewModel.createGroupChat(title, memberIds, emoji)
            }
        )
    }

    if (showNewStoryDialog) {
        CreateStoryDialog(
            onDismiss = { showNewStoryDialog = false },
            onPublish = { caption, themeKey ->
                showNewStoryDialog = false
                viewModel.publishStory(caption, themeKey)
            }
        )
    }
}

@Composable
private fun ChatingTypingBottomNavBar(
    items: List<HomeNavTab>,
    selectedTab: Int,
    containerColor: Color,
    activeColor: Color,
    inactiveColor: Color,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = activeColor.copy(alpha = 0.22f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelected = selectedTab == idx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(idx) }
                            .testTag("bottom_nav_${item.label.lowercase()}")
                    ) {
                        NavTabIconWithBadge(
                            icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                            label = item.label,
                            badgeCount = item.badgeCount,
                            selected = isSelected,
                            activeColor = activeColor,
                            inactiveColor = inactiveColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) activeColor else inactiveColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavTabIconWithBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int,
    selected: Boolean,
    activeColor: Color,
    inactiveColor: Color
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.radialGradient(
                            listOf(activeColor.copy(alpha = 0.34f), Color.Transparent)
                        ),
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
    ) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = activeColor,
                        contentColor = Color.White
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) activeColor else inactiveColor,
                    modifier = Modifier.size(23.dp)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) activeColor else inactiveColor,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun IncomingCallBanner(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val palette = LocalChatPalette.current
    Surface(
        color = Color(0xEE1A0B33),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.5.dp, palette.secondaryNeon, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonCircleAvatar(name = call.callerName, photoUrl = null, size = 42.dp, isOnline = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(call.callerName, color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    text = "Incoming ${call.callTypeEnum.name.replace('_', ' ')}…",
                    color = OnlineGreen,
                    fontSize = 12.sp
                )
            }
            NeonCircularIconButton(
                icon = Icons.Filled.CallEnd,
                contentDescription = "Decline call",
                onClick = onDecline,
                buttonSize = 42.dp,
                ringColor = CallEndRed,
                containerColor = CallEndRed
            )
            Spacer(Modifier.width(8.dp))
            NeonCircularIconButton(
                icon = Icons.Filled.Call,
                contentDescription = "Accept call",
                onClick = onAccept,
                buttonSize = 42.dp,
                ringColor = OnlineGreen,
                containerColor = OnlineGreen
            )
        }
    }
}

@Composable
private fun StoryViewerOverlay(story: StoryItem, onDismiss: () -> Unit) {
    val palette = LocalChatPalette.current
    var progress by remember { mutableStateOf(0f) }

    LaunchedEffect(story.id) {
        val steps = 50
        repeat(steps) {
            delay(80L)
            progress = (it + 1) / steps.toFloat()
        }
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.deepBackground, palette.outgoingStart, palette.deepBackground)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(onClick = onDismiss)
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LinearProgressIndicator(
                progress = { progress },
                color = palette.secondaryNeon,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonCircleAvatar(name = story.authorName, photoUrl = null, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Text(story.authorName, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close story", tint = Color.White)
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = story.caption,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = Color.White
                )
            }
            Text(
                text = "Viewed by ${story.viewerUids.size} • Tap anywhere to close",
                color = TextSecondaryLavender,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun NewChatDialog(
    currentUserId: String,
    directory: List<UserDirectoryEntry>,
    onDismiss: () -> Unit,
    onStartDirect: (String, String) -> Unit,
    onCreateGroup: () -> Unit
) {
    val isDark = LocalIsDarkMode.current
    var customName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF16092B) else Color.White,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Start New Chat", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Chat Title (e.g. My Love ❤️)") },
                    singleLine = true
                )
                Button(
                    onClick = { onStartDirect(currentUserId, customName.ifBlank { "My Love ❤️" }) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Personal / Named Chat")
                }
                Button(
                    onClick = onCreateGroup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Color(0xFF33185E) else Color(0xFF6B21A8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create Group Chat")
                }
                val others = directory.filter { it.userId != currentUserId }
                if (others.isNotEmpty()) {
                    Text("Registered Users", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    others.take(5).forEach { entry ->
                        TextButton(onClick = { onStartDirect(entry.userId, entry.displayName) }) {
                            Text("Chat with ${entry.displayName}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun CreateGroupDialog(
    currentUserId: String,
    directory: List<UserDirectoryEntry>,
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>, String) -> Unit
) {
    val isDark = LocalIsDarkMode.current
    var title by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("👑") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF16092B) else Color.White,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Create Group Chat", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Group Name") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("👑", "💜", "🔥", "🎮", "✨").forEach { icon ->
                        Surface(
                            color = if (emoji == icon) Color(0xFF9D2BFF) else if (isDark) Color(0xFF28124D) else Color(0xFFEDE4FF),
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp).clickable { emoji = icon }
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(icon) }
                        }
                    }
                }
                val others = directory.filter { it.userId != currentUserId }
                if (others.isNotEmpty()) {
                    Text("Add Members:", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                    others.take(6).forEach { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (entry.userId in selectedIds) selectedIds.remove(entry.userId)
                                else selectedIds.add(entry.userId)
                            }
                        ) {
                            Checkbox(
                                checked = entry.userId in selectedIds,
                                onCheckedChange = {
                                    if (it) selectedIds.add(entry.userId) else selectedIds.remove(entry.userId)
                                }
                            )
                            Text(entry.displayName, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title.ifBlank { "Neon Squad" }, selectedIds.toList(), emoji) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateStoryDialog(
    onDismiss: () -> Unit,
    onPublish: (String, String) -> Unit
) {
    val isDark = LocalIsDarkMode.current
    var caption by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf("NEON_PURPLE") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF16092B) else Color.White,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Publish 24h Story", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("What's on your mind? ✨") },
                    maxLines = 4
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NEON_PURPLE", "CYBER_PINK", "MIDNIGHT_EMERALD", "ROYAL_GOLD").forEach { key ->
                        val active = theme == key
                        Surface(
                            color = if (active) Color(0xFF9D2BFF) else if (isDark) Color(0xFF28124D) else Color(0xFFEDE4FF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { theme = key }
                        ) {
                            Text(
                                text = key.substringBefore('_'),
                                color = if (active || isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(caption.ifBlank { "Vibing on ChatingTyping 💜" }, theme) }
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
