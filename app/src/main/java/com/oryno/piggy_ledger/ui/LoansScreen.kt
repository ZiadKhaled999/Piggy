package com.oryno.piggy_ledger.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Loan
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.ui.loans.AvatarMorphState
import com.oryno.piggy_ledger.ui.loans.LoanCoralColor
import com.oryno.piggy_ledger.ui.loans.LoanDetailBottomSheet
import com.oryno.piggy_ledger.ui.loans.LoanDrillDownCard
import com.oryno.piggy_ledger.ui.loans.LoanInkColor
import com.oryno.piggy_ledger.ui.loans.LoanSlateTextColor
import com.oryno.piggy_ledger.ui.loans.LoanSummaryCardsSection
import com.oryno.piggy_ledger.ui.loans.LoansEmptyStateCard
import com.oryno.piggy_ledger.ui.loans.LoansFilterTabs
import com.oryno.piggy_ledger.ui.loans.LoansSearchAndAddBar
import com.oryno.piggy_ledger.ui.loans.OrbitalPersonCarousel
import com.oryno.piggy_ledger.ui.loans.ProfileAvatarCircle
import com.oryno.piggy_ledger.ui.loans.SharedAvatarMorphOverlay
import com.oryno.piggy_ledger.ui.loans.computeGroupNetBalance
import com.oryno.piggy_ledger.ui.paywall.PaywallFeatureIds
import com.oryno.piggy_ledger.ui.paywall.PaywallReason
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

internal data class ContactLoanGroup(
    val key: String,
    val displayName: String,
    val loans: List<Loan>
)

internal fun normalizeLoanContactKey(contactName: String): String {
    return contactName.trim().lowercase(Locale.getDefault())
}

internal fun groupLoansByContact(loans: List<Loan>): List<ContactLoanGroup> {
    val grouped = linkedMapOf<String, MutableList<Loan>>()
    loans.forEach { loan ->
        val normalized = normalizeLoanContactKey(loan.contactName)
        val key = if (normalized.isNotEmpty()) normalized else "_blank_${loan.id}"
        grouped.getOrPut(key) { mutableListOf() }.add(loan)
    }
    return grouped.entries.map { (key, contactLoans) ->
        val displayName = contactLoans
            .firstOrNull { it.contactName.isNotBlank() }
            ?.contactName
            ?.trim()
            .orEmpty()
        ContactLoanGroup(
            key = key,
            displayName = displayName,
            loans = contactLoans
        )
    }
}

@Composable
fun LoansScreen(
    viewModel: PiggyLedgerViewModel,
    onBack: () -> Unit
) {
    val screenContext = LocalContext.current
    val loans by viewModel.loans.collectAsState()
    val allLoanPayments by viewModel.allLoanPayments.collectAsState()
    val isPrivacyMode by viewModel.isPrivacyModeEnabled.collectAsState()
    val appCurrency by viewModel.appCurrency.collectAsState()

    val paymentsByLoanId = remember(allLoanPayments) { allLoanPayments.groupBy { it.loanId } }
    fun getRemainingAmount(loan: Loan): Double {
        val paid = paymentsByLoanId[loan.id]?.sumOf { it.amount } ?: 0.0
        return (loan.amount - paid).coerceAtLeast(0.0)
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedLoan by remember { mutableStateOf<Loan?>(null) }

    var selectedContactKey by remember { mutableStateOf<String?>(null) }
    var contactSearchQuery by remember { mutableStateOf("") }
    var contactSelectedTab by remember { mutableStateOf(0) }

    val owedToMe = loans.filter { !it.isPaidOff && it.type == LoanType.LENT }.sumOf { getRemainingAmount(it) }
    val iOwe = loans.filter { !it.isPaidOff && it.type == LoanType.BORROWED }.sumOf { getRemainingAmount(it) }
    val netLedger = owedToMe - iOwe

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) }

    val filteredLoans = remember(loans, selectedTab, searchQuery) {
        loans.filter { loan ->
            when (selectedTab) {
                0 -> !loan.isPaidOff
                1 -> loan.isPaidOff
                else -> true
            }
        }.filter { loan ->
            searchQuery.isBlank() ||
                loan.contactName.contains(searchQuery, ignoreCase = true) ||
                loan.note.contains(searchQuery, ignoreCase = true)
        }
    }

    val groupedContactLoans = remember(filteredLoans) {
        groupLoansByContact(filteredLoans)
    }

    val allContactLoans = remember(loans, selectedContactKey) {
        val key = selectedContactKey ?: return@remember emptyList()
        loans.filter { normalizeLoanContactKey(it.contactName) == key }
    }

    LaunchedEffect(selectedContactKey, allContactLoans) {
        if (selectedContactKey != null && allContactLoans.isEmpty()) {
            selectedContactKey = null
        }
    }

    val activeContactDisplayName = remember(allContactLoans) {
        allContactLoans.firstOrNull { it.contactName.isNotBlank() }?.contactName?.trim().orEmpty()
    }

    // Orbital & Shared-Element Avatar Morph State
    val orbitalScrollState = remember { Animatable(0f) }
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    val centerAvatarRects = remember { mutableStateMapOf<String, Rect>() }
    var dockedHeaderAvatarRect by remember { mutableStateOf<Rect?>(null) }
    var avatarMorphState by remember { mutableStateOf<AvatarMorphState?>(null) }
    val morphProgress = remember { Animatable(0f) }

    // Shared-element morph runner (Orbital 144dp <-> Drill-down header 48dp)
    LaunchedEffect(avatarMorphState?.id) {
        val morph = avatarMorphState ?: return@LaunchedEffect
        val targetRect = withTimeoutOrNull(450L) {
            if (morph.toDetail) {
                snapshotFlow { dockedHeaderAvatarRect }.filterNotNull().first()
            } else {
                snapshotFlow { centerAvatarRects[morph.contactKey] }.filterNotNull().first()
            }
        }
        if (targetRect != null) {
            morphProgress.snapTo(0f)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 480,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
        }
        avatarMorphState = null
    }

    val triggerAddLoan = {
        if (viewModel.canAddLoan(loans.size)) {
            showAddDialog = true
        } else {
            viewModel.openPaywall(
                startFeatureId = PaywallFeatureIds.UNLIMITED_LOANS,
                reason = PaywallReason.LIMIT_REACHED,
                limitContext = screenContext.getString(R.string.pw_limit_loans, loans.size)
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .onGloballyPositioned { coords ->
                rootPosition = coords.positionInRoot()
            }
    ) {
        if (selectedContactKey != null) {
            val contactOwedToMe = allContactLoans
                .filter { !it.isPaidOff && it.type == LoanType.LENT }
                .sumOf { getRemainingAmount(it) }
            val contactIOwe = allContactLoans
                .filter { !it.isPaidOff && it.type == LoanType.BORROWED }
                .sumOf { getRemainingAmount(it) }
            val contactNetLedger = contactOwedToMe - contactIOwe
            val isContactOwedToMe = contactNetLedger >= 0.0
            val isContactAllPaid = allContactLoans.isNotEmpty() && allContactLoans.all { it.isPaidOff }

            val handleBackFromDetail = {
                val key = selectedContactKey
                val startRect = dockedHeaderAvatarRect
                if (key != null && startRect != null) {
                    avatarMorphState = AvatarMorphState(
                        fromRect = startRect,
                        isOwedToMe = isContactOwedToMe,
                        isAllPaid = isContactAllPaid,
                        toDetail = false,
                        contactKey = key
                    )
                }
                selectedContactKey = null
            }

            BackHandler(enabled = true) {
                handleBackFromDetail()
            }

            val contactFilteredLoans = remember(allContactLoans, contactSelectedTab, contactSearchQuery) {
                allContactLoans.filter { loan ->
                    when (contactSelectedTab) {
                        0 -> !loan.isPaidOff
                        1 -> loan.isPaidOff
                        else -> true
                    }
                }.filter { loan ->
                    contactSearchQuery.isBlank() ||
                        loan.note.contains(contactSearchQuery, ignoreCase = true) ||
                        loan.contactName.contains(contactSearchQuery, ignoreCase = true)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        // Top bar with Back button + CONTACT LEDGER badge
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            HeaderCircleIconButton(
                                onClick = handleBackFromDetail,
                                testTag = "contact_detail_back_button"
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_icon),
                                    tint = LoanInkColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = stringResource(R.string.contact_ledger_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                                color = Color(0xFF9CA3AF)
                            )
                        }

                        // Docked Avatar + Contact Name & Log Count + Privacy Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val hideDockedForMorph = avatarMorphState?.toDetail == true
                                ProfileAvatarCircle(
                                    tintColor = if (isContactOwedToMe) LoanCoralColor else LoanInkColor,
                                    isAllPaid = isContactAllPaid,
                                    size = 48.dp,
                                    silhouetteSize = 35.dp,
                                    contentAlpha = if (hideDockedForMorph) 0f else 1f,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        dockedHeaderAvatarRect = coords.boundsInRoot().translate(-rootPosition)
                                    }
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeContactDisplayName,
                                        fontSize = responsiveTextSize(24f, activeContactDisplayName, minSp = 18f),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = LoanInkColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = stringResource(R.string.contact_payoffs_subtitle, allContactLoans.size),
                                        fontSize = 13.5.sp,
                                        color = LoanSlateTextColor,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            HeaderCircleIconButton(
                                onClick = { viewModel.togglePrivacyMode(screenContext) },
                                testTag = "contact_privacy_toggle_button"
                            ) {
                                Icon(
                                    painter = if (isPrivacyMode) {
                                        painterResource(id = R.drawable.ic_eye_closed)
                                    } else {
                                        painterResource(id = R.drawable.ic_eye_open)
                                    },
                                    contentDescription = "Toggle Privacy",
                                    tint = LoanInkColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LoanSummaryCardsSection(
                            owedToMe = contactOwedToMe,
                            iOwe = contactIOwe,
                            netLedger = contactNetLedger,
                            isPrivacyMode = isPrivacyMode
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        LoansSearchAndAddBar(
                            searchQuery = contactSearchQuery,
                            onSearchChange = { contactSearchQuery = it },
                            placeholderText = stringResource(R.string.search_notes_placeholder),
                            searchTestTag = "contact_search_input",
                            addButtonTestTag = "contact_add_record_button",
                            onAddClick = triggerAddLoan
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        LoansFilterTabs(
                            selectedTab = contactSelectedTab,
                            onTabSelected = { contactSelectedTab = it }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                if (contactFilteredLoans.isEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            LoansEmptyStateCard()
                        }
                    }
                } else {
                    itemsIndexed(contactFilteredLoans, key = { _, loan -> loan.id }) { idx, loan ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        ) {
                            LoanDrillDownCard(
                                loan = loan,
                                index = idx,
                                remainingAmount = getRemainingAmount(loan),
                                appCurrency = appCurrency,
                                isPrivacyMode = isPrivacyMode,
                                testTag = "contact_loan_card_${loan.id}",
                                onClick = { selectedLoan = loan }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(bottom = 100.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeaderCircleIconButton(
                                onClick = onBack,
                                testTag = "loans_back_button"
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back_icon),
                                    tint = LoanInkColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.loans_payoffs_title),
                                    fontSize = responsiveTextSize(26f, stringResource(R.string.loans_payoffs_title), minSp = 19f),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = LoanInkColor
                                )
                                Text(
                                    text = stringResource(R.string.keep_tabs_subtitle),
                                    fontSize = 13.5.sp,
                                    color = LoanSlateTextColor,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            HeaderCircleIconButton(
                                onClick = { viewModel.togglePrivacyMode(screenContext) },
                                testTag = "loans_privacy_toggle_button"
                            ) {
                                Icon(
                                    painter = if (isPrivacyMode) {
                                        painterResource(id = R.drawable.ic_eye_closed)
                                    } else {
                                        painterResource(id = R.drawable.ic_eye_open)
                                    },
                                    contentDescription = "Toggle Privacy",
                                    tint = LoanInkColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        LoanSummaryCardsSection(
                            owedToMe = owedToMe,
                            iOwe = iOwe,
                            netLedger = netLedger,
                            isPrivacyMode = isPrivacyMode
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        LoansSearchAndAddBar(
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            placeholderText = stringResource(R.string.search_person_notes),
                            searchTestTag = "loans_search_input",
                            addButtonTestTag = "loans_add_record_button",
                            onAddClick = triggerAddLoan
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        LoansFilterTabs(
                            selectedTab = selectedTab,
                            onTabSelected = { selectedTab = it }
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        if (groupedContactLoans.isEmpty()) {
                            LoansEmptyStateCard()
                        } else {
                            OrbitalPersonCarousel(
                                groups = groupedContactLoans,
                                getRemainingAmount = ::getRemainingAmount,
                                scrollState = orbitalScrollState,
                                rootPosition = rootPosition,
                                hiddenAvatarKey = if (avatarMorphState?.toDetail == false) avatarMorphState?.contactKey else null,
                                onCenterAvatarPositioned = { key, rect ->
                                    centerAvatarRects[key] = rect
                                },
                                onOpenGroup = { group, avatarRect ->
                                    if (group.loans.size == 1) {
                                        selectedLoan = group.loans.first()
                                    } else if (group.loans.size > 1) {
                                        val net = computeGroupNetBalance(group, ::getRemainingAmount)
                                        val isOwed = net >= 0.0
                                        val allPaid = group.loans.all { it.isPaidOff }
                                        val fromRect = avatarRect ?: centerAvatarRects[group.key]
                                        if (fromRect != null) {
                                            dockedHeaderAvatarRect = null
                                            centerAvatarRects.remove(group.key)
                                            avatarMorphState = AvatarMorphState(
                                                fromRect = fromRect,
                                                isOwedToMe = isOwed,
                                                isAllPaid = allPaid,
                                                toDetail = true,
                                                contactKey = group.key
                                            )
                                        }
                                        contactSearchQuery = ""
                                        contactSelectedTab = selectedTab
                                        selectedContactKey = group.key
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Shared-Element Flying Avatar Clone Overlay
        val currentMorph = avatarMorphState
        if (currentMorph != null) {
            val targetRect = if (currentMorph.toDetail) {
                dockedHeaderAvatarRect
            } else {
                centerAvatarRects[currentMorph.contactKey]
            }
            if (targetRect != null) {
                SharedAvatarMorphOverlay(
                    fromRect = currentMorph.fromRect,
                    toRect = targetRect,
                    progress = morphProgress.value,
                    isOwedToMe = currentMorph.isOwedToMe,
                    isAllPaid = currentMorph.isAllPaid
                )
            }
        }
    }

    if (showAddDialog) {
        val prefillName = if (selectedContactKey != null) activeContactDisplayName else ""
        val prefillPhone = if (selectedContactKey != null) {
            allContactLoans.firstNotNullOfOrNull { it.phone?.takeIf { p -> p.isNotBlank() } }.orEmpty()
        } else ""
        val prefillEmail = if (selectedContactKey != null) {
            allContactLoans.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }.orEmpty()
        } else ""
        val prefillPhoto = if (selectedContactKey != null) {
            allContactLoans.firstNotNullOfOrNull { it.photoUri?.takeIf { u -> u.isNotBlank() } }
        } else null
        val prefillSocial = if (selectedContactKey != null) {
            allContactLoans.firstNotNullOfOrNull { it.social?.takeIf { s -> s.isNotBlank() } }
        } else null

        AddLoanBottomSheet(
            viewModel = viewModel,
            appCurrency = appCurrency,
            initialContactName = prefillName,
            initialPhone = prefillPhone,
            initialEmail = prefillEmail,
            initialPhotoUri = prefillPhoto,
            initialSocial = prefillSocial,
            onConfirm = { isLent, amount, contactName, phone, email, photoUri, social, note, deadline, accountId ->
                viewModel.addLoan(
                    Loan(
                        id = UUID.randomUUID().toString(),
                        type = if (isLent) LoanType.LENT else LoanType.BORROWED,
                        amount = amount,
                        contactName = contactName,
                        phone = phone,
                        email = email,
                        photoUri = photoUri,
                        social = social,
                        note = note,
                        deadline = deadline,
                        accountId = accountId
                    )
                )
                ToastUtil.show(
                    screenContext,
                    screenContext.getString(R.string.toast_loan_added),
                    Toast.LENGTH_SHORT
                )
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    val liveSelectedLoan = selectedLoan?.let { sel ->
        loans.find { it.id == sel.id } ?: sel
    }
    if (liveSelectedLoan != null) {
        LoanDetailBottomSheet(
            loan = liveSelectedLoan,
            viewModel = viewModel,
            appCurrency = appCurrency,
            isPrivacyMode = isPrivacyMode,
            onDismiss = { selectedLoan = null }
        )
    }
}

@Composable
private fun HeaderCircleIconButton(
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
            .shadow(
                elevation = 3.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.06f)
            )
            .background(Color.White, CircleShape)
            .border(1.dp, Color(0xFFF3F4F6), CircleShape)
    ) {
        content()
    }
}
