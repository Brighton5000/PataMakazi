package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold

@Composable
fun AdminDashboardScreen(
    usersState: UiState<List<UserProfile>>,
    propertiesState: UiState<List<Property>>,
    paymentsState: UiState<List<PaymentSubmission>>,
    providersState: UiState<List<PaymentProvider>>,
    announcementsState: UiState<List<Announcement>>,
    settings: PlatformSettings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onModerateProperty: (Property, PropertyStatus, Boolean?, String) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onUpdateUserStatus: (UserProfile, AccountStatus?, VerificationStatus?) -> Unit,
    onUpdateUserRole: (UserProfile, UserRole) -> Unit,
    onVerifyPayment: (PaymentSubmission, PaymentStatus, String, String, Boolean) -> Unit,
    onSaveProvider: (PaymentProviderCode, String, String, String, String, Boolean, () -> Unit) -> Unit,
    onSeedDefaultProviders: () -> Unit,
    onSeedSampleProperties: () -> Unit,
    onSaveSettings: (PlatformSettings) -> Unit,
    onPublishAnnouncement: (String, String, () -> Unit) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    var selectedTab by remember { mutableIntStateOf(0) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val properties = (propertiesState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val providers = (providersState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
            }
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = SavannahGold)
            Text(AppCopy.adminDashboard(lang), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            val tabs = listOf(
                tr("Muhtasari", "Overview", lang),
                tr("Matangazo", "Listings", lang),
                tr("Malipo", "Payments", lang),
                tr("Watumiaji", "Users", lang),
                tr("Mipangilio", "Settings", lang)
            )
            tabs.forEachIndexed { idx, label ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label) })
            }
        }

        when (selectedTab) {
            0 -> AdminOverviewTab(
                users = users,
                properties = properties,
                payments = payments,
                isBusy = isBusy,
                onSeedProviders = onSeedDefaultProviders,
                onSeedProperties = onSeedSampleProperties
            )
            1 -> AdminListingsTab(
                properties = properties,
                onModerate = onModerateProperty,
                onDelete = onDeleteProperty
            )
            2 -> AdminFinancialDashboardTab(
                payments = payments,
                providers = providers,
                settings = settings,
                isBusy = isBusy,
                onVerifyPayment = onVerifyPayment,
                onSaveProvider = onSaveProvider,
                onSaveSettings = onSaveSettings,
                onSeedProviders = onSeedDefaultProviders
            )
            3 -> AdminUsersTab(
                users = users,
                onUpdateUserStatus = onUpdateUserStatus,
                onUpdateUserRole = onUpdateUserRole
            )
            4 -> AdminSettingsTab(
                settings = settings,
                announcements = announcements,
                isBusy = isBusy,
                onSaveSettings = onSaveSettings,
                onPublishAnnouncement = onPublishAnnouncement,
                onDeleteAnnouncement = onDeleteAnnouncement
            )
        }
    }
}

@Composable
private fun AdminOverviewTab(
    users: List<UserProfile>,
    properties: List<Property>,
    payments: List<PaymentSubmission>,
    isBusy: Boolean,
    onSeedProviders: () -> Unit,
    onSeedProperties: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val customers = users.count { it.roleEnum == UserRole.CUSTOMER }
    val owners = users.count { it.roleEnum == UserRole.OWNER }
    val agents = users.count { it.roleEnum == UserRole.AGENT }
    val pendingProps = properties.count { it.statusEnum == PropertyStatus.PENDING }
    val approvedProps = properties.count { it.statusEnum == PropertyStatus.APPROVED }
    val rejectedProps = properties.count { it.statusEnum == PropertyStatus.REJECTED }
    val pendingPay = payments.count { it.statusEnum == PaymentStatus.PENDING_VERIFICATION }
    val approvedRevenue = payments.filter { it.statusEnum == PaymentStatus.APPROVED }.sumOf { it.amountTsh }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(tr("Takwimu za Jukwaa", "Platform Statistics", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Watumiaji Wote", "Total Users", lang), users.size.toString(), Icons.Rounded.Groups, modifier = Modifier.weight(1f))
            StatTile(tr("Matangazo Yote", "Total Listings", lang), properties.size.toString(), Icons.Rounded.HomeWork, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Wateja", "Customers", lang), customers.toString(), Icons.Rounded.Person, modifier = Modifier.weight(1f))
            StatTile(tr("Wamiliki", "Owners", lang), owners.toString(), Icons.Rounded.Key, modifier = Modifier.weight(1f))
            StatTile(tr("Madalali", "Agents", lang), agents.toString(), Icons.Rounded.Badge, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Zinasubiri", "Pending", lang), pendingProps.toString(), Icons.Rounded.HourglassTop, tint = SavannahGold, modifier = Modifier.weight(1f))
            StatTile(tr("Zimeidhinishwa", "Approved", lang), approvedProps.toString(), Icons.Rounded.CheckCircle, tint = EmeraldPrimary, modifier = Modifier.weight(1f))
            StatTile(tr("Zimekataliwa", "Rejected", lang), rejectedProps.toString(), Icons.Rounded.Cancel, tint = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
        }
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Mapato Yaliyothibitishwa", "Verified Revenue", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(formatTsh(approvedRevenue), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Text(tr("$pendingPay malipo yanasubiri uhakiki", "$pendingPay payments pending verification", lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(tr("Zana za Kuanzisha Jukwaa", "Platform Setup Tools", lang), style = MaterialTheme.typography.titleSmall)
        Button(
            onClick = onSeedProviders,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().testTag("admin_seed_providers_btn")
        ) {
            Icon(Icons.Rounded.Payments, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(tr("Anzisha Mitandao 4 ya Malipo", "Initialize 4 Mobile Money Providers", lang))
        }
        OutlinedButton(
            onClick = onSeedProperties,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth().testTag("admin_seed_properties_btn")
        ) {
            Icon(Icons.Rounded.AddHomeWork, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(tr("Pakia Matangazo ya Mfano Tanzania", "Load Tanzania Sample Properties", lang))
        }
    }
}

@Composable
private fun AdminListingsTab(
    properties: List<Property>,
    onModerate: (Property, PropertyStatus, Boolean?, String) -> Unit,
    onDelete: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    var filter by remember { mutableStateOf<PropertyStatus?>(PropertyStatus.PENDING) }
    var rejectTarget by remember { mutableStateOf<Property?>(null) }

    val list = remember(properties, filter) {
        if (filter == null) properties else properties.filter { it.statusEnum == filter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(selected = filter == PropertyStatus.PENDING, onClick = { filter = PropertyStatus.PENDING }, label = { Text(tr("Subiri", "Pending", lang)) })
            FilterChip(selected = filter == PropertyStatus.APPROVED, onClick = { filter = PropertyStatus.APPROVED }, label = { Text(tr("Hai", "Approved", lang)) })
            FilterChip(selected = filter == PropertyStatus.REJECTED, onClick = { filter = PropertyStatus.REJECTED }, label = { Text(tr("Kataa", "Rejected", lang)) })
            FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(tr("Zote", "All", lang)) })
        }

        if (list.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.FactCheck,
                title = tr("Hakuna Matangazo", "No Listings", lang),
                subtitle = tr("Hakuna matangazo kwenye kichujio hiki kwa sasa.", "No listings match this moderation filter.", lang)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.id }) { prop ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PropertyImage(prop.coverImage, prop.title, Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    PropertyStatusBadge(prop.statusEnum)
                                    Text(prop.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${formatTsh(prop.priceTsh)} • ${prop.region}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    val roleTag = if (lang == AppLanguage.SW) prop.ownerRoleEnum.labelSw else prop.ownerRoleEnum.labelEn
                                    val repInfo = if (prop.representedOwnerName.isNotBlank()) " → ${prop.representedOwnerName}" else ""
                                    Text(
                                        "${tr("Aliyeweka:", "By:", lang)} ${prop.ownerName} ($roleTag)$repInfo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                if (prop.statusEnum != PropertyStatus.APPROVED) {
                                    Button(onClick = { onModerate(prop, PropertyStatus.APPROVED, null, "") }, modifier = Modifier.weight(1f)) {
                                        Text(tr("Idhinisha", "Approve", lang), maxLines = 1)
                                    }
                                }
                                if (prop.statusEnum != PropertyStatus.REJECTED) {
                                    OutlinedButton(onClick = { rejectTarget = prop }, modifier = Modifier.weight(1f)) {
                                        Text(tr("Kataa", "Reject", lang), maxLines = 1)
                                    }
                                }
                                IconButton(onClick = { onModerate(prop, prop.statusEnum, !prop.featured, "") }) {
                                    Icon(
                                        if (prop.featured) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = "Maalum",
                                        tint = if (prop.featured) SavannahGold else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDelete(prop.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Futa", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectTarget?.let { target ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text(tr("Sababu ya Kukataa", "Rejection Reason", lang)) },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(tr("Andika sababu...", "Enter reason...", lang)) }, minLines = 2)
            },
            confirmButton = {
                Button(onClick = {
                    onModerate(target, PropertyStatus.REJECTED, false, reason)
                    rejectTarget = null
                }) { Text(tr("Kataa", "Reject", lang)) }
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text(tr("Ghairi", "Cancel", lang)) } }
        )
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    onUpdateUserStatus: (UserProfile, AccountStatus?, VerificationStatus?) -> Unit,
    onUpdateUserRole: (UserProfile, UserRole) -> Unit
) {
    val lang = LocalAppLanguage.current
    var roleTarget by remember { mutableStateOf<UserProfile?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(users, key = { it.userId.ifBlank { it.id } }) { u ->
            val isProtectedBootstrap = RolePermissions.isProtectedBootstrapAccount(u.email)
            val requested = u.requestedRoleEnum
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (isProtectedBootstrap) 1.5.dp else 1.dp,
                    if (isProtectedBootstrap) SavannahGold else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(u.fullName.ifBlank { "Mtumiaji" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                if (isProtectedBootstrap) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = SavannahGold.copy(alpha = 0.2f)) {
                                        Text(
                                            tr("Admin Mkuu", "Primary Admin", lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SavannahGold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${if (lang == AppLanguage.SW) u.roleEnum.labelSw else u.roleEnum.labelEn} • ${u.region} • ${if (lang == AppLanguage.SW) u.accountStatusEnum.labelSw else u.accountStatusEnum.labelEn}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        VerificationBadge(u.verificationEnum)
                    }

                    if (requested != null && !isProtectedBootstrap) {
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    tr(
                                        "Anaomba jukumu: ${requested.labelSw}",
                                        "Requests role: ${requested.labelEn}",
                                        lang
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = { onUpdateUserRole(u, requested) }) {
                                    Text(tr("Idhinisha", "Approve", lang))
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (u.verificationEnum != VerificationStatus.VERIFIED) {
                            FilledTonalButton(
                                onClick = { onUpdateUserStatus(u, null, VerificationStatus.VERIFIED) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(tr("Thibitisha", "Verify", lang), maxLines = 1)
                            }
                        }
                        if (!isProtectedBootstrap) {
                            OutlinedButton(
                                onClick = { roleTarget = u },
                                modifier = Modifier.weight(1f).testTag("admin_change_role_btn")
                            ) {
                                Text(tr("Jukumu", "Role", lang), maxLines = 1)
                            }
                            if (u.roleEnum != UserRole.ADMIN) {
                                val suspended = u.accountStatusEnum == AccountStatus.SUSPENDED
                                OutlinedButton(
                                    onClick = {
                                        onUpdateUserStatus(
                                            u,
                                            if (suspended) AccountStatus.ACTIVE else AccountStatus.SUSPENDED,
                                            null
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        if (suspended) tr("Washa", "Enable", lang) else tr("Simamisha", "Suspend", lang),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    roleTarget?.let { target ->
        var selectedRole by remember(target) { mutableStateOf(target.roleEnum) }
        AlertDialog(
            onDismissRequest = { roleTarget = null },
            title = { Text(tr("Badili Jukumu la Akaunti", "Change Account Role", lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(target.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    UserRole.entries.forEach { role ->
                        Surface(
                            onClick = { selectedRole = role },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedRole == role) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selectedRole == role) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = selectedRole == role, onClick = { selectedRole = role })
                                Column {
                                    Text(if (lang == AppLanguage.SW) role.labelSw else role.labelEn, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    if (role == UserRole.ADMIN) {
                                        Text(
                                            tr("Ruhusa kamili za Dashibodi ya Msimamizi", "Full Admin Dashboard access", lang),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SavannahGold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = selectedRole != target.roleEnum,
                    onClick = {
                        onUpdateUserRole(target, selectedRole)
                        roleTarget = null
                    }
                ) { Text(tr("Hifadhi", "Save", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { roleTarget = null }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        )
    }
}

@Composable
private fun AdminSettingsTab(
    settings: PlatformSettings,
    announcements: List<Announcement>,
    isBusy: Boolean,
    onSaveSettings: (PlatformSettings) -> Unit,
    onPublishAnnouncement: (String, String, () -> Unit) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    var listingFee by remember(settings) { mutableStateOf(settings.listingFeeTsh.toString()) }
    var featuredFee by remember(settings) { mutableStateOf(settings.featuredAdFeeTsh.toString()) }
    var promoFee by remember(settings) { mutableStateOf(settings.premiumPromoFeeTsh.toString()) }
    var supportPhone by remember(settings) { mutableStateOf(settings.supportPhone) }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(tr("Ada za Huduma (TSh)", "Service Fees (TSh)", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = listingFee, onValueChange = { listingFee = it.filter(Char::isDigit) }, label = { Text("Ada ya Tangazo (TSh)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = featuredFee, onValueChange = { featuredFee = it.filter(Char::isDigit) }, label = { Text("Tangazo Maalum (TSh)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = promoFee, onValueChange = { promoFee = it.filter(Char::isDigit) }, label = { Text("Promosheni ya Juu (TSh)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = supportPhone, onValueChange = { supportPhone = it }, label = { Text("Simu ya Msaada") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(
            enabled = !isBusy,
            onClick = {
                onSaveSettings(
                    settings.copy(
                        listingFeeTsh = listingFee.toLongOrNull() ?: settings.listingFeeTsh,
                        featuredAdFeeTsh = featuredFee.toLongOrNull() ?: settings.featuredAdFeeTsh,
                        premiumPromoFeeTsh = promoFee.toLongOrNull() ?: settings.premiumPromoFeeTsh,
                        supportPhone = supportPhone
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(tr("Hifadhi Mipangilio", "Save Settings", lang))
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Text(tr("Matangazo ya Jukwaa", "Platform Announcements", lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("Kichwa cha tangazo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = annBody, onValueChange = { annBody = it }, label = { Text("Ujumbe") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        FilledTonalButton(
            enabled = annTitle.trim().length >= 2 && annBody.trim().length >= 4 && !isBusy,
            onClick = {
                onPublishAnnouncement(annTitle, annBody) {
                    annTitle = ""
                    annBody = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(tr("Chapisha Tangazo", "Publish Announcement", lang)) }

        announcements.forEach { ann ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ann.title, style = MaterialTheme.typography.titleSmall)
                        Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Futa", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
