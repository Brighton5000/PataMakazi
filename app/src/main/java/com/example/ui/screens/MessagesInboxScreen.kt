package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorCard
import com.example.ui.components.LoadingView
import com.example.ui.components.PropertyImage
import com.example.ui.theme.EmeraldPrimary

@Composable
fun MessagesInboxScreen(
    myUid: String,
    conversationsState: UiState<List<Conversation>>,
    participantStates: Map<String, ConversationParticipant>,
    onBack: () -> Unit,
    onOpenConversation: (Conversation) -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("messages_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
            }
            Text(
                AppCopy.messagesTitle(lang),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            val totalUnread = participantStates.values.sumOf { it.unreadCount }
            if (totalUnread > 0) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = EmeraldPrimary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = tr("$totalUnread mpya", "$totalUnread unread", lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Search conversations input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(tr("Tafuta mazungumzo au nyumba...", "Search conversations or properties...", lang))
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Futa")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("messages_search_input")
        )

        Spacer(modifier = Modifier.height(6.dp))

        when (conversationsState) {
            is UiState.Loading -> LoadingView()
            is UiState.Error -> ErrorCard(conversationsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                val filtered = remember(conversationsState.data, myUid, searchQuery) {
                    ChatUtils.filterConversations(conversationsState.data, myUid, searchQuery)
                }
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = if (searchQuery.isBlank()) {
                            tr("Hakuna Mazungumzo", "No Conversations Yet", lang)
                        } else {
                            tr("Hakuna Matokeo", "No Matches", lang)
                        },
                        subtitle = if (searchQuery.isBlank()) {
                            tr(
                                "Fungua tangazo lolote la nyumba kisha bofya \"Tuma Ujumbe\" kuanza mazungumzo na mmiliki au dalali.",
                                "Open any property listing and tap \"Send Message\" to chat directly with the owner or agent.",
                                lang
                            )
                        } else {
                            tr(
                                "Jaribu kutafuta kwa jina lingine au kichwa cha tangazo.",
                                "Try a different contact name or property title.",
                                lang
                            )
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { conv ->
                            val unread = participantStates[conv.id]?.unreadCount ?: 0L
                            ConversationInboxRow(
                                conversation = conv,
                                myUid = myUid,
                                unreadCount = unread,
                                onClick = { onOpenConversation(conv) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationInboxRow(
    conversation: Conversation,
    myUid: String,
    unreadCount: Long,
    onClick: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val peerName = conversation.peerName(myUid)
    val peerPhoto = conversation.peerPhoto(myUid)
    val peerRole = conversation.peerRoleEnum(myUid)
    val timeLabel = ChatUtils.formatConversationTime(
        conversation.lastMessageAt ?: conversation.updatedAt,
        isSwahili = lang == AppLanguage.SW
    )
    val isUnread = unreadCount > 0L

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isUnread) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (isUnread) 1.2.dp else 1.dp,
            if (isUnread) EmeraldPrimary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PeerAvatar(name = peerName, photoUrl = peerPhoto, sizeDp = 48)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = peerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.SW) peerRole.labelSw else peerRole.labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnread) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (conversation.lastMessageTypeEnum == MessageType.IMAGE) {
                                Icon(
                                    Icons.Rounded.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (conversation.lastMessageTypeEnum == MessageType.PROPERTY) {
                                Icon(
                                    Icons.Rounded.HomeWork,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            val preview = conversation.lastMessageText.ifBlank {
                                tr("Mazungumzo yameanzishwa", "Conversation started", lang)
                            }
                            val prefix = if (conversation.lastMessageSenderId == myUid) tr("Wewe: ", "You: ", lang) else ""
                            Text(
                                text = prefix + preview,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isUnread) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = EmeraldPrimary
                            ) {
                                Text(
                                    text = unreadCount.coerceAtMost(99L).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (conversation.hasProperty) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PropertyImage(
                            imageKey = conversation.propertyThumbnail.ifBlank { "res:house" },
                            contentDescription = conversation.propertyTitle,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = conversation.propertyTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    if (conversation.propertyPriceTsh > 0) append(formatTsh(conversation.propertyPriceTsh))
                                    if (conversation.propertyLocation.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(conversation.propertyLocation)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeerAvatar(name: String, photoUrl: String, sizeDp: Int = 40) {
    if (photoUrl.isNotBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        val initials = name.trim().split(" ")
            .filter(String::isNotBlank)
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "PM" }
        Surface(
            modifier = Modifier.size(sizeDp.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
