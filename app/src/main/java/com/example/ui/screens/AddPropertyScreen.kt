package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.DropdownField
import com.example.ui.components.PropertyImage
import com.example.ui.theme.EmeraldPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPropertyScreen(
    editingProperty: Property? = null,
    defaultPhone: String = "",
    listingFeeTsh: Long = 10000L,
    userRole: UserRole = UserRole.OWNER,
    isAdmin: Boolean = false,
    isBusy: Boolean = false,
    onBack: (() -> Unit)? = null,
    onSubmitNew: (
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
        representedOwnerName: String,
        ward: String,
        neighborhood: String,
        address: String,
        latitude: Double?,
        longitude: Double?,
        locationVisibility: LocationVisibility
    ) -> Unit,
    onUpdateExisting: (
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
        representedOwnerName: String,
        ward: String,
        neighborhood: String,
        address: String,
        latitude: Double?,
        longitude: Double?,
        locationVisibility: LocationVisibility
    ) -> Unit
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current

    var title by remember(editingProperty) { mutableStateOf(editingProperty?.title.orEmpty()) }
    var category by remember(editingProperty) { mutableStateOf(editingProperty?.categoryEnum ?: PropertyCategory.HOUSE_RENT) }
    var listingType by remember(editingProperty) { mutableStateOf(editingProperty?.listingTypeEnum ?: ListingType.RENT) }
    var priceText by remember(editingProperty) { mutableStateOf(editingProperty?.priceTsh?.toString().orEmpty()) }
    var description by remember(editingProperty) { mutableStateOf(editingProperty?.description.orEmpty()) }
    var region by remember(editingProperty) { mutableStateOf(editingProperty?.region?.ifBlank { "Dar es Salaam" } ?: "Dar es Salaam") }
    var district by remember(editingProperty) { mutableStateOf(editingProperty?.district?.ifBlank { "Kinondoni" } ?: "Kinondoni") }
    var ward by remember(editingProperty) { mutableStateOf(editingProperty?.ward.orEmpty()) }
    var specificLocation by remember(editingProperty) { mutableStateOf(editingProperty?.specificLocation.orEmpty()) }
    var neighborhood by remember(editingProperty) { mutableStateOf(editingProperty?.neighborhood.orEmpty()) }
    var address by remember(editingProperty) { mutableStateOf(editingProperty?.address.orEmpty()) }
    // Preserve any existing GPS coordinates/visibility on edit so no historical data is lost
    val latitude = editingProperty?.latitude
    val longitude = editingProperty?.longitude
    val locationVisibility = editingProperty?.locationVisibilityEnum ?: LocationVisibility.APPROXIMATE
    val wardSuggestions = remember(region, district) { TanzaniaData.wardsFor(region, district) }
    var bedroomsText by remember(editingProperty) { mutableStateOf(editingProperty?.bedrooms?.toString() ?: "2") }
    var bathroomsText by remember(editingProperty) { mutableStateOf(editingProperty?.bathrooms?.toString() ?: "1") }
    var phone by remember(editingProperty) { mutableStateOf(editingProperty?.ownerPhone?.ifBlank { defaultPhone } ?: defaultPhone) }
    var representedOwnerName by remember(editingProperty) { mutableStateOf(editingProperty?.representedOwnerName.orEmpty()) }
    var availability by remember(editingProperty) { mutableStateOf(editingProperty?.availabilityEnum ?: AvailabilityStatus.AVAILABLE) }
    var photoUris by remember(editingProperty) { mutableStateOf(editingProperty?.photoUrls ?: listOf("res:house")) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val showRepresentedOwner = userRole == UserRole.AGENT || isAdmin

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val newStrings = uris.map { it.toString() }
            photoUris = (photoUris.filterNot { it.startsWith("res:") } + newStrings).distinct().take(6)
        }
    }

    val presetCovers = listOf(
        "res:house" to tr("Nyumba", "House", lang),
        "res:apartment" to tr("Apartment", "Apartment", lang),
        "res:commercial" to tr("Biashara", "Commercial", lang),
        "res:hero" to tr("Pwani/Kiwanja", "Coastal/Land", lang)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Rudi")
                }
            }
            Column {
                Text(
                    text = if (editingProperty != null) tr("Hariri Tangazo", "Edit Listing", lang)
                    else tr("Weka Tangazo Jipya", "Publish New Property", lang),
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    text = if (isAdmin) tr("Litachapishwa moja kwa moja.", "Published immediately as admin.", lang)
                    else tr("Linapitia ukaguzi wa msimamizi • Ada: ${formatTsh(listingFeeTsh)}", "Reviewed by admin • Fee: ${formatTsh(listingFeeTsh)}", lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Photo Upload Section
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
                    Text(tr("Picha za Mali (${photoUris.size}/6)", "Property Photos (${photoUris.size}/6)", lang), style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("Chagua Picha", "Pick Photos", lang))
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(photoUris) { uri ->
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            PropertyImage(imageKey = uri, contentDescription = "Picha", modifier = Modifier.fillMaxSize())
                            if (photoUris.size > 1) {
                                IconButton(
                                    onClick = { photoUris = photoUris.filterNot { it == uri } },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Ondoa", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Text(tr("Au chagua picha ya mfano:", "Or choose a sample cover:", lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presetCovers) { (key, label) ->
                        FilterChip(
                            selected = photoUris.contains(key),
                            onClick = {
                                photoUris = if (photoUris.contains(key) && photoUris.size > 1) photoUris - key
                                else (listOf(key) + photoUris).distinct().take(6)
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Core Form
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(tr("Kichwa cha tangazo *", "Listing title *", lang)) },
            placeholder = { Text("Mf. Nyumba ya Vyumba 3 Mikocheni") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_title_input")
        )

        DropdownField(
            label = tr("Aina ya Mali *", "Category *", lang),
            selectedValue = if (lang == AppLanguage.SW) category.labelSw else category.labelEn,
            options = PropertyCategory.entries.map { if (lang == AppLanguage.SW) it.labelSw else it.labelEn },
            onSelected = { label ->
                PropertyCategory.entries.firstOrNull {
                    it.labelSw == label || it.labelEn == label
                }?.let {
                    category = it
                    listingType = it.defaultListingType
                }
            }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            ListingType.entries.forEach { t ->
                FilterChip(
                    selected = listingType == t,
                    onClick = { listingType = t },
                    label = { Text(if (lang == AppLanguage.SW) t.labelSw else t.labelEn) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it.filter(Char::isDigit) },
            label = { Text(tr("Bei (TSh) *", "Price (TSh) *", lang)) },
            prefix = { Text("TSh ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_price_input")
        )

        // Manual Property Location Selection (Region, District, Ward, Street/Neighborhood)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = EmeraldPrimary)
                    Column {
                        Text(
                            text = tr("Eneo la Mali (Uchaguzi wa Mkono)", "Property Location (Manual Selection)", lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(
                                "Chagua Mkoa, Wilaya, Kata na Mtaa au Kitongoji.",
                                "Select Region, District, Ward, and Street or Neighborhood.",
                                lang
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DropdownField(
                        label = tr("Mkoa *", "Region *", lang),
                        selectedValue = region,
                        options = TanzaniaData.regions,
                        onSelected = {
                            region = it
                            district = TanzaniaData.districtsFor(it).firstOrNull().orEmpty()
                            ward = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DropdownField(
                        label = tr("Wilaya *", "District *", lang),
                        selectedValue = district,
                        options = TanzaniaData.districtsFor(region),
                        onSelected = {
                            district = it
                            ward = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = ward,
                    onValueChange = { ward = it },
                    label = { Text(tr("Kata *", "Ward *", lang)) },
                    placeholder = { Text(tr("Mf. Msasani / Upanga Mashariki", "e.g. Msasani / Upanga East", lang)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_ward_input")
                )

                if (wardSuggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(wardSuggestions) { suggestion ->
                            FilterChip(
                                selected = ward.equals(suggestion, ignoreCase = true),
                                onClick = { ward = suggestion },
                                label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = neighborhood,
                    onValueChange = {
                        neighborhood = it
                        if (specificLocation.isBlank()) specificLocation = it
                    },
                    label = { Text(tr("Mtaa au Kitongoji *", "Street or Neighborhood *", lang)) },
                    placeholder = { Text(tr("Mf. Masaki / Mbezi Beach / Nyegezi", "e.g. Masaki / Mbezi Beach / Nyegezi", lang)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_neighborhood_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(tr("Anuani ya Barabara (hiari)", "Street Address (optional)", lang)) },
                    placeholder = { Text("Mf. Barabara ya Haile Selassie") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_address_input")
                )

                OutlinedTextField(
                    value = specificLocation,
                    onValueChange = { specificLocation = it },
                    label = { Text(tr("Alama Karibu / Maelezo ya Eneo (hiari)", "Nearby Landmark (optional)", lang)) },
                    placeholder = { Text("Mf. Karibu na Shoppers Plaza") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = bedroomsText,
                onValueChange = { bedroomsText = it.filter(Char::isDigit) },
                label = { Text(tr("Vyumba", "Bedrooms", lang)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = bathroomsText,
                onValueChange = { bathroomsText = it.filter(Char::isDigit) },
                label = { Text(tr("Mabafu", "Bathrooms", lang)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(tr("Namba ya simu ya mawasiliano *", "Contact phone number *", lang)) },
            placeholder = { Text("+255 7XX XXX XXX") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (showRepresentedOwner) {
            OutlinedTextField(
                value = representedOwnerName,
                onValueChange = { representedOwnerName = it },
                label = { Text(tr("Jina la Mmiliki Unayemwakilisha (Dalali)", "Represented Owner Name (Agent)", lang)) },
                placeholder = { Text(tr("Mf. Juma Hassan", "e.g. Juma Hassan", lang)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("represented_owner_input")
            )
        }

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(tr("Maelezo kamili *", "Full description *", lang)) },
            placeholder = { Text(tr("Elezea sifa, maji, umeme, maegesho, hati, n.k.", "Describe utilities, parking, security, title deed, etc.", lang)) },
            minLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        if (editingProperty != null) {
            Text(tr("Hali ya Upatikanaji", "Availability Status", lang), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AvailabilityStatus.entries.forEach { st ->
                    FilterChip(
                        selected = availability == st,
                        onClick = { availability = st },
                        label = { Text(if (lang == AppLanguage.SW) st.labelSw else st.labelEn) }
                    )
                }
            }
        }

        if (validationError != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            enabled = !isBusy,
            onClick = {
                val price = priceText.toLongOrNull() ?: 0L
                val beds = bedroomsText.toLongOrNull() ?: 0L
                val baths = bathroomsText.toLongOrNull() ?: 0L
                when {
                    title.trim().length < 3 -> validationError = tr("Weka kichwa cha tangazo (angalau herufi 3).", "Enter a title (at least 3 chars).", lang)
                    price <= 0L -> validationError = tr("Weka bei sahihi kwa TSh.", "Enter a valid price in TSh.", lang)
                    region.isBlank() || district.isBlank() -> validationError = tr("Chagua mkoa na wilaya.", "Select region and district.", lang)
                    ward.trim().length < 2 && neighborhood.trim().length < 2 && specificLocation.trim().length < 2 -> validationError = tr("Weka kata, mtaa au kitongoji.", "Enter a ward, street, or neighborhood.", lang)
                    description.trim().length < 10 -> validationError = tr("Maelezo yawe na angalau herufi 10.", "Description needs at least 10 chars.", lang)
                    else -> {
                        validationError = null
                        val resolvedSpecific = specificLocation.trim().ifBlank {
                            listOf(neighborhood.trim(), ward.trim()).filter { it.isNotBlank() }.distinct().joinToString(", ")
                        }
                        if (editingProperty != null) {
                            onUpdateExisting(
                                editingProperty, title, description, category, listingType,
                                price, region, district, resolvedSpecific, beds, baths,
                                phone, availability, photoUris, representedOwnerName,
                                ward.trim(), neighborhood, address, latitude, longitude, locationVisibility
                            )
                        } else {
                            onSubmitNew(
                                title, description, category, listingType, price,
                                region, district, resolvedSpecific, beds, baths, phone, photoUris,
                                representedOwnerName, ward.trim(), neighborhood, address, latitude, longitude, locationVisibility
                            )
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("submit_property_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = if (editingProperty != null) tr("Hifadhi Mabadiliko", "Save Changes", lang)
                else tr("Tuma Tangazo kwa Ukaguzi", "Submit for Review", lang),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
