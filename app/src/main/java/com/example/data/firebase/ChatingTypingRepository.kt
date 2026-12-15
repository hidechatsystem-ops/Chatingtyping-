package com.example.data.firebase

import android.content.Context
import com.example.R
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
import com.example.data.model.FriendRequestStatus
import com.example.data.model.IceCandidateRecord
import com.example.data.model.MessageType
import com.example.data.model.StoryItem
import com.example.data.model.UserDirectoryEntry
import com.example.data.model.UserPrivateProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class ChatingTypingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.wrapErrors(op: OperationType, path: String, uid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- User Profile & Directory Sync ---

    suspend fun ensureUserInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val privateRef = db.collection("users").document(uid)
            val publicRef = db.collection("userDirectory").document(uid)
            val displayName = (user.displayName ?: "ChatingTyping User").take(60).ifBlank { "ChatingTyping User" }
            val photoUrl = user.photoUrl?.toString()?.take(500)
            val email = user.email?.take(120)

            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "photoUrl" to photoUrl,
                    "statusMessage" to "Available on ChatingTyping ✨",
                    "chatTheme" to "NEON_PURPLE",
                    "privacyLastSeen" to "EVERYONE",
                    "privacyReadReceipts" to true,
                    "privacyProfilePhoto" to "EVERYONE",
                    "privacyAppLock" to false,
                    "defaultDisappearingHours" to 0L,
                    "darkMode" to true,
                    "blockedUids" to emptyList<String>(),
                    "notifyMessages" to true,
                    "notifyCalls" to true,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                privateRef.set(payload).await()
            } else {
                privateRef.update(
                    mapOf(
                        "online" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val publicPayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "photoUrl" to photoUrl,
                    "statusMessage" to "Hey there! Using ChatingTyping 💜",
                    "discoverable" to true,
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                publicRef.set(publicPayload).await()
            } else {
                publicRef.update(
                    mapOf(
                        "online" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf("online" to online, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            db.collection("userDirectory").document(uid).update(
                mapOf("online" to online, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateFcmToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val clean = token.trim().take(512)
        if (clean.isEmpty()) return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf("fcmToken" to clean, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observePrivateProfile(userId: String): Flow<UserPrivateProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Profile mismatch" }
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(OperationType.GET, "users/$uid", uid)
        )
    }

    fun observeDirectory(): Flow<List<UserDirectoryEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("userDirectory")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snap -> snap.toObjects(UserDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(OperationType.LIST, "userDirectory", uid)
        )
    }

    suspend fun updateProfileAndPrivacy(
        displayName: String? = null,
        statusMessage: String? = null,
        photoUrl: String? = null,
        chatTheme: String? = null,
        privacyLastSeen: String? = null,
        privacyReadReceipts: Boolean? = null,
        privacyProfilePhoto: String? = null,
        privacyAppLock: Boolean? = null,
        defaultDisappearingHours: Long? = null,
        darkMode: Boolean? = null,
        discoverable: Boolean? = null,
        onlineVisible: Boolean? = null,
        notifyMessages: Boolean? = null,
        notifyCalls: Boolean? = null,
        blockedUids: List<String>? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            displayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it }
            statusMessage?.trim()?.take(140)?.let { updates["statusMessage"] = it }
            photoUrl?.take(120000)?.takeIf { it.isNotBlank() }?.let { updates["photoUrl"] = it }
            chatTheme?.let { updates["chatTheme"] = it }
            privacyLastSeen?.let { updates["privacyLastSeen"] = it }
            privacyReadReceipts?.let { updates["privacyReadReceipts"] = it }
            privacyProfilePhoto?.let { updates["privacyProfilePhoto"] = it }
            privacyAppLock?.let { updates["privacyAppLock"] = it }
            defaultDisappearingHours?.let { updates["defaultDisappearingHours"] = it }
            darkMode?.let { updates["darkMode"] = it }
            onlineVisible?.let { updates["online"] = it }
            notifyMessages?.let { updates["notifyMessages"] = it }
            notifyCalls?.let { updates["notifyCalls"] = it }
            blockedUids?.let { updates["blockedUids"] = it.distinct().take(200) }

            db.collection("users").document(uid).update(updates).await()

            val publicUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            displayName?.trim()?.take(60)?.takeIf { it.isNotEmpty() }?.let { publicUpdates["displayName"] = it }
            statusMessage?.trim()?.take(140)?.let { publicUpdates["statusMessage"] = it }
            photoUrl?.take(120000)?.takeIf { it.isNotBlank() }?.let { publicUpdates["photoUrl"] = it }
            discoverable?.let { publicUpdates["discoverable"] = it }
            onlineVisible?.let { publicUpdates["online"] = it }
            if (publicUpdates.size > 1) {
                db.collection("userDirectory").document(uid).update(publicUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Conversations (1-on-1 & Group Chats) ---

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, "conversations", uid)
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snap -> snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(OperationType.GET, "conversations/$conversationId", uid)
        )
    }

    suspend fun setTypingStatus(conversationId: String, isTyping: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "typingUid" to if (isTyping) uid else "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun createOrOpenDirectChat(
        peerUid: String,
        peerName: String,
        defaultDisappearingHours: Long = 0L
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val cleanPeerId = peerUid.trim().take(128)
            val convId = if (uid == cleanPeerId) {
                "notes_${uid.take(40)}"
            } else {
                val sorted = listOf(uid, cleanPeerId).sorted()
                "dm_${sorted[0].take(24)}_${sorted[1].take(24)}"
            }
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val members = if (uid == cleanPeerId) listOf(uid) else listOf(uid, cleanPeerId)
                val payload = mapOf(
                    "title" to peerName.trim().take(80).ifBlank { "My Love ❤️" },
                    "groupChat" to false,
                    "memberUids" to members,
                    "adminUid" to uid,
                    "avatarEmoji" to "💜",
                    "lastMessageText" to "Tap to start neon chatting!",
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "disappearingHours" to defaultDisappearingHours,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        memberUidsInput: List<String>,
        avatarEmoji: String = "👑",
        disappearingHours: Long = 0L
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80).ifBlank { "Neon Squad" }
            val allMembers = (listOf(uid) + memberUidsInput).distinct().take(50)
            val ref = db.collection("conversations").document()
            val payload = mapOf(
                "title" to cleanTitle,
                "groupChat" to true,
                "memberUids" to allMembers,
                "adminUid" to uid,
                "avatarEmoji" to avatarEmoji.take(16).ifBlank { "👑" },
                "lastMessageText" to "Group created • Welcome!",
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "disappearingHours" to disappearingHours,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun updateConversationDisappearing(conversationId: String, hours: Long): Result<Unit> {
        return try {
            requireUserId()
            require(hours in listOf(0L, 24L, 168L, 2160L))
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "disappearingHours" to hours,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun updateConversationTheme(conversationId: String, themeKey: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "themeOverride" to themeKey.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    // --- Messages (Realtime, Attachments, Reply, Edit, Delete, Reactions, Polls) ---

    fun observeMessages(conversationId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val now = Timestamp.now()
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { msg -> msg.expiresAt == null || msg.expiresAt > now }
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
                }
                .wrapErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        attachmentTitle: String? = null,
        attachmentSubtitle: String? = null,
        attachmentData: String? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        pollQuestion: String? = null,
        pollOptions: List<String>? = null,
        replyTo: ChatMessage? = null
    ): Result<Unit> {
        val convId = conversation.id
        return try {
            val uid = requireUserId()
            val members = if (uid in conversation.memberUids) conversation.memberUids else (conversation.memberUids + uid).distinct()
            val msgRef = db.collection("conversations").document(convId).collection("messages").document()
            val expiresAt: Timestamp? = if (conversation.disappearingHours > 0L) {
                Timestamp(Date(System.currentTimeMillis() + conversation.disappearingHours * 3_600_000L))
            } else null

            val cleanText = text.trim().take(2000)
            val payload = mapOf(
                "conversationId" to convId,
                "senderId" to uid,
                "senderName" to senderName.trim().take(60).ifBlank { "Me" },
                "memberUids" to members,
                "text" to cleanText,
                "messageType" to messageType.name,
                "attachmentTitle" to attachmentTitle?.take(160),
                "attachmentSubtitle" to attachmentSubtitle?.take(240),
                "attachmentData" to attachmentData?.take(120000),
                "latitude" to latitude,
                "longitude" to longitude,
                "pollQuestion" to pollQuestion?.take(240),
                "pollOptions" to pollOptions?.take(6),
                "pollVotes" to if (pollOptions != null) emptyMap<String, Long>() else null,
                "replyToMessageId" to replyTo?.id?.take(128),
                "replyToSenderName" to replyTo?.senderName?.take(60),
                "replyToText" to replyTo?.let { formatMessagePreview(it) }?.take(200),
                "reactions" to emptyMap<String, String>(),
                "edited" to false,
                "deleted" to false,
                "readBy" to listOf(uid),
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            msgRef.set(payload).await()

            val preview = when (messageType) {
                MessageType.TEXT -> cleanText.ifBlank { "Message" }
                MessageType.PHOTO -> "📷 Photo"
                MessageType.VIDEO -> "🎥 Video"
                MessageType.AUDIO -> "🎧 Audio"
                MessageType.DOCUMENT -> "📄 ${attachmentTitle ?: "Document"}"
                MessageType.LOCATION -> "📍 Location"
                MessageType.LIVE_LOCATION -> "🟢 Live Location"
                MessageType.CONTACT -> "👤 Contact: ${attachmentTitle ?: ""}"
                MessageType.POLL -> "📊 Poll: ${pollQuestion ?: ""}"
                MessageType.GIFT -> "🎁 Sent a 3D Gift"
                MessageType.STICKER -> "✨ Sticker"
                MessageType.CAMERA -> "📸 Camera Photo"
                MessageType.DRAW -> "🎨 Neon Drawing"
                MessageType.FILE -> "📁 ${attachmentTitle ?: "File"}"
                MessageType.SYSTEM -> cleanText
            }.take(500)

            val convUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to preview,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            members.filter { it != uid }.forEach { memberUid ->
                convUpdates["unreadCounts.$memberUid"] = FieldValue.increment(1L)
            }
            convUpdates["unreadCounts.$uid"] = 0L

            db.collection("conversations").document(convId).update(convUpdates).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId/messages")
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversationId: String,
        unreadMessages: List<ChatMessage>,
        sendReadReceipts: Boolean
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "unreadCounts.$uid" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (sendReadReceipts && unreadMessages.isNotEmpty()) {
                val batch = db.batch()
                unreadMessages.take(25).forEach { msg ->
                    if (msg.senderId != uid && uid !in msg.readBy) {
                        val ref = db.collection("conversations").document(conversationId)
                            .collection("messages").document(msg.id)
                        batch.update(
                            ref,
                            mapOf(
                                "readBy" to (msg.readBy + uid).distinct().take(50),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    private fun formatMessagePreview(message: ChatMessage): String {
        return when (message.typeEnum) {
            MessageType.PHOTO, MessageType.CAMERA -> "📷 ${message.attachmentTitle ?: message.text.ifBlank { "Photo" }}"
            MessageType.VIDEO -> "🎥 ${message.attachmentTitle ?: message.text.ifBlank { "Video" }}"
            MessageType.AUDIO -> "🎧 ${message.attachmentTitle ?: "Audio"}"
            MessageType.DOCUMENT, MessageType.FILE -> "📄 ${message.attachmentTitle ?: "Document"}"
            MessageType.LOCATION -> "📍 Location"
            MessageType.LIVE_LOCATION -> "🟢 Live Location"
            MessageType.CONTACT -> "👤 ${message.attachmentTitle ?: "Contact"}"
            MessageType.POLL -> "📊 ${message.pollQuestion ?: message.text}"
            MessageType.GIFT -> "🎁 ${message.attachmentTitle ?: "Gift"}"
            MessageType.DRAW -> "🎨 Neon Drawing"
            else -> message.text.ifBlank { message.attachmentTitle ?: "Message" }
        }
    }

    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Result<Unit> {
        return try {
            requireUserId()
            val clean = newText.trim().take(2000)
            require(clean.isNotEmpty()) { "Edited message cannot be empty" }
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to clean,
                        "edited" to true,
                        "editedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun pinMessage(conversationId: String, message: ChatMessage): Result<Unit> {
        return try {
            val uid = requireUserId()
            val preview = formatMessagePreview(message).take(240)
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "pinnedMessageId" to message.id.take(128),
                        "pinnedMessageText" to preview,
                        "pinnedMessageSenderName" to message.senderName.ifBlank { "Member" }.take(60),
                        "pinnedByUid" to uid,
                        "pinnedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun unpinMessage(conversationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "pinnedMessageId" to FieldValue.delete(),
                        "pinnedMessageText" to FieldValue.delete(),
                        "pinnedMessageSenderName" to FieldValue.delete(),
                        "pinnedByUid" to FieldValue.delete(),
                        "pinnedAt" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FavoriteMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleFavorite(
        conversation: Conversation,
        message: ChatMessage,
        currentlyFavorited: Boolean
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/favorites/${message.id}"
            val ref = db.collection("users").document(uid).collection("favorites").document(message.id)
            if (currentlyFavorited) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "conversationId" to conversation.id,
                    "conversationTitle" to conversation.title.ifBlank { "Chat" }.take(80),
                    "messageId" to message.id,
                    "senderId" to message.senderId,
                    "senderName" to message.senderName.ifBlank { "User" }.take(60),
                    "text" to formatMessagePreview(message).take(2000),
                    "messageType" to message.typeEnum.name,
                    "attachmentTitle" to message.attachmentTitle?.take(160),
                    "attachmentData" to message.attachmentData?.take(120000),
                    "messageCreatedAt" to message.createdAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFavorite(messageId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/favorites/$messageId"
            db.collection("users").document(uid).collection("favorites").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDeletedMessageIds(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/deletedMessages"
        emitAll(
            db.collection("users").document(uid).collection("deletedMessages")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .wrapErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun deleteMessageForMe(conversationId: String, messageId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/deletedMessages/$messageId"
            val payload = mapOf(
                "userId" to uid,
                "conversationId" to conversationId.take(128),
                "messageId" to messageId.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("deletedMessages").document(messageId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(conversation: Conversation, message: ChatMessage): Result<Unit> {
        val convId = conversation.id
        val messageId = message.id
        return try {
            val uid = requireUserId()
            require(message.senderId == uid) { "Only the original sender can delete this message for everyone" }
            val msgRef = db.collection("conversations").document(convId)
                .collection("messages").document(messageId)
            msgRef.update(
                mapOf(
                    "text" to "This message was deleted",
                    "messageType" to MessageType.TEXT.name,
                    "deleted" to true,
                    "attachmentTitle" to FieldValue.delete(),
                    "attachmentSubtitle" to FieldValue.delete(),
                    "attachmentData" to FieldValue.delete(),
                    "latitude" to FieldValue.delete(),
                    "longitude" to FieldValue.delete(),
                    "pollQuestion" to FieldValue.delete(),
                    "pollOptions" to FieldValue.delete(),
                    "pollVotes" to FieldValue.delete(),
                    "replyToMessageId" to FieldValue.delete(),
                    "replyToSenderName" to FieldValue.delete(),
                    "replyToText" to FieldValue.delete(),
                    "reactions" to emptyMap<String, String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (conversation.pinnedMessageId == messageId) {
                unpinMessage(convId)
            }
            if (conversation.lastMessageSenderId == uid &&
                (conversation.lastMessageText == message.text || conversation.lastMessageText.contains(message.attachmentTitle ?: "\u0000"))
            ) {
                db.collection("conversations").document(convId).update(
                    mapOf(
                        "lastMessageText" to "This message was deleted",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForever(conversation: Conversation, message: ChatMessage): Result<Unit> {
        val convId = conversation.id
        val messageId = message.id
        return try {
            val uid = requireUserId()
            require(message.senderId == uid) { "Only the original sender can permanently delete this message" }
            db.collection("conversations").document(convId)
                .collection("messages").document(messageId)
                .delete()
                .await()

            if (conversation.pinnedMessageId == messageId) {
                unpinMessage(convId)
            }
            runCatching {
                db.collection("users").document(uid).collection("favorites").document(messageId).delete().await()
            }
            if (conversation.lastMessageSenderId == uid &&
                (conversation.lastMessageText == message.text || conversation.lastMessageText.contains(message.attachmentTitle ?: "\u0000"))
            ) {
                db.collection("conversations").document(convId).update(
                    mapOf(
                        "lastMessageText" to "Message deleted",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "conversations/$convId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: ChatMessage,
        emoji: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val updated = (message.reactions ?: emptyMap()).toMutableMap()
            if (updated[uid] == emoji) {
                updated.remove(uid)
            } else {
                updated[uid] = emoji
            }
            db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun votePoll(
        conversationId: String,
        message: ChatMessage,
        optionIndex: Int
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val updated = (message.pollVotes ?: emptyMap()).toMutableMap()
            updated[uid] = optionIndex.toLong()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "pollVotes" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
            Result.failure(e)
        }
    }

    // --- WebRTC Calls & Signaling ---

    fun observeCalls(userId: String): Flow<List<CallSession>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, "calls", uid)
        )
    }

    fun observeCallSession(callId: String): Flow<CallSession?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { it.toObject(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(OperationType.GET, "calls/$callId", uid)
        )
    }

    fun observeIceCandidates(callId: String): Flow<List<IceCandidateRecord>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { it.toObjects(IceCandidateRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .wrapErrors(OperationType.LIST, "calls/$callId/candidates", uid)
        )
    }

    suspend fun createCallSession(
        callerName: String,
        conversationId: String,
        participantUids: List<String>,
        callType: CallType,
        offerSdp: String? = null
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val members = (listOf(uid) + participantUids).distinct().take(20)
            val ref = db.collection("calls").document()
            val payload = mapOf(
                "callerId" to uid,
                "callerName" to callerName.trim().take(60).ifBlank { "Caller" },
                "conversationId" to conversationId.take(128),
                "participantUids" to members,
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "offerSdp" to offerSdp?.take(20000),
                "durationSeconds" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls")
            Result.failure(e)
        }
    }

    suspend fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "offerSdp" to offerSdp.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun answerCall(callId: String, answerSdp: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to CallStatus.CONNECTED.name,
                    "answerSdp" to answerSdp.take(20000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun addCallParticipant(callId: String, existingParticipants: List<String>, newUid: String): Result<Unit> {
        return try {
            requireUserId()
            val updated = (existingParticipants + newUid).distinct().take(20)
            db.collection("calls").document(callId).update(
                mapOf(
                    "participantUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun endCall(callId: String, durationSeconds: Long, declined: Boolean = false): Result<Unit> {
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to if (declined) CallStatus.DECLINED.name else CallStatus.ENDED.name,
                    "durationSeconds" to durationSeconds.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
            Result.failure(e)
        }
    }

    suspend fun sendIceCandidate(
        callId: String,
        participantUids: List<String>,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "senderId" to uid,
                "participantUids" to participantUids.distinct().take(20),
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.toLong().coerceAtLeast(0L),
                "candidate" to candidate.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId).collection("candidates").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "calls/$callId/candidates")
            Result.failure(e)
        }
    }

    // --- Stories & Status ---

    fun observeStories(userId: String): Flow<List<StoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("stories")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    val now = Timestamp.now()
                    snap.toObjects(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAt == null || it.expiresAt > now }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, "stories", uid)
        )
    }

    suspend fun publishStory(
        authorName: String,
        caption: String,
        backgroundTheme: String,
        mediaPreviewBase64: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 3_600_000L))
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().take(60).ifBlank { "User" },
                "caption" to caption.trim().take(300),
                "backgroundTheme" to backgroundTheme.take(40),
                "mediaPreviewBase64" to mediaPreviewBase64?.take(150000),
                "viewerUids" to emptyList<String>(),
                "active" to true,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("stories").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "stories")
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: StoryItem): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (uid in story.viewerUids) return Result.success(Unit)
            val updated = (story.viewerUids + uid).distinct().take(200)
            db.collection("stories").document(story.id).update(
                mapOf(
                    "viewerUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stories/${story.id}")
            Result.failure(e)
        }
    }

    // --- Cloud Backups ---

    fun observeBackups(userId: String): Flow<List<CloudBackup>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("users").document(uid).collection("backups")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, "users/$uid/backups", uid)
        )
    }

    suspend fun createCloudBackup(
        chatCount: Int,
        messageCount: Int,
        themeSnapshot: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val backupRef = db.collection("users").document(uid).collection("backups").document()
            val payload = mapOf(
                "userId" to uid,
                "label" to "Encrypted Cloud Backup (${chatCount} chats)",
                "chatCount" to chatCount.toLong(),
                "messageCount" to messageCount.toLong(),
                "themeSnapshot" to themeSnapshot.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            backupRef.set(payload).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "lastBackupAt" to FieldValue.serverTimestamp(),
                    "lastBackupMessageCount" to messageCount.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/backups")
            Result.failure(e)
        }
    }

    // --- chatingtypingAI Private History (Per Authenticated User) ---

    fun observeAiMessages(userId: String): Flow<List<AiChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/aiMessages"
        emitAll(
            db.collection("users").document(uid).collection("aiMessages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
                }
                .wrapErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createAiMessage(
        sessionId: String,
        role: String,
        text: String,
        sourceUrls: List<String> = emptyList(),
        sourceTitles: List<String> = emptyList(),
        failed: Boolean = false,
        errorMessage: String? = null
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/aiMessages"
            val docRef = db.collection("users").document(uid).collection("aiMessages").document()
            val payload = mapOf(
                "userId" to uid,
                "conversationSessionId" to sessionId.take(64).ifBlank { "default" },
                "role" to role,
                "text" to text.trim().take(8000).ifBlank { "..." },
                "sourceUrls" to sourceUrls.take(10),
                "sourceTitles" to sourceTitles.take(10),
                "failed" to failed,
                "errorMessage" to errorMessage?.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAiMessage(
        messageId: String,
        text: String,
        sourceUrls: List<String> = emptyList(),
        sourceTitles: List<String> = emptyList(),
        failed: Boolean = false,
        errorMessage: String? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/aiMessages/$messageId"
            val updates = mutableMapOf<String, Any>(
                "text" to text.trim().take(8000).ifBlank { "..." },
                "sourceUrls" to sourceUrls.take(10),
                "sourceTitles" to sourceTitles.take(10),
                "failed" to failed,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (errorMessage != null) {
                updates["errorMessage"] = errorMessage.take(300)
            }
            db.collection("users").document(uid).collection("aiMessages")
                .document(messageId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAiMessage(messageId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/aiMessages/$messageId"
            db.collection("users").document(uid).collection("aiMessages")
                .document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllAiMessages(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid/aiMessages"
            val snap = db.collection("users").document(uid).collection("aiMessages").get().await()
            val batch = db.batch()
            snap.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Friends, Friend Requests & Follow Graph ---

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("friendRequests")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .wrapErrors(OperationType.LIST, "friendRequests", uid)
        )
    }

    suspend fun sendFriendRequest(
        fromName: String,
        fromPhotoUrl: String?,
        toUser: UserDirectoryEntry
    ): Result<Unit> {
        var path = "friendRequests"
        return try {
            val uid = requireUserId()
            val targetUid = toUser.userId
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot send friend request to yourself" }
            val reqId = "${uid.take(60)}_${targetUid.take(60)}"
            path = "friendRequests/$reqId"
            val payload = mapOf(
                "fromUid" to uid,
                "fromName" to fromName.trim().take(60).ifBlank { "User" },
                "fromPhotoUrl" to fromPhotoUrl?.take(120000),
                "toUid" to targetUid,
                "toName" to toUser.displayName.trim().take(60).ifBlank { "Friend" },
                "toPhotoUrl" to toUser.photoUrl?.take(120000),
                "status" to FriendRequestStatus.PENDING.name,
                "participantUids" to listOf(uid, targetUid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("friendRequests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> {
        val path = "friendRequests/$requestId"
        return try {
            requireUserId()
            db.collection("friendRequests").document(requestId).update(
                mapOf(
                    "status" to if (accept) FriendRequestStatus.ACCEPTED.name else FriendRequestStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendOrRequest(requestId: String): Result<Unit> {
        val path = "friendRequests/$requestId"
        return try {
            requireUserId()
            db.collection("friendRequests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeFollows(userId: String): Flow<List<FollowEdge>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        emitAll(
            db.collection("follows")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .wrapErrors(OperationType.LIST, "follows", uid)
        )
    }

    suspend fun followUser(targetUid: String): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            require(targetUid.isNotBlank() && targetUid != uid) { "Cannot follow yourself" }
            val followId = "${uid.take(60)}_${targetUid.take(60)}"
            path = "follows/$followId"
            val payload = mapOf(
                "followerUid" to uid,
                "followingUid" to targetUid,
                "participantUids" to listOf(uid, targetUid),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("follows").document(followId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            val followId = "${uid.take(60)}_${targetUid.take(60)}"
            path = "follows/$followId"
            db.collection("follows").document(followId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
