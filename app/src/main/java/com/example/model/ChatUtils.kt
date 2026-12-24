package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.Timestamp
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

data class EncodedChatImage(
    val base64: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val mimeType: String = "image/jpeg"
)

object ChatUtils {
    const val MAX_MESSAGE_LENGTH = 2000
    const val MAX_ATTACHMENT_BASE64_LENGTH = 240_000
    const val MAX_ATTACHMENT_SIZE_BYTES = 180_000L

    private val tzDar: TimeZone = TimeZone.getTimeZone("Africa/Dar_es_Salaam")

    /**
     * Produces a deterministic, Firestore-safe conversation ID for a user pair
     * optionally scoped to a specific property so duplicate threads are avoided.
     */
    fun buildConversationId(uidA: String, uidB: String, propertyId: String? = null): String {
        val sorted = listOf(uidA.trim(), uidB.trim()).sorted()
        val propKey = propertyId?.trim().orEmpty()
        val raw = "${sorted[0]}|${sorted[1]}|$propKey"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        return "conv_$hex"
    }

    fun participantDocId(conversationId: String, uid: String): String {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return "${conversationId}_${safeUid}".take(128)
    }

    fun otherParticipantId(participantIds: List<String>, myUid: String): String =
        participantIds.firstOrNull { it != myUid }.orEmpty()

    fun canAccessConversation(uid: String, participantIds: List<String>): Boolean =
        uid.isNotBlank() && participantIds.size == 2 && uid in participantIds

    fun validateMessageText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.take(MAX_MESSAGE_LENGTH)
    }

    fun filterConversations(
        conversations: List<Conversation>,
        myUid: String,
        query: String
    ): List<Conversation> {
        val sorted = conversations.sortedByDescending {
            (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L
        }
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) return sorted
        return sorted.filter { c ->
            val peerName = c.peerName(myUid).lowercase(Locale.US)
            val propTitle = c.propertyTitle.lowercase(Locale.US)
            val propLoc = c.propertyLocation.lowercase(Locale.US)
            val lastText = c.lastMessageText.lowercase(Locale.US)
            peerName.contains(q) || propTitle.contains(q) || propLoc.contains(q) || lastText.contains(q)
        }
    }

    fun formatMessageTime(timestamp: Timestamp?, nowMillis: Long = System.currentTimeMillis()): String {
        val date = timestamp?.toDate() ?: return ""
        val calNow = Calendar.getInstance(tzDar).apply { timeInMillis = nowMillis }
        val calMsg = Calendar.getInstance(tzDar).apply { time = date }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tzDar }
        return if (calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
        ) {
            timeFmt.format(date)
        } else {
            val dayFmt = SimpleDateFormat("dd MMM HH:mm", Locale.US).apply { timeZone = tzDar }
            dayFmt.format(date)
        }
    }

    fun formatConversationTime(
        timestamp: Timestamp?,
        isSwahili: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val date = timestamp?.toDate() ?: return ""
        val diffMs = (nowMillis - date.time).coerceAtLeast(0L)
        if (diffMs < 60_000L) return if (isSwahili) "Sasa hivi" else "Just now"

        val calNow = Calendar.getInstance(tzDar).apply { timeInMillis = nowMillis }
        val calMsg = Calendar.getInstance(tzDar).apply { time = date }
        if (calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
            calNow.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
        ) {
            return SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tzDar }.format(date)
        }
        val yesterday = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (yesterday.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == calMsg.get(Calendar.DAY_OF_YEAR)
        ) {
            return if (isSwahili) "Jana" else "Yesterday"
        }
        return SimpleDateFormat("dd MMM", Locale.US).apply { timeZone = tzDar }.format(date)
    }

    /**
     * Merges notifications from the new top-level `notifications` collection and
     * legacy `users/{uid}/notifications` subcollection without duplicates.
     */
    fun mergeNotifications(
        topLevel: List<AppNotification>,
        legacy: List<AppNotification>
    ): List<AppNotification> {
        val taggedTop = topLevel.map { it.copy(sourceCollection = "notifications") }
        val taggedLegacy = legacy.map { it.copy(sourceCollection = "legacy") }
        val seenIds = taggedTop.mapNotNull { it.id.takeIf(String::isNotBlank) }.toSet()
        val combined = buildList {
            addAll(taggedTop)
            taggedLegacy.forEach { item ->
                if (item.id !in seenIds) add(item)
            }
        }
        return combined.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun isNotificationEnabled(type: NotificationType, prefs: NotificationPreferences): Boolean = when (type) {
        NotificationType.NEW_MESSAGE -> prefs.newMessages
        NotificationType.PROPERTY_INQUIRY -> prefs.propertyInquiries
        NotificationType.VIEWING_REQUEST -> prefs.viewingRequests
        NotificationType.LISTING_SUBMITTED,
        NotificationType.LISTING_APPROVED,
        NotificationType.LISTING_REJECTED,
        NotificationType.LISTING_EXPIRING -> prefs.listingUpdates
        NotificationType.PAYMENT_RECEIVED,
        NotificationType.PAYMENT_APPROVED,
        NotificationType.PAYMENT_REJECTED -> prefs.paymentUpdates
        NotificationType.ANNOUNCEMENT -> prefs.announcements
    }

    fun encodeChatImageUriToBase64(context: Context, uri: Uri): EncodedChatImage? {
        return runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxDim = 900
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > maxDim) {
                val ratio = maxDim.toFloat() / longest.toFloat()
                val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true)
            } else {
                decoded
            }

            var quality = 80
            var bytes: ByteArray
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 10
            } while (bytes.size > 165_000 && quality >= 30)

            val w = scaled.width
            val h = scaled.height
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            if (bytes.size > MAX_ATTACHMENT_SIZE_BYTES) return null
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > MAX_ATTACHMENT_BASE64_LENGTH) return null
            EncodedChatImage(
                base64 = base64,
                width = w,
                height = h,
                sizeBytes = bytes.size.toLong(),
                mimeType = "image/jpeg"
            )
        }.getOrNull()
    }

    fun decodeBase64Image(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
