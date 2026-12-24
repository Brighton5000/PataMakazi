package com.example.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

enum class PaymentDateFilter(val labelSw: String, val labelEn: String) {
    ALL("Zote", "All Dates"),
    TODAY("Leo", "Today"),
    LAST_7_DAYS("Siku 7", "7 Days"),
    LAST_30_DAYS("Siku 30", "30 Days"),
    THIS_MONTH("Mwezi Huu", "This Month"),
    CUSTOM("Tarehe Maalum", "Custom")
}

data class PaymentSummary(
    val totalCount: Int = 0,
    val totalAmountTsh: Long = 0L,
    val approvedCount: Int = 0,
    val approvedAmountTsh: Long = 0L,
    val pendingCount: Int = 0,
    val pendingAmountTsh: Long = 0L,
    val rejectedCount: Int = 0,
    val rejectedAmountTsh: Long = 0L,
    val refundedCount: Int = 0,
    val refundedAmountTsh: Long = 0L,
    val approvedByProvider: Map<PaymentProviderCode, Long> = emptyMap(),
    val approvedByPurpose: Map<PaymentPurpose, Long> = emptyMap()
)

object PaymentAnalytics {
    private val tzDar: TimeZone = TimeZone.getTimeZone("Africa/Dar_es_Salaam")

    fun expectedFeeForPurpose(purpose: PaymentPurpose, settings: PlatformSettings): Long = when (purpose) {
        PaymentPurpose.LISTING_FEE -> settings.listingFeeTsh
        PaymentPurpose.FEATURED_AD -> settings.featuredAdFeeTsh
        PaymentPurpose.PREMIUM_PROMO -> settings.premiumPromoFeeTsh
        PaymentPurpose.RENTAL_PAYMENT -> 0L
    }

    /**
     * Flags bare 4-digit numeric entries so users are warned never to type their mobile money PIN or OTP.
     */
    fun isSuspiciousPinInput(txId: String): Boolean {
        val trimmed = txId.trim()
        return trimmed.length == 4 && trimmed.all { it.isDigit() }
    }

    fun dateRangeBounds(
        filter: PaymentDateFilter,
        nowMillis: Long = System.currentTimeMillis(),
        customStartMillis: Long? = null,
        customEndMillis: Long? = null
    ): Pair<Long?, Long?> {
        val cal = Calendar.getInstance(tzDar).apply { timeInMillis = nowMillis }
        fun startOfDay(c: Calendar): Long {
            c.set(Calendar.HOUR_OF_DAY, 0)
            c.set(Calendar.MINUTE, 0)
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            return c.timeInMillis
        }
        fun endOfDay(c: Calendar): Long {
            c.set(Calendar.HOUR_OF_DAY, 23)
            c.set(Calendar.MINUTE, 59)
            c.set(Calendar.SECOND, 59)
            c.set(Calendar.MILLISECOND, 999)
            return c.timeInMillis
        }
        return when (filter) {
            PaymentDateFilter.ALL -> null to null
            PaymentDateFilter.TODAY -> startOfDay(cal.clone() as Calendar) to endOfDay(cal.clone() as Calendar)
            PaymentDateFilter.LAST_7_DAYS -> {
                val start = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
                startOfDay(start) to endOfDay(cal.clone() as Calendar)
            }
            PaymentDateFilter.LAST_30_DAYS -> {
                val start = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -29) }
                startOfDay(start) to endOfDay(cal.clone() as Calendar)
            }
            PaymentDateFilter.THIS_MONTH -> {
                val start = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                startOfDay(start) to endOfDay(cal.clone() as Calendar)
            }
            PaymentDateFilter.CUSTOM -> {
                val s = customStartMillis?.let {
                    startOfDay(Calendar.getInstance(tzDar).apply { timeInMillis = it })
                }
                val e = customEndMillis?.let {
                    endOfDay(Calendar.getInstance(tzDar).apply { timeInMillis = it })
                }
                s to e
            }
        }
    }

    fun filterPayments(
        payments: List<PaymentSubmission>,
        statusFilter: PaymentStatus? = null,
        providerFilter: PaymentProviderCode? = null,
        purposeFilter: PaymentPurpose? = null,
        dateFilter: PaymentDateFilter = PaymentDateFilter.ALL,
        customStartMillis: Long? = null,
        customEndMillis: Long? = null,
        query: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): List<PaymentSubmission> {
        val (startMs, endMs) = dateRangeBounds(dateFilter, nowMillis, customStartMillis, customEndMillis)
        val q = query.trim()
        return payments.filter { p ->
            val tsMs = p.createdAt?.toDate()?.time
            val matchesDate = (startMs == null && endMs == null) ||
                (tsMs != null &&
                    (startMs == null || tsMs >= startMs) &&
                    (endMs == null || tsMs <= endMs))
            val matchesStatus = statusFilter == null || p.statusEnum == statusFilter
            val matchesProvider = providerFilter == null || p.providerEnum == providerFilter
            val matchesPurpose = purposeFilter == null || p.purposeEnum == purposeFilter
            val matchesQuery = q.isEmpty() ||
                p.reference.contains(q, ignoreCase = true) ||
                p.userName.contains(q, ignoreCase = true) ||
                p.transactionId.contains(q, ignoreCase = true) ||
                p.propertyTitle.contains(q, ignoreCase = true)
            matchesDate && matchesStatus && matchesProvider && matchesPurpose && matchesQuery
        }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    fun summarize(payments: List<PaymentSubmission>): PaymentSummary {
        var totalAmt = 0L
        var approvedCnt = 0
        var approvedAmt = 0L
        var pendingCnt = 0
        var pendingAmt = 0L
        var rejectedCnt = 0
        var rejectedAmt = 0L
        var refundedCnt = 0
        var refundedAmt = 0L
        val byProvider = mutableMapOf<PaymentProviderCode, Long>()
        val byPurpose = mutableMapOf<PaymentPurpose, Long>()

        payments.forEach { p ->
            totalAmt += p.amountTsh
            when (p.statusEnum) {
                PaymentStatus.APPROVED -> {
                    approvedCnt++
                    approvedAmt += p.amountTsh
                    byProvider[p.providerEnum] = (byProvider[p.providerEnum] ?: 0L) + p.amountTsh
                    byPurpose[p.purposeEnum] = (byPurpose[p.purposeEnum] ?: 0L) + p.amountTsh
                }
                PaymentStatus.PENDING_VERIFICATION, PaymentStatus.UNPAID -> {
                    pendingCnt++
                    pendingAmt += p.amountTsh
                }
                PaymentStatus.REJECTED -> {
                    rejectedCnt++
                    rejectedAmt += p.amountTsh
                }
                PaymentStatus.REFUNDED -> {
                    refundedCnt++
                    refundedAmt += p.amountTsh
                }
            }
        }
        return PaymentSummary(
            totalCount = payments.size,
            totalAmountTsh = totalAmt,
            approvedCount = approvedCnt,
            approvedAmountTsh = approvedAmt,
            pendingCount = pendingCnt,
            pendingAmountTsh = pendingAmt,
            rejectedCount = rejectedCnt,
            rejectedAmountTsh = rejectedAmt,
            refundedCount = refundedCnt,
            refundedAmountTsh = refundedAmt,
            approvedByProvider = byProvider,
            approvedByPurpose = byPurpose
        )
    }

    /**
     * Escapes CSV cells and neutralizes spreadsheet formula injection (=, +, -, @, tab, CR).
     */
    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ").trim()
        val safe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$cleaned"
        } else {
            cleaned
        }
        return if (safe.contains(',') || safe.contains('"')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    fun buildCsvReport(
        payments: List<PaymentSubmission>,
        summary: PaymentSummary = summarize(payments),
        filterLabel: String = "All",
        generatedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = tzDar }
        val sb = StringBuilder()
        sb.appendLine("PataMakazi Financial Report")
        sb.appendLine("Generated,${sanitizeCsvCell(fmt.format(Date(generatedAtMillis)))} EAT")
        sb.appendLine("Filter,${sanitizeCsvCell(filterLabel)}")
        sb.appendLine("Total Transactions,${summary.totalCount}")
        sb.appendLine("Total Amount (TSh),${summary.totalAmountTsh}")
        sb.appendLine("Approved Count,${summary.approvedCount}")
        sb.appendLine("Approved Revenue (TSh),${summary.approvedAmountTsh}")
        sb.appendLine("Pending Count,${summary.pendingCount}")
        sb.appendLine("Pending Amount (TSh),${summary.pendingAmountTsh}")
        sb.appendLine("Rejected Count,${summary.rejectedCount}")
        sb.appendLine("Rejected Amount (TSh),${summary.rejectedAmountTsh}")
        sb.appendLine("Refunded Count,${summary.refundedCount}")
        sb.appendLine("Refunded Amount (TSh),${summary.refundedAmountTsh}")
        sb.appendLine()
        sb.appendLine("Reference,Date (EAT),User,Purpose,Property,Provider,Transaction ID,Amount (TSh),Status,Evidence Note,Reviewed By,Reviewed At,Rejection Reason,Admin Note")
        payments.forEach { p ->
            val created = p.createdAt?.toDate()?.let { fmt.format(it) } ?: ""
            val reviewed = p.reviewedAt?.toDate()?.let { fmt.format(it) } ?: ""
            sb.appendLine(
                listOf(
                    p.reference,
                    created,
                    p.userName,
                    p.purposeEnum.labelEn,
                    p.propertyTitle,
                    p.providerName.ifBlank { p.providerEnum.defaultName },
                    p.transactionId,
                    p.amountTsh.toString(),
                    p.statusEnum.name,
                    p.evidenceNote,
                    p.reviewedByEmail,
                    reviewed,
                    p.rejectionReason,
                    p.adminNote
                ).joinToString(",") { sanitizeCsvCell(it) }
            )
        }
        return sb.toString()
    }

    /**
     * Compresses a user-selected receipt photo into a compact JPEG Base64 string (<= ~120 KB)
     * so authorized administrators can verify receipts across devices without Storage setup.
     */
    fun encodeReceiptUriToBase64(context: Context, uriString: String): String? {
        if (uriString.isBlank()) return null
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 900) sampleSize *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val scaled = if (max(raw.width, raw.height) > 720) {
                val ratio = 720f / max(raw.width, raw.height).toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * ratio).toInt().coerceAtLeast(1),
                    (raw.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else raw

            val out = ByteArrayOutputStream()
            var quality = 72
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 115_000 && quality > 30) {
                out.reset()
                quality -= 12
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            if (scaled !== raw) raw.recycle()
            if (out.size() > 130_000) return null
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun decodeBase64Receipt(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
