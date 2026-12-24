package com.example.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PataMakaziNotificationHelper
import com.example.data.signOutUser
import com.example.localization.AppCopy
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.screens.*
import com.example.viewmodel.PataMakaziViewModel

enum class MainTab(
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector
) {
    HOME(Icons.Rounded.Home, Icons.Outlined.Home),
    SEARCH(Icons.Rounded.Search, Icons.Outlined.Search),
    ADD(Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    SAVED(Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder),
    ACCOUNT(Icons.Rounded.Person, Icons.Outlined.PersonOutline)
}

sealed interface AppOverlay {
    data object None : AppOverlay
    data class PropertyDetail(val property: Property) : AppOverlay
    data class EditProperty(val property: Property) : AppOverlay
    data object UserDashboard : AppOverlay
    data class Payments(val purpose: PaymentPurpose = PaymentPurpose.LISTING_FEE, val property: Property? = null) : AppOverlay
    data object Notifications : AppOverlay
    data object MessagesInbox : AppOverlay
    data class Chat(val conversation: Conversation) : AppOverlay
    data class PropertyMap(val focusProperty: Property? = null) : AppOverlay
    data object AdminDashboard : AppOverlay
}

@Composable
fun PataMakaziApp(
    viewModel: PataMakaziViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val lang by viewModel.language.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val userRole by viewModel.userRole.collectAsStateWithLifecycle()
    val canPublish by viewModel.canPublish.collectAsStateWithLifecycle()
    val propertiesState by viewModel.approvedProperties.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val favouritesState by viewModel.favourites.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val notificationPrefs by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val unreadCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val participantStates by viewModel.participantStates.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val settingsState by viewModel.platformSettings.collectAsStateWithLifecycle()
    val announcementsState by viewModel.activeAnnouncements.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data ?: viewModel.currentProfileOrFallback()
    val settings = (settingsState as? UiState.Success)?.data ?: PlatformSettings()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val allApproved = (propertiesState as? UiState.Success)?.data.orEmpty()
    val favouriteItems = (favouritesState as? UiState.Success)?.data.orEmpty()
    val favouriteIds = remember(favouriteItems) { favouriteItems.map { it.propertyId }.toSet() }

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var overlay by remember { mutableStateOf<AppOverlay>(AppOverlay.None) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(overlay) {
        val current = overlay
        viewModel.setActiveConversation(if (current is AppOverlay.Chat) current.conversation.id else null)
    }

    // Trigger local device alert only for newly arriving unread notifications (after initial load)
    var seenNotificationIds by remember { mutableStateOf<Set<String>?>(null) }
    LaunchedEffect(notificationsState, notificationPrefs, overlay) {
        val list = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val known = seenNotificationIds
        if (known == null) {
            seenNotificationIds = list.map { it.id }.toSet()
            return@LaunchedEffect
        }
        val fresh = list.filter { it.id !in known && !it.read }
        seenNotificationIds = known + list.map { it.id }
        if (notificationPrefs.pushEnabled) {
            fresh.take(3).forEach { n ->
                val isViewingThisChat = (overlay as? AppOverlay.Chat)?.conversation?.id == n.conversationId &&
                    n.conversationId.isNotBlank()
                if (!isViewingThisChat && ChatUtils.isNotificationEnabled(n.typeEnum, notificationPrefs)) {
                    PataMakaziNotificationHelper.showLocalNotification(
                        context = context,
                        id = n.id.hashCode(),
                        title = n.title,
                        body = n.message,
                        isMessage = n.typeEnum == NotificationType.NEW_MESSAGE
                    )
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides lang) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            if (overlay != AppOverlay.None) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0)
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (val current = overlay) {
                            is AppOverlay.PropertyDetail -> {
                                LaunchedEffect(current.property.id) {
                                    viewModel.recordPropertyView(current.property)
                                }
                                PropertyDetailScreen(
                                    property = current.property,
                                    isSaved = favouriteIds.contains(current.property.id),
                                    defaultUserPhone = profile.phone,
                                    myUid = viewModel.uid,
                                    isAdmin = isAdmin,
                                    isBusy = isBusy,
                                    onBack = { overlay = AppOverlay.None },
                                    onToggleSave = {
                                        viewModel.toggleFavourite(current.property, favouriteIds.contains(current.property.id))
                                    },
                                    onOpenFullMap = { overlay = AppOverlay.PropertyMap(current.property) },
                                    onMessageOwner = {
                                        viewModel.startConversationForProperty(current.property) { conv ->
                                            overlay = AppOverlay.Chat(conv)
                                        }
                                    },
                                    onSubmitInquiry = { type, msg, date, phone, onDone ->
                                        viewModel.submitInquiry(current.property, type, msg, date, phone, onDone)
                                    }
                                )
                            }
                            is AppOverlay.EditProperty -> {
                                AddPropertyScreen(
                                    editingProperty = current.property,
                                    defaultPhone = profile.phone,
                                    listingFeeTsh = settings.listingFeeTsh,
                                    userRole = userRole,
                                    isAdmin = isAdmin,
                                    isBusy = isBusy,
                                    onBack = { overlay = AppOverlay.UserDashboard },
                                    onSubmitNew = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                                    onUpdateExisting = { prop, title, desc, cat, type, price, reg, dist, loc, beds, baths, phone, avail, photos, repOwner, ward, neigh, addr, lat, lng, vis ->
                                        viewModel.updateProperty(
                                            prop, title, desc, cat, type, price, reg, dist, loc, beds, baths, phone, avail, photos, repOwner,
                                            ward = ward, neighborhood = neigh, address = addr, latitude = lat, longitude = lng, locationVisibility = vis
                                        ) { overlay = AppOverlay.UserDashboard }
                                    }
                                )
                            }
                            is AppOverlay.UserDashboard -> {
                                val myPropertiesState by viewModel.myProperties.collectAsStateWithLifecycle()
                                val ownerInquiriesState by viewModel.ownerInquiries.collectAsStateWithLifecycle()
                                val customerInquiriesState by viewModel.customerInquiries.collectAsStateWithLifecycle()
                                UserDashboardScreen(
                                    userRole = userRole,
                                    canPublish = canPublish,
                                    myPropertiesState = myPropertiesState,
                                    inquiriesState = ownerInquiriesState,
                                    customerInquiriesState = customerInquiriesState,
                                    onBack = { overlay = AppOverlay.None },
                                    onAddProperty = {
                                        overlay = AppOverlay.None
                                        activeTab = MainTab.ADD
                                    },
                                    onEditProperty = { prop -> overlay = AppOverlay.EditProperty(prop) },
                                    onDeleteProperty = { viewModel.deleteProperty(it) },
                                    onPayForProperty = { prop, purpose ->
                                        overlay = AppOverlay.Payments(purpose, prop)
                                    },
                                    onUpdateInquiryStatus = { id, st -> viewModel.updateInquiryStatus(id, st) }
                                )
                            }
                            is AppOverlay.Payments -> {
                                val enabledProvidersState by viewModel.enabledProviders.collectAsStateWithLifecycle()
                                val myPaymentsState by viewModel.myPayments.collectAsStateWithLifecycle()
                                PaymentCenterScreen(
                                    providersState = enabledProvidersState,
                                    paymentsState = myPaymentsState,
                                    settings = settings,
                                    userRole = userRole,
                                    accountStatus = profile.accountStatusEnum,
                                    initialPurpose = current.purpose,
                                    targetProperty = current.property,
                                    isBusy = isBusy,
                                    onBack = { overlay = AppOverlay.None },
                                    onSubmitPayment = { ref, purpose, amount, prov, txId, propId, propTitle, note, uri, b64, prevId, onDone ->
                                        viewModel.submitPayment(
                                            ref, purpose, amount, prov, txId, propId, propTitle, note, uri, b64, prevId, onDone
                                        )
                                    }
                                )
                            }
                            is AppOverlay.Notifications -> {
                                val allConvs = (conversationsState as? UiState.Success)?.data.orEmpty()
                                NotificationsScreen(
                                    notificationsState = notificationsState,
                                    preferences = notificationPrefs,
                                    onBack = { overlay = AppOverlay.None },
                                    onMarkRead = { viewModel.markNotificationRead(it) },
                                    onMarkAllRead = { viewModel.markAllNotificationsRead(it) },
                                    onDelete = { viewModel.deleteNotification(it) },
                                    onSavePreferences = { viewModel.saveNotificationPreferences(it) },
                                    onOpenConversationById = { convId ->
                                        val found = allConvs.firstOrNull { it.id == convId }
                                        overlay = if (found != null) AppOverlay.Chat(found) else AppOverlay.MessagesInbox
                                    },
                                    onOpenPropertyById = { propId ->
                                        allApproved.firstOrNull { it.id == propId }?.let {
                                            overlay = AppOverlay.PropertyDetail(it)
                                        }
                                    }
                                )
                            }
                            is AppOverlay.MessagesInbox -> {
                                MessagesInboxScreen(
                                    myUid = viewModel.uid,
                                    conversationsState = conversationsState,
                                    participantStates = participantStates,
                                    onBack = { overlay = AppOverlay.None },
                                    onOpenConversation = { conv -> overlay = AppOverlay.Chat(conv) }
                                )
                            }
                            is AppOverlay.Chat -> {
                                val activeMessagesState by viewModel.activeMessages.collectAsStateWithLifecycle()
                                val activeAttachments by viewModel.activeAttachments.collectAsStateWithLifecycle()
                                val linked = allApproved.firstOrNull { it.id == current.conversation.propertyId }
                                ChatScreen(
                                    conversation = current.conversation,
                                    myUid = viewModel.uid,
                                    messagesState = activeMessagesState,
                                    attachments = activeAttachments,
                                    linkedProperty = linked,
                                    isBusy = isBusy,
                                    onBack = { overlay = AppOverlay.MessagesInbox },
                                    onOpenPropertyById = { propId ->
                                        allApproved.firstOrNull { it.id == propId }?.let {
                                            overlay = AppOverlay.PropertyDetail(it)
                                        }
                                    },
                                    onSendText = { text, onDone ->
                                        viewModel.sendChatText(current.conversation, text, onDone)
                                    },
                                    onSendImage = { img, caption, onDone ->
                                        viewModel.sendChatImage(current.conversation, img, caption, onDone)
                                    },
                                    onSharePropertyCard = { prop ->
                                        viewModel.sharePropertyInChat(current.conversation, prop)
                                    },
                                    onMarkRead = { msgs ->
                                        viewModel.markConversationRead(current.conversation, msgs)
                                    }
                                )
                            }
                            is AppOverlay.PropertyMap -> {
                                PropertyMapScreen(
                                    properties = allApproved,
                                    filter = filter,
                                    userLocation = userLocation,
                                    viewerUid = viewModel.uid,
                                    isAdmin = isAdmin,
                                    initialFocusProperty = current.focusProperty,
                                    onUpdateFilter = { viewModel.updateFilter(it) },
                                    onUserLocationUpdated = { viewModel.setUserLocation(it) },
                                    onOpenProperty = { prop -> overlay = AppOverlay.PropertyDetail(prop) },
                                    onBack = { overlay = AppOverlay.None }
                                )
                            }
                            is AppOverlay.AdminDashboard -> {
                                if (isAdmin) {
                                    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
                                    val adminPropsState by viewModel.adminProperties.collectAsStateWithLifecycle()
                                    val adminPaymentsState by viewModel.adminPayments.collectAsStateWithLifecycle()
                                    val adminProvidersState by viewModel.adminProviders.collectAsStateWithLifecycle()
                                    val adminAnnouncementsState by viewModel.adminAnnouncements.collectAsStateWithLifecycle()
                                    AdminDashboardScreen(
                                        usersState = adminUsersState,
                                        propertiesState = adminPropsState,
                                        paymentsState = adminPaymentsState,
                                        providersState = adminProvidersState,
                                        announcementsState = adminAnnouncementsState,
                                        settings = settings,
                                        isBusy = isBusy,
                                        onBack = { overlay = AppOverlay.None },
                                        onModerateProperty = { prop, status, feat, reason ->
                                            viewModel.adminModerateProperty(prop, status, feat, reason)
                                        },
                                        onDeleteProperty = { viewModel.deleteProperty(it) },
                                        onUpdateUserStatus = { targetUser, acc, ver ->
                                            viewModel.adminUpdateUserStatus(targetUser, acc, ver)
                                        },
                                        onUpdateUserRole = { targetUser, newRole ->
                                            viewModel.adminUpdateUserRole(targetUser, newRole)
                                        },
                                        onVerifyPayment = { pay, status, reason, adminNote, applyBenefit ->
                                            viewModel.adminVerifyPayment(pay, status, reason, adminNote, applyBenefit)
                                        },
                                        onSaveProvider = { code, name, num, rec, instr, enabled, onDone ->
                                            viewModel.adminSaveProvider(code, name, num, rec, instr, enabled, onDone)
                                        },
                                        onSeedDefaultProviders = { viewModel.adminSeedDefaultProviders() },
                                        onSeedSampleProperties = { viewModel.adminSeedSampleProperties() },
                                        onSaveSettings = { viewModel.adminSaveSettings(it) },
                                        onPublishAnnouncement = { t, m, onDone ->
                                            viewModel.adminPublishAnnouncement(t, m, onDone)
                                        },
                                        onDeleteAnnouncement = { viewModel.adminDeleteAnnouncement(it) }
                                    )
                                } else {
                                    LaunchedEffect(isAdmin) {
                                        if (!isAdmin) overlay = AppOverlay.None
                                    }
                                }
                            }
                            AppOverlay.None -> Unit
                        }
                    }
                }
            } else {
                val tabLabel: (MainTab) -> String = { tab ->
                    when (tab) {
                        MainTab.HOME -> AppCopy.navHome(lang)
                        MainTab.SEARCH -> AppCopy.navSearch(lang)
                        MainTab.ADD -> AppCopy.navAdd(lang)
                        MainTab.SAVED -> AppCopy.navSaved(lang)
                        MainTab.ACCOUNT -> AppCopy.navAccount(lang)
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 4.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.iconSelected else tab.iconUnselected,
                                                contentDescription = tabLabel(tab)
                                            )
                                        },
                                        label = { Text(tabLabel(tab), maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.statusBarsPadding()
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                MainTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = {
                                            Icon(
                                                if (selected) tab.iconSelected else tab.iconUnselected,
                                                contentDescription = tabLabel(tab)
                                            )
                                        },
                                        label = { Text(tabLabel(tab)) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (activeTab) {
                                MainTab.HOME -> HomeScreen(
                                    propertiesState = propertiesState,
                                    favouritesIds = favouriteIds,
                                    announcements = announcements,
                                    unreadNotifications = unreadCount,
                                    unreadMessages = unreadMessagesCount,
                                    userName = profile.fullName,
                                    isAdmin = isAdmin,
                                    onOpenSearch = { activeTab = MainTab.SEARCH },
                                    onOpenMap = { overlay = AppOverlay.PropertyMap() },
                                    onSelectCategory = { cat ->
                                        viewModel.updateFilter { it.copy(category = cat) }
                                        activeTab = MainTab.SEARCH
                                    },
                                    onOpenProperty = { overlay = AppOverlay.PropertyDetail(it) },
                                    onToggleSave = { prop ->
                                        viewModel.toggleFavourite(prop, favouriteIds.contains(prop.id))
                                    },
                                    onOpenMessages = { overlay = AppOverlay.MessagesInbox },
                                    onOpenNotifications = { overlay = AppOverlay.Notifications },
                                    onOpenAdmin = { overlay = AppOverlay.AdminDashboard },
                                    onSeedSampleData = { viewModel.adminSeedSampleProperties() }
                                )

                                MainTab.SEARCH -> {
                                    val filteredWithDistance by viewModel.filteredWithDistance.collectAsStateWithLifecycle()
                                    val filteredResults = remember(filteredWithDistance) { filteredWithDistance.map { it.property } }
                                    SearchScreen(
                                        filter = filter,
                                        results = filteredResults,
                                        resultsWithDistance = filteredWithDistance,
                                        userLocation = userLocation,
                                        favouritesIds = favouriteIds,
                                        onUpdateFilter = { viewModel.updateFilter(it) },
                                        onUserLocationUpdated = { viewModel.setUserLocation(it) },
                                        onOpenMap = { overlay = AppOverlay.PropertyMap() },
                                        onClearFilters = { viewModel.clearFilters() },
                                        onOpenProperty = { overlay = AppOverlay.PropertyDetail(it) },
                                        onToggleSave = { prop ->
                                            viewModel.toggleFavourite(prop, favouriteIds.contains(prop.id))
                                        }
                                    )
                                }

                                MainTab.ADD -> if (canPublish) {
                                    AddPropertyScreen(
                                        defaultPhone = profile.phone,
                                        listingFeeTsh = settings.listingFeeTsh,
                                        userRole = userRole,
                                        isAdmin = isAdmin,
                                        isBusy = isBusy,
                                        onSubmitNew = { title, desc, cat, type, price, reg, dist, loc, beds, baths, phone, photos, repOwner, ward, neigh, addr, lat, lng, vis ->
                                            viewModel.submitProperty(
                                                title, desc, cat, type, price, reg, dist, loc, beds, baths, phone, photos, repOwner,
                                                ward = ward, neighborhood = neigh, address = addr, latitude = lat, longitude = lng, locationVisibility = vis
                                            ) {
                                                overlay = AppOverlay.UserDashboard
                                            }
                                        },
                                        onUpdateExisting = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .statusBarsPadding()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(56.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = tr("Ruhusa ya Kuweka Tangazo", "Publishing Access Required", lang),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = tr(
                                                "Akaunti za Wamiliki na Madalali walioidhinishwa na msimamizi pekee zinaweza kuweka matangazo ya nyumba.",
                                                "Only Property Owners and Agents approved by an administrator can publish listings.",
                                                lang
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(20.dp))
                                        val pending = profile.requestedRoleEnum
                                        if (pending != null) {
                                            Text(
                                                text = tr(
                                                    "Ombi lako la kuwa ${pending.labelSw} linasubiri idhini ya msimamizi.",
                                                    "Your request to become an ${pending.labelEn} is pending admin approval.",
                                                    lang
                                                ),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary,
                                                textAlign = TextAlign.Center
                                            )
                                        } else {
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = { viewModel.requestRoleUpgrade(UserRole.OWNER) },
                                                    enabled = !isBusy && profile.isActive
                                                ) {
                                                    Text(tr("Omba Mmiliki", "Request Owner", lang))
                                                }
                                                OutlinedButton(
                                                    onClick = { viewModel.requestRoleUpgrade(UserRole.AGENT) },
                                                    enabled = !isBusy && profile.isActive
                                                ) {
                                                    Text(tr("Omba Dalali", "Request Agent", lang))
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        TextButton(onClick = { activeTab = MainTab.SEARCH }) {
                                            Text(tr("Endelea Kutafuta Nyumba", "Continue Browsing", lang))
                                        }
                                    }
                                }

                                MainTab.SAVED -> FavouritesScreen(
                                    favouritesState = favouritesState,
                                    allApprovedProperties = allApproved,
                                    onOpenProperty = { overlay = AppOverlay.PropertyDetail(it) },
                                    onRemoveFavourite = { fav ->
                                        val dummy = Property(id = fav.propertyId, title = fav.title)
                                        viewModel.toggleFavourite(dummy, true)
                                    },
                                    onExplore = { activeTab = MainTab.SEARCH }
                                )

                                MainTab.ACCOUNT -> AccountScreen(
                                    profile = profile,
                                    userRole = userRole,
                                    isAdmin = isAdmin,
                                    unreadNotifications = unreadCount,
                                    unreadMessages = unreadMessagesCount,
                                    themeMode = themeMode,
                                    isBusy = isBusy,
                                    onLanguageChange = { viewModel.setLanguage(it) },
                                    onThemeModeChange = { viewModel.setThemeMode(it) },
                                    onUpdateProfile = { name, phone, reg, dist, onDone ->
                                        viewModel.updateProfile(name, phone, reg, dist, onDone)
                                    },
                                    onRequestRoleUpgrade = { viewModel.requestRoleUpgrade(it) },
                                    onCancelRoleRequest = { viewModel.cancelRoleRequest() },
                                    onRequestVerification = { viewModel.requestVerification() },
                                    onOpenDashboard = { overlay = AppOverlay.UserDashboard },
                                    onOpenMessages = { overlay = AppOverlay.MessagesInbox },
                                    onOpenPayments = {
                                        overlay = AppOverlay.Payments(
                                            purpose = if (canPublish) PaymentPurpose.LISTING_FEE else PaymentPurpose.RENTAL_PAYMENT
                                        )
                                    },
                                    onOpenNotifications = { overlay = AppOverlay.Notifications },
                                    onOpenAdmin = { if (isAdmin) overlay = AppOverlay.AdminDashboard },
                                    onSignOut = {
                                        signOutUser(CredentialManager.create(context), scope, onSignedOut)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
