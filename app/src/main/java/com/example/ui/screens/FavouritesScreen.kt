package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorCard
import com.example.ui.components.LoadingView
import com.example.ui.components.PropertyImage

@Composable
fun FavouritesScreen(
    favouritesState: UiState<List<Favourite>>,
    allApprovedProperties: List<Property>,
    onOpenProperty: (Property) -> Unit,
    onRemoveFavourite: (Favourite) -> Unit,
    onExplore: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Text(
            text = AppCopy.navSaved(lang),
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        when (favouritesState) {
            is UiState.Loading -> LoadingView()
            is UiState.Error -> ErrorCard(favouritesState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                val items = favouritesState.data
                if (items.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = tr("Hakuna Vipendwa Bado", "No Saved Properties Yet", lang),
                        subtitle = tr(
                            "Bonyeza alama ya moyo kwenye tangazo lolote ili kulihifadhi hapa.",
                            "Tap the heart icon on any listing to save it here for later.",
                            lang
                        ),
                        actionLabel = tr("Tafuta Nyumba", "Browse Properties", lang),
                        onAction = onExplore
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items, key = { it.propertyId }) { fav ->
                            val matched = allApprovedProperties.firstOrNull { it.id == fav.propertyId }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(enabled = matched != null) {
                                        if (matched != null) onOpenProperty(matched)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PropertyImage(
                                        imageKey = fav.coverImage,
                                        contentDescription = fav.title,
                                        modifier = Modifier
                                            .size(86.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = formatTsh(fav.priceTsh) + if (fav.listingTypeEnum == ListingType.RENT) AppCopy.perMonth(lang) else "",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = fav.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "${fav.district}, ${fav.region}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRemoveFavourite(fav) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = tr("Ondoa", "Remove", lang),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
