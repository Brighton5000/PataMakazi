package com.example.data

import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Mtumiaji lazima aingie kwa Google kwanza.")

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String? = null): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- CONVERSATIONS ---
    fun observeMyConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "conversations", uid)

    fun observeMyParticipantStates(uid: String): Flow<List<ConversationParticipant>> =
        db.collection("conversationParticipants")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { it.toObjects(ConversationParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "conversationParticipants", uid)

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("messages")
            .whereEqualTo("conversationId", conversationId)
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
            }
            .logAndRethrow(OperationType.LIST, "messages", uid)

    fun observeAttachments(conversationId: String, uid: String): Flow<Map<String, MessageAttachment>> =
        db.collection("messageAttachments")
            .whereEqualTo("conversationId", conversationId)
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(MessageAttachment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.id }
            }
            .logAndRethrow(OperationType.LIST, "messageAttachments", uid)

    suspend fun getOrCreateConversation(
        me: UserProfile,
        peerId: String,
        peerName: String,
        peerPhoto: String = "",
        peerRole: UserRole = UserRole.OWNER,
        property: Property? = null
    ): Result<Conversation> = runSafeMutation(OperationType.WRITE, "conversations") {
        val myUid = requireUserId()
        val cleanPeer = peerId.trim()
        require(cleanPeer.isNotBlank() && cleanPeer != myUid) {
            "Huwezi kuanzisha mazungumzo na akaunti yako mwenyewe."
        }
        val convId = ChatUtils.buildConversationId(myUid, cleanPeer, property?.id)
        val convRef = db.collection("conversations").document(convId)
        val existingSnap = runCatching { convRef.get().await() }.getOrNull()
        if (existingSnap != null && existingSnap.exists()) {
            val conv = existingSnap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (conv != null) {
                ensureMyParticipantDoc(convId, myUid, cleanPeer)
                return@runSafeMutation conv
            }
        }

        val sortedIds = listOf(myUid, cleanPeer).sorted()
        val names = mapOf(
            myUid to me.fullName.ifBlank { "Mtumiaji" }.take(100),
            cleanPeer to peerName.ifBlank { "Mmiliki" }.take(100)
        )
        val photos = mapOf(
            myUid to me.photoUrl.take(600),
            cleanPeer to peerPhoto.take(600)
        )
        val roles = mapOf(
            myUid to me.roleEnum.name,
            cleanPeer to peerRole.name
        )
        val propLocation = property?.let {
            listOf(it.specificLocation, it.district, it.region).filter(String::isNotBlank).joinToString(", ").take(160)
        }
        val payload = mapOf(
            "participantIds" to sortedIds,
            "participantNames" to names,
            "participantPhotos" to photos,
            "participantRoles" to roles,
            "propertyId" to property?.id?.take(128)?.ifEmpty { null },
            "propertyTitle" to property?.title?.take(140)?.ifEmpty { null },
            "propertyThumbnail" to property?.coverImage?.take(600)?.ifEmpty { null },
            "propertyPriceTsh" to property?.priceTsh,
            "propertyLocation" to propLocation?.ifEmpty { null },
            "lastMessageText" to "",
            "lastMessageType" to MessageType.TEXT.name,
            "lastMessageSenderId" to "",
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "createdBy" to myUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        convRef.set(payload as Map<String, Any>).await()

        // Create both participant unread trackers safely
        ensureMyParticipantDoc(convId, myUid, cleanPeer)
        val peerPartRef = db.collection("conversationParticipants").document(ChatUtils.participantDocId(convId, cleanPeer))
        runCatching {
            peerPartRef.set(
                mapOf(
                    "conversationId" to convId,
                    "userId" to cleanPeer,
                    "otherUserId" to myUid,
                    "unreadCount" to 0L,
                    "muted" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        Conversation(
            id = convId,
            participantIds = sortedIds,
            participantNames = names,
            participantPhotos = photos,
            participantRoles = roles,
            propertyId = property?.id.orEmpty(),
            propertyTitle = property?.title.orEmpty(),
            propertyThumbnail = property?.coverImage.orEmpty(),
            propertyPriceTsh = property?.priceTsh ?: 0L,
            propertyLocation = propLocation.orEmpty(),
            createdBy = myUid
        )
    }

    private suspend fun ensureMyParticipantDoc(conversationId: String, myUid: String, otherUid: String) {
        val ref = db.collection("conversationParticipants").document(ChatUtils.participantDocId(conversationId, myUid))
        val snap = runCatching { ref.get().await() }.getOrNull()
        if (snap == null || !snap.exists()) {
            runCatching {
                ref.set(
                    mapOf(
                        "conversationId" to conversationId,
                        "userId" to myUid,
                        "otherUserId" to otherUid,
                        "unreadCount" to 0L,
                        "muted" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun sendTextMessage(
        conversation: Conversation,
        me: UserProfile,
        rawText: String
    ): Result<String> = runSafeMutation(OperationType.CREATE, "messages") {
        val myUid = requireUserId()
        require(ChatUtils.canAccessConversation(myUid, conversation.participantIds)) {
            "Huna ruhusa ya kutuma ujumbe kwenye mazungumzo haya."
        }
        val text = ChatUtils.validateMessageText(rawText)
            ?: throw IllegalArgumentException("Andika ujumbe kabla ya kutuma.")
        val peerId = conversation.peerId(myUid)
        val msgRef = db.collection("messages").document()
        msgRef.set(
            mapOf(
                "conversationId" to conversation.id,
                "participantIds" to conversation.participantIds,
                "senderId" to myUid,
                "receiverId" to peerId,
                "senderName" to me.fullName.ifBlank { "Mtumiaji" }.take(100),
                "senderPhotoUrl" to me.photoUrl.take(600),
                "messageType" to MessageType.TEXT.name,
                "text" to text,
                "status" to MessageStatus.SENT.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        updateConversationAfterSend(conversation, me, peerId, text, MessageType.TEXT)
        msgRef.id
    }

    suspend fun sendImageMessage(
        conversation: Conversation,
        me: UserProfile,
        image: EncodedChatImage,
        caption: String = ""
    ): Result<String> = runSafeMutation(OperationType.CREATE, "messageAttachments") {
        val myUid = requireUserId()
        require(ChatUtils.canAccessConversation(myUid, conversation.participantIds)) {
            "Huna ruhusa ya kutuma picha kwenye mazungumzo haya."
        }
        require(image.base64.isNotBlank() && image.base64.length <= ChatUtils.MAX_ATTACHMENT_BASE64_LENGTH) {
            "Picha ni kubwa mno. Tafadhali chagua picha ndogo."
        }
        require(image.sizeBytes in 1..ChatUtils.MAX_ATTACHMENT_SIZE_BYTES) {
            "Ukubwa wa picha umezidi kikomo."
        }
        val peerId = conversation.peerId(myUid)
        val msgRef = db.collection("messages").document()
        val attRef = db.collection("messageAttachments").document()
        val cleanCaption = caption.trim().take(ChatUtils.MAX_MESSAGE_LENGTH)

        attRef.set(
            mapOf(
                "conversationId" to conversation.id,
                "messageId" to msgRef.id,
                "participantIds" to conversation.participantIds,
                "senderId" to myUid,
                "receiverId" to peerId,
                "mimeType" to image.mimeType,
                "width" to image.width.coerceIn(1, 4096),
                "height" to image.height.coerceIn(1, 4096),
                "sizeBytes" to image.sizeBytes,
                "imageBase64" to image.base64,
                "storagePath" to "chat_attachments/${conversation.id}/${attRef.id}.jpg",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val msgPayload = mapOf(
            "conversationId" to conversation.id,
            "participantIds" to conversation.participantIds,
            "senderId" to myUid,
            "receiverId" to peerId,
            "senderName" to me.fullName.ifBlank { "Mtumiaji" }.take(100),
            "senderPhotoUrl" to me.photoUrl.take(600),
            "messageType" to MessageType.IMAGE.name,
            "text" to cleanCaption.ifEmpty { null },
            "attachmentId" to attRef.id,
            "status" to MessageStatus.SENT.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        msgRef.set(msgPayload as Map<String, Any>).await()

        val preview = cleanCaption.ifBlank { "Picha imetumwa" }
        updateConversationAfterSend(conversation, me, peerId, preview, MessageType.IMAGE)
        msgRef.id
    }

    suspend fun sendPropertyCardMessage(
        conversation: Conversation,
        me: UserProfile,
        property: Property,
        note: String = ""
    ): Result<String> = runSafeMutation(OperationType.CREATE, "messages") {
        val myUid = requireUserId()
        require(ChatUtils.canAccessConversation(myUid, conversation.participantIds)) {
            "Huna ruhusa ya kutuma ujumbe kwenye mazungumzo haya."
        }
        val peerId = conversation.peerId(myUid)
        val msgRef = db.collection("messages").document()
        val loc = listOf(property.specificLocation, property.district, property.region)
            .filter(String::isNotBlank).joinToString(", ").take(160)
        val cleanNote = note.trim().take(ChatUtils.MAX_MESSAGE_LENGTH).ifBlank {
            "Habari, naomba maelezo zaidi kuhusu: ${property.title}"
        }
        msgRef.set(
            mapOf(
                "conversationId" to conversation.id,
                "participantIds" to conversation.participantIds,
                "senderId" to myUid,
                "receiverId" to peerId,
                "senderName" to me.fullName.ifBlank { "Mtumiaji" }.take(100),
                "senderPhotoUrl" to me.photoUrl.take(600),
                "messageType" to MessageType.PROPERTY.name,
                "text" to cleanNote,
                "propertyId" to property.id.take(128),
                "propertyTitle" to property.title.take(140),
                "propertyPriceTsh" to property.priceTsh,
                "propertyLocation" to loc,
                "propertyThumbnail" to property.coverImage.take(600),
                "status" to MessageStatus.SENT.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        updateConversationAfterSend(conversation, me, peerId, property.title.take(120), MessageType.PROPERTY)
        msgRef.id
    }

    private suspend fun updateConversationAfterSend(
        conversation: Conversation,
        me: UserProfile,
        peerId: String,
        previewText: String,
        type: MessageType
    ) {
        val myUid = me.userId.ifBlank { auth.currentUser?.uid.orEmpty() }
        val updatedNames = conversation.participantNames.toMutableMap().apply {
            this[myUid] = me.fullName.ifBlank { this[myUid].orEmpty().ifBlank { "Mtumiaji" } }.take(100)
        }
        val updatedPhotos = conversation.participantPhotos.toMutableMap().apply {
            if (me.photoUrl.isNotBlank()) this[myUid] = me.photoUrl.take(600)
        }
        db.collection("conversations").document(conversation.id).update(
            mapOf(
                "participantNames" to updatedNames,
                "participantPhotos" to updatedPhotos,
                "lastMessageText" to previewText.take(300),
                "lastMessageType" to type.name,
                "lastMessageSenderId" to myUid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Increment peer unread count safely (fallback to create if missing for legacy thread)
        val peerPartRef = db.collection("conversationParticipants")
            .document(ChatUtils.participantDocId(conversation.id, peerId))
        val updated = runCatching {
            peerPartRef.update(
                mapOf(
                    "unreadCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.isSuccess
        if (!updated) {
            runCatching {
                peerPartRef.set(
                    mapOf(
                        "conversationId" to conversation.id,
                        "userId" to peerId,
                        "otherUserId" to myUid,
                        "unreadCount" to 1L,
                        "muted" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

        // Send private NEW_MESSAGE notification to recipient
        runCatching {
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to peerId,
                    "senderId" to myUid,
                    "conversationId" to conversation.id,
                    "propertyId" to conversation.propertyId.take(128),
                    "title" to (me.fullName.ifBlank { "Ujumbe Mpya" }).take(140),
                    "message" to previewText.take(240),
                    "type" to NotificationType.NEW_MESSAGE.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun markConversationRead(conversation: Conversation, incomingMessages: List<ChatMessage>): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "conversationParticipants") {
            val myUid = requireUserId()
            val peerId = conversation.peerId(myUid)
            val partRef = db.collection("conversationParticipants")
                .document(ChatUtils.participantDocId(conversation.id, myUid))
            runCatching {
                partRef.update(
                    mapOf(
                        "unreadCount" to 0L,
                        "lastReadAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }.onFailure {
                runCatching {
                    partRef.set(
                        mapOf(
                            "conversationId" to conversation.id,
                            "userId" to myUid,
                            "otherUserId" to peerId,
                            "unreadCount" to 0L,
                            "lastReadAt" to FieldValue.serverTimestamp(),
                            "muted" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            incomingMessages
                .filter { it.receiverId == myUid && !it.read }
                .take(40)
                .forEach { msg ->
                    runCatching {
                        db.collection("messages").document(msg.id).update(
                            mapOf(
                                "status" to MessageStatus.READ.name,
                                "read" to true,
                                "readAt" to FieldValue.serverTimestamp(),
                                "deliveredAt" to (msg.deliveredAt ?: FieldValue.serverTimestamp())
                            )
                        ).await()
                    }
                }
        }

    suspend fun markMessagesDelivered(messages: List<ChatMessage>) {
        val myUid = auth.currentUser?.uid ?: return
        messages
            .filter { it.receiverId == myUid && it.statusEnum == MessageStatus.SENT }
            .take(30)
            .forEach { msg ->
                runCatching {
                    db.collection("messages").document(msg.id).update(
                        mapOf(
                            "status" to MessageStatus.DELIVERED.name,
                            "deliveredAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
    }

    // --- TOP-LEVEL NOTIFICATIONS ---
    fun observeTopLevelNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(sourceCollection = "notifications") }
            }
            .logAndRethrow(OperationType.LIST, "notifications", uid)

    suspend fun markTopLevelNotificationRead(notificationId: String): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "notifications/$notificationId") {
            db.collection("notifications").document(notificationId).update("read", true).await()
        }

    suspend fun deleteTopLevelNotification(notificationId: String): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "notifications/$notificationId") {
            db.collection("notifications").document(notificationId).delete().await()
        }

    // --- NOTIFICATION PREFERENCES ---
    fun observeNotificationPreferences(uid: String): Flow<NotificationPreferences?> =
        db.collection("notificationPreferences").document(uid)
            .snapshots()
            .map { it.toObject(NotificationPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "notificationPreferences/$uid", uid)

    suspend fun saveNotificationPreferences(prefs: NotificationPreferences): Result<Unit> =
        runSafeMutation(OperationType.WRITE, "notificationPreferences") {
            val uid = requireUserId()
            db.collection("notificationPreferences").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "newMessages" to prefs.newMessages,
                    "propertyInquiries" to prefs.propertyInquiries,
                    "viewingRequests" to prefs.viewingRequests,
                    "listingUpdates" to prefs.listingUpdates,
                    "paymentUpdates" to prefs.paymentUpdates,
                    "announcements" to prefs.announcements,
                    "pushEnabled" to prefs.pushEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    private suspend fun <T> runSafeMutation(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
