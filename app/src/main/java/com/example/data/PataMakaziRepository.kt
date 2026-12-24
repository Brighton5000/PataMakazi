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

class PataMakaziRepository(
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

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "users/$uid", uid)

    fun observeIsAdminMarker(uid: String): Flow<Boolean> =
        db.collection("admins").document(uid)
            .snapshots()
            .map { it.exists() }
            .catch { emit(false) }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String,
        emailVerified: Boolean
    ): Result<UserProfile> = runSafeMutation(OperationType.CREATE, "users/$uid") {
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        if (snap.exists()) {
            return@runSafeMutation snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(userId = uid, fullName = displayName.ifBlank { "Mtumiaji" }, email = email)
        }
        val isBootstrapAdmin = RolePermissions.isBootstrapAdminEmail(email, emailVerified)
        val role = RolePermissions.defaultRegistrationRole(email, emailVerified)
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "fullName" to displayName.ifBlank { email.substringBefore("@") }.take(100),
            "email" to email.take(150),
            "phone" to "",
            "photoUrl" to photoUrl.take(600),
            "region" to "Dar es Salaam",
            "district" to "Kinondoni",
            "role" to role.name,
            "verificationStatus" to if (isBootstrapAdmin) VerificationStatus.VERIFIED.name else VerificationStatus.UNVERIFIED.name,
            "accountStatus" to AccountStatus.ACTIVE.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        UserProfile(
            id = uid,
            userId = uid,
            fullName = payload["fullName"] as String,
            email = payload["email"] as String,
            photoUrl = payload["photoUrl"] as String,
            region = "Dar es Salaam",
            district = "Kinondoni",
            role = role.name,
            verificationStatus = payload["verificationStatus"] as String,
            accountStatus = AccountStatus.ACTIVE.name
        )
    }

    suspend fun updateProfile(
        uid: String,
        fullName: String,
        phone: String,
        region: String,
        district: String
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "users/$uid") {
        require(requireUserId() == uid)
        require(fullName.trim().length in 2..100) { "Jina kamili liwe herufi 2 hadi 100." }
        db.collection("users").document(uid).update(
            mapOf(
                "fullName" to fullName.trim(),
                "phone" to phone.trim().take(30),
                "region" to region.trim().take(60),
                "district" to district.trim().take(60),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun requestRoleUpgrade(uid: String, requestedRole: UserRole): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "users/$uid") {
            require(requireUserId() == uid)
            require(requestedRole == UserRole.OWNER || requestedRole == UserRole.AGENT) {
                "Unaweza kuomba jukumu la Mmiliki au Dalali pekee."
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "requestedRole" to requestedRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun clearRoleRequest(uid: String): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "users/$uid") {
            require(requireUserId() == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "requestedRole" to "NONE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun requestAccountVerification(uid: String): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "users/$uid") {
            require(requireUserId() == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "verificationStatus" to VerificationStatus.PENDING.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // --- ADMIN USERS ---
    fun observeAllUsersAdmin(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "users", uid)

    suspend fun adminUpdateUserStatus(
        targetUid: String,
        targetEmail: String,
        accountStatus: AccountStatus? = null,
        verificationStatus: VerificationStatus? = null
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "users/$targetUid") {
        if (accountStatus == AccountStatus.SUSPENDED && RolePermissions.isProtectedBootstrapAccount(targetEmail)) {
            throw IllegalStateException("Akaunti kuu ya msimamizi haiwezi kusimamishwa.")
        }
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (accountStatus != null) updates["accountStatus"] = accountStatus.name
        if (verificationStatus != null) updates["verificationStatus"] = verificationStatus.name
        db.collection("users").document(targetUid).update(updates).await()
    }

    suspend fun adminUpdateUserRole(
        targetUid: String,
        targetEmail: String,
        currentRole: UserRole,
        newRole: UserRole
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "users/$targetUid") {
        if (RolePermissions.isProtectedBootstrapAccount(targetEmail) && newRole != UserRole.ADMIN) {
            throw IllegalStateException("Akaunti kuu ya msimamizi haiwezi kushushwa cheo.")
        }
        val adminMarkerRef = db.collection("admins").document(targetUid)
        if (newRole == UserRole.ADMIN) {
            val markerSnap = adminMarkerRef.get().await()
            if (!markerSnap.exists()) {
                adminMarkerRef.set(
                    mapOf(
                        "uid" to targetUid,
                        "email" to targetEmail.trim().take(150),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } else if (currentRole == UserRole.ADMIN) {
            val markerSnap = adminMarkerRef.get().await()
            if (markerSnap.exists()) {
                adminMarkerRef.delete().await()
            }
        }
        db.collection("users").document(targetUid).update(
            mapOf(
                "role" to newRole.name,
                "requestedRole" to "NONE",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        createNotificationInternal(
            targetUserId = targetUid,
            title = "Jukumu la Akaunti Limesasishwa",
            message = "Akaunti yako sasa ina ruhusa ya: ${newRole.labelSw} (${newRole.labelEn}).",
            type = NotificationType.ANNOUNCEMENT
        )
    }

    // --- PROPERTIES ---
    fun observeApprovedProperties(uid: String): Flow<List<Property>> =
        db.collection("properties")
            .whereEqualTo("status", PropertyStatus.APPROVED.name)
            .snapshots()
            .map { it.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "properties", uid)

    fun observeMyProperties(uid: String): Flow<List<Property>> =
        db.collection("properties")
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { it.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "properties", uid)

    fun observeAllPropertiesAdmin(uid: String): Flow<List<Property>> =
        db.collection("properties")
            .snapshots()
            .map { it.toObjects(Property::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "properties", uid)

    suspend fun submitProperty(
        ownerProfile: UserProfile,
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
        country: String = LocationUtils.DEFAULT_COUNTRY,
        ward: String = "",
        neighborhood: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        locationVisibility: LocationVisibility = LocationVisibility.APPROXIMATE,
        autoApproveForAdmin: Boolean = false
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Hujaingia."))
        val docRef = db.collection("properties").document()
        return runSafeMutation(OperationType.CREATE, docRef.path) {
            val effectiveRole = if (autoApproveForAdmin) UserRole.ADMIN else ownerProfile.roleEnum
            val ownerRole = RolePermissions.ownerRoleForSubmission(effectiveRole)
                ?: throw IllegalStateException("Akaunti ya Mteja haiwezi kuweka tangazo. Omba jukumu la Mmiliki au Dalali kwa msimamizi.")
            require(autoApproveForAdmin || ownerProfile.isActive) { "Akaunti yako imesimamishwa." }
            require(title.trim().length in 3..120) { "Kichwa kiwe na herufi 3 hadi 120." }
            require(description.trim().length in 10..2000) { "Maelezo yawe na angalau herufi 10." }
            require(priceTsh > 0L) { "Bei lazima iwe zaidi ya TSh 0." }
            require(region.trim().length >= 2 && district.trim().length >= 2) { "Chagua mkoa na wilaya." }
            require(specificLocation.trim().length >= 2 || neighborhood.trim().length >= 2 || ward.trim().length >= 2 || address.trim().length >= 2) {
                "Weka kata, mtaa au eneo mahususi."
            }

            val cleanRepresentedOwner = if (RolePermissions.canRepresentOwner(ownerRole)) {
                representedOwnerName.trim().take(100)
            } else ""
            val cleanSpecific = specificLocation.trim().ifBlank {
                listOf(neighborhood.trim(), ward.trim(), address.trim()).filter { it.isNotBlank() }.distinct().joinToString(", ")
            }.take(150)
            val status = if (autoApproveForAdmin) PropertyStatus.APPROVED.name else PropertyStatus.PENDING.name
            val payload = hashMapOf<String, Any>(
                "ownerId" to uid,
                "ownerName" to ownerProfile.fullName.ifBlank { "Mmiliki" }.take(100),
                "ownerPhone" to ownerPhone.trim().take(30),
                "ownerRole" to ownerRole.name,
                "representedOwnerName" to cleanRepresentedOwner,
                "title" to title.trim(),
                "description" to description.trim(),
                "category" to category.name,
                "listingType" to listingType.name,
                "priceTsh" to priceTsh,
                "country" to country.trim().ifBlank { LocationUtils.DEFAULT_COUNTRY }.take(60),
                "region" to region.trim(),
                "district" to district.trim(),
                "ward" to ward.trim().take(100),
                "neighborhood" to neighborhood.trim().take(100),
                "address" to address.trim().take(200),
                "specificLocation" to cleanSpecific,
                "locationVisibility" to locationVisibility.name,
                "bedrooms" to bedrooms.coerceIn(0, 30),
                "bathrooms" to bathrooms.coerceIn(0, 30),
                "photoUrls" to photoUrls.take(8).ifEmpty { listOf(defaultPhotoKey(category)) },
                "availability" to AvailabilityStatus.AVAILABLE.name,
                "status" to status,
                "featured" to false,
                "viewsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (LocationUtils.isValidCoordinates(latitude, longitude)) {
                payload["latitude"] = latitude!!
                payload["longitude"] = longitude!!
            }
            docRef.set(payload).await()
            if (!autoApproveForAdmin) {
                createNotificationInternal(
                    targetUserId = uid,
                    title = "Tangazo Limepokelewa",
                    message = "Tangazo lako \"$title\" linasubiri ukaguzi wa msimamizi.",
                    type = NotificationType.LISTING_SUBMITTED
                )
            }
            docRef.id
        }
    }

    suspend fun updateProperty(
        property: Property,
        actorProfile: UserProfile,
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
        country: String = LocationUtils.DEFAULT_COUNTRY,
        ward: String = "",
        neighborhood: String = "",
        address: String = "",
        latitude: Double? = null,
        longitude: Double? = null,
        locationVisibility: LocationVisibility = LocationVisibility.APPROXIMATE,
        isAdmin: Boolean
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "properties/${property.id}") {
        require(property.id.isNotBlank())
        val uid = requireUserId()
        require(
            RolePermissions.canEditProperty(
                actorUid = uid,
                actorRole = actorProfile.roleEnum,
                actorStatus = actorProfile.accountStatusEnum,
                isAdmin = isAdmin,
                property = property
            )
        ) { "Huna ruhusa ya kuhariri tangazo hili." }
        val newStatus = if (isAdmin) property.status else PropertyStatus.PENDING.name
        val cleanSpecific = specificLocation.trim().ifBlank {
            listOf(neighborhood.trim(), ward.trim(), address.trim()).filter { it.isNotBlank() }.distinct().joinToString(", ")
        }.take(150)
        val updates = mutableMapOf<String, Any>(
            "title" to title.trim(),
            "description" to description.trim(),
            "category" to category.name,
            "listingType" to listingType.name,
            "priceTsh" to priceTsh,
            "country" to country.trim().ifBlank { LocationUtils.DEFAULT_COUNTRY }.take(60),
            "region" to region.trim(),
            "district" to district.trim(),
            "ward" to ward.trim().take(100),
            "neighborhood" to neighborhood.trim().take(100),
            "address" to address.trim().take(200),
            "specificLocation" to cleanSpecific,
            "locationVisibility" to locationVisibility.name,
            "bedrooms" to bedrooms.coerceIn(0, 30),
            "bathrooms" to bathrooms.coerceIn(0, 30),
            "ownerPhone" to ownerPhone.trim().take(30),
            "availability" to availability.name,
            "photoUrls" to photoUrls.take(8).ifEmpty { listOf(defaultPhotoKey(category)) },
            "status" to newStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (LocationUtils.isValidCoordinates(latitude, longitude)) {
            updates["latitude"] = latitude!!
            updates["longitude"] = longitude!!
        }
        if (property.ownerRoleEnum == UserRole.AGENT || isAdmin) {
            updates["representedOwnerName"] = representedOwnerName.trim().take(100)
        }
        db.collection("properties").document(property.id).update(updates).await()
    }

    suspend fun deleteProperty(propertyId: String): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "properties/$propertyId") {
            require(propertyId.isNotBlank())
            db.collection("properties").document(propertyId).delete().await()
        }

    suspend fun incrementPropertyViews(propertyId: String): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "properties/$propertyId") {
            db.collection("properties").document(propertyId).update(
                "viewsCount", FieldValue.increment(1L)
            ).await()
        }

    suspend fun adminModerateProperty(
        property: Property,
        newStatus: PropertyStatus,
        featured: Boolean? = null,
        rejectionReason: String = ""
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "properties/${property.id}") {
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (featured != null) updates["featured"] = featured
        if (rejectionReason.isNotBlank()) updates["rejectionReason"] = rejectionReason.trim().take(400)
        db.collection("properties").document(property.id).update(updates).await()

        when (newStatus) {
            PropertyStatus.APPROVED -> createNotificationInternal(
                property.ownerId,
                "Tangazo Limeidhinishwa",
                "Hongera! Tangazo lako \"${property.title}\" sasa linaonekana kwa wateja.",
                NotificationType.LISTING_APPROVED
            )
            PropertyStatus.REJECTED -> createNotificationInternal(
                property.ownerId,
                "Tangazo Limekataliwa",
                "Tangazo \"${property.title}\" limekataliwa. Sababu: ${rejectionReason.ifBlank { "Tafadhali kagua maelezo." }}",
                NotificationType.LISTING_REJECTED
            )
            PropertyStatus.SUSPENDED -> createNotificationInternal(
                property.ownerId,
                "Tangazo Limesimamishwa",
                "Tangazo \"${property.title}\" limesimamishwa na msimamizi.",
                NotificationType.LISTING_REJECTED
            )
            else -> Unit
        }
    }

    // --- FAVOURITES ---
    fun observeFavourites(uid: String): Flow<List<Favourite>> =
        db.collection("users").document(uid).collection("favourites")
            .snapshots()
            .map { it.toObjects(Favourite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "users/$uid/favourites", uid)

    suspend fun toggleFavourite(uid: String, property: Property, isCurrentlySaved: Boolean): Result<Unit> =
        runSafeMutation(
            if (isCurrentlySaved) OperationType.DELETE else OperationType.CREATE,
            "users/$uid/favourites/${property.id}"
        ) {
            require(requireUserId() == uid)
            val ref = db.collection("users").document(uid).collection("favourites").document(property.id)
            if (isCurrentlySaved) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "propertyId" to property.id,
                    "title" to property.title.take(140),
                    "priceTsh" to property.priceTsh,
                    "category" to property.category,
                    "listingType" to property.listingType,
                    "region" to property.region.take(60),
                    "district" to property.district.take(60),
                    "coverImage" to property.coverImage.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
        }

    // --- NOTIFICATIONS ---
    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "users/$uid/notifications", uid)

    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "users/$uid/notifications/$notificationId") {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update("read", true).await()
        }

    suspend fun deleteNotification(uid: String, notificationId: String): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "users/$uid/notifications/$notificationId") {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .delete().await()
        }

    private suspend fun createNotificationInternal(
        targetUserId: String,
        title: String,
        message: String,
        type: NotificationType,
        propertyId: String = "",
        conversationId: String = ""
    ) {
        if (targetUserId.isBlank()) return
        val senderId = auth.currentUser?.uid.orEmpty()
        val payload = mapOf(
            "userId" to targetUserId,
            "senderId" to senderId.take(128).ifEmpty { null },
            "conversationId" to conversationId.take(128).ifEmpty { null },
            "propertyId" to propertyId.take(128).ifEmpty { null },
            "title" to title.take(140),
            "message" to message.take(600),
            "type" to type.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        runCatching {
            db.collection("notifications").document().set(payload as Map<String, Any>).await()
        }
    }

    // --- INQUIRIES & VIEWING REQUESTS ---
    fun observeOwnerInquiries(uid: String): Flow<List<PropertyInquiry>> =
        db.collection("inquiries")
            .whereEqualTo("ownerId", uid)
            .snapshots()
            .map { it.toObjects(PropertyInquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "inquiries", uid)

    fun observeCustomerInquiries(uid: String): Flow<List<PropertyInquiry>> =
        db.collection("inquiries")
            .whereEqualTo("customerId", uid)
            .snapshots()
            .map { it.toObjects(PropertyInquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "inquiries", uid)

    suspend fun submitInquiry(
        customer: UserProfile,
        property: Property,
        type: InquiryType,
        message: String,
        preferredDate: String,
        phone: String
    ): Result<Unit> = runSafeMutation(OperationType.CREATE, "inquiries") {
        val uid = requireUserId()
        require(message.trim().length >= 3) { "Andika ujumbe mfupi." }
        val payload = mapOf(
            "propertyId" to property.id,
            "propertyTitle" to property.title.take(140),
            "customerId" to uid,
            "customerName" to customer.fullName.ifBlank { "Mteja" }.take(100),
            "customerPhone" to phone.trim().take(30),
            "ownerId" to property.ownerId,
            "inquiryType" to type.name,
            "message" to message.trim().take(800),
            "preferredDate" to preferredDate.trim().take(60),
            "status" to InquiryStatus.NEW.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("inquiries").document().set(payload).await()
        createNotificationInternal(
            targetUserId = property.ownerId,
            title = if (type == InquiryType.VIEWING) "Ombi Jipya la Kuona Nyumba" else "Ujumbe Mpya wa Mteja",
            message = "${customer.fullName}: ${property.title} — ${message.trim().take(120)}",
            type = if (type == InquiryType.VIEWING) NotificationType.VIEWING_REQUEST else NotificationType.PROPERTY_INQUIRY,
            propertyId = property.id
        )
    }

    suspend fun updateInquiryStatus(inquiryId: String, status: InquiryStatus): Result<Unit> =
        runSafeMutation(OperationType.UPDATE, "inquiries/$inquiryId") {
            db.collection("inquiries").document(inquiryId).update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    // --- PAYMENT PROVIDERS ---
    fun observeEnabledProviders(uid: String): Flow<List<PaymentProvider>> =
        db.collection("payment_providers")
            .whereEqualTo("enabled", true)
            .snapshots()
            .map { it.toObjects(PaymentProvider::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "payment_providers", uid)

    fun observeAllProvidersAdmin(uid: String): Flow<List<PaymentProvider>> =
        db.collection("payment_providers")
            .snapshots()
            .map { it.toObjects(PaymentProvider::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "payment_providers", uid)

    suspend fun adminSavePaymentProvider(
        code: PaymentProviderCode,
        displayName: String,
        paymentNumber: String,
        recipientName: String,
        instructionsSw: String,
        enabled: Boolean
    ): Result<Unit> = runSafeMutation(OperationType.WRITE, "payment_providers/${code.name.lowercase()}") {
        val cleanNum = paymentNumber.trim().take(30)
        val cleanRec = recipientName.trim().take(80)
        if (enabled && (cleanNum.length < 3 || cleanRec.length < 2)) {
            throw IllegalArgumentException("Weka namba ya malipo na jina la mpokeaji kabla ya kuwasha mtandao huu.")
        }
        val docId = code.name.lowercase()
        db.collection("payment_providers").document(docId).set(
            mapOf(
                "code" to code.name,
                "displayName" to displayName.trim().ifBlank { code.defaultName }.take(60),
                "paymentNumber" to cleanNum,
                "recipientName" to cleanRec,
                "instructionsSw" to instructionsSw.trim().take(600),
                "enabled" to enabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- PAYMENTS ---
    fun observeMyPayments(uid: String): Flow<List<PaymentSubmission>> =
        db.collection("payments")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { it.toObjects(PaymentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "payments", uid)

    fun observeAllPaymentsAdmin(uid: String): Flow<List<PaymentSubmission>> =
        db.collection("payments")
            .snapshots()
            .map { it.toObjects(PaymentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "payments", uid)

    suspend fun submitPayment(
        user: UserProfile,
        reference: String,
        purpose: PaymentPurpose,
        amountTsh: Long,
        settings: PlatformSettings,
        provider: PaymentProvider,
        transactionId: String,
        propertyId: String = "",
        propertyTitle: String = "",
        evidenceNote: String = "",
        evidencePhotoUri: String = "",
        evidenceImageBase64: String = "",
        previousPaymentId: String = ""
    ): Result<String> = runSafeMutation(OperationType.CREATE, "payments") {
        val uid = requireUserId()
        require(user.isActive) { "Akaunti yako imesimamishwa." }
        require(purpose in RolePermissions.allowedPaymentPurposes(user.roleEnum, user.accountStatusEnum)) {
            "Aina hii ya malipo ni kwa Wamiliki na Madalali pekee."
        }
        require(provider.enabled && provider.configured) {
            "Mtandao huu wa malipo haujasanidiwa au umewekwa mbali na msimamizi."
        }
        val expectedFee = PaymentAnalytics.expectedFeeForPurpose(purpose, settings)
        val finalAmount = if (purpose == PaymentPurpose.RENTAL_PAYMENT) {
            require(amountTsh > 0L) { "Kiasi cha kodi lazima kiwe zaidi ya TSh 0." }
            amountTsh
        } else {
            require(amountTsh == expectedFee) {
                "Kiasi cha malipo hakilingani na ada rasmi (${formatTsh(expectedFee)})."
            }
            expectedFee
        }
        val cleanRef = reference.trim().uppercase()
        require(cleanRef.matches(Regex("^PM-[A-Z0-9\\-]+$")) && cleanRef.length in 6..32) {
            "Kumbukumbu ya malipo (Reference) si sahihi."
        }
        val cleanTx = transactionId.trim().uppercase()
        require(cleanTx.length in 4..60) { "Weka namba ya muamala (Transaction ID) sahihi (herufi 4+)." }
        require(!PaymentAnalytics.isSuspiciousPinInput(cleanTx)) {
            "Usiweke PIN ya mtandao wa simu au OTP. Weka Transaction ID ya ujumbe wa SMS."
        }
        require(evidenceImageBase64.length <= 180_000) { "Picha ya risiti ni kubwa mno." }

        val docRef = db.collection("payments").document()
        val payload = mapOf(
            "userId" to uid,
            "userName" to user.fullName.ifBlank { "Mtumiaji" }.take(100),
            "reference" to cleanRef,
            "purpose" to purpose.name,
            "propertyId" to propertyId.trim().take(128).ifEmpty { null },
            "propertyTitle" to propertyTitle.trim().take(140).ifEmpty { null },
            "previousPaymentId" to previousPaymentId.trim().take(128).ifEmpty { null },
            "amountTsh" to finalAmount,
            "providerCode" to provider.code,
            "providerName" to provider.displayName.ifBlank { provider.codeEnum.defaultName }.take(60),
            "transactionId" to cleanTx,
            "evidenceNote" to evidenceNote.trim().take(500).ifEmpty { null },
            "evidencePhotoUri" to evidencePhotoUri.trim().take(600).ifEmpty { null },
            "evidenceImageBase64" to evidenceImageBase64.ifEmpty { null },
            "status" to PaymentStatus.PENDING_VERIFICATION.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        docRef.set(payload as Map<String, Any>).await()
        createNotificationInternal(
            targetUserId = uid,
            title = "Malipo Yamepokelewa kwa Uhakiki",
            message = "Kumbukumbu $cleanRef (${formatTsh(finalAmount)}) kupitia ${provider.displayName} inasubiri uthibitisho wa msimamizi.",
            type = NotificationType.PAYMENT_RECEIVED
        )
        docRef.id
    }

    suspend fun adminVerifyPayment(
        payment: PaymentSubmission,
        newStatus: PaymentStatus,
        rejectionReason: String = "",
        adminNote: String = "",
        applyToLinkedProperty: Boolean = false
    ): Result<Unit> = runSafeMutation(OperationType.UPDATE, "payments/${payment.id}") {
        val adminUid = requireUserId()
        val adminEmail = auth.currentUser?.email.orEmpty().take(150)
        require(
            newStatus in setOf(PaymentStatus.APPROVED, PaymentStatus.REJECTED, PaymentStatus.REFUNDED)
        ) { "Chagua hali halali ya uthibitisho." }
        if (newStatus == PaymentStatus.REJECTED && rejectionReason.trim().length < 3) {
            throw IllegalArgumentException("Weka sababu ya kukataa malipo.")
        }
        val updates = mutableMapOf<String, Any>(
            "status" to newStatus.name,
            "reviewedBy" to adminUid,
            "reviewedByEmail" to adminEmail,
            "reviewedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (rejectionReason.isNotBlank()) updates["rejectionReason"] = rejectionReason.trim().take(400)
        if (adminNote.isNotBlank()) updates["adminNote"] = adminNote.trim().take(500)
        db.collection("payments").document(payment.id).update(updates).await()

        // Optional: apply approved service benefit directly to linked property
        if (newStatus == PaymentStatus.APPROVED && applyToLinkedProperty && payment.propertyId.isNotBlank()) {
            val propRef = db.collection("properties").document(payment.propertyId)
            runCatching {
                when (payment.purposeEnum) {
                    PaymentPurpose.FEATURED_AD, PaymentPurpose.PREMIUM_PROMO ->
                        propRef.update(
                            mapOf("featured" to true, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    PaymentPurpose.LISTING_FEE ->
                        propRef.update(
                            mapOf("status" to PropertyStatus.APPROVED.name, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    PaymentPurpose.RENTAL_PAYMENT -> Unit
                }
            }
        }

        val (title, msg, nType) = when (newStatus) {
            PaymentStatus.APPROVED -> Triple(
                "Malipo Yamethibitishwa",
                "Malipo yako ${payment.reference} ya ${formatTsh(payment.amountTsh)} (${payment.purposeEnum.labelSw}) yamethibitishwa!" +
                    (if (adminNote.isNotBlank()) " Ujumbe: ${adminNote.trim()}" else ""),
                NotificationType.PAYMENT_APPROVED
            )
            PaymentStatus.REJECTED -> Triple(
                "Malipo Yamekataliwa",
                "Malipo ${payment.reference} (${formatTsh(payment.amountTsh)}) yamekataliwa. Sababu: ${rejectionReason.trim()}",
                NotificationType.PAYMENT_REJECTED
            )
            PaymentStatus.REFUNDED -> Triple(
                "Malipo Yamerudishwa",
                "Malipo ${payment.reference} ya ${formatTsh(payment.amountTsh)} yamerudishwa." +
                    (if (adminNote.isNotBlank()) " Maelezo: ${adminNote.trim()}" else ""),
                NotificationType.PAYMENT_REJECTED
            )
            else -> Triple("", "", NotificationType.PAYMENT_RECEIVED)
        }
        if (title.isNotBlank()) {
            createNotificationInternal(payment.userId, title, msg, nType)
        }
    }

    // --- SETTINGS & ANNOUNCEMENTS ---
    fun observePlatformSettings(uid: String): Flow<PlatformSettings?> =
        db.collection("platform_settings").document("config")
            .snapshots()
            .map { it.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.GET, "platform_settings/config", uid)

    suspend fun adminSaveSettings(settings: PlatformSettings): Result<Unit> =
        runSafeMutation(OperationType.WRITE, "platform_settings/config") {
            db.collection("platform_settings").document("config").set(
                mapOf(
                    "listingFeeTsh" to settings.listingFeeTsh.coerceAtLeast(0L),
                    "featuredAdFeeTsh" to settings.featuredAdFeeTsh.coerceAtLeast(0L),
                    "premiumPromoFeeTsh" to settings.premiumPromoFeeTsh.coerceAtLeast(0L),
                    "supportPhone" to settings.supportPhone.trim().take(30),
                    "supportWhatsApp" to settings.supportWhatsApp.trim().take(30),
                    "disabledCategories" to settings.disabledCategories.take(10),
                    "maintenanceMode" to settings.maintenanceMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    fun observeActiveAnnouncements(uid: String): Flow<List<Announcement>> =
        db.collection("announcements")
            .whereEqualTo("active", true)
            .snapshots()
            .map { it.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "announcements", uid)

    fun observeAllAnnouncementsAdmin(uid: String): Flow<List<Announcement>> =
        db.collection("announcements")
            .snapshots()
            .map { it.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logAndRethrow(OperationType.LIST, "announcements", uid)

    suspend fun adminPublishAnnouncement(title: String, message: String, targetUserIds: List<String> = emptyList()): Result<Unit> =
        runSafeMutation(OperationType.CREATE, "announcements") {
            val uid = requireUserId()
            require(title.trim().length in 2..120)
            require(message.trim().length in 4..1000)
            db.collection("announcements").document().set(
                mapOf(
                    "title" to title.trim(),
                    "message" to message.trim(),
                    "active" to true,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            targetUserIds.distinct().take(100).forEach { targetUid ->
                createNotificationInternal(
                    targetUserId = targetUid,
                    title = title.trim(),
                    message = message.trim(),
                    type = NotificationType.ANNOUNCEMENT
                )
            }
        }

    suspend fun adminDeleteAnnouncement(id: String): Result<Unit> =
        runSafeMutation(OperationType.DELETE, "announcements/$id") {
            db.collection("announcements").document(id).delete().await()
        }

    // --- OPTIONAL ADMIN INITIALIZATION HELPERS ---
    suspend fun adminSeedDefaultProviders(): Result<Unit> =
        runSafeMutation(OperationType.WRITE, "payment_providers") {
            val defaults = listOf(
                Triple(PaymentProviderCode.MPESA, "M-Pesa", "1. Piga *150*00#\n2. Chagua Lipa kwa M-Pesa\n3. Ingiza namba ya malipo iliyowekwa na msimamizi\n4. Weka kiasi na kumbukumbu\n5. Baada ya kulipa, weka Transaction ID hapa."),
                Triple(PaymentProviderCode.TIGOPESA, "Tigo Pesa", "1. Piga *150*01#\n2. Chagua Lipa Bili / Tuma Pesa\n3. Ingiza namba ya malipo na kiasi\n4. Thibitisha jina la mpokeaji\n5. Weka Transaction ID ya SMS hapa."),
                Triple(PaymentProviderCode.AIRTELMONEY, "Airtel Money", "1. Piga *150*60#\n2. Chagua Tuma Pesa / Lipa Bili\n3. Ingiza namba na kiasi husika\n4. Thibitisha jina la mpokeaji\n5. Weka Transaction ID ya muamala hapa."),
                Triple(PaymentProviderCode.HALOPESA, "HaloPesa", "1. Piga *150*88#\n2. Chagua Tuma Pesa\n3. Ingiza namba ya malipo na kiasi\n4. Thibitisha jina la mpokeaji\n5. Weka Transaction ID hapa.")
            )
            defaults.forEach { (code, name, instr) ->
                val ref = db.collection("payment_providers").document(code.name.lowercase())
                val snap = ref.get().await()
                if (!snap.exists()) {
                    ref.set(
                        mapOf(
                            "code" to code.name,
                            "displayName" to name,
                            "paymentNumber" to "",
                            "recipientName" to "",
                            "instructionsSw" to instr,
                            "enabled" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }

    suspend fun adminSeedSampleProperties(adminProfile: UserProfile): Result<Unit> =
        runSafeMutation(OperationType.CREATE, "properties") {
            val uid = requireUserId()
            val samples = listOf(
                mapOf(
                    "title" to "Nyumba ya Kisasa Masaki",
                    "description" to "Nyumba kubwa yenye vyumba 4 vya kulala (vyote self-contained), sebule pana, jiko la kisasa, bustani nzuri na maegesho ya magari 3. Karibu na barabara kuu na huduma zote.",
                    "category" to PropertyCategory.HOUSE_RENT.name,
                    "listingType" to ListingType.RENT.name,
                    "priceTsh" to 2200000L,
                    "region" to "Dar es Salaam",
                    "district" to "Kinondoni",
                    "ward" to "Msasani",
                    "neighborhood" to "Masaki",
                    "address" to "Slipway Road, Masaki",
                    "specificLocation" to "Masaki, Karibu na Slipway",
                    "latitude" to -6.7518,
                    "longitude" to 39.2775,
                    "locationVisibility" to LocationVisibility.APPROXIMATE.name,
                    "bedrooms" to 4L,
                    "bathrooms" to 4L,
                    "photoUrls" to listOf("res:house", "res:apartment"),
                    "featured" to true
                ),
                mapOf(
                    "title" to "Apartment ya Kisasa Upanga",
                    "description" to "Apartment yenye mwanga wa kutosha, balcony kubwa, mfumo wa umeme wa dharura (standby generator), maji 24/7 na ulinzi wa uhakika.",
                    "category" to PropertyCategory.APARTMENT.name,
                    "listingType" to ListingType.RENT.name,
                    "priceTsh" to 1350000L,
                    "region" to "Dar es Salaam",
                    "district" to "Ilala",
                    "ward" to "Upanga Mashariki",
                    "neighborhood" to "Upanga Mashariki",
                    "address" to "Malik Road, Upanga",
                    "specificLocation" to "Upanga Mashariki",
                    "latitude" to -6.8091,
                    "longitude" to 39.2827,
                    "locationVisibility" to LocationVisibility.APPROXIMATE.name,
                    "bedrooms" to 2L,
                    "bathrooms" to 2L,
                    "photoUrls" to listOf("res:apartment", "res:hero"),
                    "featured" to true
                ),
                mapOf(
                    "title" to "Ofisi na Maduka Arusha CBD",
                    "description" to "Nafasi za kisasa za ofisi na maduka kwenye jengo jipya lenye maegesho salama, lifti na mazingira tulivu katikati ya jiji la Arusha.",
                    "category" to PropertyCategory.COMMERCIAL.name,
                    "listingType" to ListingType.RENT.name,
                    "priceTsh" to 1800000L,
                    "region" to "Arusha",
                    "district" to "Arusha Mjini",
                    "ward" to "Sekei",
                    "neighborhood" to "CBD",
                    "address" to "Barabara ya Sokoine, Arusha",
                    "specificLocation" to "Barabara ya Sokoine",
                    "latitude" to -3.3731,
                    "longitude" to 36.6889,
                    "locationVisibility" to LocationVisibility.EXACT.name,
                    "bedrooms" to 0L,
                    "bathrooms" to 2L,
                    "photoUrls" to listOf("res:commercial"),
                    "featured" to true
                ),
                mapOf(
                    "title" to "Nyumba ya Kuuza Kigamboni",
                    "description" to "Nyumba mpya yenye hati miliki safi, vyumba 3, eneo kubwa la mita za mraba 600, ukuta wa fensi na geti imara karibu na bahari.",
                    "category" to PropertyCategory.HOUSE_SALE.name,
                    "listingType" to ListingType.SALE.name,
                    "priceTsh" to 145000000L,
                    "region" to "Dar es Salaam",
                    "district" to "Kigamboni",
                    "ward" to "Mjimwema",
                    "neighborhood" to "Gezaulole",
                    "address" to "Gezaulole, Kigamboni",
                    "specificLocation" to "Gezaulole",
                    "latitude" to -6.8669,
                    "longitude" to 39.3738,
                    "locationVisibility" to LocationVisibility.APPROXIMATE.name,
                    "bedrooms" to 3L,
                    "bathrooms" to 3L,
                    "photoUrls" to listOf("res:house", "res:hero"),
                    "featured" to false
                ),
                mapOf(
                    "title" to "Kiwanja cha Makazi Dodoma",
                    "description" to "Kiwanja kilichopimwa chenye ukubwa wa mita za mraba 800 katika eneo linalokua kwa kasi, maji na umeme vipo jirani.",
                    "category" to PropertyCategory.LAND_SALE.name,
                    "listingType" to ListingType.SALE.name,
                    "priceTsh" to 18500000L,
                    "region" to "Dodoma",
                    "district" to "Dodoma Mjini",
                    "ward" to "Nzuguni",
                    "neighborhood" to "Nzuguni",
                    "address" to "Nzuguni, Dodoma",
                    "specificLocation" to "Nzuguni",
                    "latitude" to -6.1225,
                    "longitude" to 35.8239,
                    "locationVisibility" to LocationVisibility.EXACT.name,
                    "bedrooms" to 0L,
                    "bathrooms" to 0L,
                    "photoUrls" to listOf("res:hero"),
                    "featured" to false
                ),
                mapOf(
                    "title" to "Chumba Self-Contained Mwanza",
                    "description" to "Chumba kizuri na kisafi chenye choo ndani, maji safi na ulinzi wa geti. Kinafaa kwa mfanyakazi au mwanafunzi.",
                    "category" to PropertyCategory.ROOM_RENT.name,
                    "listingType" to ListingType.RENT.name,
                    "priceTsh" to 180000L,
                    "region" to "Mwanza",
                    "district" to "Nyamagana",
                    "ward" to "Nyegezi",
                    "neighborhood" to "Nyegezi",
                    "address" to "Nyegezi, Mwanza",
                    "specificLocation" to "Nyegezi",
                    "latitude" to -2.5736,
                    "longitude" to 32.9125,
                    "locationVisibility" to LocationVisibility.APPROXIMATE.name,
                    "bedrooms" to 1L,
                    "bathrooms" to 1L,
                    "photoUrls" to listOf("res:apartment"),
                    "featured" to false
                )
            )
            samples.forEach { sample ->
                val payload = HashMap<String, Any>(sample)
                payload["country"] = LocationUtils.DEFAULT_COUNTRY
                payload["ownerId"] = uid
                payload["ownerName"] = adminProfile.fullName.ifBlank { "PataMakazi" }
                payload["ownerPhone"] = adminProfile.phone.take(30)
                payload["ownerRole"] = UserRole.ADMIN.name
                payload["availability"] = AvailabilityStatus.AVAILABLE.name
                payload["status"] = PropertyStatus.APPROVED.name
                payload["viewsCount"] = 0L
                payload["createdAt"] = FieldValue.serverTimestamp()
                payload["updatedAt"] = FieldValue.serverTimestamp()
                db.collection("properties").document().set(payload).await()
            }
        }

    private fun defaultPhotoKey(category: PropertyCategory): String = when (category) {
        PropertyCategory.APARTMENT, PropertyCategory.ROOM_RENT -> "res:apartment"
        PropertyCategory.COMMERCIAL, PropertyCategory.OFFICE_SHOP -> "res:commercial"
        PropertyCategory.LAND_SALE -> "res:hero"
        else -> "res:house"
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
