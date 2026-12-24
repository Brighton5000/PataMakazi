package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.theme.EmeraldPrimary

/**
 * Manual location summary card shown on PropertyDetailScreen while the interactive
 * Google Maps SDK is disabled. Displays Region, District, Ward, and Street/Neighborhood
 * clearly and lets users browse nearby areas or open external navigation safely.
 */
@Composable
fun PropertyMiniMapCard(
    property: Property,
    viewerUid: String,
    isAdmin: Boolean,
    onOpenFullMap: () -> Unit,
    onGetDirections: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = LocalAppLanguage.current
    val resolved = remember(property, viewerUid, isAdmin) {
        LocationUtils.resolveDisplayLocation(property, viewerUid, isAdmin)
    }

    val streetOrNeighborhood = property.neighborhood.ifBlank { property.specificLocation }

    Surface(
        modifier = modifier.fillMaxWidth(),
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = tr("Eneo la Mali", "Property Location", lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(
                    label = if (resolved.isApproximatePrivacy) {
                        tr("Faragha", "Private Area", lang)
                    } else if (lang == AppLanguage.SW) {
                        resolved.sourceLabelSw
                    } else {
                        resolved.sourceLabelEn
                    },
                    bg = if (resolved.isApproximatePrivacy) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    fg = if (resolved.isApproximatePrivacy) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    icon = if (resolved.isApproximatePrivacy) Icons.Rounded.Shield else Icons.Rounded.CheckCircle
                )
            }

            // Structured manual address hierarchy
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocationHierarchyRow(
                        icon = Icons.Rounded.Public,
                        label = AppCopy.region(lang),
                        value = property.region.ifBlank { "-" }
                    )
                    LocationHierarchyRow(
                        icon = Icons.Rounded.LocationCity,
                        label = AppCopy.district(lang),
                        value = property.district.ifBlank { "-" }
                    )
                    if (property.ward.isNotBlank()) {
                        LocationHierarchyRow(
                            icon = Icons.Rounded.AccountBalance,
                            label = AppCopy.ward(lang),
                            value = property.ward
                        )
                    }
                    if (streetOrNeighborhood.isNotBlank()) {
                        LocationHierarchyRow(
                            icon = Icons.Rounded.Signpost,
                            label = AppCopy.streetOrNeighborhood(lang),
                            value = streetOrNeighborhood
                        )
                    }
                    if (property.address.isNotBlank() && property.address != streetOrNeighborhood) {
                        LocationHierarchyRow(
                            icon = Icons.Rounded.Home,
                            label = tr("Anuani", "Address", lang),
                            value = property.address
                        )
                    }
                }
            }

            Text(
                text = tr(
                    "Ramani ya ndani imezimwa kwa muda. Tumia taarifa za mkoa, wilaya, kata na mtaa hapo juu au fungua mwelekeo kwenye programu ya ramani.",
                    "In-app map view is temporarily disabled. Use the manual region, district, ward, and street details above or open external directions.",
                    lang
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenFullMap,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_open_map_button")
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("Maeneo", "Browse Areas", lang), maxLines = 1)
                }
                Button(
                    onClick = onGetDirections,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_directions_button")
                ) {
                    Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(tr("Mwelekeo", "Directions", lang), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LocationHierarchyRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = EmeraldPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 90.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
