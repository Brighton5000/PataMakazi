package com.example

import com.example.model.AppNotification
import com.example.model.ChatUtils
import com.example.model.Conversation
import com.example.model.NotificationPreferences
import com.example.model.NotificationType
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ChatUtilsTest {

    @Test
    fun buildConversationId_isDeterministicSymmetricAndPropertyScoped() {
        val id1 = ChatUtils.buildConversationId("owner_1", "customer_2", "prop_a")
        val id2 = ChatUtils.buildConversationId("customer_2", "owner_1", "prop_a")
        val idOtherProp = ChatUtils.buildConversationId("owner_1", "customer_2", "prop_b")
        val idGeneral = ChatUtils.buildConversationId("owner_1", "customer_2", null)

        assertEquals(id1, id2)
        assertTrue(id1.startsWith("conv_"))
        assertNotEquals(id1, idOtherProp)
        assertNotEquals(id1, idGeneral)
    }

    @Test
    fun canAccessConversation_enforcesExactTwoParticipants() {
        val participants = listOf("customer_1", "owner_2")
        assertTrue(ChatUtils.canAccessConversation("customer_1", participants))
        assertTrue(ChatUtils.canAccessConversation("owner_2", participants))
        assertFalse(ChatUtils.canAccessConversation("admin_99", participants))
        assertFalse(ChatUtils.canAccessConversation("agent_3", participants))
        assertFalse(ChatUtils.canAccessConversation("", participants))
        assertFalse(ChatUtils.canAccessConversation("customer_1", listOf("customer_1")))
    }

    @Test
    fun validateMessageText_trimsAndCapsLength() {
        assertNull(ChatUtils.validateMessageText("   \n\t  "))
        assertEquals("Habari!", ChatUtils.validateMessageText("  Habari!  "))
        val oversized = "A".repeat(ChatUtils.MAX_MESSAGE_LENGTH + 250)
        assertEquals(ChatUtils.MAX_MESSAGE_LENGTH, ChatUtils.validateMessageText(oversized)?.length)
    }

    @Test
    fun filterConversations_sortsByRecencyAndSearchesPeerOrProperty() {
        val t1 = Timestamp(Date(1_700_000_000_000L))
        val t2 = Timestamp(Date(1_700_000_060_000L))
        val c1 = Conversation(
            id = "c1",
            participantIds = listOf("me", "owner_1"),
            participantNames = mapOf("me" to "Mimi", "owner_1" to "Juma Bakari"),
            propertyTitle = "Nyumba Masaki",
            propertyLocation = "Kinondoni, Dar",
            lastMessageText = "Karibu sana",
            lastMessageAt = t1
        )
        val c2 = Conversation(
            id = "c2",
            participantIds = listOf("me", "agent_2"),
            participantNames = mapOf("me" to "Mimi", "agent_2" to "Amina Dalali"),
            propertyTitle = "Apartment Mikocheni",
            propertyLocation = "Mikocheni",
            lastMessageText = "Bei ni nafuu",
            lastMessageAt = t2
        )

        val allSorted = ChatUtils.filterConversations(listOf(c1, c2), "me", "")
        assertEquals(listOf("c2", "c1"), allSorted.map { it.id })

        val byPeer = ChatUtils.filterConversations(listOf(c1, c2), "me", "juma")
        assertEquals(listOf("c1"), byPeer.map { it.id })

        val byLocation = ChatUtils.filterConversations(listOf(c1, c2), "me", "mikocheni")
        assertEquals(listOf("c2"), byLocation.map { it.id })
    }

    @Test
    fun mergeNotifications_deduplicatesByIdAndPrefersTopLevel() {
        val older = Timestamp(Date(1_700_000_000_000L))
        val newer = Timestamp(Date(1_700_000_120_000L))
        val top = listOf(
            AppNotification(id = "n1", title = "Top version", read = true, createdAt = newer),
            AppNotification(id = "n2", title = "New message", read = false, createdAt = older)
        )
        val legacy = listOf(
            AppNotification(id = "n1", title = "Legacy duplicate", read = false, createdAt = older),
            AppNotification(id = "n3", title = "Legacy announcement", read = false, createdAt = newer)
        )

        val merged = ChatUtils.mergeNotifications(top, legacy)
        assertEquals(3, merged.size)
        val n1 = merged.first { it.id == "n1" }
        assertEquals("Top version", n1.title)
        assertEquals("notifications", n1.sourceCollection)
        assertEquals("legacy", merged.first { it.id == "n3" }.sourceCollection)
        assertEquals("n2", merged.last().id)
    }

    @Test
    fun isNotificationEnabled_mapsEveryNotificationTypeToItsPreference() {
        val prefs = NotificationPreferences(
            userId = "u1",
            newMessages = false,
            propertyInquiries = true,
            viewingRequests = false,
            listingUpdates = true,
            paymentUpdates = false,
            announcements = true
        )

        assertFalse(ChatUtils.isNotificationEnabled(NotificationType.NEW_MESSAGE, prefs))
        assertTrue(ChatUtils.isNotificationEnabled(NotificationType.PROPERTY_INQUIRY, prefs))
        assertFalse(ChatUtils.isNotificationEnabled(NotificationType.VIEWING_REQUEST, prefs))
        assertTrue(ChatUtils.isNotificationEnabled(NotificationType.LISTING_APPROVED, prefs))
        assertTrue(ChatUtils.isNotificationEnabled(NotificationType.LISTING_REJECTED, prefs))
        assertFalse(ChatUtils.isNotificationEnabled(NotificationType.PAYMENT_APPROVED, prefs))
        assertFalse(ChatUtils.isNotificationEnabled(NotificationType.PAYMENT_REJECTED, prefs))
        assertTrue(ChatUtils.isNotificationEnabled(NotificationType.ANNOUNCEMENT, prefs))
    }

    @Test
    fun formatConversationTime_handlesNowTodayAndYesterday() {
        // 2026-12-23 12:00:00 EAT (UTC+3) = 09:00:00 UTC
        val nowMillis = 1798016400000L
        assertEquals("Sasa hivi", ChatUtils.formatConversationTime(Timestamp(Date(nowMillis - 20_000L)), isSwahili = true, nowMillis = nowMillis))
        assertEquals("Just now", ChatUtils.formatConversationTime(Timestamp(Date(nowMillis - 20_000L)), isSwahili = false, nowMillis = nowMillis))
        assertEquals("Jana", ChatUtils.formatConversationTime(Timestamp(Date(nowMillis - 86_400_000L)), isSwahili = true, nowMillis = nowMillis))
        assertEquals("Yesterday", ChatUtils.formatConversationTime(Timestamp(Date(nowMillis - 86_400_000L)), isSwahili = false, nowMillis = nowMillis))
        assertEquals("", ChatUtils.formatConversationTime(null, isSwahili = true, nowMillis = nowMillis))
    }
}
