package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CallType
import com.example.data.model.Conversation
import com.example.data.model.StoryItem
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.ChatingTypingLogo
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadTickCyan
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatsTabContent(
    viewModel: MainViewModel,
    conversationsState: UiState<List<Conversation>>,
    directory: List<UserDirectoryEntry>,
    stories: List<StoryItem>,
    currentUserName: String,
    currentUserPhoto: String?,
    blockedUids: List<String>,
    searchQuery: String,
    onOpenNewChat: () -> Unit,
    onOpenNewGroup: () -> Unit,
    onAddStory: () -> Unit,
    onOpenStory: (StoryItem) -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    val cardColor = if (isDark) Color(0xCC140826) else Color.White
    val secondaryCardColor = if (isDark) Color(0xFF28124D) else Color(0xFFEDE4FF)
    val directoryMap = remember(directory) { directory.associateBy { it.userId } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Horizontal Stories + Quick Action Bar
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item(key = "my_story_bubble") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable(onClick = onAddStory)
                        .testTag("add_story_pill")
                ) {
                    Box(modifier = Modifier.size(54.dp)) {
                        NeonCircleAvatar(
                            name = currentUserName,
                            photoUrl = currentUserPhoto,
                            size = 52.dp,
                            ringColor = palette.secondaryNeon
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.primaryNeon)
                                .border(1.5.dp, if (isDark) Color(0xFF07020F) else Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add story", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "My Story",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            items(stories, key = { "story_${it.id}" }) { story ->
                val authorEntry = directoryMap[story.authorId]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onOpenStory(story) }
                ) {
                    NeonCircleAvatar(
                        name = story.authorName,
                        photoUrl = authorEntry?.photoUrl,
                        size = 52.dp,
                        isOnline = authorEntry?.online == true,
                        ringColor = palette.secondaryNeon
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = story.authorName.split(" ").firstOrNull() ?: "Story",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick Action Pills Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                QuickActionPill(
                    label = "chatingtypingAI",
                    emoji = "✨",
                    onClick = { viewModel.navigateTo(AppRoute.AiChat) }
                )
            }
            item {
                QuickActionPill(
                    label = "New Group",
                    emoji = "👑",
                    onClick = onOpenNewGroup
                )
            }
            item {
                QuickActionPill(
                    label = "My Love ❤️",
                    emoji = "💜",
                    onClick = { viewModel.openOrCreateDirectChat(viewModel.currentUserId, "My Love ❤️") }
                )
            }
            item {
                QuickActionPill(
                    label = "Pro Features",
                    emoji = "🚀",
                    onClick = { viewModel.navigateTo(AppRoute.FutureFeatures) }
                )
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.primaryNeon)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = conversationsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            is UiState.Success -> {
                val visibleConversations = remember(conversationsState.data, blockedUids, searchQuery) {
                    val unblocked = conversationsState.data.filter { conv ->
                        conv.groupChat || conv.memberUids.none { it != viewModel.currentUserId && it in blockedUids }
                    }
                    if (searchQuery.isBlank()) unblocked
                    else unblocked.filter {
                        it.title.contains(searchQuery, ignoreCase = true) ||
                            it.lastMessageText.contains(searchQuery, ignoreCase = true)
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (searchQuery.isBlank() ||
                        "chatingtypingAI".contains(searchQuery, ignoreCase = true) ||
                        "AI Assistant".contains(searchQuery, ignoreCase = true)
                    ) {
                        item(key = "pinned_chatingtyping_ai") {
                            ChatingTypingAiContactCard(
                                onClick = { viewModel.navigateTo(AppRoute.AiChat) }
                            )
                        }
                    }

                    if (visibleConversations.isEmpty()) {
                        item(key = "empty_chats_cta") {
                            Surface(
                                color = cardColor,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .border(1.dp, palette.incomingBorder.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    ChatingTypingLogo(size = 64.dp)
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = if (searchQuery.isBlank()) "Start Your First Conversation" else "No matching chats",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Start a personal chat, message a friend, or create a group.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = {
                                                viewModel.openOrCreateDirectChat(viewModel.currentUserId, "My Love ❤️")
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                                            shape = RoundedCornerShape(22.dp),
                                            modifier = Modifier.testTag("start_demo_chat_button")
                                        ) {
                                            Text("My Love Chat ❤️", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                        Button(
                                            onClick = onOpenNewChat,
                                            colors = ButtonDefaults.buttonColors(containerColor = secondaryCardColor),
                                            shape = RoundedCornerShape(22.dp)
                                        ) {
                                            Text("New Chat", color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(visibleConversations, key = { it.id }) { conv ->
                            val peerUid = remember(conv.memberUids, viewModel.currentUserId) {
                                conv.memberUids.firstOrNull { it != viewModel.currentUserId }
                            }
                            val peerUser = peerUid?.let { directoryMap[it] }
                            ConversationCard(
                                conversation = conv,
                                currentUserId = viewModel.currentUserId,
                                peerPhotoUrl = peerUser?.photoUrl,
                                peerOnline = if (conv.groupChat) true else (peerUser?.online ?: true),
                                onClick = { viewModel.navigateTo(AppRoute.Chat(conv.id)) },
                                onAudioCall = {
                                    viewModel.startOutgoingCall(
                                        context = context,
                                        conversationId = conv.id,
                                        peerName = conv.title,
                                        participantUids = conv.memberUids,
                                        callType = if (conv.groupChat) CallType.GROUP_AUDIO else CallType.AUDIO
                                    )
                                },
                                onVideoCall = {
                                    viewModel.startOutgoingCall(
                                        context = context,
                                        conversationId = conv.id,
                                        peerName = conv.title,
                                        participantUids = conv.memberUids,
                                        callType = if (conv.groupChat) CallType.GROUP_VIDEO else CallType.VIDEO
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatingTypingAiContactCard(onClick: () -> Unit) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    Surface(
        color = if (isDark) Color(0xE01A0B33) else Color.White,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                    listOf(palette.secondaryNeon, palette.primaryNeon, Color(0xFF00E5FF))
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .testTag("ai_contact_card")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(54.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.img_chatingtyping_ai_avatar_1797308287690),
                    contentDescription = "chatingtypingAI Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .border(2.dp, palette.secondaryNeon, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-1).dp, y = (-1).dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(OnlineGreen)
                        .border(2.dp, if (isDark) Color(0xFF07020F) else Color.White, CircleShape)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "chatingtypingAI",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = "Verified AI Assistant",
                        tint = Color(0xFF00B8D4),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = palette.primaryNeon.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, palette.primaryNeon.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "AI",
                            color = palette.primaryNeon,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "AI Assistant – Always Ready",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Online",
                    color = OnlineGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Open chatingtypingAI",
                    tint = palette.primaryNeon,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(label: String, emoji: String, onClick: () -> Unit) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    Surface(
        color = if (isDark) Color(0xCC1B0D36) else Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .border(1.dp, palette.primaryNeon.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(emoji, fontSize = 14.sp)
            Text(label, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun ConversationCard(
    conversation: Conversation,
    currentUserId: String,
    peerPhotoUrl: String?,
    peerOnline: Boolean,
    onClick: () -> Unit,
    onAudioCall: () -> Unit,
    onVideoCall: () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val unreadCount = conversation.unreadCounts?.get(currentUserId) ?: 0L
    val isTyping = !conversation.typingUid.isNullOrBlank() && conversation.typingUid != currentUserId
    val sentByMe = conversation.lastMessageSenderId == currentUserId

    val timeText = remember(conversation.lastMessageAt) {
        val date = conversation.lastMessageAt?.toDate()
        if (date != null) SimpleDateFormat("h:mm a", Locale.getDefault()).format(date) else ""
    }

    Surface(
        color = if (isDark) Color(0xCC140826) else Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(palette.primaryNeon.copy(alpha = 0.55f), palette.incomingBorder.copy(alpha = 0.25f))
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .testTag("conversation_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonCircleAvatar(
                name = conversation.title,
                photoUrl = peerPhotoUrl,
                size = 50.dp,
                isOnline = peerOnline,
                emojiFallback = conversation.avatarEmoji
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.groupChat) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = palette.primaryNeon.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "GROUP",
                                color = palette.primaryNeon,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (conversation.disappearingHours > 0L) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Disappearing messages active",
                            tint = palette.primaryNeon,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isTyping) {
                        Text(
                            text = "typing…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primaryNeon,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    } else {
                        if (sentByMe && conversation.lastMessageText.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = "Delivered",
                                tint = ReadTickCyan,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = conversation.lastMessageText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (timeText.isNotBlank()) {
                    Text(
                        text = timeText,
                        color = if (unreadCount > 0L) palette.primaryNeon else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = if (unreadCount > 0L) FontWeight.Bold else FontWeight.Normal
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (unreadCount > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.primaryNeon)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadCount > 99L) "99+" else unreadCount.toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onVideoCall, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = palette.primaryNeon, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = onAudioCall, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Call, contentDescription = "Audio call", tint = palette.primaryNeon, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
