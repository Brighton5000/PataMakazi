package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.localization.AppCopy
import com.example.localization.LocalAppLanguage
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun PataMakaziLogoMark(size: Dp = 44.dp) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = Color(0xFF087A47),
        shadowElevation = 2.dp
    ) {
        AsyncImage(
            model = remember(context) {
                ImageRequest.Builder(context)
                    .data(R.drawable.patamakazi_icon)
                    .crossfade(true)
                    .build()
            },
            contentDescription = "PataMakazi Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun PropertyImage(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val bundledRes = when (imageKey) {
        "res:house" -> R.drawable.img_prop_house
        "res:apartment" -> R.drawable.img_prop_apartment
        "res:commercial" -> R.drawable.img_prop_commercial
        "res:hero" -> R.drawable.img_hero_banner
        else -> null
    }
    val modelData: Any = when {
        bundledRes != null -> bundledRes
        imageKey.startsWith("http") || imageKey.startsWith("content://") || imageKey.startsWith("file://") -> imageKey
        else -> R.drawable.img_prop_house
    }
    AsyncImage(
        model = remember(context, modelData) {
            ImageRequest.Builder(context)
                .data(modelData)
                .error(R.drawable.img_prop_house)
                .crossfade(true)
                .build()
        },
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

fun categoryIcon(category: PropertyCategory): ImageVector = when (category) {
    PropertyCategory.HOUSE_RENT -> Icons.Rounded.Home
    PropertyCategory.HOUSE_SALE -> Icons.Rounded.RealEstateAgent
    PropertyCategory.APARTMENT -> Icons.Rounded.Apartment
    PropertyCategory.ROOM_RENT -> Icons.Rounded.MeetingRoom
    PropertyCategory.COMMERCIAL -> Icons.Rounded.Business
    PropertyCategory.OFFICE_SHOP -> Icons.Rounded.Storefront
    PropertyCategory.LAND_SALE -> Icons.Rounded.Landscape
}

@Composable
fun StatusPill(label: String, bg: Color, fg: Color, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PropertyStatusBadge(status: PropertyStatus) {
    val lang = LocalAppLanguage.current
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (status) {
        PropertyStatus.APPROVED -> (if (dark) StatusApprovedBgDark else StatusApprovedBgLight) to (if (dark) StatusApprovedFgDark else StatusApprovedFgLight)
        PropertyStatus.PENDING -> (if (dark) StatusPendingBgDark else StatusPendingBgLight) to (if (dark) StatusPendingFgDark else StatusPendingFgLight)
        PropertyStatus.REJECTED, PropertyStatus.SUSPENDED -> (if (dark) StatusRejectedBgDark else StatusRejectedBgLight) to (if (dark) StatusRejectedFgDark else StatusRejectedFgLight)
    }
    val label = if (lang == com.example.localization.AppLanguage.SW) status.labelSw else status.labelEn
    StatusPill(label, bg, fg)
}

@Composable
fun PaymentStatusBadge(status: PaymentStatus) {
    val lang = LocalAppLanguage.current
    val dark = isSystemInDarkTheme()
    val (bg, fg) = when (status) {
        PaymentStatus.APPROVED -> (if (dark) StatusApprovedBgDark else StatusApprovedBgLight) to (if (dark) StatusApprovedFgDark else StatusApprovedFgLight)
        PaymentStatus.PENDING_VERIFICATION -> (if (dark) StatusPendingBgDark else StatusPendingBgLight) to (if (dark) StatusPendingFgDark else StatusPendingFgLight)
        PaymentStatus.REJECTED -> (if (dark) StatusRejectedBgDark else StatusRejectedBgLight) to (if (dark) StatusRejectedFgDark else StatusRejectedFgLight)
        PaymentStatus.UNPAID, PaymentStatus.REFUNDED -> (if (dark) StatusNeutralBgDark else StatusNeutralBgLight) to (if (dark) StatusNeutralFgDark else StatusNeutralFgLight)
    }
    val label = if (lang == com.example.localization.AppLanguage.SW) status.labelSw else status.labelEn
    StatusPill(label, bg, fg)
}

@Composable
fun VerificationBadge(status: VerificationStatus) {
    val lang = LocalAppLanguage.current
    val dark = isSystemInDarkTheme()
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFIED -> Triple(
            if (dark) StatusApprovedBgDark else StatusApprovedBgLight,
            if (dark) StatusApprovedFgDark else StatusApprovedFgLight,
            Icons.Rounded.Verified
        )
        VerificationStatus.PENDING -> Triple(
            if (dark) StatusPendingBgDark else StatusPendingBgLight,
            if (dark) StatusPendingFgDark else StatusPendingFgLight,
            Icons.Rounded.HourglassTop
        )
        VerificationStatus.UNVERIFIED -> Triple(
            if (dark) StatusNeutralBgDark else StatusNeutralBgLight,
            if (dark) StatusNeutralFgDark else StatusNeutralFgLight,
            Icons.Outlined.Shield
        )
    }
    val label = if (lang == com.example.localization.AppLanguage.SW) status.labelSw else status.labelEn
    StatusPill(label, bg, fg, icon)
}

@Composable
fun FeaturedPropertyCard(
    property: Property,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Surface(
        modifier = modifier
            .width(272.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("featured_property_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 3.dp
    ) {
        Box(modifier = Modifier.height(210.dp)) {
            PropertyImage(
                imageKey = property.coverImage,
                contentDescription = property.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.80f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = SavannahGold
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFF2B1F00), modifier = Modifier.size(13.dp))
                        Text(
                            text = if (lang == com.example.localization.AppLanguage.SW) "Maalum" else "Featured",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2B1F00)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.36f), CircleShape)
                        .testTag("featured_save_button")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isSaved) AppCopy.saved(lang) else AppCopy.save(lang),
                        tint = if (isSaved) Color(0xFFFF6B6B) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatTsh(property.priceTsh) + if (property.listingTypeEnum == ListingType.RENT) AppCopy.perMonth(lang) else "",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = property.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(0xFF9BE8BD), modifier = Modifier.size(14.dp))
                    Text(
                        text = "${property.district}, ${property.region}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun PropertyListCard(
    property: Property,
    isSaved: Boolean,
    onClick: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("property_list_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
            ) {
                PropertyImage(
                    imageKey = property.coverImage,
                    contentDescription = property.title,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (property.listingTypeEnum == ListingType.RENT) EmeraldPrimary else Color(0xFF1F2937)
                    ) {
                        Text(
                            text = if (lang == com.example.localization.AppLanguage.SW) property.listingTypeEnum.labelSw else property.listingTypeEnum.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.36f), CircleShape)
                            .testTag("save_property_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isSaved) AppCopy.saved(lang) else AppCopy.save(lang),
                            tint = if (isSaved) Color(0xFFFF6B6B) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTsh(property.priceTsh) + if (property.listingTypeEnum == ListingType.RENT) AppCopy.perMonth(lang) else "",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (property.featured) {
                        StatusPill("Maalum", SavannahGoldContainerLight, OnSavannahGoldLight, Icons.Rounded.Star)
                    }
                }
                Text(
                    text = property.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    Text(
                        text = "${property.specificLocation}, ${property.district}, ${property.region}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (property.bedrooms > 0) {
                        SpecMiniChip(Icons.Outlined.Bed, "${property.bedrooms} ${AppCopy.bedrooms(lang)}")
                    }
                    if (property.bathrooms > 0) {
                        SpecMiniChip(Icons.Outlined.Bathtub, "${property.bathrooms} ${AppCopy.bathrooms(lang)}")
                    }
                    SpecMiniChip(categoryIcon(property.categoryEnum), property.categoryEnum.shortSw)
                }
            }
        }
    }
}

@Composable
fun SpecMiniChip(icon: ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.size(68.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun LoadingView(message: String = "Inapakia...") {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ErrorCard(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    includeEmptyOption: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val allOptions = remember(options, includeEmptyOption) {
        if (includeEmptyOption != null) listOf(includeEmptyOption) + options else options
    }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedValue.ifBlank { includeEmptyOption ?: "" },
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            allOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelected(if (option == includeEmptyOption) "" else option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionText, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
