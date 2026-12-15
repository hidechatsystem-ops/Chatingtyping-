package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MessageType {
    TEXT,
    PHOTO,
    VIDEO,
    AUDIO,
    DOCUMENT,
    LOCATION,
    LIVE_LOCATION,
    CONTACT,
    POLL,
    GIFT,
    STICKER,
    CAMERA,
    DRAW,
    FILE,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class CallType {
    AUDIO,
    VIDEO,
    GROUP_AUDIO,
    GROUP_VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: AUDIO
    }
}

enum class CallStatus {
    RINGING,
    CONNECTED,
    ENDED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: RINGING
    }
}

enum class PrivacyVisibility(val label: String) {
    EVERYONE("Everyone"),
    CONTACTS("Contacts"),
    NOBODY("Nobody");

    companion object {
        fun fromRaw(raw: String?): PrivacyVisibility =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val statusMessage: String? = "Available on ChatingTyping",
    val chatTheme: String = "NEON_PURPLE",
    val privacyLastSeen: String = "EVERYONE",
    val privacyReadReceipts: Boolean = true,
    val privacyProfilePhoto: String = "EVERYONE",
    val privacyAppLock: Boolean = false,
    val defaultDisappearingHours: Long = 0L,
    val lastBackupAt: Timestamp? = null,
    val lastBackupMessageCount: Long? = null,
    val darkMode: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    val notifyMessages: Boolean = true,
    val notifyCalls: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDirectoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val statusMessage: String = "Hey there! Using ChatingTyping",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val chatCount: Long = 0L,
    val messageCount: Long = 0L,
    val themeSnapshot: String = "NEON_PURPLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val title: String = "",
    val groupChat: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val adminUid: String = "",
    val avatarEmoji: String = "💜",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    val disappearingHours: Long = 0L,
    val themeOverride: String? = null,
    val typingUid: String? = null,
    val unreadCounts: Map<String, Long>? = null,
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    val pinnedMessageSenderName: String? = null,
    val pinnedByUid: String? = null,
    val pinnedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val attachmentTitle: String? = null,
    val attachmentSubtitle: String? = null,
    val attachmentData: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val pollQuestion: String? = null,
    val pollOptions: List<String>? = null,
    val pollVotes: Map<String, Long>? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val reactions: Map<String, String>? = null,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val deleted: Boolean = false,
    val readBy: List<String> = emptyList(),
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: MessageType
        get() = MessageType.fromRaw(messageType)
}

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val callType: String = CallType.AUDIO.name,
    val status: String = CallStatus.RINGING.name,
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val callTypeEnum: CallType get() = CallType.fromRaw(callType)
    val statusEnum: CallStatus get() = CallStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val conversationTitle: String = "",
    val messageId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val attachmentTitle: String? = null,
    val attachmentData: String? = null,
    val messageCreatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: MessageType
        get() = MessageType.fromRaw(messageType)
}

@Keep
@IgnoreExtraProperties
data class DeletedMessageMarker(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val caption: String = "",
    val backgroundTheme: String = "NEON_PURPLE",
    val mediaPreviewBase64: String? = null,
    val viewerUids: List<String> = emptyList(),
    val active: Boolean = true,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
data class AiSourceLink(
    val title: String = "",
    val url: String = ""
)

@Keep
@IgnoreExtraProperties
data class AiChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationSessionId: String = "",
    val role: String = "USER",
    val text: String = "",
    val sourceUrls: List<String> = emptyList(),
    val sourceTitles: List<String> = emptyList(),
    val failed: Boolean = false,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isUser: Boolean get() = role == "USER"
    val sources: List<AiSourceLink>
        get() = sourceUrls.mapIndexed { idx, url ->
            AiSourceLink(
                title = sourceTitles.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: url,
                url = url
            )
        }
}

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): FriendRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromPhotoUrl: String? = null,
    val toUid: String = "",
    val toName: String = "",
    val toPhotoUrl: String? = null,
    val status: String = FriendRequestStatus.PENDING.name,
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: FriendRequestStatus
        get() = FriendRequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val followingUid: String = "",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

