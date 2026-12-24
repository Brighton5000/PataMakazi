package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*

@Composable
fun UserDashboardScreen(
    userRole: UserRole,
    canPublish: Boolean,
    myPropertiesState: UiState<List<Property>>,
    inquiriesState: UiState<List<PropertyInquiry>>,
    customerInquiriesState: UiState<List<PropertyInquiry>>,
    onBack: () -> Unit,
    onAddProperty: () -> Unit,
    onEditProperty: (Property) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onPayForProperty: (Property, PaymentPurpose) -> Unit,
    onUpdateInquiryStatus: (String, InquiryStatus) -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    var selectedTab by remember(canPublish) { mutableIntStateOf(0) }
    var statusFilter by remember { mutableStateOf<PropertyStatus?>(null) }

    val myProps = (myPropertiesState as? UiState.Success)?.data.orEmpty()
    val inquiries = (inquiriesState as? UiState.Success)?.data.orEmpty()
    val sentInquiries = (customerInquiriesState as? UiState.Success)?.data.orEmpty()
    val filteredProps = remember(myProps, statusFilter) {
        if (statusFilter == null) myProps else myProps.filter { it.statusEnum == statusFilter }
    }
    val totalViews = myProps.sumOf { it.viewsCount }
    val pendingCount = myProps.count { it.statusEnum == PropertyStatus.PENDING }
    val approvedCount = myProps.count { it.statusEnum == PropertyStatus.APPROVED }
    val rejectedCount = myProps.count { it.statusEnum == PropertyStatus.REJECTED }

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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
                }
                Text(
                    text = if (canPublish) AppCopy.myDashboard(lang) else tr("Maombi Yangu", "My Inquiries", lang),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            if (canPublish) {
                FilledTonalButton(onClick = onAddProperty) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("Weka", "Add", lang))
                }
            }
        }

        if (!canPublish) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = tr(
                        "Akaunti yako ni ya Mteja (${userRole.labelSw}). Ili kuweka au kusimamia matangazo, omba jukumu la Mmiliki au Dalali kwenye ukurasa wa Akaunti.",
                        "Your account is a Customer (${userRole.labelEn}). To publish or manage listings, request an Owner or Agent role from your Account page.",
                        lang
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
            when (customerInquiriesState) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorCard(customerInquiriesState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (sentInquiries.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.MailOutline,
                            title = tr("Hujatuma Maombi Bado", "No Inquiries Sent Yet", lang),
                            subtitle = tr(
                                "Ukituma ombi la kuona nyumba litaonekana hapa.",
                                "Viewing requests you send will appear here.",
                                lang
                            )
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(sentInquiries, key = { it.id }) { inq ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(inq.propertyTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                            Text(if (lang == AppLanguage.SW) inq.statusEnum.labelSw else inq.statusEnum.labelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        if (inq.preferredDate.isNotBlank()) Text("${tr("Tarehe:", "Date:", lang)} ${inq.preferredDate}", style = MaterialTheme.typography.bodySmall)
                                        Text(inq.message, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            return@Column
        }

        // KPI Summary Grid
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatTile(tr("Zote", "Total", lang), myProps.size.toString(), Icons.Rounded.HomeWork, modifier = Modifier.weight(1f))
            StatTile(tr("Zinasubiri", "Pending", lang), pendingCount.toString(), Icons.Rounded.HourglassTop, modifier = Modifier.weight(1f))
            StatTile(tr("Watazamaji", "Views", lang), totalViews.toString(), Icons.Outlined.Visibility, modifier = Modifier.weight(1f))
            StatTile(tr("Maombi", "Inquiries", lang), inquiries.size.toString(), Icons.Outlined.Mail, modifier = Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(10.dp))

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(tr("Matangazo Yangu", "My Listings", lang)) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(tr("Maombi (${inquiries.size})", "Inquiries (${inquiries.size})", lang)) })
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("${myProps.size}") })
                FilterChip(selected = statusFilter == PropertyStatus.PENDING, onClick = { statusFilter = PropertyStatus.PENDING }, label = { Text("${tr("Subiri", "Pend", lang)} $pendingCount") })
                FilterChip(selected = statusFilter == PropertyStatus.APPROVED, onClick = { statusFilter = PropertyStatus.APPROVED }, label = { Text("${tr("Hai", "Live", lang)} $approvedCount") })
                FilterChip(selected = statusFilter == PropertyStatus.REJECTED, onClick = { statusFilter = PropertyStatus.REJECTED }, label = { Text("${tr("Kataa", "Rej", lang)} $rejectedCount") })
            }

            when (myPropertiesState) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorCard(myPropertiesState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (filteredProps.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Rounded.AddHomeWork,
                            title = tr("Hakuna Matangazo Hapa", "No Listings Here", lang),
                            subtitle = tr("Weka tangazo lako la kwanza kuanza kupata wateja.", "Post your first property to start receiving inquiries.", lang),
                            actionLabel = tr("Weka Tangazo", "Post Listing", lang),
                            onAction = onAddProperty
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredProps, key = { it.id }) { prop ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            PropertyImage(
                                                imageKey = prop.coverImage,
                                                contentDescription = prop.title,
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                PropertyStatusBadge(prop.statusEnum)
                                                Text(prop.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(formatTsh(prop.priceTsh), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                                if (prop.representedOwnerName.isNotBlank()) {
                                                    Text(
                                                        text = "${tr("Mmiliki:", "Owner:", lang)} ${prop.representedOwnerName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                }
                                                Text("${prop.viewsCount} ${tr("watazamaji", "views", lang)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (prop.statusEnum == PropertyStatus.REJECTED && prop.rejectionReason.isNotBlank()) {
                                            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.errorContainer) {
                                                Text(
                                                    text = "${tr("Sababu:", "Reason:", lang)} ${prop.rejectionReason}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(8.dp)
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(onClick = { onEditProperty(prop) }, modifier = Modifier.weight(1f)) {
                                                Text(tr("Hariri", "Edit", lang), maxLines = 1)
                                            }
                                            FilledTonalButton(
                                                onClick = {
                                                    onPayForProperty(
                                                        prop,
                                                        if (prop.statusEnum == PropertyStatus.APPROVED) PaymentPurpose.FEATURED_AD
                                                        else PaymentPurpose.LISTING_FEE
                                                    )
                                                },
                                                modifier = Modifier.weight(1.2f)
                                            ) {
                                                Text(
                                                    if (prop.statusEnum == PropertyStatus.APPROVED) tr("Tangaza", "Promote", lang)
                                                    else tr("Lipia Ada", "Pay Fee", lang),
                                                    maxLines = 1
                                                )
                                            }
                                            IconButton(onClick = { onDeleteProperty(prop.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Futa", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(20.dp)) }
                        }
                    }
                }
            }
        } else {
            when (inquiriesState) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorCard(inquiriesState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    if (inquiries.isEmpty()) {
                        EmptyStateView(
                            icon = Icons.Outlined.MailOutline,
                            title = tr("Hakuna Maombi Bado", "No Inquiries Yet", lang),
                            subtitle = tr("Wateja watakapotuma maombi ya kuona nyumba yataonekana hapa.", "Customer viewing requests and inquiries will appear here.", lang)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(inquiries, key = { it.id }) { inq ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(inq.customerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(if (lang == AppLanguage.SW) inq.statusEnum.labelSw else inq.statusEnum.labelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(inq.propertyTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (inq.customerPhone.isNotBlank()) Text("Simu: ${inq.customerPhone}", style = MaterialTheme.typography.bodySmall)
                                        if (inq.preferredDate.isNotBlank()) Text("Tarehe: ${inq.preferredDate}", style = MaterialTheme.typography.bodySmall)
                                        Text(inq.message, style = MaterialTheme.typography.bodyMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(InquiryStatus.CONTACTED, InquiryStatus.SCHEDULED, InquiryStatus.CLOSED).forEach { st ->
                                                FilterChip(
                                                    selected = inq.statusEnum == st,
                                                    onClick = { onUpdateInquiryStatus(inq.id, st) },
                                                    label = { Text(if (lang == AppLanguage.SW) st.labelSw else st.labelEn, style = MaterialTheme.typography.labelSmall) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
