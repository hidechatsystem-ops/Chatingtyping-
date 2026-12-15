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
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.UserDirectoryEntry
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.LocalIsDarkMode
import com.example.ui.theme.OnlineGreen
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Locale

private enum class CallFilter(val label: String) {
    ALL("All"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    MISSED("Missed")
}

@Composable
fun CallsTabContent(
    viewModel: MainViewModel,
    calls: List<CallSession>,
    directory: List<UserDirectoryEntry>,
    blockedUids: List<String>,
    searchQuery: String
) {
    val palette = LocalChatPalette.current
    val isDark = LocalIsDarkMode.current
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(CallFilter.ALL) }
    val directoryMap = remember(directory) { directory.associateBy { it.userId } }
    val friendsToCall = remember(directory, blockedUids, viewModel.currentUserId) {
        directory.filter { it.userId != viewModel.currentUserId && it.userId !in blockedUids }
    }

    val filteredCalls = remember(calls, activeFilter, searchQuery, viewModel.currentUserId) {
        calls.filter { call ->
            val isOutgoing = call.callerId == viewModel.currentUserId
            val isMissed = call.statusEnum == CallStatus.DECLINED ||
                (!isOutgoing && call.durationSeconds == 0L && call.statusEnum == CallStatus.ENDED)
            val matchesFilter = when (activeFilter) {
                CallFilter.ALL -> true
                CallFilter.INCOMING -> !isOutgoing && !isMissed
                CallFilter.OUTGOING -> isOutgoing
                CallFilter.MISSED -> isMissed
            }
            val matchesSearch = searchQuery.isBlank() ||
                call.callerName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Quick Audio & Video Call Launchers
        item(key = "quick_call_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val peer = friendsToCall.firstOrNull()
                        viewModel.startOutgoingCall(
                            context = context,
                            conversationId = "quick_audio_${viewModel.currentUserId.take(24)}",
                            peerName = peer?.displayName ?: "My Love ❤️",
                            participantUids = listOfNotNull(peer?.userId),
                            callType = CallType.AUDIO
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("launch_audio_call_button")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Audio Call", fontWeight = FontWeight.Bold, color = Color.White)
                }
                Button(
                    onClick = {
                        val peer = friendsToCall.firstOrNull()
                        viewModel.startOutgoingCall(
                            context = context,
                            conversationId = "quick_video_${viewModel.currentUserId.take(24)}",
                            peerName = peer?.displayName ?: "My Love ❤️",
                            participantUids = listOfNotNull(peer?.userId),
                            callType = CallType.VIDEO
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Color(0xFF28124D) else Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .border(1.5.dp, palette.primaryNeon, RoundedCornerShape(20.dp))
                        .testTag("launch_video_call_button")
                ) {
                    Icon(
                        Icons.Filled.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (isDark) Color.White else palette.primaryNeon
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Video Call",
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color.White else palette.primaryNeon
                    )
                }
            }
        }

        // Quick Dial Registered Friends
        if (friendsToCall.isNotEmpty()) {
            item(key = "quick_dial_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick Dial Friends",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.primaryNeon,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(friendsToCall.take(10), key = { "dial_${it.userId}" }) { friend ->
                            Surface(
                                color = if (isDark) Color(0xCC16092B) else Color.White,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    palette.incomingBorder.copy(alpha = 0.45f),
                                    RoundedCornerShape(18.dp)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NeonCircleAvatar(
                                        name = friend.displayName,
                                        photoUrl = friend.photoUrl,
                                        size = 36.dp,
                                        isOnline = friend.online
                                    )
                                    Text(
                                        text = friend.displayName.split(" ").firstOrNull() ?: friend.displayName,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = {
                                            viewModel.startOutgoingCall(
                                                context = context,
                                                conversationId = "dm_${friend.userId.take(20)}",
                                                peerName = friend.displayName,
                                                participantUids = listOf(friend.userId),
                                                callType = CallType.AUDIO
                                            )
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = "Audio call ${friend.displayName}", tint = OnlineGreen, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.startOutgoingCall(
                                                context = context,
                                                conversationId = "dm_${friend.userId.take(20)}",
                                                peerName = friend.displayName,
                                                participantUids = listOf(friend.userId),
                                                callType = CallType.VIDEO
                                            )
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.Videocam, contentDescription = "Video call ${friend.displayName}", tint = palette.primaryNeon, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Call History Filters
        item(key = "call_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CallFilter.entries) { filter ->
                    val selected = activeFilter == filter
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
                            text = filter.label,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (filteredCalls.isEmpty()) {
            item(key = "empty_calls") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (activeFilter == CallFilter.ALL) {
                            "No call history yet. Start an Audio or Video call above!"
                        } else {
                            "No ${activeFilter.label.lowercase()} calls found."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredCalls, key = { it.id }) { call ->
                val isOutgoing = call.callerId == viewModel.currentUserId
                val isMissed = call.statusEnum == CallStatus.DECLINED ||
                    (!isOutgoing && call.durationSeconds == 0L && call.statusEnum == CallStatus.ENDED)
                val peerUid = if (isOutgoing) {
                    call.participantUids.firstOrNull { it != viewModel.currentUserId }
                } else {
                    call.callerId
                }
                val peerEntry = peerUid?.let { directoryMap[it] }
                val displayName = if (isOutgoing && peerEntry != null) peerEntry.displayName else call.callerName
                val timeStr = remember(call.createdAt) {
                    call.createdAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
                    } ?: "Recent"
                }
                val durationLabel = if (call.durationSeconds > 0L) {
                    String.format(Locale.US, "%02d:%02d", call.durationSeconds / 60, call.durationSeconds % 60)
                } else {
                    call.statusEnum.name.lowercase().replaceFirstChar { it.uppercase() }
                }

                Surface(
                    color = if (isDark) Color(0xCC140826) else Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, palette.incomingBorder.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeonCircleAvatar(
                            name = displayName,
                            photoUrl = peerEntry?.photoUrl,
                            size = 46.dp,
                            isOnline = peerEntry?.online == true
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                color = if (isMissed) CallEndRed else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        isMissed -> Icons.AutoMirrored.Filled.CallMissed
                                        isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                    },
                                    contentDescription = null,
                                    tint = if (isMissed) CallEndRed else OnlineGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "$timeStr • $durationLabel",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = {
                            viewModel.startOutgoingCall(
                                context = context,
                                conversationId = call.conversationId,
                                peerName = displayName,
                                participantUids = call.participantUids,
                                callType = CallType.AUDIO
                            )
                        }) {
                            Icon(Icons.Filled.Call, contentDescription = "Audio call back", tint = OnlineGreen)
                        }
                        IconButton(onClick = {
                            viewModel.startOutgoingCall(
                                context = context,
                                conversationId = call.conversationId,
                                peerName = displayName,
                                participantUids = call.participantUids,
                                callType = CallType.VIDEO
                            )
                        }) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video call back", tint = palette.primaryNeon)
                        }
                    }
                }
            }
        }
    }
}
