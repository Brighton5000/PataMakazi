package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold

@Composable
fun HomeScreen(
    propertiesState: UiState<List<Property>>,
    favouritesIds: Set<String>,
    announcements: List<Announcement>,
    unreadNotifications: Int,
    unreadMessages: Int = 0,
    userName: String,
    isAdmin: Boolean,
    onOpenSearch: () -> Unit,
    onOpenMap: () -> Unit = {},
    onSelectCategory: (PropertyCategory?) -> Unit,
    onOpenProperty: (Property) -> Unit,
    onToggleSave: (Property) -> Unit,
    onOpenMessages: () -> Unit = {},
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSeedSampleData: () -> Unit
) {
    val lang = LocalAppLanguage.current
    var selectedCategory by remember { mutableStateOf<PropertyCategory?>(null) }

    val allProperties = (propertiesState as? UiState.Success)?.data.orEmpty()
    val filteredByCat = remember(allProperties, selectedCategory) {
        if (selectedCategory == null) allProperties
        else allProperties.filter { it.categoryEnum == selectedCategory }
    }
    val featured = remember(allProperties) { allProperties.filter { it.featured } }
    val recent = remember(filteredByCat) { filteredByCat.take(10) }
    val recommended = remember(allProperties) { allProperties.sortedByDescending { it.viewsCount }.take(5) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Branded Header + Hero Banner
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PataMakaziLogoMark(size = 40.dp)
                        Column {
                            Text(
                                text = "PataMakazi",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = tr(
                                    "Habari, ${userName.substringBefore(" ").ifBlank { "Karibu" }}",
                                    "Hello, ${userName.substringBefore(" ").ifBlank { "Welcome" }}",
                                    lang
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isAdmin) {
                            IconButton(
                                onClick = onOpenAdmin,
                                modifier = Modifier.testTag("home_admin_button")
                            ) {
                                Icon(
                                    Icons.Rounded.AdminPanelSettings,
                                    contentDescription = AppCopy.adminDashboard(lang),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenMessages,
                            modifier = Modifier.testTag("home_messages_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadMessages > 0) {
                                        Badge { Text(unreadMessages.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = AppCopy.messagesTitle(lang),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotifications > 0) {
                                        Badge { Text(unreadNotifications.coerceAtMost(99).toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Notifications,
                                    contentDescription = AppCopy.notificationsTitle(lang),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Hero Card with Search Trigger
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(178.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    val heroContext = LocalContext.current
                    AsyncImage(
                        model = remember(heroContext) {
                            ImageRequest.Builder(heroContext)
                                .data(R.drawable.img_hero_banner)
                                .crossfade(true)
                                .build()
                        },
                        contentDescription = "PataMakazi Tanzania",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().background(EmeraldDark)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        EmeraldDark.copy(alpha = 0.88f),
                                        EmeraldPrimary.copy(alpha = 0.55f),
                                        Color.Black.copy(alpha = 0.30f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = tr("Pata Nyumba Bora\nTanzania Nzima", "Find Your Ideal\nHome in Tanzania", lang),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = tr("Mikoa 31 • Bei kwa TSh • Wamiliki Waliothibitishwa", "31 Regions • TSh Prices • Verified Owners", lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = onOpenSearch,
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_search_trigger")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary)
                                    Text(
                                        text = AppCopy.searchPlaceholder(lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF47584E),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Surface(
                                onClick = onOpenMap,
                                shape = RoundedCornerShape(14.dp),
                                color = EmeraldPrimary,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_open_map_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = AppCopy.areas(lang), tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = AppCopy.areas(lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Platform Announcement Strip
        if (announcements.isNotEmpty()) {
            item {
                val ann = announcements.first()
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, SavannahGold.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ann.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Category Quick Row
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    CategoryChipTile(
                        label = AppCopy.allCategories(lang),
                        icon = Icons.Rounded.GridView,
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null }
                    )
                }
                items(PropertyCategory.entries) { cat ->
                    CategoryChipTile(
                        label = if (lang == AppLanguage.SW) cat.shortSw else cat.labelEn.substringBefore(" "),
                        icon = categoryIcon(cat),
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        }
                    )
                }
            }
        }

        when (propertiesState) {
            is UiState.Loading -> item { LoadingView(tr("Inapakia matangazo...", "Loading listings...", lang)) }
            is UiState.Error -> item {
                ErrorCard(
                    message = propertiesState.message,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            is UiState.Success -> {
                if (allProperties.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.HomeWork,
                            title = tr("Hakuna Matangazo Bado", "No Approved Listings Yet", lang),
                            subtitle = tr(
                                "Matangazo yatakayoidhinishwa na msimamizi yataonekana hapa.",
                                "Properties approved by the administrator will appear here.",
                                lang
                            ),
                            actionLabel = if (isAdmin) tr("Pakia Mifano ya Tanzania", "Load Tanzania Samples", lang) else null,
                            onAction = if (isAdmin) onSeedSampleData else null
                        )
                    }
                } else {
                    // Featured Carousel
                    if (featured.isNotEmpty() && selectedCategory == null) {
                        item {
                            SectionHeader(
                                title = AppCopy.featuredTitle(lang),
                                actionText = tr("Ona Zote", "See All", lang),
                                onAction = onOpenSearch,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(featured, key = { "feat_${it.id}" }) { prop ->
                                    FeaturedPropertyCard(
                                        property = prop,
                                        isSaved = favouritesIds.contains(prop.id),
                                        onClick = { onOpenProperty(prop) },
                                        onToggleSave = { onToggleSave(prop) }
                                    )
                                }
                            }
                        }
                    }

                    // Recently Added
                    item {
                        SectionHeader(
                            title = if (selectedCategory == null) AppCopy.recentTitle(lang)
                            else if (lang == AppLanguage.SW) selectedCategory!!.labelSw
                            else selectedCategory!!.labelEn,
                            actionText = tr("Chuja", "Filter", lang),
                            onAction = { onSelectCategory(selectedCategory) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    if (recent.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.SearchOff,
                                title = tr("Hakuna katika kundi hili", "Nothing in this category", lang),
                                subtitle = tr("Jaribu kuchagua aina nyingine ya mali.", "Try choosing a different property type.", lang)
                            )
                        }
                    } else {
                        items(recent, key = { "rec_${it.id}" }) { prop ->
                            PropertyListCard(
                                property = prop,
                                isSaved = favouritesIds.contains(prop.id),
                                onClick = { onOpenProperty(prop) },
                                onToggleSave = { onToggleSave(prop) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    // Recommended / Most Viewed
                    if (recommended.size >= 2 && selectedCategory == null) {
                        item {
                            SectionHeader(
                                title = AppCopy.recommendedTitle(lang),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recommended, key = { "top_${it.id}" }) { prop ->
                                    CompactRecommendedCard(
                                        property = prop,
                                        onClick = { onOpenProperty(prop) }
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

@Composable
private fun CategoryChipTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("category_chip_$label")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CompactRecommendedCard(
    property: Property,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(190.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            PropertyImage(
                imageKey = property.coverImage,
                contentDescription = property.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
            )
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = formatTsh(property.priceTsh),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Text(
                    text = property.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                    Text(
                        text = property.region,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
