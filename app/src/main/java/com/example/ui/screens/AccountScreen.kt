package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.DropdownField
import com.example.ui.components.VerificationBadge
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold
import com.example.ui.theme.ThemeMode

@Composable
fun AccountScreen(
    profile: UserProfile,
    userRole: UserRole,
    isAdmin: Boolean,
    unreadNotifications: Int,
    unreadMessages: Int = 0,
    themeMode: ThemeMode,
    isBusy: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUpdateProfile: (String, String, String, String, () -> Unit) -> Unit,
    onRequestRoleUpgrade: (UserRole) -> Unit,
    onCancelRoleRequest: () -> Unit,
    onRequestVerification: () -> Unit,
    onOpenDashboard: () -> Unit,
    onOpenMessages: () -> Unit = {},
    onOpenPayments: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var showEditDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(AppCopy.navAccount(lang), style = MaterialTheme.typography.headlineLarge)

        // Profile Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (profile.photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = profile.photoUrl,
                            contentDescription = profile.fullName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(profile.fullName.ifBlank { "Mtumiaji" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (profile.phone.isNotBlank()) {
                            Text(profile.phone, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "${profile.district}, ${profile.region}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("edit_profile_button")) {
                        Icon(Icons.Outlined.Edit, contentDescription = tr("Hariri Wasifu", "Edit Profile", lang))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerificationBadge(profile.verificationEnum)
                    if (profile.verificationEnum == VerificationStatus.UNVERIFIED) {
                        TextButton(onClick = onRequestVerification, enabled = !isBusy) {
                            Text(tr("Omba Uthibitisho", "Request Verification", lang))
                        }
                    }
                }
            }
        }

        // Read-only Account Role Badge & Admin-Approved Role Upgrade Request (no self-role changes)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Jukumu la Akaunti", "Account Role", lang), style = MaterialTheme.typography.titleSmall)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isAdmin) SavannahGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isAdmin) Icons.Rounded.AdminPanelSettings else Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = if (isAdmin) SavannahGold else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (lang == AppLanguage.SW) userRole.labelSw else userRole.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdmin) SavannahGold else MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Text(
                    text = if (isAdmin) {
                        tr(
                            "Akaunti yako imeidhinishwa kama Msimamizi wa Jukwaa.",
                            "Your account is authorized as a Platform Administrator.",
                            lang
                        )
                    } else {
                        tr(
                            "Akaunti mpya huanza kama Mteja. Mabadiliko ya jukumu huidhinishwa na msimamizi pekee.",
                            "New accounts default to Customer. Role changes require administrator approval.",
                            lang
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isAdmin && profile.isActive) {
                    val pendingReq = profile.requestedRoleEnum
                    if (pendingReq != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr(
                                        "Ombi linasubiri: ${pendingReq.labelSw}",
                                        "Pending request: ${pendingReq.labelEn}",
                                        lang
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onCancelRoleRequest, enabled = !isBusy) {
                                    Text(tr("Ghairi", "Cancel", lang))
                                }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (userRole != UserRole.OWNER) {
                                OutlinedButton(
                                    onClick = { onRequestRoleUpgrade(UserRole.OWNER) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).testTag("request_owner_role_btn")
                                ) {
                                    Text(tr("Omba Mmiliki", "Request Owner", lang), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (userRole != UserRole.AGENT) {
                                OutlinedButton(
                                    onClick = { onRequestRoleUpgrade(UserRole.AGENT) },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f).testTag("request_agent_role_btn")
                                ) {
                                    Text(tr("Omba Dalali", "Request Agent", lang), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Menu
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                AccountMenuRow(
                    icon = Icons.Rounded.Dashboard,
                    title = AppCopy.myDashboard(lang),
                    subtitle = if (userRole == UserRole.CUSTOMER) {
                        tr("Maombi yako ya kuona nyumba", "Your viewing requests and inquiries", lang)
                    } else {
                        tr("Matangazo yangu, maoni na maombi ya wateja", "My listings, views and customer inquiries", lang)
                    },
                    onClick = onOpenDashboard,
                    testTag = "account_dashboard_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AccountMenuRow(
                    icon = Icons.Rounded.Payments,
                    title = AppCopy.paymentsTitle(lang),
                    subtitle = tr("M-Pesa, Tigo Pesa, Airtel Money & HaloPesa", "Mobile money fees & history", lang),
                    onClick = onOpenPayments,
                    testTag = "account_payments_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AccountMenuRow(
                    icon = Icons.Rounded.ChatBubble,
                    title = AppCopy.messagesTitle(lang),
                    subtitle = if (unreadMessages > 0) tr("$unreadMessages ujumbe mpya", "$unreadMessages unread messages", lang)
                    else tr("Mazungumzo na wamiliki na madalali", "Chat with owners and agents", lang),
                    badgeCount = unreadMessages,
                    onClick = onOpenMessages,
                    testTag = "account_messages_row"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                AccountMenuRow(
                    icon = Icons.Rounded.Notifications,
                    title = AppCopy.notificationsTitle(lang),
                    subtitle = if (unreadNotifications > 0) tr("$unreadNotifications ambazo hazijasomwa", "$unreadNotifications unread", lang)
                    else tr("Taarifa za matangazo na malipo", "Listing & payment updates", lang),
                    badgeCount = unreadNotifications,
                    onClick = onOpenNotifications,
                    testTag = "account_notifications_row"
                )
                if (isAdmin) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AccountMenuRow(
                        icon = Icons.Rounded.AdminPanelSettings,
                        title = AppCopy.adminDashboard(lang),
                        subtitle = tr("Idhinisha matangazo, malipo na watumiaji", "Manage listings, payments & users", lang),
                        iconTint = SavannahGold,
                        onClick = onOpenAdmin,
                        testTag = "account_admin_row"
                    )
                }
            }
        }

        // Language & Theme Preferences
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Lugha / Language", "Language / Lugha", lang), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = lang == AppLanguage.SW, onClick = { onLanguageChange(AppLanguage.SW) }, label = { Text("Kiswahili") })
                        FilterChip(selected = lang == AppLanguage.EN, onClick = { onLanguageChange(AppLanguage.EN) }, label = { Text("English") })
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Mwonekano (Theme)", "Appearance (Theme)", lang), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = themeMode == ThemeMode.SYSTEM, onClick = { onThemeModeChange(ThemeMode.SYSTEM) }, label = { Text(tr("Mfumo", "System", lang)) })
                        FilterChip(selected = themeMode == ThemeMode.LIGHT, onClick = { onThemeModeChange(ThemeMode.LIGHT) }, label = { Text(tr("Mwangaza", "Light", lang)) })
                        FilterChip(selected = themeMode == ThemeMode.DARK, onClick = { onThemeModeChange(ThemeMode.DARK) }, label = { Text(tr("Giza", "Dark", lang)) })
                    }
                }
            }
        }

        // Sign out
        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(AppCopy.signOut(lang), fontWeight = FontWeight.Bold)
        }

        Text(
            text = "PataMakazi v1.0 • Tanzania",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 8.dp)
        )
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(profile.fullName) }
        var phone by remember { mutableStateOf(profile.phone) }
        var region by remember { mutableStateOf(profile.region.ifBlank { "Dar es Salaam" }) }
        var district by remember { mutableStateOf(profile.district.ifBlank { "Kinondoni" }) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(tr("Hariri Wasifu", "Edit Profile", lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr("Jina kamili", "Full name", lang)) }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(tr("Simu", "Phone", lang)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    DropdownField(
                        label = AppCopy.region(lang),
                        selectedValue = region,
                        options = TanzaniaData.regions,
                        onSelected = {
                            region = it
                            district = TanzaniaData.districtsFor(it).firstOrNull().orEmpty()
                        }
                    )
                    DropdownField(
                        label = AppCopy.district(lang),
                        selectedValue = district,
                        options = TanzaniaData.districtsFor(region),
                        onSelected = { district = it }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.trim().length >= 2 && !isBusy,
                    onClick = { onUpdateProfile(name, phone, region, district) { showEditDialog = false } }
                ) {
                    Text(tr("Hifadhi", "Save", lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        )
    }
}

@Composable
private fun AccountMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeCount: Int = 0,
    iconTint: Color = EmeraldPrimary,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = iconTint.copy(alpha = 0.14f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (badgeCount > 0) {
            Badge { Text(badgeCount.toString()) }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
