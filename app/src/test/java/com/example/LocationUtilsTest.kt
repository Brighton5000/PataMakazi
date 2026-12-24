package com.example

import com.example.model.GeoPoint
import com.example.model.ListingType
import com.example.model.LocationUtils
import com.example.model.LocationVisibility
import com.example.model.Property
import com.example.model.PropertyCategory
import com.example.model.PropertyFilter
import com.example.model.PropertySort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationUtilsTest {

    @Test
    fun isValidCoordinates_validatesBoundsAndRejectsOrigin() {
        assertTrue(LocationUtils.isValidCoordinates(-6.7518, 39.2775))
        assertFalse(LocationUtils.isValidCoordinates(null, 39.2775))
        assertFalse(LocationUtils.isValidCoordinates(-95.0, 39.2775))
        assertFalse(LocationUtils.isValidCoordinates(-6.75, 190.0))
        assertFalse(LocationUtils.isValidCoordinates(0.0, 0.0))
        assertFalse(LocationUtils.isValidCoordinates(Double.NaN, 39.0))
    }

    @Test
    fun haversineDistanceKm_computesAccurateTanzaniaDistances() {
        val masaki = GeoPoint(-6.7518, 39.2775)
        val upanga = GeoPoint(-6.8091, 39.2827)
        val arusha = GeoPoint(-3.3731, 36.6889)

        val darShort = LocationUtils.haversineDistanceKm(masaki, upanga)
        assertTrue("Expected ~6.4 km between Masaki and Upanga, got $darShort", darShort in 5.8..7.0)

        val darToArusha = LocationUtils.haversineDistanceKm(masaki, arusha)
        assertTrue("Expected ~465–485 km between Dar and Arusha, got $darToArusha", darToArusha in 440.0..500.0)
    }

    @Test
    fun resolveDisplayLocation_protectsPrivateResidentialCoordinates() {
        val exactProp = Property(
            id = "prop_private_1",
            ownerId = "owner_1",
            title = "Nyumba Masaki",
            region = "Dar es Salaam",
            district = "Kinondoni",
            latitude = -6.7518123,
            longitude = 39.2775456,
            locationVisibility = LocationVisibility.APPROXIMATE.name
        )

        // Customer sees obfuscated approximate area
        val customerView = LocationUtils.resolveDisplayLocation(exactProp, viewerUid = "customer_9", isAdmin = false)
        assertFalse(customerView.isExact)
        assertTrue(customerView.isApproximatePrivacy)
        assertNotEquals(-6.7518123, customerView.point.latitude, 0.00001)

        // Owner and Admin still see exact stored coordinates
        val ownerView = LocationUtils.resolveDisplayLocation(exactProp, viewerUid = "owner_1", isAdmin = false)
        assertTrue(ownerView.isExact)
        assertEquals(-6.7518123, ownerView.point.latitude, 0.000001)

        val adminView = LocationUtils.resolveDisplayLocation(exactProp, viewerUid = "admin_1", isAdmin = true)
        assertTrue(adminView.isExact)

        // Public EXACT listing exposes exact pin to everyone
        val publicExact = exactProp.copy(locationVisibility = LocationVisibility.EXACT.name)
        val publicView = LocationUtils.resolveDisplayLocation(publicExact, viewerUid = "customer_9", isAdmin = false)
        assertTrue(publicView.isExact)
        assertFalse(publicView.isApproximatePrivacy)

        // REGION_ONLY falls back to district center
        val regionOnly = exactProp.copy(locationVisibility = LocationVisibility.REGION_ONLY.name)
        val regionView = LocationUtils.resolveDisplayLocation(regionOnly, viewerUid = "customer_9", isAdmin = false)
        assertFalse(regionView.isExact)
        assertTrue(regionView.isApproximatePrivacy)
    }

    @Test
    fun filterAndComputeDistances_filtersByRadiusCategoryPriceAndSortsNearest() {
        val origin = GeoPoint(-6.7518, 39.2775) // Masaki
        val nearRent = Property(
            id = "p_near",
            title = "Karibu Masaki",
            category = PropertyCategory.HOUSE_RENT.name,
            listingType = ListingType.RENT.name,
            priceTsh = 1_500_000L,
            region = "Dar es Salaam",
            district = "Kinondoni",
            latitude = -6.7580,
            longitude = 39.2750,
            locationVisibility = LocationVisibility.EXACT.name
        )
        val midRent = Property(
            id = "p_mid",
            title = "Upanga Apartment",
            category = PropertyCategory.APARTMENT.name,
            listingType = ListingType.RENT.name,
            priceTsh = 1_200_000L,
            region = "Dar es Salaam",
            district = "Ilala",
            latitude = -6.8091,
            longitude = 39.2827,
            locationVisibility = LocationVisibility.EXACT.name
        )
        val farSale = Property(
            id = "p_far",
            title = "Dodoma Plot",
            category = PropertyCategory.LAND_SALE.name,
            listingType = ListingType.SALE.name,
            priceTsh = 18_500_000L,
            region = "Dodoma",
            district = "Dodoma Mjini",
            latitude = -6.1225,
            longitude = 35.8239,
            locationVisibility = LocationVisibility.EXACT.name
        )
        val all = listOf(farSale, midRent, nearRent)

        val within5km = LocationUtils.filterAndComputeDistances(
            properties = all,
            filter = PropertyFilter(radiusKm = 5, sort = PropertySort.NEAREST),
            userLocation = origin,
            viewerUid = "cust",
            isAdmin = false
        )
        assertEquals(listOf("p_near"), within5km.map { it.property.id })

        val within10kmSorted = LocationUtils.filterAndComputeDistances(
            properties = all,
            filter = PropertyFilter(radiusKm = 10, sort = PropertySort.NEAREST),
            userLocation = origin,
            viewerUid = "cust",
            isAdmin = false
        )
        assertEquals(listOf("p_near", "p_mid"), within10kmSorted.map { it.property.id })

        val rentUnder14 = LocationUtils.filterAndComputeDistances(
            properties = all,
            filter = PropertyFilter(listingType = ListingType.RENT, maxPriceTsh = 1_400_000L, sort = PropertySort.NEAREST),
            userLocation = origin,
            viewerUid = "cust",
            isAdmin = false
        )
        assertEquals(listOf("p_mid"), rentUnder14.map { it.property.id })
    }

    @Test
    fun formatDistanceKm_formatsMetersAndKilometers() {
        assertEquals("450 m", LocationUtils.formatDistanceKm(0.45))
        assertEquals("6.4 km", LocationUtils.formatDistanceKm(6.42))
        assertEquals("", LocationUtils.formatDistanceKm(null))
    }

    @Test
    fun regionCenters_coversAll31TanzaniaRegions() {
        assertEquals(31, LocationUtils.regionCenters.size)
        val fallback = LocationUtils.centerForRegionDistrict("UnknownRegion", "")
        assertEquals(LocationUtils.DAR_ES_SALAAM_CENTER, fallback)
    }

    @Test
    fun manualLocationFiltering_filtersByWardAndNeighborhoodAndFormatsDisplay() {
        val msasani = Property(
            id = "p_msasani",
            title = "Nyumba Masaki",
            region = "Dar es Salaam",
            district = "Kinondoni",
            ward = "Msasani",
            neighborhood = "Masaki"
        )
        val upanga = Property(
            id = "p_upanga",
            title = "Apartment Upanga",
            region = "Dar es Salaam",
            district = "Ilala",
            ward = "Upanga Mashariki",
            neighborhood = "Upanga Mashariki"
        )
        val all = listOf(msasani, upanga)

        assertEquals("Masaki, Msasani, Kinondoni, Dar es Salaam", msasani.displayLocationShort)
        assertEquals("Upanga Mashariki, Ilala, Dar es Salaam", upanga.displayLocationShort)

        val wardMatch = LocationUtils.filterAndComputeDistances(
            properties = all,
            filter = PropertyFilter(region = "Dar es Salaam", district = "Kinondoni", ward = "Msasani"),
            userLocation = null,
            viewerUid = "cust",
            isAdmin = false
        )
        assertEquals(listOf("p_msasani"), wardMatch.map { it.property.id })

        val streetMatch = LocationUtils.filterAndComputeDistances(
            properties = all,
            filter = PropertyFilter(neighborhood = "Upanga"),
            userLocation = null,
            viewerUid = "cust",
            isAdmin = false
        )
        assertEquals(listOf("p_upanga"), streetMatch.map { it.property.id })

        assertTrue(com.example.model.TanzaniaData.wardsFor("Dar es Salaam", "Kinondoni").contains("Msasani"))
    }
}
