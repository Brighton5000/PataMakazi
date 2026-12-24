package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.PataMakaziRepository
import com.example.data.friendlyFirestoreMessage
import com.example.localization.AppLanguage
import com.example.model.*
import com.example.ui.theme.ThemeMode
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class PataMakaziViewModel(
    private val repository: PataMakaziRepository,
    private val chatRepository: ChatRepository,
    private val currentUser: FirebaseUser
) : ViewModel() {

    val uid: String = currentUser.uid

    private val _language = MutableStateFlow(AppLanguage.SW)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _filter = MutableStateFlow(PropertyFilter())
    val filter: StateFlow<PropertyFilter> = _filter.asStateFlow()

    private val _userLocation = MutableStateFlow<GeoPoint?>(null)
    val userLocation: StateFlow<GeoPoint?> = _userLocation.asStateFlow()

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val isBootstrapAdmin: Boolean =
        RolePermissions.isBootstrapAdminEmail(currentUser.email, currentUser.isEmailVerified)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(uid)
            .toUiState("profile")

    private val hasAdminMarker: StateFlow<Boolean> =
        repository.observeIsAdminMarker(uid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val isAdmin: StateFlow<Boolean> =
        hasAdminMarker.map { marker ->
            RolePermissions.canAccessAdmin(isBootstrapAdmin, marker)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), isBootstrapAdmin)

    val userRole: StateFlow<UserRole> =
        combine(userProfile, isAdmin) { state, admin ->
            if (admin) UserRole.ADMIN
            else {
                val r = (state as? UiState.Success)?.data?.roleEnum ?: UserRole.CUSTOMER
                // Never treat an unbacked ADMIN role string as admin in UI
                if (r == UserRole.ADMIN) UserRole.CUSTOMER else r
            }
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            if (isBootstrapAdmin) UserRole.ADMIN else UserRole.CUSTOMER
        )

    val canPublish: StateFlow<Boolean> =
        combine(userProfile, userRole) { state, role ->
            val status = (state as? UiState.Success)?.data?.accountStatusEnum ?: AccountStatus.ACTIVE
            RolePermissions.canPublish(role, status)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), isBootstrapAdmin)

    val approvedProperties: StateFlow<UiState<List<Property>>> =
        repository.observeApprovedProperties(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("approvedProperties")

    val filteredWithDistance: StateFlow<List<PropertyWithDistance>> =
        combine(approvedProperties, _filter, _userLocation, isAdmin) { state, f, loc, admin ->
            val items = (state as? UiState.Success)?.data.orEmpty()
            LocationUtils.filterAndComputeDistances(
                properties = items,
                filter = f,
                userLocation = loc,
                viewerUid = uid,
                isAdmin = admin
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredProperties: StateFlow<List<Property>> =
        filteredWithDistance.map { list -> list.map { it.property } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myProperties: StateFlow<UiState<List<Property>>> =
        repository.observeMyProperties(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myProperties")

    val favourites: StateFlow<UiState<List<Favourite>>> =
        repository.observeFavourites(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("favourites")

    private val topLevelNotifications: Flow<List<AppNotification>> =
        chatRepository.observeTopLevelNotifications(uid).catch { emit(emptyList()) }

    private val legacyNotifications: Flow<List<AppNotification>> =
        repository.observeNotifications(uid).catch { emit(emptyList()) }

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        combine(topLevelNotifications, legacyNotifications) { top, leg ->
            ChatUtils.mergeNotifications(top, leg)
        }.toUiState("notifications")

    val unreadNotificationCount: StateFlow<Int> =
        notifications.map { state ->
            (state as? UiState.Success)?.data?.count { !it.read } ?: 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val notificationPreferences: StateFlow<NotificationPreferences> =
        chatRepository.observeNotificationPreferences(uid)
            .map { it ?: NotificationPreferences(userId = uid) }
            .catch { emit(NotificationPreferences(userId = uid)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationPreferences(userId = uid))

    // --- REAL-TIME CHAT ---
    val conversations: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeMyConversations(uid)
            .toUiState("conversations")

    val participantStates: StateFlow<Map<String, ConversationParticipant>> =
        chatRepository.observeMyParticipantStates(uid)
            .map { list -> list.associateBy { it.conversationId } }
            .catch { emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val unreadMessagesCount: StateFlow<Int> =
        participantStates.map { map ->
            map.values.sumOf { it.unreadCount }.toInt()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val _activeConversationId = MutableStateFlow<String?>(null)

    val activeMessages: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else chatRepository.observeMessages(convId, uid)
                .onEach { list -> chatRepository.markMessagesDelivered(list) }
                .toUiStateFlow()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeAttachments: StateFlow<Map<String, MessageAttachment>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyMap())
            else chatRepository.observeAttachments(convId, uid).catch { emit(emptyMap()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val enabledProviders: StateFlow<UiState<List<PaymentProvider>>> =
        repository.observeEnabledProviders(uid)
            .toUiState("enabledProviders")

    val myPayments: StateFlow<UiState<List<PaymentSubmission>>> =
        repository.observeMyPayments(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("myPayments")

    val ownerInquiries: StateFlow<UiState<List<PropertyInquiry>>> =
        repository.observeOwnerInquiries(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("ownerInquiries")

    val customerInquiries: StateFlow<UiState<List<PropertyInquiry>>> =
        repository.observeCustomerInquiries(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("customerInquiries")

    val platformSettings: StateFlow<UiState<PlatformSettings?>> =
        repository.observePlatformSettings(uid)
            .toUiState("platformSettings")

    val activeAnnouncements: StateFlow<UiState<List<Announcement>>> =
        repository.observeActiveAnnouncements(uid)
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            .toUiState("activeAnnouncements")

    // Admin streams — only subscribed when isAdmin is true
    val adminUsers: StateFlow<UiState<List<UserProfile>>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllUsersAdmin(uid).toUiStateFlow()
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminProperties: StateFlow<UiState<List<Property>>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllPropertiesAdmin(uid)
                .map { l -> l.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
                .toUiStateFlow()
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminPayments: StateFlow<UiState<List<PaymentSubmission>>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllPaymentsAdmin(uid)
                .map { l -> l.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
                .toUiStateFlow()
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminProviders: StateFlow<UiState<List<PaymentProvider>>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllProvidersAdmin(uid).toUiStateFlow()
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminAnnouncements: StateFlow<UiState<List<Announcement>>> =
        isAdmin.flatMapLatest { admin ->
            if (admin) repository.observeAllAnnouncementsAdmin(uid)
                .map { l -> l.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
                .toUiStateFlow()
            else flowOf(UiState.Success(emptyList()))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUser.uid,
                displayName = currentUser.displayName.orEmpty(),
                email = currentUser.email.orEmpty(),
                photoUrl = currentUser.photoUrl?.toString().orEmpty(),
                emailVerified = currentUser.isEmailVerified
            )
        }
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun updateFilter(transform: (PropertyFilter) -> PropertyFilter) {
        _filter.value = transform(_filter.value)
    }

    fun setUserLocation(point: GeoPoint) {
        _userLocation.value = point
    }

    fun clearFilters() {
        _filter.value = PropertyFilter()
    }

    fun currentProfileOrFallback(): UserProfile =
        (userProfile.value as? UiState.Success)?.data ?: UserProfile(
            userId = uid,
            fullName = currentUser.displayName.orEmpty().ifBlank { "Mtumiaji" },
            email = currentUser.email.orEmpty(),
            photoUrl = currentUser.photoUrl?.toString().orEmpty(),
            role = if (isBootstrapAdmin) UserRole.ADMIN.name else UserRole.CUSTOMER.name
        )

    fun currentSettingsOrDefault(): PlatformSettings =
        (platformSettings.value as? UiState.Success)?.data ?: PlatformSettings()

    // --- ACTIONS ---
    fun toggleFavourite(property: Property, currentlySaved: Boolean) {
        viewModelScope.launch {
            repository.toggleFavourite(uid, property, currentlySaved)
                .onSuccess {
                    emitMsg(if (currentlySaved) "Imeondolewa kwenye Vipendwa." else "Imehifadhiwa kwenye Vipendwa.")
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun recordPropertyView(property: Property) {
        if (property.ownerId == uid || property.id.isBlank()) return
        viewModelScope.launch {
            repository.incrementPropertyViews(property.id)
        }
    }

    fun submitProperty(
        title: String,
        description: String,
        category: PropertyCategory,
        listingType: ListingType,
        priceTsh: Long,
        region: String,
        district: String,
        specificLocation: String,
        bedrooms: Long,
        bathrooms: Long,
        ownerPhone: String,
        photoUrls: List<String>,
        representedOwnerName: String = "",
        ward: String = "",
        neighborhood: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        locationVisibility: LocationVisibility = LocationVisibility.APPROXIMATE,
        onSuccess: (String) -> Unit
    ) {
        if (!canPublish.value) {
            emitMsg("Akaunti ya Mteja haiwezi kuweka tangazo. Omba jukumu la Mmiliki au Dalali kwa msimamizi.")
            return
        }
        runAction {
            repository.submitProperty(
                ownerProfile = currentProfileOrFallback(),
                title = title,
                description = description,
                category = category,
                listingType = listingType,
                priceTsh = priceTsh,
                region = region,
                district = district,
                specificLocation = specificLocation,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                ownerPhone = ownerPhone,
                photoUrls = photoUrls,
                representedOwnerName = representedOwnerName,
                country = LocationUtils.DEFAULT_COUNTRY,
                ward = ward,
                neighborhood = neighborhood,
                address = address,
                latitude = latitude,
                longitude = longitude,
                locationVisibility = locationVisibility,
                autoApproveForAdmin = isAdmin.value
            ).onSuccess { id ->
                emitMsg(
                    if (isAdmin.value) "Tangazo limechapishwa moja kwa moja."
                    else "Tangazo limetumwa kwa msimamizi kwa ukaguzi."
                )
                onSuccess(id)
            }.onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun updateProperty(
        property: Property,
        title: String,
        description: String,
        category: PropertyCategory,
        listingType: ListingType,
        priceTsh: Long,
        region: String,
        district: String,
        specificLocation: String,
        bedrooms: Long,
        bathrooms: Long,
        ownerPhone: String,
        availability: AvailabilityStatus,
        photoUrls: List<String>,
        representedOwnerName: String = "",
        ward: String = "",
        neighborhood: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        locationVisibility: LocationVisibility = LocationVisibility.APPROXIMATE,
        onSuccess: () -> Unit
    ) {
        if (!canPublish.value) {
            emitMsg("Huna ruhusa ya kuhariri tangazo hili.")
            return
        }
        runAction {
            repository.updateProperty(
                property = property,
                actorProfile = currentProfileOrFallback(),
                title = title,
                description = description,
                category = category,
                listingType = listingType,
                priceTsh = priceTsh,
                region = region,
                district = district,
                specificLocation = specificLocation,
                bedrooms = bedrooms,
                bathrooms = bathrooms,
                ownerPhone = ownerPhone,
                availability = availability,
                photoUrls = photoUrls,
                representedOwnerName = representedOwnerName,
                country = property.country.ifBlank { LocationUtils.DEFAULT_COUNTRY },
                ward = ward,
                neighborhood = neighborhood,
                address = address,
                latitude = latitude,
                longitude = longitude,
                locationVisibility = locationVisibility,
                isAdmin = isAdmin.value
            ).onSuccess {
                emitMsg("Tangazo limesasishwa.")
                onSuccess()
            }.onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun deleteProperty(propertyId: String) {
        if (!canPublish.value && !isAdmin.value) {
            emitMsg("Huna ruhusa ya kufuta tangazo hili.")
            return
        }
        runAction {
            repository.deleteProperty(propertyId)
                .onSuccess { emitMsg("Tangazo limefutwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun updateProfile(fullName: String, phone: String, region: String, district: String, onSuccess: () -> Unit) {
        runAction {
            repository.updateProfile(uid, fullName, phone, region, district)
                .onSuccess {
                    emitMsg("Wasifu umesasishwa.")
                    onSuccess()
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun requestRoleUpgrade(requestedRole: UserRole) {
        runAction {
            repository.requestRoleUpgrade(uid, requestedRole)
                .onSuccess {
                    emitMsg("Ombi la kuwa ${requestedRole.labelSw} limetumwa kwa msimamizi.")
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun cancelRoleRequest() {
        runAction {
            repository.clearRoleRequest(uid)
                .onSuccess { emitMsg("Ombi la kubadili jukumu limefutwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun requestVerification() {
        runAction {
            repository.requestAccountVerification(uid)
                .onSuccess { emitMsg("Ombi la uthibitisho limetumwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun submitInquiry(
        property: Property,
        type: InquiryType,
        message: String,
        preferredDate: String,
        phone: String,
        onSuccess: () -> Unit
    ) {
        runAction {
            repository.submitInquiry(currentProfileOrFallback(), property, type, message, preferredDate, phone)
                .onSuccess {
                    emitMsg("Ombi lako limetumwa kwa mmiliki/dalali.")
                    onSuccess()
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun updateInquiryStatus(inquiryId: String, status: InquiryStatus) {
        runAction {
            repository.updateInquiryStatus(inquiryId, status)
                .onSuccess { emitMsg("Hali ya ombi imesasishwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun submitPayment(
        reference: String,
        purpose: PaymentPurpose,
        amountTsh: Long,
        provider: PaymentProvider,
        transactionId: String,
        propertyId: String,
        propertyTitle: String,
        evidenceNote: String,
        evidencePhotoUri: String,
        evidenceImageBase64: String,
        previousPaymentId: String = "",
        onSuccess: () -> Unit
    ) {
        runAction {
            repository.submitPayment(
                user = currentProfileOrFallback(),
                reference = reference,
                purpose = purpose,
                amountTsh = amountTsh,
                settings = currentSettingsOrDefault(),
                provider = provider,
                transactionId = transactionId,
                propertyId = propertyId,
                propertyTitle = propertyTitle,
                evidenceNote = evidenceNote,
                evidencePhotoUri = evidencePhotoUri,
                evidenceImageBase64 = evidenceImageBase64,
                previousPaymentId = previousPaymentId
            ).onSuccess {
                emitMsg("Malipo yametumwa kwa uhakiki wa msimamizi.")
                onSuccess()
            }.onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun markNotificationRead(notification: AppNotification) {
        viewModelScope.launch {
            if (notification.sourceCollection == "legacy") {
                repository.markNotificationRead(uid, notification.id)
            } else {
                chatRepository.markTopLevelNotificationRead(notification.id)
            }
        }
    }

    fun deleteNotification(notification: AppNotification) {
        viewModelScope.launch {
            if (notification.sourceCollection == "legacy") {
                repository.deleteNotification(uid, notification.id)
            } else {
                chatRepository.deleteTopLevelNotification(notification.id)
            }
        }
    }

    fun markAllNotificationsRead(items: List<AppNotification>) {
        viewModelScope.launch {
            items.filter { !it.read }.forEach { n ->
                if (n.sourceCollection == "legacy") {
                    repository.markNotificationRead(uid, n.id)
                } else {
                    chatRepository.markTopLevelNotificationRead(n.id)
                }
            }
        }
    }

    fun saveNotificationPreferences(prefs: NotificationPreferences) {
        runAction {
            chatRepository.saveNotificationPreferences(prefs)
                .onSuccess { emitMsg("Mipangilio ya arifa imehifadhiwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    // --- CHAT ACTIONS ---
    fun setActiveConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun startConversationForProperty(property: Property, onOpened: (Conversation) -> Unit) {
        if (property.ownerId.isBlank() || property.ownerId == uid) return
        runAction {
            chatRepository.getOrCreateConversation(
                me = currentProfileOrFallback(),
                peerId = property.ownerId,
                peerName = property.ownerName,
                peerRole = property.ownerRoleEnum,
                property = property
            ).onSuccess { conv ->
                _activeConversationId.value = conv.id
                onOpened(conv)
            }.onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun sendChatText(conversation: Conversation, text: String, onSent: () -> Unit) {
        runAction {
            chatRepository.sendTextMessage(conversation, currentProfileOrFallback(), text)
                .onSuccess { onSent() }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun sendChatImage(
        conversation: Conversation,
        image: EncodedChatImage,
        caption: String,
        onSent: () -> Unit
    ) {
        runAction {
            chatRepository.sendImageMessage(conversation, currentProfileOrFallback(), image, caption)
                .onSuccess { onSent() }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun sharePropertyInChat(conversation: Conversation, property: Property) {
        runAction {
            chatRepository.sendPropertyCardMessage(conversation, currentProfileOrFallback(), property)
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun markConversationRead(conversation: Conversation, messages: List<ChatMessage>) {
        viewModelScope.launch {
            chatRepository.markConversationRead(conversation, messages)
        }
    }

    // --- ADMIN ACTIONS (strictly guarded; Firestore rules enforce server-side) ---
    private fun requireAdminAction(): Boolean {
        if (!isAdmin.value) {
            emitMsg("Huna ruhusa ya kufanya kitendo hiki cha msimamizi.")
            return false
        }
        return true
    }

    fun adminModerateProperty(property: Property, status: PropertyStatus, featured: Boolean? = null, reason: String = "") {
        if (!requireAdminAction()) return
        runAction {
            repository.adminModerateProperty(property, status, featured, reason)
                .onSuccess { emitMsg("Hali ya tangazo imesasishwa: ${status.labelSw}.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminUpdateUserStatus(
        targetUser: UserProfile,
        accountStatus: AccountStatus? = null,
        verificationStatus: VerificationStatus? = null
    ) {
        if (!requireAdminAction()) return
        val targetUid = targetUser.userId.ifBlank { targetUser.id }
        runAction {
            repository.adminUpdateUserStatus(targetUid, targetUser.email, accountStatus, verificationStatus)
                .onSuccess { emitMsg("Taarifa za mtumiaji zimesasishwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminUpdateUserRole(targetUser: UserProfile, newRole: UserRole) {
        if (!requireAdminAction()) return
        val targetUid = targetUser.userId.ifBlank { targetUser.id }
        if (!RolePermissions.canChangeTargetRole(isAdmin.value, targetUser.email, newRole)) {
            emitMsg("Akaunti kuu ya msimamizi haiwezi kushushwa cheo.")
            return
        }
        runAction {
            repository.adminUpdateUserRole(targetUid, targetUser.email, targetUser.roleEnum, newRole)
                .onSuccess { emitMsg("Jukumu limebadilishwa kuwa ${newRole.labelSw}.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminSaveProvider(
        code: PaymentProviderCode,
        displayName: String,
        paymentNumber: String,
        recipientName: String,
        instructionsSw: String,
        enabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (!requireAdminAction()) return
        runAction {
            repository.adminSavePaymentProvider(code, displayName, paymentNumber, recipientName, instructionsSw, enabled)
                .onSuccess {
                    emitMsg("Mipangilio ya $displayName imehifadhiwa.")
                    onSuccess()
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminVerifyPayment(
        payment: PaymentSubmission,
        status: PaymentStatus,
        reason: String = "",
        adminNote: String = "",
        applyToLinkedProperty: Boolean = false
    ) {
        if (!requireAdminAction()) return
        runAction {
            repository.adminVerifyPayment(payment, status, reason, adminNote, applyToLinkedProperty)
                .onSuccess { emitMsg("Malipo ${payment.reference}: ${status.labelSw}.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminSaveSettings(settings: PlatformSettings) {
        if (!requireAdminAction()) return
        runAction {
            repository.adminSaveSettings(settings)
                .onSuccess { emitMsg("Mipangilio ya jukwaa imehifadhiwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminPublishAnnouncement(title: String, message: String, onSuccess: () -> Unit) {
        if (!requireAdminAction()) return
        val targetUids = (adminUsers.value as? UiState.Success)?.data
            ?.map { it.userId.ifBlank { it.id } }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        runAction {
            repository.adminPublishAnnouncement(title, message, targetUids)
                .onSuccess {
                    emitMsg("Tangazo la jukwaa limechapishwa.")
                    onSuccess()
                }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminDeleteAnnouncement(id: String) {
        if (!requireAdminAction()) return
        runAction {
            repository.adminDeleteAnnouncement(id)
                .onSuccess { emitMsg("Tangazo limefutwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminSeedDefaultProviders() {
        if (!requireAdminAction()) return
        runAction {
            repository.adminSeedDefaultProviders()
                .onSuccess { emitMsg("Mitandao 4 ya malipo imeanzishwa. Weka namba za malipo sasa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    fun adminSeedSampleProperties() {
        if (!requireAdminAction()) return
        runAction {
            repository.adminSeedSampleProperties(currentProfileOrFallback())
                .onSuccess { emitMsg("Matangazo 6 ya mfano wa Tanzania yameongezwa.") }
                .onFailure { emitMsg(friendlyFirestoreMessage(it)) }
        }
    }

    private fun runAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun emitMsg(msg: String) {
        _feedback.tryEmit(msg)
    }

    private fun <T> Flow<T>.toUiStateFlow(): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Stream error", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError)))
            }

    private fun <T> Flow<T>.toUiState(tag: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val rootError = fsError ?: error
                Log.w(TAG, "Error observing $tag", rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "PataMakaziVM"
    }
}
