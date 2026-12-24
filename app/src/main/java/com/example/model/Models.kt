package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val labelSw: String, val labelEn: String) {
    CUSTOMER("Mteja", "Customer"),
    OWNER("Mmiliki wa Nyumba", "Property Owner"),
    AGENT("Dalali / Wakala", "Agent"),
    ADMIN("Msimamizi", "Administrator")
}

enum class VerificationStatus(val labelSw: String, val labelEn: String) {
    UNVERIFIED("Haijathibitishwa", "Unverified"),
    PENDING("Inasubiri Uthibitisho", "Pending Verification"),
    VERIFIED("Imethibitishwa", "Verified")
}

enum class AccountStatus(val labelSw: String, val labelEn: String) {
    ACTIVE("Hai", "Active"),
    SUSPENDED("Imesimamishwa", "Suspended")
}

enum class PropertyCategory(val labelSw: String, val labelEn: String, val shortSw: String, val defaultListingType: ListingType) {
    HOUSE_RENT("Nyumba ya Kupanga", "House for Rent", "Nyumba", ListingType.RENT),
    HOUSE_SALE("Nyumba ya Kuuza", "House for Sale", "Kuuza", ListingType.SALE),
    APARTMENT("Apartment", "Apartment", "Apartment", ListingType.RENT),
    ROOM_RENT("Chumba cha Kupanga", "Room for Rent", "Vyumba", ListingType.RENT),
    COMMERCIAL("Jengo la Biashara", "Commercial Building", "Biashara", ListingType.RENT),
    OFFICE_SHOP("Ofisi / Duka", "Office / Shop", "Ofisi", ListingType.RENT),
    LAND_SALE("Kiwanja / Ardhi", "Land for Sale", "Viwanja", ListingType.SALE)
}

enum class ListingType(val labelSw: String, val labelEn: String) {
    RENT("Kukodisha", "For Rent"),
    SALE("Kuuza", "For Sale")
}

enum class AvailabilityStatus(val labelSw: String, val labelEn: String) {
    AVAILABLE("Inapatikana", "Available"),
    RENTED("Imepangishwa", "Rented"),
    SOLD("Imeuzwa", "Sold")
}

enum class PropertyStatus(val labelSw: String, val labelEn: String) {
    PENDING("Inasubiri", "Pending"),
    APPROVED("Imeidhinishwa", "Approved"),
    REJECTED("Imekataliwa", "Rejected"),
    SUSPENDED("Imesimamishwa", "Suspended")
}

enum class PaymentProviderCode(val defaultName: String) {
    MPESA("M-Pesa"),
    TIGOPESA("Tigo Pesa"),
    AIRTELMONEY("Airtel Money"),
    HALOPESA("HaloPesa")
}

enum class PaymentPurpose(val labelSw: String, val labelEn: String) {
    LISTING_FEE("Ada ya Tangazo", "Listing Fee"),
    FEATURED_AD("Tangazo Maalum", "Featured Ad"),
    PREMIUM_PROMO("Promosheni ya Juu", "Premium Promotion"),
    RENTAL_PAYMENT("Malipo ya Kodi", "Rental Payment")
}

enum class PaymentStatus(val labelSw: String, val labelEn: String) {
    UNPAID("Haijalipwa", "Unpaid"),
    PENDING_VERIFICATION("Inasubiri Uthibitisho", "Pending Verification"),
    APPROVED("Imethibitishwa", "Approved"),
    REJECTED("Imekataliwa", "Rejected"),
    REFUNDED("Imerudishwa", "Refunded")
}

enum class InquiryType(val labelSw: String, val labelEn: String) {
    VIEWING("Ombi la Kuona", "Viewing Request"),
    INQUIRY("Ulizo", "Inquiry")
}

enum class InquiryStatus(val labelSw: String, val labelEn: String) {
    NEW("Mpya", "New"),
    CONTACTED("Imewasiliana", "Contacted"),
    SCHEDULED("Imepangwa", "Scheduled"),
    CLOSED("Imefungwa", "Closed")
}

enum class NotificationType {
    NEW_MESSAGE,
    PROPERTY_INQUIRY,
    LISTING_SUBMITTED,
    LISTING_APPROVED,
    LISTING_REJECTED,
    PAYMENT_RECEIVED,
    PAYMENT_APPROVED,
    PAYMENT_REJECTED,
    LISTING_EXPIRING,
    ANNOUNCEMENT,
    VIEWING_REQUEST
}

enum class MessageType {
    TEXT,
    IMAGE,
    PROPERTY
}

enum class MessageStatus {
    SENT,
    DELIVERED,
    READ
}

enum class LocationVisibility(val labelSw: String, val labelEn: String) {
    APPROXIMATE("Eneo la Makadirio (Faragha)", "Approximate Area (Private)"),
    EXACT("Eneo Halisi (Imeidhinishwa)", "Exact Pin (Authorized)"),
    REGION_ONLY("Mkoa na Wilaya Pekee", "Region & District Only")
}

enum class PropertySort(val labelSw: String, val labelEn: String) {
    NEWEST("Mpya zaidi", "Newest"),
    NEAREST("Karibu zaidi", "Nearest"),
    PRICE_LOW("Bei ndogo", "Lowest Price"),
    PRICE_HIGH("Bei kubwa", "Highest Price")
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: fallback

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val region: String = "Dar es Salaam",
    val district: String = "Kinondoni",
    val role: String = UserRole.CUSTOMER.name,
    val requestedRole: String = "",
    val verificationStatus: String = VerificationStatus.UNVERIFIED.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = safeEnum(role, UserRole.CUSTOMER)
    val requestedRoleEnum: UserRole?
        get() = when (requestedRole) {
            UserRole.OWNER.name -> UserRole.OWNER
            UserRole.AGENT.name -> UserRole.AGENT
            else -> null
        }
    val verificationEnum: VerificationStatus get() = safeEnum(verificationStatus, VerificationStatus.UNVERIFIED)
    val accountStatusEnum: AccountStatus get() = safeEnum(accountStatus, AccountStatus.ACTIVE)
    val isActive: Boolean get() = accountStatusEnum == AccountStatus.ACTIVE
    val canPublishProperties: Boolean get() = RolePermissions.canPublish(roleEnum, accountStatusEnum)
}

@Keep
@IgnoreExtraProperties
data class Property(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val ownerRole: String = UserRole.OWNER.name,
    val representedOwnerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = PropertyCategory.HOUSE_RENT.name,
    val listingType: String = ListingType.RENT.name,
    val priceTsh: Long = 0L,
    val region: String = "",
    val district: String = "",
    val ward: String = "",
    val specificLocation: String = "",
    val country: String = "Tanzania",
    val neighborhood: String = "",
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationVisibility: String = LocationVisibility.APPROXIMATE.name,
    val bedrooms: Long = 0L,
    val bathrooms: Long = 0L,
    val photoUrls: List<String> = emptyList(),
    val availability: String = AvailabilityStatus.AVAILABLE.name,
    val status: String = PropertyStatus.PENDING.name,
    val featured: Boolean = false,
    val viewsCount: Long = 0L,
    val rejectionReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: PropertyCategory get() = safeEnum(category, PropertyCategory.HOUSE_RENT)
    val listingTypeEnum: ListingType get() = safeEnum(listingType, ListingType.RENT)
    val availabilityEnum: AvailabilityStatus get() = safeEnum(availability, AvailabilityStatus.AVAILABLE)
    val statusEnum: PropertyStatus get() = safeEnum(status, PropertyStatus.PENDING)
    val ownerRoleEnum: UserRole get() = safeEnum(ownerRole, UserRole.OWNER)
    val locationVisibilityEnum: LocationVisibility get() = safeEnum(locationVisibility, LocationVisibility.APPROXIMATE)
    val coverImage: String get() = photoUrls.firstOrNull() ?: "res:house"
    val hasExactCoordinates: Boolean get() = LocationUtils.isValidCoordinates(latitude, longitude)
    val displayLocationShort: String
        get() = listOf(
            neighborhood.ifBlank { specificLocation },
            ward,
            district,
            region
        ).filter { it.isNotBlank() }.distinct().joinToString(", ")
}

@Keep
@IgnoreExtraProperties
data class Favourite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val title: String = "",
    val priceTsh: Long = 0L,
    val category: String = PropertyCategory.HOUSE_RENT.name,
    val listingType: String = ListingType.RENT.name,
    val region: String = "",
    val district: String = "",
    val coverImage: String = "res:house",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val listingTypeEnum: ListingType get() = safeEnum(listingType, ListingType.RENT)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderId: String = "",
    val conversationId: String = "",
    val propertyId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = NotificationType.ANNOUNCEMENT.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val sourceCollection: String = "notifications"
) {
    val typeEnum: NotificationType get() = safeEnum(type, NotificationType.ANNOUNCEMENT)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val participantRoles: Map<String, String> = emptyMap(),
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyThumbnail: String = "",
    val propertyPriceTsh: Long = 0L,
    val propertyLocation: String = "",
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerId(myUid: String): String = ChatUtils.otherParticipantId(participantIds, myUid)
    fun peerName(myUid: String): String = participantNames[peerId(myUid)].orEmpty().ifBlank { "Mtumiaji" }
    fun peerPhoto(myUid: String): String = participantPhotos[peerId(myUid)].orEmpty()
    fun peerRoleEnum(myUid: String): UserRole = safeEnum(participantRoles[peerId(myUid)], UserRole.CUSTOMER)
    val lastMessageTypeEnum: MessageType get() = safeEnum(lastMessageType, MessageType.TEXT)
    val hasProperty: Boolean get() = propertyId.isNotBlank() && propertyTitle.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class ConversationParticipant(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val userId: String = "",
    val otherUserId: String = "",
    val unreadCount: Long = 0L,
    val lastReadAt: Timestamp? = null,
    val muted: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val receiverId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String = "",
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val attachmentId: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyPriceTsh: Long = 0L,
    val propertyLocation: String = "",
    val propertyThumbnail: String = "",
    val status: String = MessageStatus.SENT.name,
    val read: Boolean = false,
    val deliveredAt: Timestamp? = null,
    val readAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val typeEnum: MessageType get() = safeEnum(messageType, MessageType.TEXT)
    val statusEnum: MessageStatus get() = safeEnum(status, MessageStatus.SENT)
    val hasPropertyCard: Boolean get() = propertyId.isNotBlank() && propertyTitle.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class MessageAttachment(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val messageId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val receiverId: String = "",
    val mimeType: String = "image/jpeg",
    val width: Int = 0,
    val height: Int = 0,
    val sizeBytes: Long = 0L,
    val imageBase64: String = "",
    val storagePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val newMessages: Boolean = true,
    val propertyInquiries: Boolean = true,
    val viewingRequests: Boolean = true,
    val listingUpdates: Boolean = true,
    val paymentUpdates: Boolean = true,
    val announcements: Boolean = true,
    val pushEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentProvider(
    @DocumentId val id: String = "",
    val code: String = PaymentProviderCode.MPESA.name,
    val displayName: String = "",
    val paymentNumber: String = "",
    val recipientName: String = "",
    val instructionsSw: String = "",
    val enabled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val codeEnum: PaymentProviderCode get() = safeEnum(code, PaymentProviderCode.MPESA)
    val configured: Boolean get() = paymentNumber.isNotBlank() && recipientName.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PaymentSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val reference: String = "",
    val purpose: String = PaymentPurpose.LISTING_FEE.name,
    val propertyId: String = "",
    val propertyTitle: String = "",
    val amountTsh: Long = 0L,
    val providerCode: String = PaymentProviderCode.MPESA.name,
    val providerName: String = "",
    val transactionId: String = "",
    val evidenceNote: String = "",
    val evidencePhotoUri: String = "",
    val evidenceImageBase64: String = "",
    val previousPaymentId: String = "",
    val status: String = PaymentStatus.UNPAID.name,
    val rejectionReason: String = "",
    val reviewedBy: String = "",
    val reviewedByEmail: String = "",
    val reviewedAt: Timestamp? = null,
    val adminNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val purposeEnum: PaymentPurpose get() = safeEnum(purpose, PaymentPurpose.LISTING_FEE)
    val statusEnum: PaymentStatus get() = safeEnum(status, PaymentStatus.UNPAID)
    val providerEnum: PaymentProviderCode get() = safeEnum(providerCode, PaymentProviderCode.MPESA)
    val hasEvidence: Boolean
        get() = evidenceNote.isNotBlank() || evidencePhotoUri.isNotBlank() || evidenceImageBase64.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PropertyInquiry(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val ownerId: String = "",
    val inquiryType: String = InquiryType.VIEWING.name,
    val message: String = "",
    val preferredDate: String = "",
    val status: String = InquiryStatus.NEW.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: InquiryType get() = safeEnum(inquiryType, InquiryType.VIEWING)
    val statusEnum: InquiryStatus get() = safeEnum(status, InquiryStatus.NEW)
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val listingFeeTsh: Long = 10000L,
    val featuredAdFeeTsh: Long = 25000L,
    val premiumPromoFeeTsh: Long = 50000L,
    val supportPhone: String = "",
    val supportWhatsApp: String = "",
    val disabledCategories: List<String> = emptyList(),
    val maintenanceMode: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PropertyFilter(
    val query: String = "",
    val region: String = "",
    val district: String = "",
    val ward: String = "",
    val neighborhood: String = "",
    val category: PropertyCategory? = null,
    val listingType: ListingType? = null,
    val minPriceTsh: Long? = null,
    val maxPriceTsh: Long? = null,
    val minBedrooms: Int = 0,
    val radiusKm: Int? = null,
    val referenceLat: Double? = null,
    val referenceLng: Double? = null,
    val sort: PropertySort = PropertySort.NEWEST
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            region.takeIf { it.isNotBlank() },
            district.takeIf { it.isNotBlank() },
            ward.takeIf { it.isNotBlank() },
            neighborhood.takeIf { it.isNotBlank() },
            category,
            listingType,
            minPriceTsh,
            maxPriceTsh,
            minBedrooms.takeIf { it > 0 },
            radiusKm
        ).size
}

/**
 * Pure role & permission matrix helpers mirroring firestore.rules.
 */
object RolePermissions {
    fun isBootstrapAdminEmail(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && email != null && email.trim().equals(TanzaniaData.ADMIN_EMAIL, ignoreCase = true)

    fun isProtectedBootstrapAccount(email: String?): Boolean =
        email != null && email.trim().equals(TanzaniaData.ADMIN_EMAIL, ignoreCase = true)

    fun defaultRegistrationRole(email: String?, emailVerified: Boolean): UserRole =
        if (isBootstrapAdminEmail(email, emailVerified)) UserRole.ADMIN else UserRole.CUSTOMER

    fun canAccessAdmin(isBootstrapAdmin: Boolean, hasAdminMarker: Boolean): Boolean =
        isBootstrapAdmin || hasAdminMarker

    fun canPublish(role: UserRole, accountStatus: AccountStatus = AccountStatus.ACTIVE): Boolean =
        accountStatus == AccountStatus.ACTIVE && role in setOf(UserRole.OWNER, UserRole.AGENT, UserRole.ADMIN)

    fun canRepresentOwner(role: UserRole): Boolean =
        role == UserRole.AGENT || role == UserRole.ADMIN

    fun ownerRoleForSubmission(role: UserRole): UserRole? = when (role) {
        UserRole.OWNER -> UserRole.OWNER
        UserRole.AGENT -> UserRole.AGENT
        UserRole.ADMIN -> UserRole.ADMIN
        UserRole.CUSTOMER -> null
    }

    fun canEditProperty(
        actorUid: String,
        actorRole: UserRole,
        actorStatus: AccountStatus,
        isAdmin: Boolean,
        property: Property
    ): Boolean {
        if (isAdmin) return true
        if (actorStatus != AccountStatus.ACTIVE) return false
        if (property.statusEnum == PropertyStatus.SUSPENDED) return false
        if (property.ownerId != actorUid) return false
        return when (actorRole) {
            UserRole.OWNER -> property.ownerRoleEnum == UserRole.OWNER
            UserRole.AGENT -> property.ownerRoleEnum == UserRole.AGENT
            else -> false
        }
    }

    fun allowedPaymentPurposes(role: UserRole, accountStatus: AccountStatus = AccountStatus.ACTIVE): List<PaymentPurpose> {
        if (accountStatus != AccountStatus.ACTIVE) return emptyList()
        return if (canPublish(role, accountStatus)) PaymentPurpose.entries.toList()
        else listOf(PaymentPurpose.RENTAL_PAYMENT)
    }

    fun canChangeTargetRole(isActorAdmin: Boolean, targetEmail: String?, newRole: UserRole): Boolean {
        if (!isActorAdmin) return false
        if (isProtectedBootstrapAccount(targetEmail) && newRole != UserRole.ADMIN) return false
        return true
    }

    fun canSuspendTarget(isActorAdmin: Boolean, targetEmail: String?, targetRole: UserRole): Boolean {
        if (!isActorAdmin) return false
        if (isProtectedBootstrapAccount(targetEmail) || targetRole == UserRole.ADMIN) return false
        return true
    }
}
