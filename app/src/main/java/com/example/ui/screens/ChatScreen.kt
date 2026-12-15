package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.MessageType
import com.example.ui.components.NeonCircleAvatar
import com.example.ui.components.NeonCosmicBackground
import com.example.ui.theme.BubbleIncomingDark
import com.example.ui.theme.CallEndRed
import com.example.ui.theme.ChatThemePalette
import com.example.ui.theme.CrownGold
import com.example.ui.theme.LocalChatPalette
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.ReadTickCyan
import com.example.ui.theme.TextMutedPlum
import com.example.ui.theme.TextSecondaryLavender
import com.example.ui.viewmodel.AppRoute
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private sealed interface PendingDeleteAction {
    data class SingleForMe(val message: ChatMessage) : PendingDeleteAction
    data class SingleForEveryone(val message: ChatMessage) : PendingDeleteAction
    data class SingleForever(val message: ChatMessage) : PendingDeleteAction
    data class BatchChoice(val messages: List<ChatMessage>) : PendingDeleteAction
    data class BatchForMe(val messages: List<ChatMessage>) : PendingDeleteAction
    data class BatchForEveryone(val messages: List<ChatMessage>) : PendingDeleteAction
}

@Composable
fun ChatScreen(
    conversationId: String,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val liveConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteMessageIds.collectAsStateWithLifecycle()
    val pendingScrollId by viewModel.pendingScrollToMessageId.collectAsStateWithLifecycle()

    val conversation = remember(liveConversation, conversationsState, conversationId) {
        liveConversation
            ?: (conversationsState as? UiState.Success)?.data?.firstOrNull { it.id == conversationId }
            ?: Conversation(
                id = conversationId,
                title = "My Love ❤️",
                memberUids = listOf(viewModel.currentUserId),
                adminUid = viewModel.currentUserId
            )
    }
    val peerIsTyping = remember(conversation.typingUid, viewModel.currentUserId) {
        !conversation.typingUid.isNullOrBlank() && conversation.typingUid != viewModel.currentUserId
    }

    val effectivePalette = remember(conversation.themeOverride, LocalChatPalette.current) {
        if (!conversation.themeOverride.isNullOrBlank()) {
            ChatThemePalette.fromKey(conversation.themeOverride)
        } else {
            null
        }
    }
    val palette = effectivePalette ?: LocalChatPalette.current

    var inputText by remember { mutableStateOf("") }
    var showAttachmentPopup by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showGiftDialog by remember { mutableStateOf(false) }
    var showStickerDialog by remember { mutableStateOf(false) }
    var showDrawingDialog by remember { mutableStateOf(false) }
    var showLiveLocationDialog by remember { mutableStateOf(false) }
    var selectedMessageForAction by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteAction by remember { mutableStateOf<PendingDeleteAction?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingLiveLocationMinutes by remember { mutableStateOf<Int?>(null) }

    BackHandler {
        if (selectedMessageIds.isNotEmpty()) {
            selectedMessageIds = emptySet()
        } else {
            viewModel.navigateBack()
        }
    }

    LaunchedEffect(editingMessage) {
        if (editingMessage != null) {
            inputText = editingMessage?.text ?: ""
        }
    }

    // --- Real Android Launchers for All Attachments ---
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val b64 = encodeThumbnailBase64(context, uri)
            val name = queryDisplayName(context, uri) ?: "Neon Photo.jpg"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = name,
                messageType = MessageType.PHOTO,
                attachmentTitle = name,
                attachmentSubtitle = "HD Photo",
                attachmentData = b64
            )
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Neon Video.mp4"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = name,
                messageType = MessageType.VIDEO,
                attachmentTitle = name,
                attachmentSubtitle = "HD Video Attachment"
            )
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Voice_Note.m4a"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = name,
                messageType = MessageType.AUDIO,
                attachmentTitle = name,
                attachmentSubtitle = "Audio Clip"
            )
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Document.pdf"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = name,
                messageType = MessageType.DOCUMENT,
                attachmentTitle = name,
                attachmentSubtitle = "Document File"
            )
        }
    }

    val fileManagerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "Shared_File"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = name,
                messageType = MessageType.FILE,
                attachmentTitle = name,
                attachmentSubtitle = "File Manager Attachment"
            )
        }
    }

    val contactPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null) {
            val contactName = queryContactName(context, uri) ?: "Shared Contact"
            viewModel.sendChatMessage(
                conversation = conversation,
                text = contactName,
                messageType = MessageType.CONTACT,
                attachmentTitle = contactName,
                attachmentSubtitle = "Contact Card"
            )
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val b64 = encodeThumbnailBase64(context, uri)
            viewModel.sendChatMessage(
                conversation = conversation,
                text = "Camera Photo",
                messageType = MessageType.CAMERA,
                attachmentTitle = "Camera Capture",
                attachmentSubtitle = "Captured live",
                attachmentData = b64
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempImageUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            viewModel.showToast("Camera permission is needed to snap a photo")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val liveMins = pendingLiveLocationMinutes
            pendingLiveLocationMinutes = null
            fetchCurrentLocationAndSend(context) { lat, lng ->
                if (liveMins != null) {
                    viewModel.sendChatMessage(
                        conversation = conversation,
                        text = "Live Location ($liveMins min)",
                        messageType = MessageType.LIVE_LOCATION,
                        attachmentTitle = "Live Location Active • ${liveMins}m",
                        attachmentSubtitle = String.format(Locale.US, "%.5f, %.5f", lat, lng),
                        latitude = lat,
                        longitude = lng
                    )
                } else {
                    viewModel.sendChatMessage(
                        conversation = conversation,
                        text = "Shared Location",
                        messageType = MessageType.LOCATION,
                        attachmentTitle = "Current GPS Location",
                        attachmentSubtitle = String.format(Locale.US, "%.5f, %.5f", lat, lng),
                        latitude = lat,
                        longitude = lng
                    )
                }
            }
        } else {
            viewModel.showToast("Location permission declined")
        }
    }

    val listState = rememberLazyListState()
    val messageList = (messagesState as? UiState.Success)?.data ?: emptyList()

    fun jumpToMessage(targetId: String?) {
        if (targetId.isNullOrBlank()) return
        val idx = messageList.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(idx + 1)
                highlightedMessageId = targetId
                delay(1800L)
                if (highlightedMessageId == targetId) {
                    highlightedMessageId = null
                }
            }
        } else {
            viewModel.showToast("Original message is no longer available")
        }
    }

    LaunchedEffect(pendingScrollId, messageList) {
        val target = pendingScrollId
        if (!target.isNullOrBlank() && messageList.isNotEmpty()) {
            val idx = messageList.indexOfFirst { it.id == target }
            if (idx >= 0) {
                listState.animateScrollToItem(idx + 1)
                highlightedMessageId = target
                viewModel.clearPendingScrollToMessage()
                delay(1800L)
                if (highlightedMessageId == target) {
                    highlightedMessageId = null
                }
            }
        }
    }

    LaunchedEffect(conversationId, messageList.size) {
        if (messageList.isNotEmpty()) {
            if (pendingScrollId == null) {
                listState.animateScrollToItem(messageList.lastIndex + 1)
            }
            val unread = messageList.filter { it.senderId != viewModel.currentUserId && viewModel.currentUserId !in it.readBy }
            if (unread.isNotEmpty() || (conversation.unreadCounts?.get(viewModel.currentUserId) ?: 0L) > 0L) {
                viewModel.markConversationRead(conversationId, unread)
            }
        } else if ((conversation.unreadCounts?.get(viewModel.currentUserId) ?: 0L) > 0L) {
            viewModel.markConversationRead(conversationId, emptyList())
        }
    }

    NeonCosmicBackground(showHearts = true, palette = palette) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // --- Top Chat Header or Multi-Select Contextual Bar ---
                if (selectedMessageIds.isNotEmpty()) {
                    val selectedMsgs = remember(messageList, selectedMessageIds) {
                        messageList.filter { it.id in selectedMessageIds }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xEE180A2E))
                            .border(1.dp, palette.secondaryNeon.copy(alpha = 0.45f))
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("multi_select_action_bar"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedMessageIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Exit selection", tint = Color.White)
                        }
                        Text(
                            text = "${selectedMsgs.size} selected",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val combined = selectedMsgs.filter { !it.deleted }.joinToString("\n") {
                                it.text.ifBlank { it.attachmentTitle ?: "" }
                            }.trim()
                            if (combined.isNotBlank()) {
                                clipboard.setText(AnnotatedString(combined))
                                viewModel.showToast("Message copied")
                            }
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy selected", tint = palette.secondaryNeon)
                        }
                        IconButton(onClick = {
                            viewModel.favoriteMessagesBatch(conversation, selectedMsgs)
                            selectedMessageIds = emptySet()
                        }) {
                            Icon(Icons.Filled.Star, contentDescription = "Favorite selected", tint = CrownGold)
                        }
                        IconButton(onClick = {
                            if (selectedMsgs.isNotEmpty()) {
                                pendingDeleteAction = PendingDeleteAction.BatchChoice(selectedMsgs)
                            }
                        }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete selected", tint = CallEndRed)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xD9080312))
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.navigateBack() },
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }

                        NeonCircleAvatar(
                            name = conversation.title,
                            photoUrl = null,
                            size = 44.dp,
                            isOnline = true,
                            ringColor = palette.secondaryNeon,
                            emojiFallback = conversation.avatarEmoji
                        )

                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conversation.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = when {
                                        peerIsTyping -> "typing…"
                                        conversation.groupChat -> "Group • ${conversation.memberUids.size} online"
                                        else -> "Online"
                                    },
                                    color = if (peerIsTyping) palette.secondaryNeon else OnlineGreen,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                if (conversation.disappearingHours > 0L) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Filled.Timer, contentDescription = null, tint = palette.secondaryNeon, modifier = Modifier.size(13.dp))
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                viewModel.startOutgoingCall(
                                    context = context,
                                    conversationId = conversation.id,
                                    peerName = conversation.title,
                                    participantUids = conversation.memberUids,
                                    callType = if (conversation.groupChat) CallType.GROUP_VIDEO else CallType.VIDEO
                                )
                            },
                            modifier = Modifier.testTag("chat_video_call_button")
                        ) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Start Video Call", tint = palette.secondaryNeon)
                        }

                        IconButton(
                            onClick = {
                                viewModel.startOutgoingCall(
                                    context = context,
                                    conversationId = conversation.id,
                                    peerName = conversation.title,
                                    participantUids = conversation.memberUids,
                                    callType = if (conversation.groupChat) CallType.GROUP_AUDIO else CallType.AUDIO
                                )
                            },
                            modifier = Modifier.testTag("chat_audio_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = "Start Audio Call", tint = palette.secondaryNeon)
                        }

                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Chat options", tint = Color.White)
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = Color(0xFF1A0B33)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Starred Messages ⭐", color = CrownGold, fontWeight = FontWeight.SemiBold) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.navigateTo(AppRoute.StarredMessages)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Ask chatingtypingAI ✨", color = palette.secondaryNeon, fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.navigateTo(AppRoute.AiChat)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Disappearing: 24h", color = Color.White) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setConversationDisappearing(conversation.id, 24L)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Disappearing: Off", color = Color.White) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.setConversationDisappearing(conversation.id, 0L)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Future Features Hub", color = Color.White) },
                                    onClick = {
                                        showMoreMenu = false
                                        viewModel.navigateTo(AppRoute.FutureFeatures)
                                    }
                                )
                            }
                        }
                    }
                }

                // --- Pinned Message Banner ---
                AnimatedVisibility(
                    visible = !conversation.pinnedMessageId.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        color = Color(0xE0170A2D),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, palette.secondaryNeon.copy(alpha = 0.55f))
                            .clickable { jumpToMessage(conversation.pinnedMessageId) }
                            .testTag("pinned_message_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned message",
                                tint = palette.secondaryNeon,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pinned • ${conversation.pinnedMessageSenderName ?: "Message"}",
                                    color = palette.secondaryNeon,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = conversation.pinnedMessageText ?: "",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { viewModel.unpinMessage(conversation.id) },
                                modifier = Modifier.size(32.dp).testTag("unpin_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Unpin message",
                                    tint = TextSecondaryLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // --- Messages Timeline ---
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (messagesState) {
                        is UiState.Loading -> {
                            CircularProgressIndicator(
                                color = palette.secondaryNeon,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                        is UiState.Error -> {
                            Text(
                                text = (messagesState as UiState.Error).message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.align(Alignment.Center).padding(20.dp)
                            )
                        }
                        is UiState.Success -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Surface(
                                            color = Color(0xCC1B0D36),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.border(
                                                1.dp,
                                                palette.secondaryNeon.copy(alpha = 0.65f),
                                                RoundedCornerShape(16.dp)
                                            )
                                        ) {
                                            Text(
                                                text = "Today",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                if (messageList.isEmpty()) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Say Hey! 😊 or tap the attachment icon below",
                                                color = TextSecondaryLavender,
                                                fontSize = 13.sp
                                            )
                                        }
                                    }
                                }

                                items(messageList, key = { it.id }) { msg ->
                                    val isMine = msg.senderId == viewModel.currentUserId
                                    val isBubbleSelected = selectedMessageForAction?.id == msg.id ||
                                        msg.id in selectedMessageIds ||
                                        highlightedMessageId == msg.id
                                    ChatBubbleRow(
                                        message = msg,
                                        isMine = isMine,
                                        isSelected = isBubbleSelected,
                                        isMultiSelected = msg.id in selectedMessageIds,
                                        isFavorite = msg.id in favoriteIds,
                                        palette = palette,
                                        contactName = conversation.title,
                                        onClick = {
                                            if (selectedMessageIds.isNotEmpty()) {
                                                selectedMessageIds = if (msg.id in selectedMessageIds) {
                                                    selectedMessageIds - msg.id
                                                } else {
                                                    selectedMessageIds + msg.id
                                                }
                                            }
                                        },
                                        onLongPress = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (selectedMessageIds.isNotEmpty()) {
                                                selectedMessageIds = if (msg.id in selectedMessageIds) {
                                                    selectedMessageIds - msg.id
                                                } else {
                                                    selectedMessageIds + msg.id
                                                }
                                            } else {
                                                selectedMessageForAction = msg
                                            }
                                        },
                                        onReplyClick = { jumpToMessage(msg.replyToMessageId) },
                                        onVotePoll = { idx -> viewModel.votePoll(conversation.id, msg, idx) }
                                    )
                                }
                            }
                        }
                    }

                    // --- Floating Animated Attachment Popup ---
                    AnimatedAttachmentPopup(
                        visible = showAttachmentPopup,
                        onActionSelected = { action ->
                            showAttachmentPopup = false
                            when (action) {
                                AttachmentAction.PHOTO -> photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                AttachmentAction.VIDEO -> videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                AttachmentAction.AUDIO -> audioPicker.launch("audio/*")
                                AttachmentAction.DOCUMENT -> documentPicker.launch(arrayOf("application/pdf", "text/*", "application/*"))
                                AttachmentAction.LOCATION -> {
                                    pendingLiveLocationMinutes = null
                                    locationPermissionLauncher.launch(
                                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                    )
                                }
                                AttachmentAction.LIVE_LOCATION -> showLiveLocationDialog = true
                                AttachmentAction.CONTACT -> contactPicker.launch(null)
                                AttachmentAction.POLL -> showPollDialog = true
                                AttachmentAction.GIFT -> showGiftDialog = true
                                AttachmentAction.STICKER -> showStickerDialog = true
                                AttachmentAction.CAMERA -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                AttachmentAction.DRAW -> showDrawingDialog = true
                                AttachmentAction.FILE_MANAGER -> fileManagerPicker.launch(arrayOf("*/*"))
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                // --- Reply / Edit Active Strip ---
                if (replyingTo != null || editingMessage != null) {
                    Surface(
                        color = Color(0xDD1A0B33),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, palette.secondaryNeon.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (editingMessage != null) "Editing message" else "Replying to ${replyingTo?.senderName}",
                                    color = palette.secondaryNeon,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                val replyPreviewText = when (replyingTo?.typeEnum) {
                                    MessageType.PHOTO, MessageType.CAMERA -> "📷 ${replyingTo?.attachmentTitle ?: "Photo"}"
                                    MessageType.VIDEO -> "🎥 ${replyingTo?.attachmentTitle ?: "Video"}"
                                    MessageType.AUDIO -> "🎧 ${replyingTo?.attachmentTitle ?: "Audio"}"
                                    MessageType.DOCUMENT, MessageType.FILE -> "📄 ${replyingTo?.attachmentTitle ?: "Document"}"
                                    else -> replyingTo?.text ?: ""
                                }
                                Text(
                                    text = editingMessage?.text ?: replyPreviewText,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                viewModel.startReplyTo(null)
                                viewModel.startEditing(null)
                                inputText = ""
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // --- Bottom Input Bar (Reference Image 1) ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xD907020F))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Left 4-square grid button
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B0C36))
                            .border(1.5.dp, palette.secondaryNeon, CircleShape)
                            .clickable { viewModel.navigateTo(AppRoute.FutureFeatures) }
                            .testTag("chat_grid_features_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.GridView, contentDescription = "Future features", tint = palette.secondaryNeon, modifier = Modifier.size(22.dp))
                    }

                    // Center glowing pill input
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0xCC120724))
                            .border(
                                1.5.dp,
                                Brush.horizontalGradient(listOf(palette.primaryNeon, palette.secondaryNeon)),
                                RoundedCornerShape(26.dp)
                            )
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showStickerDialog = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.SentimentSatisfiedAlt, contentDescription = "Stickers", tint = Color.White, modifier = Modifier.size(22.dp))
                        }

                        Box(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            if (inputText.isEmpty()) {
                                Text("Type a message…", color = TextMutedPlum, fontSize = 15.sp)
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = {
                                    inputText = it
                                    viewModel.onChatInputChanged(conversation.id, it)
                                },
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                cursorBrush = SolidColor(palette.secondaryNeon),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_message_input")
                            )
                        }

                        // Glowing Attachment Button (toggles AnimatedAttachmentPopup)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (showAttachmentPopup) palette.primaryNeon else Color(0xFF28124D))
                                .border(1.5.dp, Color.White.copy(alpha = if (showAttachmentPopup) 0.9f else 0.5f), CircleShape)
                                .clickable { showAttachmentPopup = !showAttachmentPopup }
                                .testTag("chat_attachment_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = "Attachments",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Right glowing Send button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(palette.secondaryNeon, palette.primaryNeon))
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            .clickable {
                                val text = inputText.trim()
                                if (text.isNotEmpty()) {
                                    viewModel.sendChatMessage(conversation, text)
                                    inputText = ""
                                }
                            }
                            .testTag("chat_send_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }

    if (showPollDialog) {
        PollCreatorDialog(
            onDismiss = { showPollDialog = false },
            onCreate = { q, opts ->
                showPollDialog = false
                viewModel.sendChatMessage(
                    conversation = conversation,
                    text = q,
                    messageType = MessageType.POLL,
                    pollQuestion = q,
                    pollOptions = opts
                )
            }
        )
    }

    if (showGiftDialog) {
        GiftPickerDialog(
            onDismiss = { showGiftDialog = false },
            onSelectGift = { title, sub ->
                showGiftDialog = false
                viewModel.sendChatMessage(
                    conversation = conversation,
                    text = title,
                    messageType = MessageType.GIFT,
                    attachmentTitle = title,
                    attachmentSubtitle = sub
                )
            }
        )
    }

    if (showStickerDialog) {
        StickerPickerDialog(
            onDismiss = { showStickerDialog = false },
            onSelectSticker = { sticker ->
                showStickerDialog = false
                viewModel.sendChatMessage(
                    conversation = conversation,
                    text = sticker,
                    messageType = MessageType.STICKER
                )
            }
        )
    }

    if (showDrawingDialog) {
        DrawingPadDialog(
            onDismiss = { showDrawingDialog = false },
            onSendDrawing = { b64 ->
                showDrawingDialog = false
                viewModel.sendChatMessage(
                    conversation = conversation,
                    text = "Neon Drawing",
                    messageType = MessageType.DRAW,
                    attachmentTitle = "Neon Sketch",
                    attachmentData = b64
                )
            }
        )
    }

    if (showLiveLocationDialog) {
        LiveLocationDialog(
            onDismiss = { showLiveLocationDialog = false },
            onShare = { mins ->
                showLiveLocationDialog = false
                pendingLiveLocationMinutes = mins
                locationPermissionLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }
        )
    }

    selectedMessageForAction?.let { msg ->
        val isMine = msg.senderId == viewModel.currentUserId
        MessageActionSheet(
            message = msg,
            isMine = isMine,
            isPinned = conversation.pinnedMessageId == msg.id,
            isFavorite = msg.id in favoriteIds,
            onDismiss = { selectedMessageForAction = null },
            onReact = { emoji ->
                selectedMessageForAction = null
                viewModel.toggleReaction(conversation.id, msg, emoji)
            },
            onCopy = {
                selectedMessageForAction = null
                val copyText = msg.text.ifBlank { msg.attachmentTitle ?: "" }
                clipboard.setText(AnnotatedString(copyText))
                viewModel.showToast("Message copied")
            },
            onEdit = {
                selectedMessageForAction = null
                viewModel.startEditing(msg)
            },
            onReply = {
                selectedMessageForAction = null
                viewModel.startReplyTo(msg)
            },
            onPinToggle = {
                selectedMessageForAction = null
                if (conversation.pinnedMessageId == msg.id) {
                    viewModel.unpinMessage(conversation.id)
                } else {
                    viewModel.pinMessage(conversation.id, msg)
                }
            },
            onFavoriteToggle = {
                selectedMessageForAction = null
                viewModel.toggleFavorite(conversation, msg)
            },
            onSelectMultiple = {
                selectedMessageForAction = null
                selectedMessageIds = setOf(msg.id)
            },
            onDeleteForMe = {
                selectedMessageForAction = null
                pendingDeleteAction = PendingDeleteAction.SingleForMe(msg)
            },
            onDeleteForEveryone = {
                selectedMessageForAction = null
                pendingDeleteAction = PendingDeleteAction.SingleForEveryone(msg)
            },
            onDeleteForever = {
                selectedMessageForAction = null
                pendingDeleteAction = PendingDeleteAction.SingleForever(msg)
            }
        )
    }

    // --- Deletion Confirmation Dialogs ---
    when (val action = pendingDeleteAction) {
        is PendingDeleteAction.SingleForMe -> {
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete for Me", fontWeight = FontWeight.Bold) },
                text = { Text("Delete this message only from your chat?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteMessageForMe(conversation.id, action.message.id)
                            pendingDeleteAction = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                        modifier = Modifier.testTag("confirm_delete_for_me")
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        is PendingDeleteAction.SingleForEveryone -> {
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete for Everyone", fontWeight = FontWeight.Bold) },
                text = { Text("Delete this message for everyone?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteMessageForEveryone(conversation, action.message)
                            pendingDeleteAction = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CallEndRed),
                        modifier = Modifier.testTag("confirm_delete_for_everyone")
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        is PendingDeleteAction.SingleForever -> {
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete Forever?", fontWeight = FontWeight.Bold) },
                text = {
                    Text("Permanent deletion cannot be undone. This will permanently delete the message and any associated media from this chat and all synchronized devices.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteMessageForever(conversation, action.message)
                            pendingDeleteAction = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        modifier = Modifier.testTag("confirm_delete_forever")
                    ) { Text("Delete Forever") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        is PendingDeleteAction.BatchChoice -> {
            val canDeleteForEveryone = action.messages.all {
                it.senderId == viewModel.currentUserId && !it.deleted
            }
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete ${action.messages.size} Message(s)", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Choose how to delete the selected messages:")
                        Button(
                            onClick = { pendingDeleteAction = PendingDeleteAction.BatchForMe(action.messages) },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Delete for Me") }
                        if (canDeleteForEveryone) {
                            Button(
                                onClick = { pendingDeleteAction = PendingDeleteAction.BatchForEveryone(action.messages) },
                                colors = ButtonDefaults.buttonColors(containerColor = CallEndRed),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Delete for Everyone") }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        is PendingDeleteAction.BatchForMe -> {
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete for Me", fontWeight = FontWeight.Bold) },
                text = { Text("Delete this message only from your chat?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteMessagesForMeBatch(conversation.id, action.messages)
                            selectedMessageIds = emptySet()
                            pendingDeleteAction = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryNeon)
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        is PendingDeleteAction.BatchForEveryone -> {
            AlertDialog(
                onDismissRequest = { pendingDeleteAction = null },
                containerColor = Color(0xFF16092B),
                titleContentColor = Color.White,
                textContentColor = TextSecondaryLavender,
                title = { Text("Delete for Everyone", fontWeight = FontWeight.Bold) },
                text = { Text("Delete this message for everyone?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteMessagesForEveryoneBatch(conversation, action.messages)
                            selectedMessageIds = emptySet()
                            pendingDeleteAction = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CallEndRed)
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteAction = null }) { Text("Cancel") }
                }
            )
        }
        null -> Unit
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    isSelected: Boolean,
    isMultiSelected: Boolean,
    isFavorite: Boolean,
    palette: ChatThemePalette,
    contactName: String,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onReplyClick: () -> Unit,
    onVotePoll: (Int) -> Unit
) {
    val timeStr = remember(message.createdAt) {
        val d = message.createdAt?.toDate()
        if (d != null) SimpleDateFormat("h:mm a", Locale.getDefault()).format(d) else "Now"
    }

    val rowBg = if (isSelected) palette.primaryNeon.copy(alpha = 0.22f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(rowBg)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (isMultiSelected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Selected",
                tint = palette.secondaryNeon,
                modifier = Modifier.size(18.dp).padding(end = 4.dp)
            )
        }

        if (!isMine) {
            NeonCircleAvatar(
                name = message.senderName.ifBlank { contactName },
                photoUrl = null,
                size = 34.dp,
                ringColor = palette.secondaryNeon
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
            if (message.typeEnum == MessageType.STICKER && !message.deleted) {
                Text(
                    text = message.text,
                    fontSize = 54.sp,
                    modifier = Modifier
                        .combinedClickable(onClick = onClick, onLongClick = onLongPress)
                        .padding(4.dp)
                )
            } else {
                val bubbleShape = if (isMine) {
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
                } else {
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
                }

                val activeBorderWidth = if (isSelected) 2.dp else 1.2.dp
                val activeBorderColor = if (isSelected) Color.White else if (isMine) palette.secondaryNeon.copy(alpha = 0.75f) else palette.incomingBorder

                val bubbleModifier = if (isMine) {
                    Modifier
                        .widthIn(max = 285.dp)
                        .clip(bubbleShape)
                        .background(Brush.horizontalGradient(listOf(palette.outgoingStart, palette.outgoingEnd)))
                        .border(activeBorderWidth, activeBorderColor, bubbleShape)
                } else {
                    Modifier
                        .widthIn(max = 285.dp)
                        .clip(bubbleShape)
                        .background(BubbleIncomingDark)
                        .border(activeBorderWidth, activeBorderColor, bubbleShape)
                }

                Column(
                    modifier = bubbleModifier
                        .combinedClickable(onClick = onClick, onLongClick = onLongPress)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("chat_bubble_${message.id}")
                ) {
                    if (!message.replyToText.isNullOrBlank() && !message.deleted) {
                        Surface(
                            color = Color(0x44000000),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .border(0.8.dp, palette.secondaryNeon.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable(onClick = onReplyClick)
                                .testTag("quoted_reply_${message.id}")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Text(
                                    text = message.replyToSenderName ?: "Reply",
                                    color = palette.secondaryNeon,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = message.replyToText,
                                    color = TextSecondaryLavender,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (message.deleted) {
                        Text(
                            text = "This message was deleted",
                            color = TextSecondaryLavender,
                            fontStyle = FontStyle.Italic,
                            fontSize = 14.sp
                        )
                    } else {
                        BubbleMediaContent(message = message, palette = palette, onVotePoll = onVotePoll)
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isFavorite && !message.deleted) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Favorited message",
                                tint = CrownGold,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (message.edited && !message.deleted) {
                            Text("edited", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
                        }
                        Text(
                            text = timeStr,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 10.sp
                        )
                        if (isMine && !message.deleted) {
                            val isSeen = message.readBy.size > 1 || message.memberUids.size <= 1
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = if (isSeen) "Seen" else "Delivered",
                                tint = if (isSeen) ReadTickCyan else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Reaction pills
            val reactionsMap = message.reactions.orEmpty()
            if (reactionsMap.isNotEmpty() && !message.deleted) {
                Surface(
                    color = Color(0xEE1D0D38),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .border(1.dp, palette.secondaryNeon.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = reactionsMap.values.distinct().joinToString(" ") + " ${reactionsMap.size}",
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BubbleMediaContent(
    message: ChatMessage,
    palette: ChatThemePalette,
    onVotePoll: (Int) -> Unit
) {
    when (message.typeEnum) {
        MessageType.PHOTO, MessageType.CAMERA, MessageType.DRAW -> {
            val bmp = remember(message.attachmentData) {
                message.attachmentData?.let { decodeBase64Bitmap(it) }
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = message.attachmentTitle ?: "Image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(message.text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        MessageType.POLL -> {
            Text(message.pollQuestion ?: message.text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            val opts = message.pollOptions.orEmpty()
            val votes = message.pollVotes.orEmpty()
            val totalVotes = votes.size.coerceAtLeast(1)
            opts.forEachIndexed { idx, opt ->
                val count = votes.values.count { it == idx.toLong() }
                val ratio = count / totalVotes.toFloat()
                Surface(
                    color = Color(0x44000000),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clickable { onVotePoll(idx) }
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(opt, color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("$count", color = palette.secondaryNeon, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            color = palette.secondaryNeon,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                        )
                    }
                }
            }
        }
        MessageType.LOCATION, MessageType.LIVE_LOCATION -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = if (message.typeEnum == MessageType.LIVE_LOCATION) OnlineGreen else palette.secondaryNeon,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(message.attachmentTitle ?: "Location", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(message.attachmentSubtitle ?: "", color = TextSecondaryLavender, fontSize = 12.sp)
                }
            }
        }
        MessageType.VIDEO -> AttachmentBadgeRow(Icons.Filled.PlayCircleFilled, message.attachmentTitle ?: "Video", message.attachmentSubtitle ?: "Tap to play")
        MessageType.AUDIO -> AttachmentBadgeRow(Icons.Filled.Headphones, message.attachmentTitle ?: "Audio", message.attachmentSubtitle ?: "Audio Clip")
        MessageType.DOCUMENT, MessageType.FILE -> AttachmentBadgeRow(Icons.Filled.Description, message.attachmentTitle ?: "File", message.attachmentSubtitle ?: "Document")
        MessageType.CONTACT -> AttachmentBadgeRow(Icons.Filled.Person, message.attachmentTitle ?: "Contact", message.attachmentSubtitle ?: "Contact Card")
        MessageType.GIFT -> {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(message.attachmentTitle ?: "🎁 3D Gift", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                if (!message.attachmentSubtitle.isNullOrBlank()) {
                    Text(message.attachmentSubtitle, color = Color(0xFFFFD54F), fontSize = 12.sp)
                }
            }
        }
        else -> Text(message.text, color = Color.White, fontSize = 15.sp)
    }
}

@Composable
private fun AttachmentBadgeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = TextSecondaryLavender, fontSize = 11.sp)
        }
    }
}

// --- Media & Hardware Helpers ---

private fun createTempImageUri(context: Context): Uri {
    val file = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

private fun encodeThumbnailBase64(context: Context, uri: Uri): String? {
    return try {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(stream)
        stream.close()
        original ?: return null
        val maxDim = 420
        val ratio = minOf(maxDim / original.width.toFloat(), maxDim / original.height.toFloat(), 1f)
        val scaled = Bitmap.createScaledBitmap(
            original,
            (original.width * ratio).toInt().coerceAtLeast(1),
            (original.height * ratio).toInt().coerceAtLeast(1),
            true
        )
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

private fun decodeBase64Bitmap(b64: String): Bitmap? {
    return try {
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}

private fun queryContactName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }
}

@SuppressLint("MissingPermission")
private fun fetchCurrentLocationAndSend(context: Context, onLocation: (Double, Double) -> Unit) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    client.lastLocation
        .addOnSuccessListener { loc ->
            if (loc != null) {
                onLocation(loc.latitude, loc.longitude)
            } else {
                onLocation(28.6139, 77.2090)
            }
        }
        .addOnFailureListener {
            onLocation(28.6139, 77.2090)
        }
}
