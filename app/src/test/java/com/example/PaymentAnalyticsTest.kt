package com.example

import com.example.model.PaymentAnalytics
import com.example.model.PaymentDateFilter
import com.example.model.PaymentProviderCode
import com.example.model.PaymentPurpose
import com.example.model.PaymentStatus
import com.example.model.PaymentSubmission
import com.example.model.PlatformSettings
import com.example.model.generatePaymentReference
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class PaymentAnalyticsTest {

    private val now = 1_766_500_000_000L
    private val oneDayMs = 86_400_000L

    private fun samplePayment(
        id: String,
        reference: String,
        purpose: PaymentPurpose = PaymentPurpose.LISTING_FEE,
        amountTsh: Long = 10_000L,
        provider: PaymentProviderCode = PaymentProviderCode.MPESA,
        status: PaymentStatus = PaymentStatus.APPROVED,
        userName: String = "Asha Juma",
        txId: String = "SHK123456",
        ageDays: Long = 0L
    ): PaymentSubmission {
        val ts = Timestamp(Date(now - ageDays * oneDayMs))
        return PaymentSubmission(
            id = id,
            userId = "u_$id",
            userName = userName,
            reference = reference,
            purpose = purpose.name,
            amountTsh = amountTsh,
            providerCode = provider.name,
            providerName = provider.defaultName,
            transactionId = txId,
            status = status.name,
            createdAt = ts,
            updatedAt = ts
        )
    }

    @Test
    fun generatePaymentReference_matchesFormatAndIsUnique() {
        val pattern = Regex("^PM-\\d{6}-[A-Z2-9]{6}$")
        val refs = (1..100).map { generatePaymentReference(now) }.toSet()
        assertEquals(100, refs.size)
        refs.forEach { ref ->
            assertTrue("Unexpected reference format: $ref", pattern.matches(ref))
        }
    }

    @Test
    fun expectedFeeForPurpose_readsPlatformSettings() {
        val settings = PlatformSettings(
            listingFeeTsh = 15_000L,
            featuredAdFeeTsh = 30_000L,
            premiumPromoFeeTsh = 60_000L
        )
        assertEquals(15_000L, PaymentAnalytics.expectedFeeForPurpose(PaymentPurpose.LISTING_FEE, settings))
        assertEquals(30_000L, PaymentAnalytics.expectedFeeForPurpose(PaymentPurpose.FEATURED_AD, settings))
        assertEquals(60_000L, PaymentAnalytics.expectedFeeForPurpose(PaymentPurpose.PREMIUM_PROMO, settings))
        assertEquals(0L, PaymentAnalytics.expectedFeeForPurpose(PaymentPurpose.RENTAL_PAYMENT, settings))
    }

    @Test
    fun isSuspiciousPinInput_flagsFourDigitPinsOnly() {
        assertTrue(PaymentAnalytics.isSuspiciousPinInput("1234"))
        assertTrue(PaymentAnalytics.isSuspiciousPinInput(" 0987 "))
        assertFalse(PaymentAnalytics.isSuspiciousPinInput("SHK8294710"))
        assertFalse(PaymentAnalytics.isSuspiciousPinInput("1234567890"))
        assertFalse(PaymentAnalytics.isSuspiciousPinInput("12AB"))
        assertFalse(PaymentAnalytics.isSuspiciousPinInput(""))
    }

    @Test
    fun filterAndSummarize_computesAccurateTotalsAndBreakdowns() {
        val items = listOf(
            samplePayment("1", "PM-261223-AAA111", PaymentPurpose.LISTING_FEE, 10_000L, PaymentProviderCode.MPESA, PaymentStatus.APPROVED, ageDays = 0),
            samplePayment("2", "PM-261223-BBB222", PaymentPurpose.FEATURED_AD, 25_000L, PaymentProviderCode.TIGOPESA, PaymentStatus.APPROVED, ageDays = 3),
            samplePayment("3", "PM-261223-CCC333", PaymentPurpose.LISTING_FEE, 10_000L, PaymentProviderCode.AIRTELMONEY, PaymentStatus.PENDING_VERIFICATION, ageDays = 2),
            samplePayment("4", "PM-261223-DDD444", PaymentPurpose.PREMIUM_PROMO, 50_000L, PaymentProviderCode.HALOPESA, PaymentStatus.REJECTED, ageDays = 10),
            samplePayment("5", "PM-261223-EEE555", PaymentPurpose.RENTAL_PAYMENT, 300_000L, PaymentProviderCode.MPESA, PaymentStatus.REFUNDED, userName = "=cmd|evil", ageDays = 40)
        )

        val summary = PaymentAnalytics.summarize(items)
        assertEquals(5, summary.totalCount)
        assertEquals(2, summary.approvedCount)
        assertEquals(35_000L, summary.approvedAmountTsh)
        assertEquals(1, summary.pendingCount)
        assertEquals(10_000L, summary.pendingAmountTsh)
        assertEquals(1, summary.rejectedCount)
        assertEquals(50_000L, summary.rejectedAmountTsh)
        assertEquals(1, summary.refundedCount)
        assertEquals(300_000L, summary.refundedAmountTsh)
        assertEquals(395_000L, summary.totalAmountTsh)
        assertEquals(10_000L, summary.approvedByProvider[PaymentProviderCode.MPESA])
        assertEquals(25_000L, summary.approvedByProvider[PaymentProviderCode.TIGOPESA])
        assertEquals(10_000L, summary.approvedByPurpose[PaymentPurpose.LISTING_FEE])
        assertEquals(25_000L, summary.approvedByPurpose[PaymentPurpose.FEATURED_AD])

        val last7 = PaymentAnalytics.filterPayments(
            payments = items,
            dateFilter = PaymentDateFilter.LAST_7_DAYS,
            nowMillis = now
        )
        assertEquals(3, last7.size)

        val byProvider = PaymentAnalytics.filterPayments(
            payments = items,
            providerFilter = PaymentProviderCode.MPESA,
            statusFilter = PaymentStatus.APPROVED,
            nowMillis = now
        )
        assertEquals(1, byProvider.size)
        assertEquals("1", byProvider.first().id)

        val byQuery = PaymentAnalytics.filterPayments(payments = items, query = "bbb222", nowMillis = now)
        assertEquals(1, byQuery.size)
        assertEquals("2", byQuery.first().id)
    }

    @Test
    fun sanitizeCsvCellAndBuildCsvReport_preventsFormulaInjection() {
        assertEquals("'=SUM(A1:A2)", PaymentAnalytics.sanitizeCsvCell("=SUM(A1:A2)"))
        assertEquals("'+255712345678", PaymentAnalytics.sanitizeCsvCell("+255712345678"))
        assertEquals("'-100", PaymentAnalytics.sanitizeCsvCell("-100"))
        assertEquals("'@admin", PaymentAnalytics.sanitizeCsvCell("@admin"))
        assertEquals("\"hello, \"\"world\"\"\"", PaymentAnalytics.sanitizeCsvCell("hello, \"world\""))

        val payments = listOf(
            samplePayment("1", "PM-261223-AAA111", userName = "=HYPERLINK(\"http://evil\")")
        )
        val csv = PaymentAnalytics.buildCsvReport(payments, PaymentAnalytics.summarize(payments), "All Time")
        assertTrue(csv.contains("PataMakazi Financial Report"))
        assertTrue(csv.contains("Approved Revenue (TSh),10000"))
        assertTrue(csv.contains("\"'=HYPERLINK("))
        assertFalse(csv.contains(",\"=HYPERLINK("))
    }
}
