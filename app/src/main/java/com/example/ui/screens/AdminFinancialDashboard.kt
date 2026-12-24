package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SavannahGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminFinancialDashboardTab(
    payments: List<PaymentSubmission>,
    providers: List<PaymentProvider>,
    settings: PlatformSettings,
    isBusy: Boolean,
    onVerifyPayment: (PaymentSubmission, PaymentStatus, String, String, Boolean) -> Unit,
    onSaveProvider: (PaymentProviderCode, String, String, String, String, Boolean, () -> Unit) -> Unit,
    onSaveSettings: (PlatformSettings) -> Unit,
    onSeedProviders: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<PaymentStatus?>(null) }
    var providerFilter by remember { mutableStateOf<PaymentProviderCode?>(null) }
    var dateFilter by remember { mutableStateOf(PaymentDateFilter.ALL) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    var editingCode by remember { mutableStateOf<PaymentProviderCode?>(null) }
    var approveTarget by remember { mutableStateOf<PaymentSubmission?>(null) }
    var rejectTarget by remember { mutableStateOf<PaymentSubmission?>(null) }
    var refundTarget by remember { mutableStateOf<PaymentSubmission?>(null) }
    var inspectTarget by remember { mutableStateOf<PaymentSubmission?>(null) }
    var exportNotice by remember { mutableStateOf<String?>(null) }

    val filteredPayments = remember(
        payments, statusFilter, providerFilter, dateFilter, customStartMillis, customEndMillis, searchQuery
    ) {
        PaymentAnalytics.filterPayments(
            payments = payments,
            statusFilter = statusFilter,
            providerFilter = providerFilter,
            dateFilter = dateFilter,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis,
            query = searchQuery
        )
    }
    val summary = remember(filteredPayments) { PaymentAnalytics.summarize(filteredPayments) }
    val filterLabel = remember(dateFilter, statusFilter, providerFilter, customStartMillis, customEndMillis) {
        val parts = mutableListOf<String>()
        parts += dateFilter.labelEn
        val startMs = customStartMillis
        val endMs = customEndMillis
        if (dateFilter == PaymentDateFilter.CUSTOM && startMs != null && endMs != null) {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            parts += "${sdf.format(Date(startMs))} to ${sdf.format(Date(endMs))}"
        }
        statusFilter?.let { parts += it.name }
        providerFilter?.let { parts += it.defaultName }
        parts.joinToString(" | ")
    }

    // Zero-permission SAF CSV report download
    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = PaymentAnalytics.buildCsvReport(filteredPayments, summary, filterLabel)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                exportNotice = if (ok) {
                    tr("Ripoti ya CSV imehifadhiwa!", "CSV report saved!", lang)
                } else {
                    tr("Imeshindikana kuhifadhi ripoti.", "Failed to save report.", lang)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = subTab == 0,
                onClick = { subTab = 0 },
                label = { Text(tr("Dashibodi ya Fedha", "Financial Dashboard", lang)) }
            )
            FilterChip(
                selected = subTab == 1,
                onClick = { subTab = 1 },
                label = { Text(tr("Miamala (${filteredPayments.size})", "Submissions (${filteredPayments.size})", lang)) }
            )
            FilterChip(
                selected = subTab == 2,
                onClick = { subTab = 2 },
                label = { Text(tr("Mitandao & Ada", "Providers & Fees", lang)) }
            )
        }

        // Shared date/status/provider filter bar for Dashboard and Submissions tabs
        if (subTab == 0 || subTab == 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentDateFilter.entries.forEach { df ->
                    FilterChip(
                        selected = dateFilter == df,
                        onClick = {
                            if (df == PaymentDateFilter.CUSTOM) {
                                showDateRangePicker = true
                            } else {
                                dateFilter = df
                            }
                        },
                        label = { Text(if (lang == AppLanguage.SW) df.labelSw else df.labelEn) }
                    )
                }
            }
            if (exportNotice != null) {
                Text(
                    text = exportNotice.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        when (subTab) {
            0 -> FinancialOverviewSection(
                summary = summary,
                filteredCount = filteredPayments.size,
                filterLabel = filterLabel,
                onDownloadCsv = {
                    val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    createCsvLauncher.launch("patamakazi_payments_$dateStamp.csv")
                },
                onShareCsv = {
                    val csv = PaymentAnalytics.buildCsvReport(filteredPayments, summary, filterLabel)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_SUBJECT, "PataMakazi Financial Report ($filterLabel)")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(intent, tr("Shiriki Ripoti ya Malipo", "Share Payment Report", lang)))
                    }
                },
                onOpenQueue = {
                    statusFilter = PaymentStatus.PENDING_VERIFICATION
                    subTab = 1
                }
            )

            1 -> Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(tr("Tafuta Ref, jina au TxID...", "Search ref, user or TxID...", lang)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text(tr("Zote", "All", lang)) })
                    FilterChip(selected = statusFilter == PaymentStatus.PENDING_VERIFICATION, onClick = { statusFilter = PaymentStatus.PENDING_VERIFICATION }, label = { Text(tr("Subiri", "Pending", lang)) })
                    FilterChip(selected = statusFilter == PaymentStatus.APPROVED, onClick = { statusFilter = PaymentStatus.APPROVED }, label = { Text(tr("Imethibitishwa", "Approved", lang)) })
                    FilterChip(selected = statusFilter == PaymentStatus.REJECTED, onClick = { statusFilter = PaymentStatus.REJECTED }, label = { Text(tr("Imekataliwa", "Rejected", lang)) })
                    FilterChip(selected = statusFilter == PaymentStatus.REFUNDED, onClick = { statusFilter = PaymentStatus.REFUNDED }, label = { Text(tr("Imerudishwa", "Refunded", lang)) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = providerFilter == null, onClick = { providerFilter = null }, label = { Text(tr("Mitandao Yote", "All Networks", lang)) })
                    PaymentProviderCode.entries.forEach { code ->
                        FilterChip(
                            selected = providerFilter == code,
                            onClick = { providerFilter = code },
                            label = { Text(code.defaultName) }
                        )
                    }
                }

                if (filteredPayments.isEmpty()) {
                    EmptyStateView(
                        Icons.Rounded.Payments,
                        tr("Hakuna Malipo", "No Submissions", lang),
                        tr("Hakuna miamala inayolingana na vichujio ulivyochagua.", "No payments match the selected filters.", lang)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filteredPayments, key = { it.id }) { pay ->
                            AdminPaymentRowCard(
                                payment = pay,
                                onInspect = { inspectTarget = pay },
                                onApprove = { approveTarget = pay },
                                onReject = { rejectTarget = pay },
                                onRefund = { refundTarget = pay }
                            )
                        }
                    }
                }
            }

            2 -> ProvidersAndFeesSection(
                providers = providers,
                settings = settings,
                isBusy = isBusy,
                onSeedProviders = onSeedProviders,
                onEditProvider = { editingCode = it },
                onSaveSettings = onSaveSettings
            )
        }
    }

    if (showDateRangePicker) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        customStartMillis = state.selectedStartDateMillis
                        customEndMillis = state.selectedEndDateMillis
                        if (customStartMillis != null) {
                            dateFilter = PaymentDateFilter.CUSTOM
                        }
                        showDateRangePicker = false
                    }
                ) { Text(tr("Chagua", "Apply", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f))
        }
    }

    // Verified Approval Confirmation Dialog (prevents accidental/unverified approval!)
    approveTarget?.let { target ->
        var confirmedFunds by remember(target) { mutableStateOf(false) }
        var adminNote by remember(target) { mutableStateOf("") }
        val hasLinkedBenefit = target.propertyId.isNotBlank() &&
            target.purposeEnum in setOf(PaymentPurpose.LISTING_FEE, PaymentPurpose.FEATURED_AD, PaymentPurpose.PREMIUM_PROMO)
        var applyBenefit by remember(target) { mutableStateOf(hasLinkedBenefit) }

        AlertDialog(
            onDismissRequest = { approveTarget = null },
            title = { Text(tr("Thibitisha Malipo", "Confirm Verified Payment", lang)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${target.reference} • ${target.userName}", fontWeight = FontWeight.Bold)
                    Text("${formatTsh(target.amountTsh)} • ${target.providerName} • TxID: ${target.transactionId}", style = MaterialTheme.typography.bodySmall)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { confirmedFunds = !confirmedFunds },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = confirmedFunds, onCheckedChange = { confirmedFunds = it })
                        Text(
                            text = tr(
                                "Nimethibitisha pesa imeingia kwenye akaunti ya simu kabla ya kuidhinisha.",
                                "I have manually verified that the funds arrived in our mobile money account.",
                                lang
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (hasLinkedBenefit) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { applyBenefit = !applyBenefit },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = applyBenefit, onCheckedChange = { applyBenefit = it })
                            Text(
                                text = when (target.purposeEnum) {
                                    PaymentPurpose.LISTING_FEE -> tr("Idhinisha tangazo husika pia", "Also approve linked listing", lang)
                                    else -> tr("Weka tangazo husika kama Maalum (Featured)", "Also mark linked listing as Featured", lang)
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { adminNote = it.take(500) },
                        label = { Text(tr("Ujumbe wa ziada (si lazima)", "Admin note (optional)", lang)) },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmedFunds && !isBusy,
                    onClick = {
                        onVerifyPayment(target, PaymentStatus.APPROVED, "", adminNote, applyBenefit)
                        approveTarget = null
                    },
                    modifier = Modifier.testTag("admin_confirm_approve_payment_btn")
                ) { Text(tr("Idhinisha", "Approve", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { approveTarget = null }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        )
    }

    rejectTarget?.let { target ->
        var reason by remember(target) { mutableStateOf("") }
        var adminNote by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text(tr("Kataa Malipo", "Reject Payment", lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.reference} • ${formatTsh(target.amountTsh)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(400) },
                        label = { Text(tr("Sababu ya kukataa *", "Rejection reason *", lang)) },
                        minLines = 2
                    )
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { adminNote = it.take(500) },
                        label = { Text(tr("Maelezo ya ziada", "Additional note", lang)) }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reason.trim().length >= 3 && !isBusy,
                    onClick = {
                        onVerifyPayment(target, PaymentStatus.REJECTED, reason, adminNote, false)
                        rejectTarget = null
                    }
                ) { Text(tr("Kataa", "Reject", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        )
    }

    refundTarget?.let { target ->
        var note by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text(tr("Weka Kama Yamerudishwa", "Mark as Refunded", lang)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${target.reference} • ${formatTsh(target.amountTsh)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(500) },
                        label = { Text(tr("Maelezo ya kurejesha fedha", "Refund note / TxID", lang)) },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        onVerifyPayment(target, PaymentStatus.REFUNDED, "", note, false)
                        refundTarget = null
                    }
                ) { Text(tr("Thibitisha Marejesho", "Confirm Refund", lang)) }
            },
            dismissButton = {
                TextButton(onClick = { refundTarget = null }) { Text(tr("Ghairi", "Cancel", lang)) }
            }
        )
    }

    inspectTarget?.let { target ->
        PaymentReceiptDialog(payment = target, onDismiss = { inspectTarget = null })
    }

    editingCode?.let { code ->
        val existing = providers.firstOrNull { it.codeEnum == code }
        var displayName by remember(code) { mutableStateOf(existing?.displayName ?: code.defaultName) }
        var number by remember(code) { mutableStateOf(existing?.paymentNumber.orEmpty()) }
        var recipient by remember(code) { mutableStateOf(existing?.recipientName.orEmpty()) }
        var instr by remember(code) { mutableStateOf(existing?.instructionsSw.orEmpty()) }
        var enabled by remember(code) { mutableStateOf(existing?.enabled ?: false) }
        var providerError by remember(code) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingCode = null },
            title = { Text("${tr("Sanidi", "Configure", lang)} ${code.defaultName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text(tr("Jina la Mtandao", "Provider Name", lang)) }, singleLine = true)
                    OutlinedTextField(value = number, onValueChange = { number = it }, label = { Text(tr("Namba ya Malipo / Lipa Namba", "Payment / Till Number", lang)) }, singleLine = true)
                    OutlinedTextField(value = recipient, onValueChange = { recipient = it }, label = { Text(tr("Jina la Mpokeaji", "Recipient Name", lang)) }, singleLine = true)
                    OutlinedTextField(value = instr, onValueChange = { instr = it }, label = { Text(tr("Maelekezo ya Kiswahili", "Instructions (Swahili)", lang)) }, minLines = 3)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Washa mtandao huu", "Enable provider", lang))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                    if (providerError != null) {
                        Text(providerError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (enabled && (number.trim().length < 3 || recipient.trim().length < 2)) {
                        providerError = tr("Weka namba na jina la mpokeaji kabla ya kuwasha.", "Set payment number and recipient before enabling.", lang)
                    } else {
                        providerError = null
                        onSaveProvider(code, displayName, number, recipient, instr, enabled) { editingCode = null }
                    }
                }) { Text(tr("Hifadhi", "Save", lang)) }
            },
            dismissButton = { TextButton(onClick = { editingCode = null }) { Text(tr("Ghairi", "Cancel", lang)) } }
        )
    }
}

@Composable
private fun FinancialOverviewSection(
    summary: PaymentSummary,
    filteredCount: Int,
    filterLabel: String,
    onDownloadCsv: () -> Unit,
    onShareCsv: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val lang = LocalAppLanguage.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Mapato Yaliyothibitishwa", "Approved Revenue", lang), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(formatTsh(summary.approvedAmountTsh), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    tr("Jumla ya miamala $filteredCount • $filterLabel", "$filteredCount transactions • $filterLabel", lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Jumla (TSh)", "Total Volume", lang), formatTsh(summary.totalAmountTsh), Icons.Rounded.AccountBalanceWallet, modifier = Modifier.weight(1f))
            StatTile(tr("Zote", "Transactions", lang), summary.totalCount.toString(), Icons.Rounded.ReceiptLong, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Imethibitishwa (${summary.approvedCount})", "Approved (${summary.approvedCount})", lang), formatTsh(summary.approvedAmountTsh), Icons.Rounded.CheckCircle, tint = EmeraldPrimary, modifier = Modifier.weight(1f))
            StatTile(tr("Inasubiri (${summary.pendingCount})", "Pending (${summary.pendingCount})", lang), formatTsh(summary.pendingAmountTsh), Icons.Rounded.HourglassTop, tint = SavannahGold, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(tr("Imekataliwa (${summary.rejectedCount})", "Rejected (${summary.rejectedCount})", lang), formatTsh(summary.rejectedAmountTsh), Icons.Rounded.Cancel, tint = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
            StatTile(tr("Imerudishwa (${summary.refundedCount})", "Refunded (${summary.refundedCount})", lang), formatTsh(summary.refundedAmountTsh), Icons.Rounded.Undo, modifier = Modifier.weight(1f))
        }

        if (summary.pendingCount > 0) {
            FilledTonalButton(onClick = onOpenQueue, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.FactCheck, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(tr("Kagua Miamala Inayosubiri (${summary.pendingCount})", "Review Pending Payments (${summary.pendingCount})", lang))
            }
        }

        // Report Download & Share Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onDownloadCsv,
                modifier = Modifier.weight(1f).testTag("admin_download_csv_btn")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Pakua CSV", "Download CSV", lang), maxLines = 1)
            }
            OutlinedButton(
                onClick = onShareCsv,
                modifier = Modifier.weight(1f).testTag("admin_share_csv_btn")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(tr("Shiriki Ripoti", "Share Report", lang), maxLines = 1)
            }
        }

        // Revenue by Mobile Money Provider
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Mapato kwa Mtandao", "Approved Revenue by Provider", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val maxProvider = (summary.approvedByProvider.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
                PaymentProviderCode.entries.forEach { code ->
                    val amount = summary.approvedByProvider[code] ?: 0L
                    val fraction = (amount.toFloat() / maxProvider.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(code.defaultName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(formatTsh(amount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = providerAccentColor(code),
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }

        // Revenue by Payment Purpose
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Mapato kwa Huduma", "Approved Revenue by Purpose", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val maxPurpose = (summary.approvedByPurpose.values.maxOrNull() ?: 0L).coerceAtLeast(1L)
                PaymentPurpose.entries.forEach { purpose ->
                    val amount = summary.approvedByPurpose[purpose] ?: 0L
                    val fraction = (amount.toFloat() / maxPurpose.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (lang == AppLanguage.SW) purpose.labelSw else purpose.labelEn, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text(formatTsh(amount), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPaymentRowCard(
    payment: PaymentSubmission,
    onInspect: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onRefund: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val thumb = remember(payment.evidenceImageBase64) {
        PaymentAnalytics.decodeBase64Receipt(payment.evidenceImageBase64)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onInspect),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${payment.reference} • ${payment.userName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatDateTime(payment.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                PaymentStatusBadge(payment.statusEnum)
            }
            Text(
                "${if (lang == AppLanguage.SW) payment.purposeEnum.labelSw else payment.purposeEnum.labelEn} • ${formatTsh(payment.amountTsh)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            if (payment.propertyTitle.isNotBlank()) {
                Text("${tr("Tangazo:", "Listing:", lang)} ${payment.propertyTitle}", style = MaterialTheme.typography.bodySmall)
            }
            Text("${payment.providerName} • TxID: ${payment.transactionId}", style = MaterialTheme.typography.bodySmall)
            if (payment.evidenceNote.isNotBlank()) {
                Text(payment.evidenceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = tr("Risiti", "Receipt", lang),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp))
                )
            }
            if (payment.statusEnum == PaymentStatus.PENDING_VERIFICATION) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onApprove, modifier = Modifier.weight(1f)) {
                        Text(tr("Thibitisha", "Approve", lang))
                    }
                    OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f)) {
                        Text(tr("Kataa", "Reject", lang))
                    }
                }
            } else if (payment.statusEnum == PaymentStatus.APPROVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onInspect) { Text(tr("Risiti", "Receipt", lang)) }
                    TextButton(onClick = onRefund) { Text(tr("Rejesha Fedha", "Mark Refunded", lang)) }
                }
            }
        }
    }
}

@Composable
private fun ProvidersAndFeesSection(
    providers: List<PaymentProvider>,
    settings: PlatformSettings,
    isBusy: Boolean,
    onSeedProviders: () -> Unit,
    onEditProvider: (PaymentProviderCode) -> Unit,
    onSaveSettings: (PlatformSettings) -> Unit
) {
    val lang = LocalAppLanguage.current
    var listingFee by remember(settings) { mutableStateOf(settings.listingFeeTsh.toString()) }
    var featuredFee by remember(settings) { mutableStateOf(settings.featuredAdFeeTsh.toString()) }
    var promoFee by remember(settings) { mutableStateOf(settings.premiumPromoFeeTsh.toString()) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Ada za Matangazo (TSh)", "Service Fees (TSh)", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = listingFee,
                        onValueChange = { listingFee = it.filter(Char::isDigit) },
                        label = { Text(tr("Ada ya Tangazo (Listing Fee)", "Listing Fee (TSh)", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = featuredFee,
                        onValueChange = { featuredFee = it.filter(Char::isDigit) },
                        label = { Text(tr("Ada ya Tangazo Maalum (Featured)", "Featured Ad Fee (TSh)", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = promoFee,
                        onValueChange = { promoFee = it.filter(Char::isDigit) },
                        label = { Text(tr("Promosheni ya Juu (Premium Promo)", "Premium Promo Fee (TSh)", lang)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    listingFeeTsh = listingFee.toLongOrNull() ?: settings.listingFeeTsh,
                                    featuredAdFeeTsh = featuredFee.toLongOrNull() ?: settings.featuredAdFeeTsh,
                                    premiumPromoFeeTsh = promoFee.toLongOrNull() ?: settings.premiumPromoFeeTsh
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("Hifadhi Ada", "Save Fees", lang))
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = onSeedProviders, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Ongeza Mitandao 4 ya Msingi (M-Pesa / Tigo / Airtel / Halo)", "Initialize 4 Mobile Money Providers", lang))
            }
        }
        items(PaymentProviderCode.entries) { code ->
            val existing = providers.firstOrNull { it.codeEnum == code }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            existing?.displayName ?: code.defaultName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = providerAccentColor(code)
                        )
                        Text(
                            text = if (existing == null || existing.paymentNumber.isBlank()) tr("Namba haijawekwa", "Not configured", lang)
                            else "${existing.paymentNumber} (${existing.recipientName})",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = if (existing?.enabled == true) tr("Imewashwa", "Enabled", lang) else tr("Imezimwa", "Disabled", lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (existing?.enabled == true) EmeraldPrimary else MaterialTheme.colorScheme.error
                        )
                    }
                    FilledTonalButton(onClick = { onEditProvider(code) }) {
                        Text(tr("Hariri", "Edit", lang))
                    }
                }
            }
        }
    }
}
