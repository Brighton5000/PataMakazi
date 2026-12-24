package com.example.model

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class ResolvedPropertyLocation(
    val point: GeoPoint,
    val isExact: Boolean,
    val isApproximatePrivacy: Boolean,
    val sourceLabelSw: String,
    val sourceLabelEn: String
)

data class PropertyWithDistance(
    val property: Property,
    val distanceKm: Double?,
    val resolvedLocation: ResolvedPropertyLocation
)

object LocationUtils {
    const val DEFAULT_COUNTRY = "Tanzania"
    val TANZANIA_CENTER = GeoPoint(-6.3690, 34.8888)
    val DAR_ES_SALAAM_CENTER = GeoPoint(-6.7924, 39.2083)
    val NEARBY_RADII_KM = listOf(1, 5, 10, 20, 50)

    fun isValidCoordinates(latitude: Double?, longitude: Double?): Boolean =
        latitude != null && longitude != null &&
            latitude.isFinite() && longitude.isFinite() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)

    /** Approximate center coordinates for all 31 regions of Tanzania. */
    val regionCenters: Map<String, GeoPoint> = mapOf(
        "Dar es Salaam" to GeoPoint(-6.7924, 39.2083),
        "Arusha" to GeoPoint(-3.3869, 36.6830),
        "Dodoma" to GeoPoint(-6.1630, 35.7516),
        "Mwanza" to GeoPoint(-2.5164, 32.9175),
        "Mbeya" to GeoPoint(-8.9094, 33.4608),
        "Morogoro" to GeoPoint(-6.8278, 37.6591),
        "Kilimanjaro" to GeoPoint(-3.3349, 37.3404),
        "Tanga" to GeoPoint(-5.0689, 39.0988),
        "Pwani" to GeoPoint(-6.7667, 38.9167),
        "Zanzibar Mjini Magharibi" to GeoPoint(-6.1659, 39.2026),
        "Zanzibar Kaskazini" to GeoPoint(-5.8000, 39.2833),
        "Zanzibar Kusini" to GeoPoint(-6.2667, 39.4167),
        "Iringa" to GeoPoint(-7.7667, 35.7000),
        "Kagera" to GeoPoint(-1.3317, 31.8122),
        "Tabora" to GeoPoint(-5.0162, 32.8266),
        "Kigoma" to GeoPoint(-4.8769, 29.6267),
        "Shinyanga" to GeoPoint(-3.6639, 33.4211),
        "Singida" to GeoPoint(-4.8164, 34.7436),
        "Mara" to GeoPoint(-1.5000, 33.8000),
        "Ruvuma" to GeoPoint(-10.6833, 35.6500),
        "Mtwara" to GeoPoint(-10.2667, 40.1833),
        "Lindi" to GeoPoint(-9.9971, 39.7165),
        "Manyara" to GeoPoint(-4.2167, 35.7500),
        "Geita" to GeoPoint(-2.8667, 32.2333),
        "Simiyu" to GeoPoint(-2.8000, 33.9833),
        "Katavi" to GeoPoint(-6.3500, 31.1333),
        "Njombe" to GeoPoint(-9.3333, 34.7667),
        "Rukwa" to GeoPoint(-7.9667, 31.6167),
        "Songwe" to GeoPoint(-9.1167, 32.9333),
        "Pemba Kaskazini" to GeoPoint(-5.0500, 39.7333),
        "Pemba Kusini" to GeoPoint(-5.2500, 39.7667)
    )

    /** Popular district centers for finer fallback positioning. */
    private val districtCenters: Map<String, GeoPoint> = mapOf(
        "Kinondoni" to GeoPoint(-6.7536, 39.2665),
        "Ilala" to GeoPoint(-6.8160, 39.2803),
        "Temeke" to GeoPoint(-6.8667, 39.2667),
        "Ubungo" to GeoPoint(-6.7833, 39.2000),
        "Kigamboni" to GeoPoint(-6.8350, 39.3260),
        "Arusha Mjini" to GeoPoint(-3.3869, 36.6830),
        "Dodoma Mjini" to GeoPoint(-6.1630, 35.7516),
        "Nyamagana" to GeoPoint(-2.5164, 32.9000),
        "Ilemela" to GeoPoint(-2.4600, 32.9200),
        "Bagamoyo" to GeoPoint(-6.4422, 38.9042),
        "Kibaha" to GeoPoint(-6.7667, 38.9167),
        "Moshi Mjini" to GeoPoint(-3.3349, 37.3404),
        "Mjini" to GeoPoint(-6.1659, 39.1920)
    )

    fun centerForRegionDistrict(region: String, district: String = ""): GeoPoint {
        val d = districtCenters[district.trim()]
        if (d != null) return d
        return regionCenters[region.trim()] ?: DAR_ES_SALAAM_CENTER
    }

    /**
     * Computes great-circle distance in kilometers using the Haversine formula.
     */
    fun haversineDistanceKm(a: GeoPoint, b: GeoPoint): Double {
        val earthRadiusKm = 6371.0
        val dLat = (b.latitude - a.latitude) * PI / 180.0
        val dLon = (b.longitude - a.longitude) * PI / 180.0
        val lat1 = a.latitude * PI / 180.0
        val lat2 = b.latitude * PI / 180.0
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(h), sqrt((1 - h).coerceAtLeast(0.0)))
        return earthRadiusKm * c
    }

    /**
     * Deterministically rounds/offsets coordinates to protect private residential addresses
     * when the owner has NOT authorized public exact pin visibility.
     */
    fun obfuscatePoint(point: GeoPoint, seedId: String): GeoPoint {
        val roundedLat = kotlin.math.round(point.latitude * 200.0) / 200.0 // ~550m grid
        val roundedLng = kotlin.math.round(point.longitude * 200.0) / 200.0
        val hash = abs(seedId.hashCode())
        val latJitter = ((hash % 7) - 3) * 0.0007
        val lngJitter = (((hash / 7) % 7) - 3) * 0.0007
        return GeoPoint(
            latitude = (roundedLat + latJitter).coerceIn(-89.9, 89.9),
            longitude = (roundedLng + lngJitter).coerceIn(-179.9, 179.9)
        )
    }

    /**
     * Resolves safe public display coordinates for a property honoring owner locationVisibility.
     * Owners and authorized admins always see their exact stored pin.
     */
    fun resolveDisplayLocation(
        property: Property,
        viewerUid: String,
        isAdmin: Boolean
    ): ResolvedPropertyLocation {
        val isPrivileged = isAdmin || (viewerUid.isNotBlank() && property.ownerId == viewerUid)
        val hasCoords = isValidCoordinates(property.latitude, property.longitude)
        val visibility = property.locationVisibilityEnum

        if (hasCoords) {
            val raw = GeoPoint(property.latitude!!, property.longitude!!)
            return when {
                isPrivileged || visibility == LocationVisibility.EXACT -> ResolvedPropertyLocation(
                    point = raw,
                    isExact = true,
                    isApproximatePrivacy = false,
                    sourceLabelSw = "Eneo halisi",
                    sourceLabelEn = "Exact location"
                )
                visibility == LocationVisibility.REGION_ONLY -> ResolvedPropertyLocation(
                    point = centerForRegionDistrict(property.region, property.district),
                    isExact = false,
                    isApproximatePrivacy = true,
                    sourceLabelSw = "Eneo la wilaya (faragha)",
                    sourceLabelEn = "District area (private)"
                )
                else -> ResolvedPropertyLocation(
                    point = obfuscatePoint(raw, property.id.ifBlank { property.title }),
                    isExact = false,
                    isApproximatePrivacy = true,
                    sourceLabelSw = "Eneo la makadirio (faragha)",
                    sourceLabelEn = "Approximate area (private)"
                )
            }
        }

        // Legacy listing without saved GPS coordinates: fall back to district/region center
        val fallback = centerForRegionDistrict(property.region, property.district)
        return ResolvedPropertyLocation(
            point = fallback,
            isExact = false,
            isApproximatePrivacy = true,
            sourceLabelSw = "Kituo cha ${property.district.ifBlank { property.region }}",
            sourceLabelEn = "${property.district.ifBlank { property.region }} center"
        )
    }

    fun formatDistanceKm(distanceKm: Double?): String {
        if (distanceKm == null || !distanceKm.isFinite()) return ""
        return if (distanceKm < 1.0) {
            "${(distanceKm * 1000).toInt().coerceAtLeast(50)} m"
        } else {
            String.format(Locale.US, "%.1f km", distanceKm)
        }
    }

    fun formatCoordinates(latitude: Double?, longitude: Double?): String {
        if (!isValidCoordinates(latitude, longitude)) return ""
        return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
    }

    /**
     * Filters properties by search text, region, district, category, listing type, price,
     * bedrooms, and optional nearby radius (1/5/10/20/50 km), attaching computed distance.
     */
    fun filterAndComputeDistances(
        properties: List<Property>,
        filter: PropertyFilter,
        userLocation: GeoPoint?,
        viewerUid: String,
        isAdmin: Boolean
    ): List<PropertyWithDistance> {
        val origin = if (isValidCoordinates(filter.referenceLat, filter.referenceLng)) {
            GeoPoint(filter.referenceLat!!, filter.referenceLng!!)
        } else {
            userLocation
        }
        val queryLower = filter.query.trim().lowercase(Locale.US)

        val mapped = properties.mapNotNull { prop ->
            val matchesQuery = queryLower.isBlank() ||
                prop.title.lowercase(Locale.US).contains(queryLower) ||
                prop.region.lowercase(Locale.US).contains(queryLower) ||
                prop.district.lowercase(Locale.US).contains(queryLower) ||
                prop.ward.lowercase(Locale.US).contains(queryLower) ||
                prop.neighborhood.lowercase(Locale.US).contains(queryLower) ||
                prop.address.lowercase(Locale.US).contains(queryLower) ||
                prop.specificLocation.lowercase(Locale.US).contains(queryLower) ||
                prop.description.lowercase(Locale.US).contains(queryLower)
            val matchesRegion = filter.region.isBlank() || prop.region.equals(filter.region, ignoreCase = true)
            val matchesDistrict = filter.district.isBlank() || prop.district.equals(filter.district, ignoreCase = true)
            val matchesWard = filter.ward.isBlank() ||
                prop.ward.contains(filter.ward.trim(), ignoreCase = true)
            val matchesNeighborhood = filter.neighborhood.isBlank() ||
                prop.neighborhood.contains(filter.neighborhood.trim(), ignoreCase = true) ||
                prop.specificLocation.contains(filter.neighborhood.trim(), ignoreCase = true) ||
                prop.address.contains(filter.neighborhood.trim(), ignoreCase = true)
            val matchesCategory = filter.category == null || prop.categoryEnum == filter.category
            val matchesType = filter.listingType == null || prop.listingTypeEnum == filter.listingType
            val matchesMin = filter.minPriceTsh == null || prop.priceTsh >= filter.minPriceTsh
            val matchesMax = filter.maxPriceTsh == null || prop.priceTsh <= filter.maxPriceTsh
            val matchesBeds = filter.minBedrooms <= 0 || prop.bedrooms >= filter.minBedrooms

            if (!(matchesQuery && matchesRegion && matchesDistrict && matchesWard && matchesNeighborhood &&
                    matchesCategory && matchesType && matchesMin && matchesMax && matchesBeds)
            ) {
                return@mapNotNull null
            }

            val resolved = resolveDisplayLocation(prop, viewerUid, isAdmin)
            val distance = origin?.let { haversineDistanceKm(it, resolved.point) }
            if (filter.radiusKm != null && origin != null) {
                if (distance == null || distance > filter.radiusKm.toDouble()) {
                    return@mapNotNull null
                }
            }
            PropertyWithDistance(prop, distance, resolved)
        }

        return when (filter.sort) {
            PropertySort.NEAREST -> mapped.sortedWith(
                compareBy<PropertyWithDistance> { it.distanceKm ?: Double.MAX_VALUE }
                    .thenByDescending { it.property.createdAt?.toDate()?.time ?: 0L }
            )
            PropertySort.PRICE_LOW -> mapped.sortedBy { it.property.priceTsh }
            PropertySort.PRICE_HIGH -> mapped.sortedByDescending { it.property.priceTsh }
            PropertySort.NEWEST -> mapped.sortedByDescending { it.property.createdAt?.toDate()?.time ?: 0L }
        }
    }

    /**
     * Launches Google Maps / any installed navigation app with privacy protection:
     * only exact coordinates are shared when the owner authorized EXACT visibility
     * (or the viewer is the owner/admin); otherwise neighborhood/district text is queried.
     */
    fun openDirections(
        context: Context,
        property: Property,
        viewerUid: String,
        isAdmin: Boolean
    ) {
        val resolved = resolveDisplayLocation(property, viewerUid, isAdmin)
        val manualQuery = listOf(
            property.neighborhood.ifBlank { property.specificLocation },
            property.ward,
            property.district,
            property.region,
            property.country.ifBlank { DEFAULT_COUNTRY }
        ).filter { it.isNotBlank() }.distinct().joinToString(", ")

        val uri = if (resolved.isExact) {
            Uri.parse("google.navigation:q=${resolved.point.latitude},${resolved.point.longitude}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(manualQuery)}")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
        }
        val fallbackQuery = if (resolved.isExact) {
            "${resolved.point.latitude},${resolved.point.longitude}"
        } else {
            manualQuery
        }
        val webFallback = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(fallbackQuery)}")
        )
        runCatching { context.startActivity(mapsIntent) }
            .recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            .recoverCatching { context.startActivity(webFallback) }
    }
}
