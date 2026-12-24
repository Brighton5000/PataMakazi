package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold
import com.example.ui.theme.SavannahGoldContainerLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertyDetailScreen(
    property: Property,
    isSaved: Boolean,
    defaultUserPhone: String,
    myUid: String = "",
    isAdmin: Boolean = false,
    isBusy: Boolean,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenFullMap: () -> Unit = {},
    onMessageOwner: () -> Unit = {},
    onSubmitInquiry: (InquiryType, String, String, String, () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val photos = remember(property.photoUrls) {
        property.photoUrls.ifEmpty { listOf("res:house") }
    }
    val pagerState = rememberPagerState(pageCount = { photos.size })
    var showViewingDialog by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { openPhoneDialer(context, property.ownerPhone) },
                        enabled = property.ownerPhone.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_call_button")
                    ) {
                        Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(AppCopy.callOwner(lang), maxLines = 1)
                    }
                    Button(
                        onClick = {
                            openWhatsApp(
                                context,
                                property.ownerPhone,
                                "Habari, ninaulizia tangazo la PataMakazi: ${property.title} (${formatTsh(property.priceTsh)})"
                            )
                        },
                        enabled = property.ownerPhone.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F9D55)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_whatsapp_button")
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(AppCopy.whatsapp(lang), maxLines = 1)
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
        ) {
            // Photo Gallery Pager
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    PropertyImage(
                        imageKey = photos[page],
                        contentDescription = property.title,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Overlay top controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi", tint = Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { shareProperty(context, property) },
                            modifier = Modifier.background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = AppCopy.share(lang), tint = Color.White)
                        }
                        IconButton(
                            onClick = onToggleSave,
                            modifier = Modifier.background(Color.Black.copy(alpha = 0.45f), CircleShape)
                        ) {
                            Icon(
                                if (isSaved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = AppCopy.save(lang),
                                tint = if (isSaved) Color(0xFFFF6B6B) else Color.White
                            )
                        }
                    }
                }

                // Page Indicator Dots
                if (photos.size > 1) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(99.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(photos.size) { index ->
                            Box(
                                modifier = Modifier
                                    .size(if (pagerState.currentPage == index) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (pagerState.currentPage == index) Color.White else Color.White.copy(alpha = 0.5f))
                            )
                        }
                    }
                }
            }

            // Content Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (property.listingTypeEnum == ListingType.RENT) EmeraldPrimary else Color(0xFF1F2937)
                    ) {
                        Text(
                            text = if (lang == AppLanguage.SW) property.listingTypeEnum.labelSw else property.listingTypeEnum.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    PropertyStatusBadge(property.statusEnum)
                    if (property.featured) {
                        StatusPill("Maalum", SavannahGoldContainerLight, Color(0xFF3F2E00), Icons.Rounded.Star)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = formatTsh(property.priceTsh) + if (property.listingTypeEnum == ListingType.RENT) AppCopy.perMonth(lang) else "",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = property.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = property.displayLocationShort.ifBlank { "${property.specificLocation}, ${property.district}, ${property.region}" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Specs Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = AppCopy.bedrooms(lang),
                        value = property.bedrooms.toString(),
                        icon = Icons.Outlined.Bed,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = AppCopy.bathrooms(lang),
                        value = property.bathrooms.toString(),
                        icon = Icons.Outlined.Bathtub,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = tr("Watazamaji", "Views", lang),
                        value = property.viewsCount.toString(),
                        icon = Icons.Outlined.Visibility,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Availability + Category Info
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailRow(tr("Aina ya Mali", "Category", lang), if (lang == AppLanguage.SW) property.categoryEnum.labelSw else property.categoryEnum.labelEn)
                        DetailRow(tr("Upatikanaji", "Availability", lang), if (lang == AppLanguage.SW) property.availabilityEnum.labelSw else property.availabilityEnum.labelEn)
                        DetailRow(tr("Imechapishwa", "Published", lang), formatDate(property.createdAt))
                    }
                }

                // Description
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr("Maelezo Kamili", "Full Description", lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = property.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Embedded Location Map & Directions
                PropertyMiniMapCard(
                    property = property,
                    viewerUid = myUid,
                    isAdmin = isAdmin,
                    onOpenFullMap = onOpenFullMap,
                    onGetDirections = {
                        LocationUtils.openDirections(context, property, myUid, isAdmin)
                    }
                )

                // Owner / Agent Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = property.ownerName.ifBlank { "Mmiliki" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (lang == AppLanguage.SW) property.ownerRoleEnum.labelSw else property.ownerRoleEnum.labelEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (property.ownerPhone.isNotBlank()) {
                                Text(
                                    text = property.ownerPhone,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = SavannahGold)
                    }
                }

                // Direct In-App Chat + Request Viewing CTAs
                if (property.ownerId.isNotBlank() && property.ownerId != myUid) {
                    Button(
                        onClick = onMessageOwner,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("detail_message_owner_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ChatBubble, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(AppCopy.sendMessage(lang), fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = { showViewingDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("request_viewing_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(AppCopy.requestViewing(lang), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showViewingDialog) {
        var inquiryType by remember { mutableStateOf(InquiryType.VIEWING) }
        var message by remember { mutableStateOf("") }
        var preferredDate by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf(defaultUserPhone) }

        AlertDialog(
            onDismissRequest = { showViewingDialog = false },
            title = { Text(AppCopy.requestViewing(lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InquiryType.entries.forEach { t ->
                            FilterChip(
                                selected = inquiryType == t,
                                onClick = { inquiryType = t },
                                label = { Text(if (lang == AppLanguage.SW) t.labelSw else t.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(tr("Namba yako ya simu", "Your phone number", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (inquiryType == InquiryType.VIEWING) {
                        OutlinedTextField(
                            value = preferredDate,
                            onValueChange = { preferredDate = it },
                            label = { Text(tr("Tarehe/Muda unaopendelea", "Preferred date/time", lang)) },
                            placeholder = { Text("Mf. Jumamosi, saa 4 asubuhi") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text(tr("Ujumbe wako", "Your message", lang)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = message.trim().length >= 3 && !isBusy,
                    onClick = {
                        onSubmitInquiry(inquiryType, message, preferredDate, phone) {
                            showViewingDialog = false
                        }
                    }
                ) {
                    Text(tr("Tuma Ombi", "Send Request", lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showViewingDialog = false }) {
                    Text(tr("Ghairi", "Cancel", lang))
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
