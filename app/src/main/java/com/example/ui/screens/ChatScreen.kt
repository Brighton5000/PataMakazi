package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChatScreen(
    conversation: Conversation,
    myUid: String,
    messagesState: UiState<List<ChatMessage>>,
    attachments: Map<String, MessageAttachment>,
    linkedProperty: Property?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onOpenPropertyById: (String) -> Unit,
    onSendText: (String, () -> Unit) -> Unit,
    onSendImage: (EncodedChatImage, String, () -> Unit) -> Unit,
    onSharePropertyCard: (Property) -> Unit,
    onMarkRead: (List<ChatMessage>) -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var pendingPreviewUri by remember { mutableStateOf<Uri?>(null) }
    var pendingEncoded by remember { mutableStateOf<EncodedChatImage?>(null) }
    var pendingCaption by remember { mutableStateOf("") }
    var isEncoding by remember { mutableStateOf(false) }
    var imageError by remember { mutableStateOf<String?>(null) }
    var fullScreenBase64 by remember { mutableStateOf<String?>(null) }

    val peerName = conversation.peerName(myUid)
    val peerPhoto = conversation.peerPhoto(myUid)
    val peerRole = conversation.peerRoleEnum(myUid)
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    // Mark incoming messages read whenever list updates
    LaunchedEffect(messages.size, conversation.id) {
        if (messages.isNotEmpty()) {
            onMarkRead(messages)
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPreviewUri = uri
            pendingEncoded = null
            pendingCaption = ""
            imageError = null
            isEncoding = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ChatUtils.encodeChatImageUriToBase64(context, uri)
                }
                pendingEncoded = encoded
                if (encoded == null) {
                    imageError = tr("Imeshindikana kusindika picha. Jaribu picha nyingine.", "Could not process image. Try another photo.", lang)
                }
                isEncoding = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .navigationBarsPadding()
    ) {
        // Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
                }
                PeerAvatar(name = peerName, photoUrl = peerPhoto, sizeDp = 40)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (lang == AppLanguage.SW) peerRole.labelSw else peerRole.labelEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (linkedProperty != null) {
                    IconButton(
                        onClick = { onSharePropertyCard(linkedProperty) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("chat_share_property_button")
                    ) {
                        Icon(
                            Icons.Rounded.HomeWork,
                            contentDescription = tr("Tuma kadi ya nyumba", "Share property card", lang),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Pinned Linked Property Context Banner
        if (conversation.hasProperty) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPropertyById(conversation.propertyId) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("chat_property_banner"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PropertyImage(
                        imageKey = conversation.propertyThumbnail.ifBlank { "res:house" },
                        contentDescription = conversation.propertyTitle,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = conversation.propertyTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (conversation.propertyPriceTsh > 0) {
                            Text(
                                text = formatTsh(conversation.propertyPriceTsh),
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (conversation.propertyLocation.isNotBlank()) {
                            Text(
                                text = conversation.propertyLocation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(
                        Icons.Rounded.OpenInNew,
                        contentDescription = tr("Fungua tangazo", "Open listing", lang),
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Messages List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorCard(messagesState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.MarkChatUnread,
                            title = tr("Anza Mazungumzo", "Start the Conversation", lang),
                            subtitle = tr(
                                "Tuma ujumbe au picha ya nyumba kwa $peerName. Mazungumzo haya ni ya faragha kati yenu wawili pekee.",
                                "Send a message or property photo to $peerName. This conversation is private between the two of you.",
                                lang
                            )
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                val isMine = msg.senderId == myUid
                                val att = attachments[msg.attachmentId]
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    attachment = att,
                                    onOpenImage = { fullScreenBase64 = it },
                                    onOpenProperty = onOpenPropertyById
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.testTag("chat_attach_photo_button")
                ) {
                    Icon(
                        Icons.Rounded.AddPhotoAlternate,
                        contentDescription = tr("Tuma picha", "Send photo", lang),
                        tint = EmeraldPrimary
                    )
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= ChatUtils.MAX_MESSAGE_LENGTH) draft = it },
                    placeholder = {
                        Text(tr("Andika ujumbe...", "Write a message...", lang))
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                FilledIconButton(
                    onClick = {
                        val toSend = draft
                        if (toSend.isNotBlank()) {
                            onSendText(toSend) { draft = "" }
                        }
                    },
                    enabled = draft.isNotBlank() && !isBusy,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = tr("Tuma", "Send", lang),
                        tint = Color.White
                    )
                }
            }
        }
    }

    // Image Preview Dialog before Sending
    if (pendingPreviewUri != null) {
        val previewBitmap = remember(pendingEncoded) {
            pendingEncoded?.base64?.let { ChatUtils.decodeBase64Image(it) }
        }
        AlertDialog(
            onDismissRequest = {
                pendingPreviewUri = null
                pendingEncoded = null
            },
            title = { Text(tr("Hakiki Picha Kabla ya Kutuma", "Preview Photo Before Sending", lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        isEncoding -> {
                            CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                            Text(tr("Inaandaa picha...", "Preparing image...", lang), style = MaterialTheme.typography.bodySmall)
                        }
                        previewBitmap != null -> {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = tr("Hakiki picha", "Image preview", lang),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Text(
                                text = "${pendingEncoded?.width ?: 0}x${pendingEncoded?.height ?: 0} • ${((pendingEncoded?.sizeBytes ?: 0L) / 1024)} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        imageError != null -> {
                            Text(imageError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = pendingCaption,
                        onValueChange = { if (it.length <= 500) pendingCaption = it },
                        label = { Text(tr("Maelezo (si lazima)", "Caption (optional)", lang)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = pendingEncoded != null && !isEncoding && !isBusy,
                    onClick = {
                        val enc = pendingEncoded ?: return@Button
                        onSendImage(enc, pendingCaption) {
                            pendingPreviewUri = null
                            pendingEncoded = null
                            pendingCaption = ""
                        }
                    },
                    modifier = Modifier.testTag("chat_confirm_send_photo_button")
                ) {
                    Text(tr("Tuma Picha", "Send Photo", lang))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingPreviewUri = null
                    pendingEncoded = null
                }) {
                    Text(tr("Ghairi", "Cancel", lang))
                }
            }
        )
    }

    // Full-Screen Image Viewer Dialog
    fullScreenBase64?.let { b64 ->
        val bmp = remember(b64) { ChatUtils.decodeBase64Image(b64) }
        Dialog(
            onDismissRequest = { fullScreenBase64 = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullScreenBase64 = null }
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = tr("Picha kamili", "Full-screen photo", lang),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                }
                IconButton(
                    onClick = { fullScreenBase64 = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = tr("Funga", "Close", lang), tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    attachment: MessageAttachment?,
    onOpenImage: (String) -> Unit,
    onOpenProperty: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val bubbleColor = if (isMine) EmeraldPrimary else MaterialTheme.colorScheme.surface
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            PeerAvatar(name = message.senderName, photoUrl = message.senderPhotoUrl, sizeDp = 28)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Surface(
            modifier = Modifier.widthIn(max = 280.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            color = bubbleColor,
            border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!isMine && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Image attachment
                if (message.typeEnum == MessageType.IMAGE) {
                    val bmp = remember(attachment?.imageBase64) {
                        attachment?.imageBase64?.let { ChatUtils.decodeBase64Image(it) }
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = tr("Picha iliyotumwa", "Shared photo", lang),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenImage(attachment!!.imageBase64) }
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(metaColor.copy(alpha = 0.15f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = metaColor)
                            Text(
                                tr("Inapakia picha...", "Loading photo...", lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = metaColor
                            )
                        }
                    }
                }

                // Linked Property Card inside message
                if (message.hasPropertyCard) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenProperty(message.propertyId) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PropertyImage(
                                imageKey = message.propertyThumbnail.ifBlank { "res:house" },
                                contentDescription = message.propertyTitle,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    message.propertyTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (message.propertyPriceTsh > 0) {
                                    Text(
                                        formatTsh(message.propertyPriceTsh),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White else EmeraldPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (message.propertyLocation.isNotBlank()) {
                                    Text(
                                        message.propertyLocation,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = metaColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ChatUtils.formatMessageTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = metaColor
                    )
                    if (isMine) {
                        val (icon, tint, label) = when (message.statusEnum) {
                            MessageStatus.READ -> Triple(Icons.Rounded.DoneAll, Color(0xFFA7F3D0), tr("Imesomwa", "Read", lang))
                            MessageStatus.DELIVERED -> Triple(Icons.Rounded.DoneAll, Color.White.copy(alpha = 0.85f), tr("Imefikishwa", "Delivered", lang))
                            MessageStatus.SENT -> Triple(Icons.Rounded.Done, Color.White.copy(alpha = 0.8f), tr("Imetumwa", "Sent", lang))
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = tint,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
