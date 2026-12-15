package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ChatingTypingAiService
import com.example.data.firebase.ChatingTypingRepository
import com.example.data.model.AiChatMessage
import com.example.data.model.CallSession
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.CloudBackup
import com.example.data.model.Conversation
import com.example.data.model.FavoriteMessage
import com.example.data.model.FollowEdge
import com.example.data.model.FriendRequest
import com.example.data.model.MessageType
import com.example.data.model.StoryItem
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateProfile
import com.example.webrtc.WebRtcCallEngine
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.webrtc.VideoTrack
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AppRoute {
    data object Home : AppRoute
    data class Chat(val conversationId: String) : AppRoute
    data object AiChat : AppRoute
    data class AudioCall(val callId: String, val peerName: String, val isGroup: Boolean = false) : AppRoute
    data class VideoCall(val callId: String, val peerName: String, val isGroup: Boolean = false) : AppRoute
    data object FutureFeatures : AppRoute
    data object Profile : AppRoute
    data object StarredMessages : AppRoute
}

class MainViewModel(
    private val repository: ChatingTypingRepository,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    companion object {
        private const val TAG = "MainViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _routeStack = MutableStateFlow<List<AppRoute>>(listOf(AppRoute.Home))
    val currentRoute: StateFlow<AppRoute> = _routeStack
        .map { it.lastOrNull() ?: AppRoute.Home }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppRoute.Home)

    private val _selectedHomeTab = MutableStateFlow(0)
    val selectedHomeTab: StateFlow<Int> = _selectedHomeTab.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    // Profile, Directory, Conversations, Stories, Calls, Backups
    val userProfile: StateFlow<UserPrivateProfile?> = repository.observePrivateProfile(currentUserId)
        .catch { e -> unwrapAndLog("userProfile", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val directoryUsers: StateFlow<List<UserDirectoryEntry>> = repository.observeDirectory()
        .catch { e -> unwrapAndLog("directory", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { e ->
            val msg = unwrapErrorMessage(e) ?: "Failed to load chats"
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val stories: StateFlow<List<StoryItem>> = repository.observeStories(currentUserId)
        .catch { e -> unwrapAndLog("stories", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val callHistory: StateFlow<List<CallSession>> = repository.observeCalls(currentUserId)
        .catch { e -> unwrapAndLog("calls", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val backups: StateFlow<List<CloudBackup>> = repository.observeBackups(currentUserId)
        .catch { e -> unwrapAndLog("backups", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val friendRequests: StateFlow<List<FriendRequest>> = repository.observeFriendRequests(currentUserId)
        .catch { e -> unwrapAndLog("friendRequests", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val follows: StateFlow<List<FollowEdge>> = repository.observeFollows(currentUserId)
        .catch { e -> unwrapAndLog("follows", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val favorites: StateFlow<List<FavoriteMessage>> = repository.observeFavorites(currentUserId)
        .catch { e -> unwrapAndLog("favorites", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val favoriteMessageIds: StateFlow<Set<String>> = favorites
        .map { list -> list.map { it.messageId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val deletedForMeIds: StateFlow<Set<String>> = repository.observeDeletedMessageIds(currentUserId)
        .catch { e -> unwrapAndLog("deletedForMeIds", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    private val _pendingScrollToMessageId = MutableStateFlow<String?>(null)
    val pendingScrollToMessageId: StateFlow<String?> = _pendingScrollToMessageId.asStateFlow()

    // Active chat state
    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()
    private val _messages = MutableStateFlow<UiState<List<ChatMessage>>>(UiState.Loading)
    val messagesState: StateFlow<UiState<List<ChatMessage>>> = combine(_messages, deletedForMeIds) { state, hiddenIds ->
        when (state) {
            is UiState.Success -> UiState.Success(state.data.filter { it.id !in hiddenIds })
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
    private var messagesJob: Job? = null
    private var conversationJob: Job? = null
    private var typingResetJob: Job? = null

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    // chatingtypingAI State
    private val aiService by lazy { ChatingTypingAiService() }
    private val _activeAiSessionId = MutableStateFlow("default")
    private val _allAiMessages: StateFlow<List<AiChatMessage>> = repository.observeAiMessages(currentUserId)
        .catch { e -> unwrapAndLog("aiMessages", e) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val aiMessages: StateFlow<List<AiChatMessage>> = combine(_allAiMessages, _activeAiSessionId) { all, sessionId ->
        val filtered = all.filter { it.conversationSessionId == sessionId }
        if (filtered.isNotEmpty() || sessionId != "default") {
            filtered
        } else {
            val latestSession = all.lastOrNull()?.conversationSessionId
            if (latestSession != null) all.filter { it.conversationSessionId == latestSession } else emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _isAiGenerating = MutableStateFlow(false)
    val isAiGenerating: StateFlow<Boolean> = _isAiGenerating.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private var aiJob: Job? = null

    // Active WebRTC Call State
    private var callEngine: WebRtcCallEngine? = null
    private var callSessionJob: Job? = null
    private var iceCandidatesJob: Job? = null
    private var callTimerJob: Job? = null
    private val processedIceIds = mutableSetOf<String>()

    private val _activeCallSession = MutableStateFlow<CallSession?>(null)
    val activeCallSession: StateFlow<CallSession?> = _activeCallSession.asStateFlow()

    private val _callElapsedSeconds = MutableStateFlow(0L)
    val callElapsedSeconds: StateFlow<Long> = _callElapsedSeconds.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _callAudioLevels = MutableStateFlow(List(24) { 0.14f })
    val callAudioLevels: StateFlow<List<Float>> = _callAudioLevels.asStateFlow()

    private val _callIceState = MutableStateFlow("CONNECTING")
    val callIceState: StateFlow<String> = _callIceState.asStateFlow()

    private val _isCallMuted = MutableStateFlow(false)
    val isCallMuted: StateFlow<Boolean> = _isCallMuted.asStateFlow()

    private val _isCallSpeaker = MutableStateFlow(false)
    val isCallSpeaker: StateFlow<Boolean> = _isCallSpeaker.asStateFlow()

    private val _isCallCameraOff = MutableStateFlow(false)
    val isCallCameraOff: StateFlow<Boolean> = _isCallCameraOff.asStateFlow()

    private val _isCallBluetooth = MutableStateFlow(false)
    val isCallBluetooth: StateFlow<Boolean> = _isCallBluetooth.asStateFlow()

    val currentEglContext
        get() = callEngine?.eglBase?.eglBaseContext

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized(firebaseUser)
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                repository.updateFcmToken(token)
            }.onFailure { err ->
                Log.w(TAG, "FCM token sync skipped: ${err.message}")
            }
        }
    }

    fun selectHomeTab(index: Int) {
        _selectedHomeTab.value = index.coerceIn(0, 3)
    }

    fun navigateTo(route: AppRoute) {
        if (_routeStack.value.lastOrNull() == route) return
        _routeStack.value = _routeStack.value + route
        if (route is AppRoute.Chat) {
            observeChatMessages(route.conversationId)
        }
    }

    fun navigateBack() {
        val current = _routeStack.value
        if (current.size > 1) {
            val popped = current.last()
            if (popped is AppRoute.Chat) {
                val convId = popped.conversationId
                viewModelScope.launch { repository.setTypingStatus(convId, false) }
                messagesJob?.cancel()
                conversationJob?.cancel()
                typingResetJob?.cancel()
                _activeConversationId.value = null
                _activeConversation.value = null
                _replyingTo.value = null
                _editingMessage.value = null
            }
            _routeStack.value = current.dropLast(1)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    private fun observeChatMessages(conversationId: String) {
        if (_activeConversationId.value == conversationId && messagesJob?.isActive == true) return
        _activeConversationId.value = conversationId
        _messages.value = UiState.Loading
        messagesJob?.cancel()
        conversationJob?.cancel()
        conversationJob = viewModelScope.launch {
            repository.observeConversation(conversationId)
                .catch { e -> unwrapAndLog("activeConversation", e) }
                .collect { _activeConversation.value = it }
        }
        messagesJob = viewModelScope.launch {
            repository.observeMessages(conversationId, currentUserId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { e ->
                    val msg = unwrapErrorMessage(e) ?: "Failed to load messages"
                    emit(UiState.Error(msg))
                }
                .collect { _messages.value = it }
        }
    }

    fun onChatInputChanged(conversationId: String, text: String) {
        typingResetJob?.cancel()
        if (text.isBlank()) {
            viewModelScope.launch { repository.setTypingStatus(conversationId, false) }
            return
        }
        viewModelScope.launch { repository.setTypingStatus(conversationId, true) }
        typingResetJob = viewModelScope.launch {
            delay(2500L)
            repository.setTypingStatus(conversationId, false)
        }
    }

    fun openOrCreateDirectChat(peerUid: String, peerName: String) {
        viewModelScope.launch {
            val defaultHours = userProfile.value?.defaultDisappearingHours ?: 0L
            repository.createOrOpenDirectChat(peerUid, peerName, defaultHours)
                .onSuccess { convId -> navigateTo(AppRoute.Chat(convId)) }
                .onFailure { showToast(it.message ?: "Unable to open chat") }
        }
    }

    fun openChatAtMessage(conversationId: String, messageId: String) {
        _pendingScrollToMessageId.value = messageId
        navigateTo(AppRoute.Chat(conversationId))
    }

    fun clearPendingScrollToMessage() {
        _pendingScrollToMessageId.value = null
    }

    fun createGroupChat(title: String, selectedMemberUids: List<String>, avatarEmoji: String) {
        viewModelScope.launch {
            val defaultHours = userProfile.value?.defaultDisappearingHours ?: 0L
            repository.createGroupChat(title, selectedMemberUids, avatarEmoji, defaultHours)
                .onSuccess { convId ->
                    showToast("Group \"$title\" created!")
                    navigateTo(AppRoute.Chat(convId))
                }
                .onFailure { showToast(it.message ?: "Failed to create group") }
        }
    }

    fun startReplyTo(message: ChatMessage?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun startEditing(message: ChatMessage?) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    fun sendChatMessage(
        conversation: Conversation,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        attachmentTitle: String? = null,
        attachmentSubtitle: String? = null,
        attachmentData: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null
    ) {
        val editing = _editingMessage.value
        if (editing != null && messageType == MessageType.TEXT) {
            viewModelScope.launch {
                repository.editMessage(conversation.id, editing.id, text)
                    .onSuccess { _editingMessage.value = null }
                    .onFailure { showToast(it.message ?: "Edit failed") }
            }
            return
        }

        val senderName = userProfile.value?.displayName ?: firebaseUser.displayName ?: "Me"
        val reply = _replyingTo.value
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conversation,
                senderName = senderName,
                text = text,
                messageType = messageType,
                attachmentTitle = attachmentTitle,
                attachmentSubtitle = attachmentSubtitle,
                attachmentData = attachmentData,
                latitude = latitude,
                longitude = longitude,
                pollQuestion = pollQuestion,
                pollOptions = pollOptions,
                replyTo = reply
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure {
                showToast(it.message ?: "Message failed to send")
            }
        }
    }

    fun pinMessage(conversationId: String, message: ChatMessage) {
        viewModelScope.launch {
            repository.pinMessage(conversationId, message)
                .onSuccess { showToast("Message pinned") }
                .onFailure { showToast(it.message ?: "Failed to pin message") }
        }
    }

    fun unpinMessage(conversationId: String) {
        viewModelScope.launch {
            repository.unpinMessage(conversationId)
                .onSuccess { showToast("Message unpinned") }
                .onFailure { showToast(it.message ?: "Failed to unpin message") }
        }
    }

    fun toggleFavorite(conversation: Conversation, message: ChatMessage) {
        val isFav = message.id in favoriteMessageIds.value
        viewModelScope.launch {
            repository.toggleFavorite(conversation, message, isFav)
                .onSuccess { showToast(if (isFav) "Removed from favorites" else "Added to favorites ⭐") }
                .onFailure { showToast(it.message ?: "Failed to update favorites") }
        }
    }

    fun removeFavorite(messageId: String) {
        viewModelScope.launch {
            repository.removeFavorite(messageId)
                .onSuccess { showToast("Removed from favorites") }
                .onFailure { showToast(it.message ?: "Failed to remove favorite") }
        }
    }

    fun deleteMessageForMe(conversationId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForMe(conversationId, messageId)
                .onSuccess { showToast("Deleted from your chat") }
                .onFailure { showToast(it.message ?: "Delete for me failed") }
        }
    }

    fun deleteMessageForEveryone(conversation: Conversation, message: ChatMessage) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(conversation, message)
                .onSuccess { showToast("Deleted for everyone") }
                .onFailure { showToast(it.message ?: "Delete for everyone failed") }
        }
    }

    fun deleteMessageForever(conversation: Conversation, message: ChatMessage) {
        viewModelScope.launch {
            repository.deleteMessageForever(conversation, message)
                .onSuccess { showToast("Message permanently deleted") }
                .onFailure { showToast(it.message ?: "Permanent delete failed") }
        }
    }

    fun favoriteMessagesBatch(conversation: Conversation, messages: List<ChatMessage>) {
        viewModelScope.launch {
            val favIds = favoriteMessageIds.value
            messages.filter { !it.deleted }.forEach { msg ->
                if (msg.id !in favIds) {
                    repository.toggleFavorite(conversation, msg, currentlyFavorited = false)
                }
            }
            showToast("Added ${messages.count { !it.deleted }} to favorites ⭐")
        }
    }

    fun deleteMessagesForMeBatch(conversationId: String, messages: List<ChatMessage>) {
        viewModelScope.launch {
            messages.forEach { msg ->
                repository.deleteMessageForMe(conversationId, msg.id)
            }
            showToast("Deleted ${messages.size} message(s) from your chat")
        }
    }

    fun deleteMessagesForEveryoneBatch(conversation: Conversation, messages: List<ChatMessage>) {
        viewModelScope.launch {
            val mine = messages.filter { it.senderId == currentUserId && !it.deleted }
            mine.forEach { msg ->
                repository.deleteMessageForEveryone(conversation, msg)
            }
            if (mine.isNotEmpty()) {
                showToast("Deleted ${mine.size} message(s) for everyone")
            }
        }
    }

    fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(conversationId, message, emoji)
                .onFailure { showToast(it.message ?: "Reaction failed") }
        }
    }

    fun votePoll(conversationId: String, message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(conversationId, message, optionIndex)
                .onFailure { showToast(it.message ?: "Vote failed") }
        }
    }

    fun setConversationDisappearing(conversationId: String, hours: Long) {
        viewModelScope.launch {
            repository.updateConversationDisappearing(conversationId, hours)
                .onSuccess {
                    val label = when (hours) {
                        24L -> "24 hours"
                        168L -> "7 days"
                        2160L -> "90 days"
                        else -> "Off"
                    }
                    showToast("Disappearing messages: $label")
                }
                .onFailure { showToast(it.message ?: "Failed to update timer") }
        }
    }

    fun setChatTheme(themeKey: String, conversationId: String? = null) {
        viewModelScope.launch {
            if (conversationId != null) {
                repository.updateConversationTheme(conversationId, themeKey)
            }
            repository.updateProfileAndPrivacy(chatTheme = themeKey)
                .onSuccess { showToast("Theme updated") }
                .onFailure { showToast(it.message ?: "Failed to update theme") }
        }
    }

    fun markConversationRead(conversationId: String, messages: List<ChatMessage>) {
        val sendReceipts = userProfile.value?.privacyReadReceipts ?: true
        viewModelScope.launch {
            repository.markConversationRead(conversationId, messages, sendReceipts)
        }
    }

    fun updatePrivacyAndProfile(
        displayName: String? = null,
        statusMessage: String? = null,
        photoUrl: String? = null,
        privacyLastSeen: String? = null,
        privacyReadReceipts: Boolean? = null,
        privacyProfilePhoto: String? = null,
        privacyAppLock: Boolean? = null,
        defaultDisappearingHours: Long? = null,
        darkMode: Boolean? = null,
        discoverable: Boolean? = null,
        onlineVisible: Boolean? = null,
        notifyMessages: Boolean? = null,
        notifyCalls: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateProfileAndPrivacy(
                displayName = displayName,
                statusMessage = statusMessage,
                photoUrl = photoUrl,
                privacyLastSeen = privacyLastSeen,
                privacyReadReceipts = privacyReadReceipts,
                privacyProfilePhoto = privacyProfilePhoto,
                privacyAppLock = privacyAppLock,
                defaultDisappearingHours = defaultDisappearingHours,
                darkMode = darkMode,
                discoverable = discoverable,
                onlineVisible = onlineVisible,
                notifyMessages = notifyMessages,
                notifyCalls = notifyCalls
            ).onSuccess {
                showToast("Saved to cloud")
            }.onFailure {
                showToast(it.message ?: "Update failed")
            }
        }
    }

    fun sendFriendRequest(targetUser: UserDirectoryEntry) {
        val myName = userProfile.value?.displayName ?: firebaseUser.displayName ?: "User"
        val myPhoto = userProfile.value?.photoUrl
        viewModelScope.launch {
            repository.sendFriendRequest(myName, myPhoto, targetUser)
                .onSuccess { showToast("Friend request sent to ${targetUser.displayName}") }
                .onFailure { showToast(it.message ?: "Failed to send friend request") }
        }
    }

    fun respondToFriendRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.respondToFriendRequest(requestId, accept)
                .onSuccess { showToast(if (accept) "Friend request accepted!" else "Request declined") }
                .onFailure { showToast(it.message ?: "Unable to respond") }
        }
    }

    fun removeFriendOrRequest(requestId: String) {
        viewModelScope.launch {
            repository.removeFriendOrRequest(requestId)
                .onSuccess { showToast("Updated friends list") }
                .onFailure { showToast(it.message ?: "Unable to update") }
        }
    }

    fun toggleFollow(targetUid: String, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            val res = if (currentlyFollowing) repository.unfollowUser(targetUid)
            else repository.followUser(targetUid)
            res.onSuccess {
                showToast(if (currentlyFollowing) "Unfollowed" else "Following!")
            }.onFailure {
                showToast(it.message ?: "Follow action failed")
            }
        }
    }

    fun toggleBlockUser(targetUid: String, block: Boolean) {
        val existing = userProfile.value?.blockedUids ?: emptyList()
        val updated = if (block) (existing + targetUid).distinct() else existing.filter { it != targetUid }
        viewModelScope.launch {
            repository.updateProfileAndPrivacy(blockedUids = updated)
                .onSuccess { showToast(if (block) "User blocked" else "User unblocked") }
                .onFailure { showToast(it.message ?: "Failed to update block list") }
        }
    }

    fun clearLocalMediaCache(context: Context) {
        runCatching {
            context.cacheDir?.deleteRecursively()
            context.cacheDir?.mkdirs()
        }
        showToast("Local media cache cleared")
    }

    fun publishStory(caption: String, backgroundTheme: String, mediaPreviewBase64: String? = null) {
        val authorName = userProfile.value?.displayName ?: firebaseUser.displayName ?: "User"
        viewModelScope.launch {
            repository.publishStory(authorName, caption, backgroundTheme, mediaPreviewBase64)
                .onSuccess { showToast("Story published for 24h!") }
                .onFailure { showToast(it.message ?: "Story publish failed") }
        }
    }

    fun markStoryViewed(story: StoryItem) {
        viewModelScope.launch { repository.markStoryViewed(story) }
    }

    fun createCloudBackup() {
        val chats = (conversationsState.value as? UiState.Success)?.data ?: emptyList()
        val msgCount = ((messagesState.value as? UiState.Success)?.data?.size ?: 0) + chats.size * 4
        val theme = userProfile.value?.chatTheme ?: "NEON_PURPLE"
        viewModelScope.launch {
            repository.createCloudBackup(chats.size, msgCount, theme)
                .onSuccess { showToast("Cloud backup completed!") }
                .onFailure { showToast(it.message ?: "Backup failed") }
        }
    }

    // --- WebRTC Calling Orchestration ---

    fun startOutgoingCall(
        context: Context,
        conversationId: String,
        peerName: String,
        participantUids: List<String>,
        callType: CallType
    ) {
        val isVideo = callType == CallType.VIDEO || callType == CallType.GROUP_VIDEO
        val isGroup = callType == CallType.GROUP_AUDIO || callType == CallType.GROUP_VIDEO || participantUids.size > 2
        val callerName = userProfile.value?.displayName ?: firebaseUser.displayName ?: "Me"
        val members = (listOf(currentUserId) + participantUids).distinct()

        viewModelScope.launch {
            repository.createCallSession(
                callerName = callerName,
                conversationId = conversationId,
                participantUids = members,
                callType = callType
            ).onSuccess { callId ->
                initWebRtcEngine(
                    context = context,
                    callId = callId,
                    participantUids = members,
                    isVideo = isVideo,
                    isCaller = true,
                    offerSdp = null
                )
                navigateTo(
                    if (isVideo) AppRoute.VideoCall(callId, peerName, isGroup)
                    else AppRoute.AudioCall(callId, peerName, isGroup)
                )
            }.onFailure {
                showToast(it.message ?: "Failed to start call")
            }
        }
    }

    fun answerIncomingCall(context: Context, call: CallSession) {
        val isVideo = call.callTypeEnum == CallType.VIDEO || call.callTypeEnum == CallType.GROUP_VIDEO
        val isGroup = call.callTypeEnum == CallType.GROUP_AUDIO || call.callTypeEnum == CallType.GROUP_VIDEO
        initWebRtcEngine(
            context = context,
            callId = call.id,
            participantUids = call.participantUids,
            isVideo = isVideo,
            isCaller = false,
            offerSdp = call.offerSdp
        )
        navigateTo(
            if (isVideo) AppRoute.VideoCall(call.id, call.callerName, isGroup)
            else AppRoute.AudioCall(call.id, call.callerName, isGroup)
        )
    }

    fun declineIncomingCall(call: CallSession) {
        viewModelScope.launch {
            repository.endCall(call.id, durationSeconds = 0L, declined = true)
        }
    }

    fun addParticipantToActiveCall(newUid: String) {
        val call = _activeCallSession.value ?: return
        viewModelScope.launch {
            repository.addCallParticipant(call.id, call.participantUids, newUid)
                .onSuccess { showToast("Added participant to call") }
                .onFailure { showToast(it.message ?: "Failed to add participant") }
        }
    }

    private fun initWebRtcEngine(
        context: Context,
        callId: String,
        participantUids: List<String>,
        isVideo: Boolean,
        isCaller: Boolean,
        offerSdp: String?
    ) {
        cleanupWebRtcOnly()
        processedIceIds.clear()
        _callElapsedSeconds.value = 0L

        val engine = WebRtcCallEngine(context, viewModelScope)
        callEngine = engine

        // Mirror WebRTC engine flows
        viewModelScope.launch { engine.localVideoTrack.collect { _localVideoTrack.value = it } }
        viewModelScope.launch { engine.remoteVideoTrack.collect { _remoteVideoTrack.value = it } }
        viewModelScope.launch { engine.audioLevels.collect { _callAudioLevels.value = it } }
        viewModelScope.launch { engine.iceState.collect { _callIceState.value = it } }
        viewModelScope.launch { engine.isMuted.collect { _isCallMuted.value = it } }
        viewModelScope.launch { engine.isSpeakerOn.collect { _isCallSpeaker.value = it } }
        viewModelScope.launch { engine.isCameraOff.collect { _isCallCameraOff.value = it } }
        viewModelScope.launch { engine.isBluetoothOn.collect { _isCallBluetooth.value = it } }

        engine.startSession(
            isVideoCall = isVideo,
            isCaller = isCaller,
            offerSdp = offerSdp,
            onLocalSdpCreated = { sdp ->
                viewModelScope.launch {
                    if (isCaller) {
                        repository.updateCallOffer(callId, sdp.description)
                    } else {
                        repository.answerCall(callId, sdp.description)
                    }
                }
            },
            onIceCandidateGenerated = { candidate ->
                viewModelScope.launch {
                    val latestMembers = _activeCallSession.value?.participantUids ?: participantUids
                    repository.sendIceCandidate(
                        callId = callId,
                        participantUids = latestMembers,
                        sdpMid = candidate.sdpMid ?: "0",
                        sdpMLineIndex = candidate.sdpMLineIndex,
                        candidate = candidate.sdp
                    )
                }
            }
        )

        // Observe remote SDP answer & status
        callSessionJob = viewModelScope.launch {
            repository.observeCallSession(callId)
                .catch { e -> unwrapAndLog("callSession", e) }
                .collect { session ->
                    _activeCallSession.value = session
                    if (session != null) {
                        if (isCaller && !session.answerSdp.isNullOrBlank()) {
                            engine.applyRemoteAnswer(session.answerSdp)
                        }
                        if (session.statusEnum == CallStatus.ENDED || session.statusEnum == CallStatus.DECLINED) {
                            finishLocalCallUiOnly()
                        }
                    }
                }
        }

        // Observe remote ICE candidates
        iceCandidatesJob = viewModelScope.launch {
            repository.observeIceCandidates(callId)
                .catch { e -> unwrapAndLog("iceCandidates", e) }
                .collect { list ->
                    list.forEach { rec ->
                        if (rec.senderId != currentUserId && processedIceIds.add(rec.id)) {
                            engine.addRemoteIceCandidate(rec.sdpMid, rec.sdpMLineIndex.toInt(), rec.candidate)
                        }
                    }
                }
        }

        // Live ticking call timer
        callTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _callElapsedSeconds.value = _callElapsedSeconds.value + 1L
            }
        }
    }

    fun toggleCallMute() { callEngine?.toggleMute() }
    fun toggleCallSpeaker() { callEngine?.toggleSpeaker() }
    fun toggleCallCamera() { callEngine?.toggleCamera() }
    fun switchCallCamera() { callEngine?.switchCamera() }
    fun toggleCallBluetooth() { callEngine?.toggleBluetooth() }

    fun endActiveCall() {
        val activeId = _activeCallSession.value?.id
            ?: when (val r = currentRoute.value) {
                is AppRoute.AudioCall -> r.callId
                is AppRoute.VideoCall -> r.callId
                else -> null
            }
        val elapsed = _callElapsedSeconds.value
        cleanupWebRtcOnly()
        if (activeId != null) {
            viewModelScope.launch {
                repository.endCall(activeId, durationSeconds = elapsed, declined = false)
            }
        }
        popCallRoute()
    }

    private fun finishLocalCallUiOnly() {
        cleanupWebRtcOnly()
        popCallRoute()
    }

    private fun popCallRoute() {
        val current = _routeStack.value
        if (current.lastOrNull() is AppRoute.AudioCall || current.lastOrNull() is AppRoute.VideoCall) {
            _routeStack.value = current.dropLast(1).ifEmpty { listOf(AppRoute.Home) }
        }
    }

    private fun cleanupWebRtcOnly() {
        callSessionJob?.cancel()
        iceCandidatesJob?.cancel()
        callTimerJob?.cancel()
        callSessionJob = null
        iceCandidatesJob = null
        callTimerJob = null
        callEngine?.release()
        callEngine = null
        _activeCallSession.value = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
    }

    // --- chatingtypingAI Orchestration ---

    fun sendAiMessage(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            _aiError.value = "Please enter a question or message first."
            return
        }
        if (_isAiGenerating.value) {
            return
        }

        val currentMessages = aiMessages.value
        val sessionId = currentMessages.lastOrNull()?.conversationSessionId ?: _activeAiSessionId.value
        _activeAiSessionId.value = sessionId
        _aiError.value = null
        _aiStreamingText.value = ""
        _isAiGenerating.value = true

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                val userMsgResult = repository.createAiMessage(
                    sessionId = sessionId,
                    role = "USER",
                    text = cleanPrompt
                )
                if (userMsgResult.isFailure) {
                    _aiError.value = "Could not save your message. Check your connection and try again."
                    _isAiGenerating.value = false
                    return@launch
                }

                val aiResult = aiService.streamReply(
                    history = currentMessages,
                    userPrompt = cleanPrompt,
                    onDelta = { partial ->
                        _aiStreamingText.value = partial
                    }
                )

                aiResult.onSuccess { reply ->
                    repository.createAiMessage(
                        sessionId = sessionId,
                        role = "AI",
                        text = reply.text,
                        sourceUrls = reply.sources.map { it.url },
                        sourceTitles = reply.sources.map { it.title },
                        failed = false
                    )
                    _aiStreamingText.value = ""
                    _aiError.value = null
                }.onFailure { err ->
                    val friendly = err.message ?: "Couldn't reach chatingtypingAI right now. Please tap Retry."
                    repository.createAiMessage(
                        sessionId = sessionId,
                        role = "AI",
                        text = friendly,
                        failed = true,
                        errorMessage = friendly
                    )
                    _aiStreamingText.value = ""
                    _aiError.value = friendly
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAiGenerating.value = false
                _aiStreamingText.value = ""
            }
        }
    }

    fun regenerateLastAiResponse() {
        if (_isAiGenerating.value) return
        val current = aiMessages.value
        val lastModel = current.lastOrNull { !it.isUser } ?: return
        val lastUserIndex = current.indexOfLast { it.isUser }
        if (lastUserIndex < 0) return
        val userPrompt = current[lastUserIndex].text
        val priorHistory = current.take(lastUserIndex)
        val sessionId = lastModel.conversationSessionId.ifBlank { _activeAiSessionId.value }

        _aiError.value = null
        _aiStreamingText.value = ""
        _isAiGenerating.value = true

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                val aiResult = aiService.streamReply(
                    history = priorHistory,
                    userPrompt = userPrompt,
                    onDelta = { partial -> _aiStreamingText.value = partial }
                )
                aiResult.onSuccess { reply ->
                    repository.updateAiMessage(
                        messageId = lastModel.id,
                        text = reply.text,
                        sourceUrls = reply.sources.map { it.url },
                        sourceTitles = reply.sources.map { it.title },
                        failed = false
                    )
                    _aiError.value = null
                }.onFailure { err ->
                    val friendly = err.message ?: "Unable to regenerate right now. Please tap Retry."
                    repository.updateAiMessage(
                        messageId = lastModel.id,
                        text = friendly,
                        failed = true,
                        errorMessage = friendly
                    )
                    _aiError.value = friendly
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAiGenerating.value = false
                _aiStreamingText.value = ""
            }
        }
    }

    fun retryAiMessage(failedAiMessage: AiChatMessage) {
        if (_isAiGenerating.value) return
        val current = aiMessages.value
        val failedIdx = current.indexOfFirst { it.id == failedAiMessage.id }
        val userPromptIdx = if (failedIdx > 0) {
            (failedIdx - 1 downTo 0).firstOrNull { current[it].isUser }
        } else {
            current.indexOfLast { it.isUser }
        }
        if (userPromptIdx == null || userPromptIdx < 0) return

        val userPrompt = current[userPromptIdx].text
        val priorHistory = current.take(userPromptIdx)
        val sessionId = failedAiMessage.conversationSessionId.ifBlank { _activeAiSessionId.value }

        _aiError.value = null
        _aiStreamingText.value = ""
        _isAiGenerating.value = true

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            try {
                val aiResult = aiService.streamReply(
                    history = priorHistory,
                    userPrompt = userPrompt,
                    onDelta = { partial -> _aiStreamingText.value = partial }
                )
                aiResult.onSuccess { reply ->
                    repository.updateAiMessage(
                        messageId = failedAiMessage.id,
                        text = reply.text,
                        sourceUrls = reply.sources.map { it.url },
                        sourceTitles = reply.sources.map { it.title },
                        failed = false
                    )
                    _aiError.value = null
                }.onFailure { err ->
                    val friendly = err.message ?: "Still unable to connect. Please tap Retry."
                    repository.updateAiMessage(
                        messageId = failedAiMessage.id,
                        text = friendly,
                        failed = true,
                        errorMessage = friendly
                    )
                    _aiError.value = friendly
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isAiGenerating.value = false
                _aiStreamingText.value = ""
            }
        }
    }

    fun startNewAiConversation() {
        if (_isAiGenerating.value) {
            aiJob?.cancel()
            _isAiGenerating.value = false
        }
        _aiStreamingText.value = ""
        _aiError.value = null
        _activeAiSessionId.value = "session_${UUID.randomUUID().toString().take(8)}"
        showToast("Started a fresh chatingtypingAI conversation")
    }

    fun clearAiHistory() {
        if (_isAiGenerating.value) {
            aiJob?.cancel()
            _isAiGenerating.value = false
        }
        _aiStreamingText.value = ""
        _aiError.value = null
        viewModelScope.launch {
            repository.clearAllAiMessages()
                .onSuccess {
                    _activeAiSessionId.value = "default"
                    showToast("AI chat history cleared")
                }
                .onFailure { showToast("Failed to clear AI history") }
        }
    }

    suspend fun prepareSignOut() {
        cleanupWebRtcOnly()
        messagesJob?.cancel()
        conversationJob?.cancel()
        typingResetJob?.cancel()
        aiJob?.cancel()
        repository.setOnlineStatus(false)
    }

    override fun onCleared() {
        super.onCleared()
        cleanupWebRtcOnly()
        messagesJob?.cancel()
        conversationJob?.cancel()
        typingResetJob?.cancel()
        aiJob?.cancel()
    }

    private fun unwrapErrorMessage(error: Throwable): String? {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return (firestoreError ?: error).localizedMessage
    }

    private fun unwrapAndLog(tag: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream error ($tag): ${(firestoreError ?: error).message}")
    }
}
