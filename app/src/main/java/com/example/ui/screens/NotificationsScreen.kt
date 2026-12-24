package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PataMakaziNotificationHelper
import com.example.localization.AppCopy
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorCard
import com.example.ui.components.LoadingView
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold

private enum class NotificationFilter(val labelSw: String, val labelEn: String) {
    ALL("Zote", "All"),
    UNREAD("Hazijasomwa", "Unread"),
    MESSAGES("Ujumbe", "Messages"),
    PROPERTIES("Matangazo", "Listings"),
    PAYMENTS("Malipo", "Payments")
}

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    preferences: NotificationPreferences = NotificationPreferences(),
    onBack: () -> Unit,
    onMarkRead: (AppNotification) -> Unit,
    onMarkAllRead: (List<AppNotification>) -> Unit,
    onDelete: (AppNotification) -> Unit,
    onSavePreferences: (NotificationPreferences) -> Unit = {},
    onOpenConversationById: (String) -> Unit = {},
    onOpenPropertyById: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val items = (notificationsState as? UiState.Success)?.data.orEmpty()
    var filter by remember { mutableStateOf(NotificationFilter.ALL) }
    var showPrefsDialog by remember { mutableStateOf(false) }

    val filtered = remember(items, filter) {
        when (filter) {
            NotificationFilter.ALL -> items
            NotificationFilter.UNREAD -> items.filter { !it.read }
            NotificationFilter.MESSAGES -> items.filter {
                it.typeEnum in setOf(NotificationType.NEW_MESSAGE, NotificationType.PROPERTY_INQUIRY, NotificationType.VIEWING_REQUEST)
            }
            NotificationFilter.PROPERTIES -> items.filter {
                it.typeEnum in setOf(NotificationType.LISTING_SUBMITTED, NotificationType.LISTING_APPROVED, NotificationType.LISTING_REJECTED, NotificationType.LISTING_EXPIRING, NotificationType.ANNOUNCEMENT)
            }
            NotificationFilter.PAYMENTS -> items.filter {
                it.typeEnum in setOf(NotificationType.PAYMENT_RECEIVED, NotificationType.PAYMENT_APPROVED, NotificationType.PAYMENT_REJECTED)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            PataMakaziNotificationHelper.ensureChannels(context)
        }
    }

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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
                }
                Text(AppCopy.notificationsTitle(lang), style = MaterialTheme.typography.headlineMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (items.any { !it.read }) {
                    TextButton(onClick = { onMarkAllRead(items) }) {
                        Text(tr("Soma Zote", "Read All", lang))
                    }
                }
                IconButton(
                    onClick = { showPrefsDialog = true },
                    modifier = Modifier.testTag("notifications_settings_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = tr("Mipangilio ya arifa", "Notification settings", lang))
                }
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NotificationFilter.entries.forEach { f ->
                val count = if (f == NotificationFilter.UNREAD) items.count { !it.read } else null
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = {
                        Text(
                            if (count != null && count > 0) "${tr(f.labelSw, f.labelEn, lang)} ($count)"
                            else tr(f.labelSw, f.labelEn, lang)
                        )
                    }
                )
            }
        }

        when (notificationsState) {
            is UiState.Loading -> LoadingView()
            is UiState.Error -> ErrorCard(notificationsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.NotificationsNone,
                        title = tr("Hakuna Arifa", "No Notifications", lang),
                        subtitle = tr(
                            "Taarifa za ujumbe mpya, maombi ya kuona nyumba, matangazo, malipo na matangazo ya msimamizi zitaonekana hapa.",
                            "Updates about new messages, viewing requests, listings, payments and announcements will show here.",
                            lang
                        )
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { "${it.sourceCollection}_${it.id}" }) { n ->
                            val (icon, tint) = notificationIcon(n.typeEnum)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (!n.read) onMarkRead(n)
                                        if (n.conversationId.isNotBlank()) {
                                            onOpenConversationById(n.conversationId)
                                        } else if (n.propertyId.isNotBlank()) {
                                            onOpenPropertyById(n.propertyId)
                                        }
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = if (n.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    1.dp,
                                    if (n.read) MaterialTheme.colorScheme.outlineVariant else EmeraldPrimary.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Surface(
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        color = tint.copy(alpha = 0.16f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!n.read) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .background(EmeraldPrimary, CircleShape)
                                                )
                                            }
                                            Text(
                                                text = n.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (n.read) FontWeight.Medium else FontWeight.Bold
                                            )
                                        }
                                        Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatDateTime(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onDelete(n) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Futa", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrefsDialog) {
        var newMsg by remember(preferences) { mutableStateOf(preferences.newMessages) }
        var propInq by remember(preferences) { mutableStateOf(preferences.propertyInquiries) }
        var viewing by remember(preferences) { mutableStateOf(preferences.viewingRequests) }
        var listings by remember(preferences) { mutableStateOf(preferences.listingUpdates) }
        var payments by remember(preferences) { mutableStateOf(preferences.paymentUpdates) }
        var ann by remember(preferences) { mutableStateOf(preferences.announcements) }
        var push by remember(preferences) { mutableStateOf(preferences.pushEnabled) }
        val hasSysPerm = PataMakaziNotificationHelper.hasNotificationPermission(context)

        AlertDialog(
            onDismissRequest = { showPrefsDialog = false },
            title = { Text(tr("Mipangilio ya Arifa", "Notification Preferences", lang)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!hasSysPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        FilledTonalButton(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("Ruhusu Arifa za Simu", "Enable Device Notifications", lang))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    PrefSwitchRow(tr("Ujumbe Mpya", "New Messages", lang), newMsg) { newMsg = it }
                    PrefSwitchRow(tr("Maswali ya Nyumba", "Property Inquiries", lang), propInq) { propInq = it }
                    PrefSwitchRow(tr("Maombi ya Kuona Nyumba", "Viewing Requests", lang), viewing) { viewing = it }
                    PrefSwitchRow(tr("Hali ya Matangazo", "Listing Updates", lang), listings) { listings = it }
                    PrefSwitchRow(tr("Hali ya Malipo", "Payment Updates", lang), payments) { payments = it }
                    PrefSwitchRow(tr("Matangazo ya Msimamizi", "Admin Announcements", lang), ann) { ann = it }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    PrefSwitchRow(tr("Arifa za Papo Hapo (Device)", "Device Alerts", lang), push) {
                        push = it
                        if (it && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasSysPerm) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSavePreferences(
                        preferences.copy(
                            newMessages = newMsg,
                            propertyInquiries = propInq,
                            viewingRequests = viewing,
                            listingUpdates = listings,
                            paymentUpdates = payments,
                            announcements = ann,
                            pushEnabled = push
                        )
                    )
                    showPrefsDialog = false
                }) {
                    Text(tr("Hifadhi", "Save", lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPrefsDialog = false }) {
                    Text(tr("Ghairi", "Cancel", lang))
                }
            }
        )
    }
}

@Composable
private fun PrefSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun notificationIcon(type: NotificationType): Pair<ImageVector, Color> = when (type) {
    NotificationType.NEW_MESSAGE -> Icons.Rounded.ChatBubble to EmeraldPrimary
    NotificationType.PROPERTY_INQUIRY -> Icons.Rounded.QuestionAnswer to EmeraldPrimary
    NotificationType.LISTING_APPROVED -> Icons.Rounded.CheckCircle to EmeraldPrimary
    NotificationType.LISTING_REJECTED -> Icons.Rounded.Cancel to Color(0xFFB3261E)
    NotificationType.PAYMENT_APPROVED -> Icons.Rounded.Verified to EmeraldPrimary
    NotificationType.PAYMENT_REJECTED -> Icons.Rounded.Error to Color(0xFFB3261E)
    NotificationType.PAYMENT_RECEIVED -> Icons.Rounded.Payments to SavannahGold
    NotificationType.LISTING_EXPIRING -> Icons.Rounded.Schedule to SavannahGold
    NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign to SavannahGold
    else -> Icons.Rounded.HomeWork to EmeraldPrimary
}
