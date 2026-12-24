package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.localization.AppCopy
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.tr
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PaymentCenterScreen(
    providersState: UiState<List<PaymentProvider>>,
    paymentsState: UiState<List<PaymentSubmission>>,
    settings: PlatformSettings,
    userRole: UserRole = UserRole.CUSTOMER,
    accountStatus: AccountStatus = AccountStatus.ACTIVE,
    initialPurpose: PaymentPurpose = PaymentPurpose.LISTING_FEE,
    targetProperty: Property? = null,
    isBusy: Boolean = false,
    onBack: () -> Unit,
    onSubmitPayment: (
        reference: String,
        purpose: PaymentPurpose,
        amountTsh: Long,
        provider: PaymentProvider,
        transactionId: String,
        propertyId: String,
        propertyTitle: String,
        evidenceNote: String,
        evidencePhotoUri: String,
        evidenceImageBase64: String,
        previousPaymentId: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val allowedPurposes = remember(userRole, accountStatus) {
        RolePermissions.allowedPaymentPurposes(userRole, accountStatus)
    }
    var purpose by remember(initialPurpose, allowedPurposes) {
        mutableStateOf(
            if (initialPurpose in allowedPurposes) initialPurpose
            else allowedPurposes.firstOrNull() ?: PaymentPurpose.RENTAL_PAYMENT
        )
    }
    var activePropertyId by remember(targetProperty) { mutableStateOf(targetProperty?.id.orEmpty()) }
    var activePropertyTitle by remember(targetProperty) { mutableStateOf(targetProperty?.title.orEmpty()) }
    var previousPaymentId by remember { mutableStateOf("") }
    var rentalAmountText by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf(generatePaymentReference()) }
    var selectedProviderCode by remember { mutableStateOf<PaymentProviderCode?>(null) }
    var transactionId by remember { mutableStateOf("") }
    var evidenceNote by remember { mutableStateOf("") }
    var evidencePhotoUri by remember { mutableStateOf("") }
    var evidenceImageBase64 by remember { mutableStateOf("") }
    var isEncodingReceipt by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }

    // History filters
    var historyStatusFilter by remember { mutableStateOf<PaymentStatus?>(null) }
    var historyDateFilter by remember { mutableStateOf(PaymentDateFilter.ALL) }
    var selectedReceipt by remember { mutableStateOf<PaymentSubmission?>(null) }

    val evidencePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            evidencePhotoUri = uri.toString()
            isEncodingReceipt = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    PaymentAnalytics.encodeReceiptUriToBase64(context, uri.toString())
                }
                evidenceImageBase64 = encoded.orEmpty()
                isEncodingReceipt = false
            }
        }
    }

    val providers = (providersState as? UiState.Success)?.data.orEmpty()
    val configuredProviders = remember(providers) { providers.filter { it.enabled } }
    val selectedProvider = configuredProviders.firstOrNull { it.codeEnum == selectedProviderCode }
        ?: configuredProviders.firstOrNull { it.configured }
        ?: configuredProviders.firstOrNull()

    val amountTsh = when (purpose) {
        PaymentPurpose.RENTAL_PAYMENT -> rentalAmountText.toLongOrNull() ?: 0L
        else -> PaymentAnalytics.expectedFeeForPurpose(purpose, settings)
    }

    val suspiciousPin = remember(transactionId) { PaymentAnalytics.isSuspiciousPinInput(transactionId) }

    val allMyPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val filteredHistory = remember(allMyPayments, historyStatusFilter, historyDateFilter) {
        PaymentAnalytics.filterPayments(
            payments = allMyPayments,
            statusFilter = historyStatusFilter,
            dateFilter = historyDateFilter
        )
    }
    val mySummary = remember(allMyPayments) { PaymentAnalytics.summarize(allMyPayments) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Rudi", "Back", lang))
            }
            Text(AppCopy.paymentsTitle(lang), style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(tr("Lipa Huduma", "Make Payment", lang), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(tr("Historia (${allMyPayments.size})", "History (${allMyPayments.size})", lang), maxLines = 1) }
            )
        }

        if (selectedTab == 0) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Security Warning Banner (NEVER request PIN / OTP!)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, SavannahGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Text(
                            text = AppCopy.securityPinNotice(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                if (previousPaymentId.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr(
                                    "Unatuma malipo mapya baada ya muamala uliokataliwa (kumbukumbu mpya imetolewa).",
                                    "Submitting a new payment after a rejected record (new unique reference assigned).",
                                    lang
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { previousPaymentId = "" }) {
                                Text(tr("Ondoa", "Clear", lang))
                            }
                        }
                    }
                }

                if (activePropertyTitle.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = activePropertyTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Purpose Selector (role-scoped)
                Text(tr("1. Chagua Huduma ya Malipo", "1. Choose Payment Purpose", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                if (userRole == UserRole.CUSTOMER) {
                    Text(
                        text = tr(
                            "Ada za matangazo na promosheni zinapatikana kwa Wamiliki na Madalali walioidhinishwa pekee.",
                            "Listing and promotion fees are available only to approved Property Owners and Agents.",
                            lang
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                allowedPurposes.forEach { p ->
                    val feeLabel = if (p == PaymentPurpose.RENTAL_PAYMENT) {
                        tr("Kiasi cha kodi", "Enter rent amount", lang)
                    } else {
                        formatTsh(PaymentAnalytics.expectedFeeForPurpose(p, settings))
                    }
                    Surface(
                        onClick = { purpose = p },
                        shape = RoundedCornerShape(14.dp),
                        color = if (purpose == p) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (purpose == p) 1.5.dp else 1.dp,
                            if (purpose == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RadioButton(selected = purpose == p, onClick = { purpose = p })
                                Text(if (lang == AppLanguage.SW) p.labelSw else p.labelEn, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(feeLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (purpose == PaymentPurpose.RENTAL_PAYMENT) {
                    OutlinedTextField(
                        value = rentalAmountText,
                        onValueChange = { rentalAmountText = it.filter(Char::isDigit) },
                        label = { Text(tr("Kiasi cha kodi (TSh)", "Rental amount (TSh)", lang)) },
                        prefix = { Text("TSh ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payment_rental_amount_input")
                    )
                }

                // Reference & Amount Summary
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Kiasi cha Kulipa:", "Amount Due:", lang), style = MaterialTheme.typography.bodyMedium)
                            Text(formatTsh(amountTsh), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tr("Kumbukumbu ya Kipekee (Ref):", "Unique Reference:", lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(reference, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        @Suppress("DEPRECATION")
                                        clipboard.setText(AnnotatedString(reference))
                                        copiedMessage = tr("Kumbukumbu imenakiliwa!", "Reference copied!", lang)
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Nakili Kumbukumbu", "Copy Reference", lang), modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { reference = generatePaymentReference() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = tr("Tengeneza Mpya", "Regenerate", lang), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Mobile Money Providers (All 4 Tanzanian networks, Admin-configured)
                Text(tr("2. Chagua Mtandao wa Malipo", "2. Select Mobile Money Provider", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                when (providersState) {
                    is UiState.Loading -> LoadingView()
                    is UiState.Error -> ErrorCard(providersState.message)
                    is UiState.Success -> {
                        if (configuredProviders.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = tr(
                                        "Mitandao ya malipo (M-Pesa, Tigo Pesa, Airtel Money, HaloPesa) bado haijawezeshwa na msimamizi.",
                                        "Mobile money providers (M-Pesa, Tigo Pesa, Airtel Money, HaloPesa) have not been configured by the administrator yet.",
                                        lang
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                            ) {
                                PaymentProviderCode.entries.forEach { code ->
                                    val prov = configuredProviders.firstOrNull { it.codeEnum == code }
                                    val isAvailable = prov != null && prov.configured
                                    val selected = selectedProvider?.codeEnum == code && isAvailable
                                    val accent = providerAccentColor(code)
                                    Surface(
                                        onClick = { if (prov != null) selectedProviderCode = code },
                                        enabled = prov != null,
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            selected -> accent
                                            isAvailable -> MaterialTheme.colorScheme.surface
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                        },
                                        border = BorderStroke(
                                            if (selected) 1.5.dp else 1.dp,
                                            if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = code.defaultName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = when {
                                                    selected -> Color.White
                                                    isAvailable -> MaterialTheme.colorScheme.onSurface
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1
                                            )
                                            Text(
                                                text = when {
                                                    isAvailable -> tr("Tayari", "Ready", lang)
                                                    prov != null -> tr("Inasubiri namba", "Pending #", lang)
                                                    else -> tr("Haijawashwa", "Disabled", lang)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            if (selectedProvider != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, providerAccentColor(selectedProvider.codeEnum).copy(alpha = 0.5f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            selectedProvider.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = providerAccentColor(selectedProvider.codeEnum)
                                        )
                                        if (!selectedProvider.configured) {
                                            Text(
                                                text = tr(
                                                    "Namba rasmi ya malipo haijawekwa bado na msimamizi. Tafadhali subiri kabla ya kutuma pesa.",
                                                    "The official payment number has not been set by the administrator yet. Please wait before sending funds.",
                                                    lang
                                                ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(tr("Namba ya Malipo", "Payment Number", lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    Text(selectedProvider.paymentNumber, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                                    Text("${tr("Jina la Mpokeaji:", "Recipient:", lang)} ${selectedProvider.recipientName}", style = MaterialTheme.typography.bodySmall)
                                                }
                                                IconButton(onClick = {
                                                    @Suppress("DEPRECATION")
                                                    clipboard.setText(AnnotatedString(selectedProvider.paymentNumber))
                                                    copiedMessage = tr("Namba imenakiliwa!", "Number copied!", lang)
                                                }) {
                                                    Icon(Icons.Rounded.ContentCopy, contentDescription = tr("Nakili Namba", "Copy Number", lang))
                                                }
                                            }
                                            if (copiedMessage != null) {
                                                Text(copiedMessage.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (selectedProvider.instructionsSw.isNotBlank()) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            Text(tr("Maelekezo ya Malipo:", "Payment Instructions:", lang), style = MaterialTheme.typography.labelLarge)
                                            Text(selectedProvider.instructionsSw, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Transaction ID & Evidence Submission (Never auto-approved; never asks PIN/OTP!)
                Text(tr("3. Weka Uthibitisho wa Muamala", "3. Submit Transaction Evidence", lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = transactionId,
                    onValueChange = { transactionId = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }.take(60) },
                    label = { Text(tr("Namba ya Muamala (Transaction ID) *", "Transaction ID *", lang)) },
                    placeholder = { Text("Mf. SHK8294710") },
                    supportingText = {
                        Text(
                            if (suspiciousPin) tr("Tahadhari: Usiweke PIN au OTP! Weka Transaction ID ya SMS.", "Warning: Never enter your PIN or OTP! Enter the SMS Transaction ID.", lang)
                            else tr("Nakili Transaction ID kutoka SMS ya uthibitisho wa malipo.", "Copy the Transaction ID from your payment confirmation SMS.", lang),
                            color = if (suspiciousPin) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    isError = suspiciousPin,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_tx_id_input")
                )
                OutlinedTextField(
                    value = evidenceNote,
                    onValueChange = { evidenceNote = it.take(500) },
                    label = { Text(tr("Maelezo ya ziada / Jina la mtumaji", "Additional note / Sender name", lang)) },
                    placeholder = { Text(tr("Mf. Nimetuma kutoka 0712 XXX XXX", "e.g. Sent from 0712 XXX XXX", lang)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { evidencePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isEncodingReceipt,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isEncodingReceipt) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(tr("Inaandaa picha ya risiti...", "Preparing receipt image...", lang))
                    } else {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (evidencePhotoUri.isNotBlank()) tr("Badilisha picha ya risiti", "Change receipt image", lang)
                            else tr("Ambatisha picha ya risiti (si lazima)", "Attach receipt image (optional)", lang)
                        )
                    }
                }
                if (evidencePhotoUri.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = evidencePhotoUri,
                                contentDescription = tr("Picha ya risiti", "Receipt preview", lang),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (evidenceImageBase64.isNotBlank()) tr("Risiti iko tayari kutumwa", "Receipt ready for admin review", lang)
                                    else tr("Picha imechaguliwa (hakikisha si kubwa mno)", "Image selected", lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(tr("Msimamizi ataweza kuiona akihakiki malipo.", "The admin can inspect it during verification.", lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                evidencePhotoUri = ""
                                evidenceImageBase64 = ""
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = tr("Ondoa", "Remove", lang))
                            }
                        }
                    }
                }

                if (formError != null) {
                    ErrorCard(formError.orEmpty())
                }

                Button(
                    enabled = !isBusy && !isEncodingReceipt && selectedProvider != null && selectedProvider.configured && !suspiciousPin,
                    onClick = {
                        when {
                            selectedProvider == null || !selectedProvider.configured ->
                                formError = tr("Mtandao wa malipo haujawekwa namba na msimamizi.", "Selected provider is not configured yet.", lang)
                            amountTsh <= 0L ->
                                formError = tr("Weka kiasi sahihi cha malipo.", "Enter a valid amount.", lang)
                            transactionId.trim().length < 4 ->
                                formError = tr("Weka Transaction ID sahihi (angalau herufi 4).", "Enter a valid Transaction ID (min 4 chars).", lang)
                            suspiciousPin ->
                                formError = tr("Usiweke PIN au OTP ya simu! Weka Transaction ID ya SMS.", "Never enter a mobile money PIN or OTP!", lang)
                            else -> {
                                formError = null
                                onSubmitPayment(
                                    reference,
                                    purpose,
                                    amountTsh,
                                    selectedProvider,
                                    transactionId.trim(),
                                    activePropertyId,
                                    activePropertyTitle,
                                    evidenceNote,
                                    evidencePhotoUri,
                                    evidenceImageBase64,
                                    previousPaymentId
                                ) {
                                    transactionId = ""
                                    evidenceNote = ""
                                    evidencePhotoUri = ""
                                    evidenceImageBase64 = ""
                                    previousPaymentId = ""
                                    reference = generatePaymentReference()
                                    selectedTab = 1
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("submit_payment_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(tr("Tuma kwa Uhakiki wa Msimamizi", "Submit for Admin Verification", lang), fontWeight = FontWeight.Bold)
                }
                Text(
                    text = tr(
                        "Kumbuka: Baada ya kutuma, rekodi hii haiwezi kubadilishwa na haihesabiwi kama imelipwa hadi msimamizi athibitishe muamala.",
                        "Note: Once submitted, payment records are locked for audit integrity and remain Pending Verification until an administrator confirms receipt.",
                        lang
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            // User Payment History
            when (paymentsState) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorCard(paymentsState.message, Modifier.padding(16.dp))
                is UiState.Success -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Mini summary strip
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTile(tr("Yaliyothibitishwa", "Approved", lang), formatTsh(mySummary.approvedAmountTsh), Icons.Rounded.CheckCircle, tint = EmeraldPrimary, modifier = Modifier.weight(1f))
                            StatTile(tr("Inasubiri", "Pending", lang), mySummary.pendingCount.toString(), Icons.Rounded.HourglassTop, tint = SavannahGold, modifier = Modifier.weight(1f))
                            StatTile(tr("Imekataliwa", "Rejected", lang), mySummary.rejectedCount.toString(), Icons.Rounded.Cancel, tint = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                        }
                        // Status & Date Filters
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(selected = historyStatusFilter == null, onClick = { historyStatusFilter = null }, label = { Text(tr("Zote", "All", lang)) })
                            FilterChip(selected = historyStatusFilter == PaymentStatus.PENDING_VERIFICATION, onClick = { historyStatusFilter = PaymentStatus.PENDING_VERIFICATION }, label = { Text(tr("Subiri", "Pending", lang)) })
                            FilterChip(selected = historyStatusFilter == PaymentStatus.APPROVED, onClick = { historyStatusFilter = PaymentStatus.APPROVED }, label = { Text(tr("Imethibitishwa", "Approved", lang)) })
                            FilterChip(selected = historyStatusFilter == PaymentStatus.REJECTED, onClick = { historyStatusFilter = PaymentStatus.REJECTED }, label = { Text(tr("Imekataliwa", "Rejected", lang)) })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                PaymentDateFilter.ALL,
                                PaymentDateFilter.TODAY,
                                PaymentDateFilter.LAST_7_DAYS,
                                PaymentDateFilter.LAST_30_DAYS,
                                PaymentDateFilter.THIS_MONTH
                            ).forEach { df ->
                                FilterChip(
                                    selected = historyDateFilter == df,
                                    onClick = { historyDateFilter = df },
                                    label = { Text(if (lang == AppLanguage.SW) df.labelSw else df.labelEn) }
                                )
                            }
                        }

                        if (filteredHistory.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                                title = tr("Hakuna Historia ya Malipo", "No Payment History", lang),
                                subtitle = tr("Malipo yote unayotuma yataonekana hapa na hali yake.", "All submitted mobile money payments will appear here.", lang)
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredHistory, key = { it.id }) { pay ->
                                    UserPaymentHistoryCard(
                                        payment = pay,
                                        onViewDetails = { selectedReceipt = pay },
                                        onSubmitReplacement = if (pay.statusEnum == PaymentStatus.REJECTED && pay.purposeEnum in allowedPurposes) {
                                            {
                                                purpose = pay.purposeEnum
                                                activePropertyId = pay.propertyId
                                                activePropertyTitle = pay.propertyTitle
                                                previousPaymentId = pay.id
                                                if (pay.purposeEnum == PaymentPurpose.RENTAL_PAYMENT) {
                                                    rentalAmountText = pay.amountTsh.toString()
                                                }
                                                reference = generatePaymentReference()
                                                transactionId = ""
                                                evidenceNote = ""
                                                evidencePhotoUri = ""
                                                evidenceImageBase64 = ""
                                                selectedTab = 0
                                            }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedReceipt?.let { receipt ->
        PaymentReceiptDialog(
            payment = receipt,
            onDismiss = { selectedReceipt = null }
        )
    }
}

@Composable
private fun UserPaymentHistoryCard(
    payment: PaymentSubmission,
    onViewDetails: () -> Unit,
    onSubmitReplacement: (() -> Unit)?
) {
    val lang = LocalAppLanguage.current
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onViewDetails),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(payment.reference, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                PaymentStatusBadge(payment.statusEnum)
            }
            Text(
                text = "${if (lang == AppLanguage.SW) payment.purposeEnum.labelSw else payment.purposeEnum.labelEn} • ${formatTsh(payment.amountTsh)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text("${payment.providerName} • TxID: ${payment.transactionId}", style = MaterialTheme.typography.bodySmall)
            Text(formatDateTime(payment.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (payment.statusEnum == PaymentStatus.REJECTED && payment.rejectionReason.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.errorContainer) {
                    Text(
                        text = "${tr("Sababu:", "Reason:", lang)} ${payment.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onViewDetails) {
                    Text(tr("Angalia Risiti", "View Receipt", lang))
                }
                if (onSubmitReplacement != null) {
                    TextButton(onClick = onSubmitReplacement) {
                        Text(tr("Tuma Malipo Mapya", "Submit New Payment", lang))
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentReceiptDialog(
    payment: PaymentSubmission,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val decodedBitmap = remember(payment.evidenceImageBase64) {
        PaymentAnalytics.decodeBase64Receipt(payment.evidenceImageBase64)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(tr("Risiti ya Malipo", "Payment Receipt", lang))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentStatusBadge(payment.statusEnum)
                ReceiptLine(tr("Kumbukumbu", "Reference", lang), payment.reference)
                ReceiptLine(tr("Mtumiaji", "User", lang), payment.userName)
                ReceiptLine(tr("Huduma", "Purpose", lang), if (lang == AppLanguage.SW) payment.purposeEnum.labelSw else payment.purposeEnum.labelEn)
                if (payment.propertyTitle.isNotBlank()) {
                    ReceiptLine(tr("Tangazo", "Listing", lang), payment.propertyTitle)
                }
                ReceiptLine(tr("Kiasi", "Amount", lang), formatTsh(payment.amountTsh))
                ReceiptLine(tr("Mtandao", "Provider", lang), payment.providerName.ifBlank { payment.providerEnum.defaultName })
                ReceiptLine("Transaction ID", payment.transactionId)
                ReceiptLine(tr("Tarehe ya Kutuma", "Submitted", lang), formatDateTime(payment.createdAt))
                if (payment.evidenceNote.isNotBlank()) {
                    ReceiptLine(tr("Maelezo ya Mtumiaji", "Evidence Note", lang), payment.evidenceNote)
                }
                if (payment.reviewedAt != null) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    ReceiptLine(tr("Imekaguliwa Tarehe", "Reviewed At", lang), formatDateTime(payment.reviewedAt))
                }
                if (payment.rejectionReason.isNotBlank()) {
                    ReceiptLine(tr("Sababu ya Kukataa", "Rejection Reason", lang), payment.rejectionReason)
                }
                if (payment.adminNote.isNotBlank()) {
                    ReceiptLine(tr("Ujumbe wa Msimamizi", "Admin Note", lang), payment.adminNote)
                }
                if (decodedBitmap != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(tr("Picha ya Risiti:", "Receipt Image:", lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = tr("Risiti iliyoambatishwa", "Attached receipt", lang),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(tr("Funga", "Close", lang))
            }
        }
    )
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

fun providerAccentColor(code: PaymentProviderCode): Color = when (code) {
    PaymentProviderCode.MPESA -> MPesaColor
    PaymentProviderCode.TIGOPESA -> TigoPesaColor
    PaymentProviderCode.AIRTELMONEY -> AirtelMoneyColor
    PaymentProviderCode.HALOPESA -> HaloPesaColor
}
