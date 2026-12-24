package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.DropdownField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PropertyListCard
import com.example.ui.theme.EmeraldPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    filter: PropertyFilter,
    results: List<Property>,
    resultsWithDistance: List<PropertyWithDistance> = emptyList(),
    userLocation: GeoPoint? = null,
    favouritesIds: Set<String>,
    onUpdateFilter: ((PropertyFilter) -> PropertyFilter) -> Unit,
    onUserLocationUpdated: (GeoPoint) -> Unit = {},
    onOpenMap: () -> Unit = {},
    onClearFilters: () -> Unit,
    onOpenProperty: (Property) -> Unit,
    onToggleSave: (Property) -> Unit
) {
    val lang = LocalAppLanguage.current
    var showFilterSheet by remember { mutableStateOf(false) }

    val availableSorts = remember {
        listOf(PropertySort.NEWEST, PropertySort.PRICE_LOW, PropertySort.PRICE_HIGH)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header + Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("Tafuta Mali", "Search Properties", lang),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(
                        onClick = onOpenMap,
                        modifier = Modifier.testTag("search_open_map_button")
                    ) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = AppCopy.areas(lang),
                            tint = EmeraldPrimary
                        )
                    }
                    FilledTonalButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("open_filters_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (filter.activeFilterCount > 0) "${AppCopy.filters(lang)} (${filter.activeFilterCount})"
                            else AppCopy.filters(lang)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = { Text(AppCopy.searchPlaceholder(lang)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Futa")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_query_input")
            )

            // Quick Rent / Sale / All Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    null to AppCopy.allCategories(lang),
                    ListingType.RENT to AppCopy.forRent(lang),
                    ListingType.SALE to AppCopy.forSale(lang)
                )
                options.forEach { (type, label) ->
                    FilterChip(
                        selected = filter.listingType == type,
                        onClick = { onUpdateFilter { it.copy(listingType = type) } },
                        label = { Text(label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Sort + Count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr("${results.size} yamepatikana", "${results.size} found", lang),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableSorts) { sort ->
                        FilterChip(
                            selected = filter.sort == sort || (filter.sort == PropertySort.NEAREST && sort == PropertySort.NEWEST),
                            onClick = { onUpdateFilter { it.copy(sort = sort) } },
                            label = {
                                Text(
                                    if (lang == AppLanguage.SW) sort.labelSw else sort.labelEn,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }
        }

        if (filter.activeFilterCount > 0) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                if (filter.region.isNotBlank()) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(region = "", district = "", ward = "") } },
                            label = { Text(filter.region) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                if (filter.district.isNotBlank()) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(district = "", ward = "") } },
                            label = { Text(filter.district) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                if (filter.ward.isNotBlank()) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(ward = "") } },
                            label = { Text("${AppCopy.ward(lang)}: ${filter.ward}") },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                if (filter.neighborhood.isNotBlank()) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(neighborhood = "") } },
                            label = { Text(filter.neighborhood) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                if (filter.category != null) {
                    item {
                        InputChip(
                            selected = true,
                            onClick = { onUpdateFilter { it.copy(category = null) } },
                            label = { Text(if (lang == AppLanguage.SW) filter.category.shortSw else filter.category.labelEn) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                item {
                    TextButton(onClick = onClearFilters) {
                        Text(tr("Futa Vichujio", "Reset All", lang))
                    }
                }
            }
        }

        // Results
        if (results.isEmpty()) {
            EmptyStateView(
                icon = Icons.Outlined.SearchOff,
                title = tr("Hakuna Kilichopatikana", "No Matching Properties", lang),
                subtitle = tr("Jaribu kubadilisha mkoa, wilaya, kata au bei.", "Try adjusting the region, district, ward, or price range.", lang),
                actionLabel = if (filter.activeFilterCount > 0 || filter.query.isNotBlank()) tr("Ondoa Vichujio", "Clear Filters", lang) else null,
                onAction = onClearFilters
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { it.id }) { prop ->
                    PropertyListCard(
                        property = prop,
                        isSaved = favouritesIds.contains(prop.id),
                        onClick = { onOpenProperty(prop) },
                        onToggleSave = { onToggleSave(prop) }
                    )
                }
                item { Spacer(modifier = Modifier.height(18.dp)) }
            }
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            current = filter,
            onDismiss = { showFilterSheet = false },
            onApply = { newFilter ->
                onUpdateFilter { newFilter }
                showFilterSheet = false
            },
            onReset = {
                onClearFilters()
                showFilterSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterBottomSheet(
    current: PropertyFilter,
    onDismiss: () -> Unit,
    onApply: (PropertyFilter) -> Unit,
    onReset: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var region by remember { mutableStateOf(current.region) }
    var district by remember { mutableStateOf(current.district) }
    var ward by remember { mutableStateOf(current.ward) }
    var neighborhood by remember { mutableStateOf(current.neighborhood) }
    var category by remember { mutableStateOf(current.category) }
    var minPrice by remember { mutableStateOf(current.minPriceTsh?.toString().orEmpty()) }
    var maxPrice by remember { mutableStateOf(current.maxPriceTsh?.toString().orEmpty()) }
    var minBeds by remember { mutableIntStateOf(current.minBedrooms) }
    val wardSuggestions = remember(region, district) {
        if (district.isNotBlank()) TanzaniaData.wardsFor(region, district) else emptyList()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = tr("Vichujio vya Kina", "Advanced Filters", lang),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            DropdownField(
                label = AppCopy.region(lang),
                selectedValue = region,
                options = TanzaniaData.regions,
                includeEmptyOption = tr("Mikoa Yote", "All Regions", lang),
                onSelected = {
                    region = it
                    district = ""
                    ward = ""
                }
            )
            if (region.isNotBlank()) {
                DropdownField(
                    label = AppCopy.district(lang),
                    selectedValue = district,
                    options = TanzaniaData.districtsFor(region),
                    includeEmptyOption = tr("Wilaya Zote", "All Districts", lang),
                    onSelected = {
                        district = it
                        ward = ""
                    }
                )
            }
            OutlinedTextField(
                value = ward,
                onValueChange = { ward = it },
                label = { Text(AppCopy.ward(lang)) },
                placeholder = { Text(tr("Mf. Msasani", "e.g. Msasani", lang)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (wardSuggestions.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(wardSuggestions) { w ->
                        FilterChip(
                            selected = ward.equals(w, ignoreCase = true),
                            onClick = { ward = if (ward.equals(w, ignoreCase = true)) "" else w },
                            label = { Text(w, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = neighborhood,
                onValueChange = { neighborhood = it },
                label = { Text(AppCopy.streetOrNeighborhood(lang)) },
                placeholder = { Text(tr("Mf. Masaki / Sinza", "e.g. Masaki / Sinza", lang)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(tr("Aina ya Mali", "Property Category", lang), style = MaterialTheme.typography.titleSmall)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = category == null,
                    onClick = { category = null },
                    label = { Text(AppCopy.allCategories(lang)) }
                )
                PropertyCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = if (category == cat) null else cat },
                        label = { Text(if (lang == AppLanguage.SW) cat.shortSw else cat.labelEn) }
                    )
                }
            }

            Text(tr("Kiwango cha Bei (TSh)", "Price Range (TSh)", lang), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minPrice,
                    onValueChange = { minPrice = it.filter(Char::isDigit) },
                    label = { Text(tr("Bei ya chini", "Min TSh", lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxPrice,
                    onValueChange = { maxPrice = it.filter(Char::isDigit) },
                    label = { Text(tr("Bei ya juu", "Max TSh", lang)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(tr("Vyumba vya Kulala (Kuanzia)", "Minimum Bedrooms", lang), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 2, 3, 4).forEach { count ->
                    FilterChip(
                        selected = minBeds == count,
                        onClick = { minBeds = count },
                        label = { Text(if (count == 0) tr("Yote", "Any", lang) else "$count+") }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onReset, modifier = Modifier.weight(1f)) {
                    Text(tr("Futa", "Reset", lang))
                }
                Button(
                    onClick = {
                        onApply(
                            current.copy(
                                region = region,
                                district = district,
                                ward = ward.trim(),
                                neighborhood = neighborhood.trim(),
                                radiusKm = null,
                                category = category,
                                minPriceTsh = minPrice.toLongOrNull(),
                                maxPriceTsh = maxPrice.toLongOrNull(),
                                minBedrooms = minBeds
                            )
                        )
                    },
                    modifier = Modifier.weight(1.4f)
                ) {
                    Text(tr("Tumia Vichujio", "Apply Filters", lang))
                }
            }
        }
    }
}
