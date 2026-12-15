package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallType
import com.example.data.model.FollowEdge
import com.example.data.model.FriendRequest
import com.example.data.model.FriendRequestStatus
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.MainViewModel

private enum class FriendsFilter(val label: String) {
    ALL("All Users"),
    REQUESTS("Requests"),
    FRIENDS("Friends"),
    ONLINE("Online"),
    FOLLOWERS("Followers"),
    FOLLOWING("Following")
}

@Composable
fun FriendsTabContent(
    viewModel: MainViewModel,
    directory: List<UserDirectoryEntry>,
    friendRequests: List<FriendRequest>,
    follows: List<FollowEdge>,
    blockedUids: List<String>,
    externalSearchQuery: String,
    onOpenNewGroup: () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var localSearch by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(FriendsFilter.ALL) }
    var selectedFriendProfile by remember { mutableStateOf<UserDirectoryEntry?>(null) }
    var showAddByUidDialog by remember { mutableStateOf(false) }

    val effectiveQuery = (if (localSearch.isNotBlank()) localSearch else externalSearchQuery).trim()

    val registeredOthers = remember(directory, blockedUids, viewModel.currentUserId) {
        directory.filter { it.userId != viewModel.currentUserId && it.userId !in blockedUids }
    }
    val incomingPending = remember(friendRequests, viewModel.currentUserId) {
        friendRequests.filter { it.toUid == viewModel.currentUserId && it.statusEnum == FriendRequestStatus.PENDING }
    }
    val acceptedFriendUids = remember(friendRequests, viewModel.currentUserId) {
        friendRequests
            .filter { it.statusEnum == FriendRequestStatus.ACCEPTED }
            .mapNotNull { req ->
                when (viewModel.currentUserId) {
                    req.fromUid -> req.toUid
                    req.toUid -> req.fromUid
                    else -> null
                }
            }
            .toSet()
    }
    val followingUids = remember(follows, viewModel.currentUserId) {
        follows.filter { it.followerUid == viewModel.currentUserId }.map { it.followingUid }.toSet()
    }
    val followerUids = remember(follows, viewModel.currentUserId) {
        follows.filter { it.followingUid == viewModel.currentUserId }.map { it.followerUid }.toSet()
    }

    val filteredUsers = remember(
        registeredOthers,
        activeFilter,
        effectiveQuery,
        incomingPending,
        acceptedFriendUids,
        followerUids,
        followingUids
    ) {
        val base = when (activeFilter) {
            FriendsFilter.ALL -> registeredOthers
            FriendsFilter.REQUESTS -> {
                val reqUids = incomingPending.map { it.fromUid }.toSet()
                registeredOthers.filter { it.userId in reqUids }
            }
            FriendsFilter.FRIENDS -> registeredOthers.filter { it.userId in acceptedFriendUids }
            FriendsFilter.ONLINE -> registeredOthers.filter { it.online }
            FriendsFilter.FOLLOWERS -> registeredOthers.filter { it.userId in followerUids }
            FriendsFilter.FOLLOWING -> registeredOthers.filter { it.userId in followingUids }
        }
        if (effectiveQuery.isBlank()) base
        else base.filter {
            it.displayName.contains(effectiveQuery, ignoreCase = true) ||
                it.userId.contains(effectiveQuery, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // My Unique UID & Action Buttons Row
        item(key = "friends_header_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = localSearch,
                    onValueChange = { localSearch = it },
                    placeholder = { Text("Search by friend name or UID…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = palette.primaryNeon) },
                    trailingIcon = {
                        if (localSearch.isNotBlank()) {
                            IconButton(onClick = { localSearch = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.secondaryNeon,
                        unfocusedBorderColor = palette.incomingBorder.copy(alpha = 0.55f),
                        focusedContainerColor = if (isDark) Color(0xAA16092B) else Color.White,
                        unfocusedContainerColor = if (isDark) Color(0xAA16092B) else Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("friends_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showAddByUidDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).testTag("add_friend_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(17.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Friend", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Button(
                        onClick = onOpenNewGroup,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Color(0xFF28124D) else Color.White
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, palette.primaryNeon, RoundedCornerShape(16.dp))
                            .testTag("friends_create_group_button")
                    ) {
                        Icon(
                            Icons.Filled.GroupAdd,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = if (isDark) Color.White else palette.primaryNeon
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Create Group",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color.White else palette.primaryNeon
                        )
                    }
                }

                // My UID Copy Chip + Stats
                Surface(
                    color = if (isDark) Color(0xCC140826) else Color.White,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.incomingBorder.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(viewModel.currentUserId))
                            viewModel.showToast("Your UID copied!")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My UID: ${viewModel.currentUserId.take(16)}…",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${acceptedFriendUids.size} Friends • ${followerUids.size} Followers • ${followingUids.size} Following",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy my UID", tint = palette.primaryNeon, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }

        // Filter Chips
        item(key = "friends_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FriendsFilter.entries) { filter ->
                    val selected = activeFilter == filter
                    val countSuffix = when (filter) {
                        FriendsFilter.REQUESTS -> if (incomingPending.isNotEmpty()) " (${incomingPending.size})" else ""
                        FriendsFilter.FRIENDS -> " (${acceptedFriendUids.size})"
                        FriendsFilter.FOLLOWERS -> " (${followerUids.size})"
                        FriendsFilter.FOLLOWING -> " (${followingUids.size})"
                        else -> ""
                    }
                    Surface(
                        color = if (selected) palette.primaryNeon else if (isDark) Color(0xCC1B0D36) else Color.White,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (selected) palette.secondaryNeon else palette.incomingBorder.copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { activeFilter = filter }
                    ) {
                        Text(
                            text = filter.label + countSuffix,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Incoming Friend Requests Banner when on ALL or REQUESTS
        if (incomingPending.isNotEmpty() && (activeFilter == FriendsFilter.ALL || activeFilter == FriendsFilter.REQUESTS)) {
            item(key = "pending_requests_header") {
                Text(
                    text = "Incoming Friend Requests (${incomingPending.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primaryNeon,
                    fontWeight = FontWeight.Bold
                )
            }
            items(incomingPending, key = { "req_${it.id}" }) { req ->
                Surface(
                    color = if (isDark) Color(0xCC1A0B33) else Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.secondaryNeon.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonCircleAvatar(name = req.fromName, photoUrl = req.fromPhotoUrl, size = 44.dp, isOnline = true)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.fromName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Wants to connect as friends", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.respondToFriendRequest(req.id, accept = false) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Reject request", tint = CallEndRed)
                        }
                        IconButton(onClick = { viewModel.respondToFriendRequest(req.id, accept = true) }) {
                            Icon(Icons.Filled.Check, contentDescription = "Accept request", tint = OnlineGreen)
                        }
                    }
                }
            }
        }

        if (filteredUsers.isEmpty()) {
            item(key = "empty_friends") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (effectiveQuery.isNotBlank()) "No registered users matched \"$effectiveQuery\""
                        else "No registered users in this category yet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredUsers, key = { "user_${it.userId}" }) { user ->
                val rel = remember(friendRequests, user.userId, viewModel.currentUserId) {
                    friendRequests.firstOrNull {
                        (it.fromUid == viewModel.currentUserId && it.toUid == user.userId) ||
                            (it.toUid == viewModel.currentUserId && it.fromUid == user.userId)
                    }
                }
                val isFollowing = user.userId in followingUids
                val followsMe = user.userId in followerUids

                RegisteredUserCard(
                    user = user,
                    relationship = rel,
                    currentUserId = viewModel.currentUserId,
                    isFollowing = isFollowing,
                    followsMe = followsMe,
                    onOpenProfile = { selectedFriendProfile = user },
                    onChat = { viewModel.openOrCreateDirectChat(user.userId, user.displayName) },
                    onSendRequest = { viewModel.sendFriendRequest(user) },
                    onAcceptRequest = { req -> viewModel.respondToFriendRequest(req.id, accept = true) },
                    onToggleFollow = { viewModel.toggleFollow(user.userId, isFollowing) }
                )
            }
        }
    }

    selectedFriendProfile?.let { user ->
        val rel = friendRequests.firstOrNull {
            (it.fromUid == viewModel.currentUserId && it.toUid == user.userId) ||
                (it.toUid == viewModel.currentUserId && it.fromUid == user.userId)
        }
        val isFollowing = user.userId in followingUids
        val isBlocked = user.userId in blockedUids

        AlertDialog(
            onDismissRequest = { selectedFriendProfile = null },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NeonCircleAvatar(
                        name = user.displayName,
                        photoUrl = user.photoUrl,
                        size = 54.dp,
                        isOnline = user.online
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(user.displayName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = if (user.online) "Online now" else "ChatingTyping Member",
                            fontSize = 12.sp,
                            color = if (user.online) OnlineGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(user.statusMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Surface(
                        color = palette.primaryNeon.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                clipboard.setText(AnnotatedString(user.userId))
                                viewModel.showToast("Friend UID copied!")
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "UID: ${user.userId}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy UID", tint = palette.primaryNeon, modifier = Modifier.size(16.dp))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                selectedFriendProfile = null
                                viewModel.openOrCreateDirectChat(user.userId, user.displayName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(Modifier.width(4.dp))
                            Text("Chat", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = {
                                selectedFriendProfile = null
                                viewModel.startOutgoingCall(
                                    context = context,
                                    conversationId = "dm_${user.userId.take(20)}",
                                    peerName = user.displayName,
                                    participantUids = listOf(user.userId),
                                    callType = CallType.AUDIO
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.toggleFollow(user.userId, isFollowing) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (isFollowing) "Unfollow" else "Follow")
                        }
                        OutlinedButton(
                            onClick = {
                                when {
                                    rel == null || rel.statusEnum == FriendRequestStatus.REJECTED -> viewModel.sendFriendRequest(user)
                                    rel.statusEnum == FriendRequestStatus.PENDING && rel.toUid == viewModel.currentUserId ->
                                        viewModel.respondToFriendRequest(rel.id, accept = true)
                                    else -> viewModel.removeFriendOrRequest(rel.id)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                when {
                                    rel == null || rel.statusEnum == FriendRequestStatus.REJECTED -> "Add Friend"
                                    rel.statusEnum == FriendRequestStatus.ACCEPTED -> "Unfriend"
                                    rel.toUid == viewModel.currentUserId -> "Accept"
                                    else -> "Cancel Req"
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                selectedFriendProfile = null
                                viewModel.startOutgoingCall(
                                    context = context,
                                    conversationId = "dm_${user.userId.take(20)}",
                                    peerName = user.displayName,
                                    participantUids = listOf(user.userId),
                                    callType = CallType.VIDEO
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Video Call")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedFriendProfile = null
                                viewModel.toggleBlockUser(user.userId, !isBlocked)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CallEndRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBlocked) "Unblock" else "Block")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedFriendProfile = null }) { Text("Close") }
            }
        )
    }

    if (showAddByUidDialog) {
        var uidOrName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddByUidDialog = false },
            containerColor = if (isDark) Color(0xFF16092B) else Color.White,
            title = { Text("Add Friend by Name or UID", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uidOrName,
                        onValueChange = { uidOrName = it },
                        label = { Text("Enter Name or Firebase UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val matches = remember(uidOrName, registeredOthers) {
                        val q = uidOrName.trim()
                        if (q.isEmpty()) registeredOthers.take(5)
                        else registeredOthers.filter {
                            it.userId.contains(q, ignoreCase = true) || it.displayName.contains(q, ignoreCase = true)
                        }.take(5)
                    }
                    if (matches.isEmpty()) {
                        Text("No matching registered user found.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        matches.forEach { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.sendFriendRequest(candidate)
                                        showAddByUidDialog = false
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NeonCircleAvatar(name = candidate.displayName, photoUrl = candidate.photoUrl, size = 36.dp, isOnline = candidate.online)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.displayName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text("UID: ${candidate.userId.take(14)}…", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Add", color = palette.primaryNeon, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddByUidDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun RegisteredUserCard(
    user: UserDirectoryEntry,
    relationship: FriendRequest?,
    currentUserId: String,
    isFollowing: Boolean,
    followsMe: Boolean,
    onOpenProfile: () -> Unit,
    onChat: () -> Unit,
    onSendRequest: () -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onToggleFollow: () -> Unit
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current

    Surface(
        color = if (isDark) Color(0xCC140826) else Color.White,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.incomingBorder.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenProfile)
            .testTag("friend_card_${user.userId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NeonCircleAvatar(
                    name = user.displayName,
                    photoUrl = user.photoUrl,
                    size = 48.dp,
                    isOnline = user.online
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (followsMe) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = palette.primaryNeon.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Follows you",
                                    fontSize = 9.sp,
                                    color = palette.primaryNeon,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = user.statusMessage,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "UID: ${user.userId.take(12)}…",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
                IconButton(onClick = onChat) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Message ${user.displayName}", tint = palette.primaryNeon)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val friendLabel = when {
                    relationship == null || relationship.statusEnum == FriendRequestStatus.REJECTED -> "Add Friend"
                    relationship.statusEnum == FriendRequestStatus.ACCEPTED -> "Friends ✓"
                    relationship.toUid == currentUserId -> "Accept Request"
                    else -> "Requested"
                }
                Button(
                    onClick = {
                        when {
                            relationship == null || relationship.statusEnum == FriendRequestStatus.REJECTED -> onSendRequest()
                            relationship.statusEnum == FriendRequestStatus.PENDING && relationship.toUid == currentUserId ->
                                onAcceptRequest(relationship)
                            else -> onOpenProfile()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (relationship?.statusEnum == FriendRequestStatus.ACCEPTED) {
                            OnlineGreen.copy(alpha = 0.22f)
                        } else {
                            palette.primaryNeon
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) {
                    Text(
                        text = friendLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (relationship?.statusEnum == FriendRequestStatus.ACCEPTED) OnlineGreen else Color.White
                    )
                }

                OutlinedButton(
                    onClick = onToggleFollow,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).height(36.dp)
                ) {
                    Text(
                        text = if (isFollowing) "Following" else "Follow",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
