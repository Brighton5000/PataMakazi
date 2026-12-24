package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold

/**
 * Manual location browser replacing the interactive Google Map screen temporarily.
 * Lets users browse and filter properties across Tanzania by Region, District, Ward,
 * Street/Neighborhood, listing type, and search keyword without MAPS_API_KEY or GPS.
 */
@Composable
fun PropertyMapScreen(
    properties: List<Property>,
    filter: PropertyFilter,
    userLocation: GeoPoint? = null,
    viewerUid: String,
    isAdmin: Boolean,
    initialFocusProperty: Property? = null,
    onUpdateFilter: ((PropertyFilter) -> PropertyFilter) -> Unit,
    onUserLocationUpdated: (GeoPoint) -> Unit = {},
    onOpenProperty: (Property) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lang = LocalAppLanguage.current

    // Pre-seed manual area selectors if opened from a specific property detail page
    LaunchedEffect(initialFocusProperty?.id) {
        if (initialFocusProperty != null && filter.region.isBlank() && initialFocusProperty.region.isNotBlank()) {
            onUpdateFilter {
                it.copy(
                    region = initialFocusProperty.region,
                    district = initialFocusProperty.district,
                    ward = initialFocusProperty.ward
                )
            }
        }
    }

    val wardSuggestions = remember(filter.region, filter.district) {
        if (filter.district.isNotBlank()) TanzaniaData.wardsFor(filter.region, filter.district)
        else emptyList()
    }

    val itemsWithDistance = remember(properties, filter, userLocation, viewerUid, isAdmin) {
        LocationUtils.filterAndComputeDistances(
            properties = properties,
            filter = filter.copy(radiusKm = null, sort = if (filter.sort == PropertySort.NEAREST) PropertySort.NEWEST else filter.sort),
            userLocation = null,
            viewerUid = viewerUid,
            isAdmin = isAdmin
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("map_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Tafuta kwa Eneo", "Browse by Location", lang),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr(
                        "Mkoa • Wilaya • Kata • Mtaa / Kitongoji",
                        "Region • District • Ward • Street / Neighborhood",
                        lang
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (filter.region.isNotBlank() || filter.district.isNotBlank() ||
                filter.ward.isNotBlank() || filter.neighborhood.isNotBlank() || filter.query.isNotBlank()
            ) {
                TextButton(
                    onClick = {
                        onUpdateFilter {
                            it.copy(region = "", district = "", ward = "", neighborhood = "", query = "", listingType = null)
                        }
                    },
                    modifier = Modifier.testTag("location_browser_clear_button")
                ) {
                    Text(tr("Futa", "Clear", lang))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Manual selector card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.query,
                            onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                            placeholder = { Text(AppCopy.searchPlaceholder(lang), maxLines = 1) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filter.query.isNotEmpty()) {
                                    IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Futa")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DropdownField(
                                label = AppCopy.region(lang),
                                selectedValue = filter.region,
                                options = TanzaniaData.regions,
                                includeEmptyOption = tr("Mikoa Yote", "All Regions", lang),
                                onSelected = { reg ->
                                    onUpdateFilter { it.copy(region = reg, district = "", ward = "") }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            DropdownField(
                                label = AppCopy.district(lang),
                                selectedValue = filter.district,
                                options = if (filter.region.isNotBlank()) TanzaniaData.districtsFor(filter.region) else emptyList(),
                                includeEmptyOption = tr("Wilaya Zote", "All Districts", lang),
                                onSelected = { dist ->
                                    onUpdateFilter { it.copy(district = dist, ward = "") }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = filter.ward,
                                onValueChange = { w -> onUpdateFilter { it.copy(ward = w) } },
                                label = { Text(AppCopy.ward(lang)) },
                                placeholder = { Text(tr("Mf. Msasani", "e.g. Msasani", lang)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("location_ward_filter_input")
                            )
                            OutlinedTextField(
                                value = filter.neighborhood,
                                onValueChange = { n -> onUpdateFilter { it.copy(neighborhood = n) } },
                                label = { Text(tr("Mtaa / Eneo", "Street / Area", lang)) },
                                placeholder = { Text(tr("Mf. Masaki", "e.g. Masaki", lang)) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("location_neighborhood_filter_input")
                            )
                        }

                        if (wardSuggestions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = tr("Kata maarufu (${filter.district}):", "Popular wards (${filter.district}):", lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(wardSuggestions) { w ->
                                        FilterChip(
                                            selected = filter.ward.equals(w, ignoreCase = true),
                                            onClick = {
                                                onUpdateFilter {
                                                    it.copy(ward = if (it.ward.equals(w, ignoreCase = true)) "" else w)
                                                }
                                            },
                                            label = { Text(w, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = filter.listingType == ListingType.RENT,
                                    onClick = {
                                        onUpdateFilter {
                                            it.copy(listingType = if (it.listingType == ListingType.RENT) null else ListingType.RENT)
                                        }
                                    },
                                    label = { Text(tr("Kupanga", "Rent", lang)) }
                                )
                                FilterChip(
                                    selected = filter.listingType == ListingType.SALE,
                                    onClick = {
                                        onUpdateFilter {
                                            it.copy(listingType = if (it.listingType == ListingType.SALE) null else ListingType.SALE)
                                        }
                                    },
                                    label = { Text(tr("Kuuza", "Sale", lang)) }
                                )
                            }
                            Text(
                                text = tr("${itemsWithDistance.size} mali", "${itemsWithDistance.size} found", lang),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }

            // Friendly notice about manual location mode
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tr(
                                "Hali ya uchaguzi wa eneo kwa mkono imewashwa (ramani shirikishi imezimwa kwa muda).",
                                "Manual location selection mode is active (in-app interactive map is temporarily disabled).",
                                lang
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (itemsWithDistance.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.LocationOff,
                        title = tr("Hakuna Mali Kwenye Eneo Hili", "No Properties in This Area", lang),
                        subtitle = tr(
                            "Jaribu kubadilisha mkoa, wilaya, kata au mtaa.",
                            "Try changing the region, district, ward, or street.",
                            lang
                        ),
                        actionLabel = tr("Onyesha Zote", "Show All", lang),
                        onAction = {
                            onUpdateFilter {
                                it.copy(region = "", district = "", ward = "", neighborhood = "", query = "", listingType = null)
                            }
                        }
                    )
                }
            } else {
                items(itemsWithDistance, key = { it.property.id }) { item ->
                    ManualAreaPropertyCard(
                        item = item,
                        onClick = { onOpenProperty(item.property) },
                        onDirections = { LocationUtils.openDirections(context, item.property, viewerUid, isAdmin) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualAreaPropertyCard(
    item: PropertyWithDistance,
    onClick: () -> Unit,
    onDirections: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val prop = item.property
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("map_preview_card_${prop.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PropertyImage(
                imageKey = prop.coverImage,
                contentDescription = prop.title,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(
                        color = if (prop.listingTypeEnum == ListingType.RENT) EmeraldPrimary else SavannahGold,
                        label = if (prop.listingTypeEnum == ListingType.RENT) tr("Kupanga", "Rent", lang) else tr("Kuuza", "Sale", lang)
                    )
                }
                Text(
                    text = prop.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatTsh(prop.priceTsh) + if (prop.listingTypeEnum == ListingType.RENT) "/mwezi" else "",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = prop.displayLocationShort,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onDirections,
                    modifier = Modifier.testTag("map_card_directions_${prop.id}")
                ) {
                    Icon(
                        Icons.Rounded.Directions,
                        contentDescription = tr("Mwelekeo", "Directions", lang),
                        tint = EmeraldPrimary
                    )
                }
                if (item.resolvedLocation.isApproximatePrivacy) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = tr("Faragha", "Approximate area", lang),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
