package com.oryno.piggy_ledger.ui.paywall

import android.util.Log
import android.widget.Toast
import androidx.compose.ui.text.style.TextOverflow
import com.oryno.piggy_ledger.ui.responsiveTitleSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.ui.BillingErrorHandler
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.oryno.piggy_ledger.ui.ToastUtil
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.interfaces.SyncAttributesAndOfferingsCallback
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.ui.revenuecatui.Paywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private sealed interface RemotePaywallState {
    data object Loading : RemotePaywallState
    data class Remote(val offering: Offering) : RemotePaywallState
    data class Error(val reason: String, val message: String) : RemotePaywallState
}

/**
 * Displays RevenueCat's hosted Dashboard Paywall for `offerings.current`
 * (supporting RevenueCat Paywalls V1/V2 and RevenueCat Experiments A/B testing).
 * Never falls back to any hardcoded local paywall UI.
 */
@Composable
fun RevenueCatRemotePaywall(
    viewModel: PiggyLedgerViewModel,
    onPurchaseSuccess: (CustomerInfo?) -> Unit,
    onRestoreSuccess: (CustomerInfo?) -> Unit = onPurchaseSuccess,
    onClose: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentOnPurchaseSuccess by rememberUpdatedState(onPurchaseSuccess)
    val currentOnRestoreSuccess by rememberUpdatedState(onRestoreSuccess)
    val currentOnClose by rememberUpdatedState(onClose)

    var retryTrigger by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<RemotePaywallState>(RemotePaywallState.Loading) }

    LaunchedEffect(retryTrigger) {
        state = RemotePaywallState.Loading

        if (!Purchases.isConfigured) {
            Log.w("RevenueCatPaywall", "Purchases SDK is not configured")
            PiggyAnalytics.trackPaywallEvent(
                "paywall_remote_unavailable",
                "full_screen",
                mapOf("reason" to "not_configured")
            )
            state = RemotePaywallState.Error(
                reason = "not_configured",
                message = context.getString(R.string.billing_initializing)
            )
            return@LaunchedEffect
        }

        try {
            viewModel.ensureRevenueCatIdentitySynced()

            val offeringsResult = awaitOfferings()
            if (offeringsResult.error != null) {
                val err = offeringsResult.error
                Log.w(
                    "RevenueCatPaywall",
                    "Offerings error: code=${err.code.name}, msg=${err.message}, underlying=${err.underlyingErrorMessage}"
                )
                PiggyAnalytics.trackPaywallEvent(
                    "paywall_remote_unavailable",
                    "full_screen",
                    mapOf(
                        "reason" to "offerings_error",
                        "error_code" to err.code.name,
                        "error_message" to err.message
                    )
                )
                state = RemotePaywallState.Error(
                    reason = "offerings_error",
                    message = BillingErrorHandler.formatPurchasesError(context, err)
                )
                return@LaunchedEffect
            }

            var offerings = offeringsResult.offerings
            var current = offerings?.current

            // If current offering is missing or has no attached paywall yet, sync attributes & offerings
            // once in case the SDK cache held pre-publish / pre-experiment data.
            if (current == null || !current.hasPaywall) {
                Log.d(
                    "RevenueCatPaywall",
                    "Refreshing offerings via syncAttributesAndOfferingsIfNeeded (current=${current?.identifier}, hasPaywall=${current?.hasPaywall})"
                )
                val syncedResult = awaitSyncAttributesAndOfferings()
                if (syncedResult.offerings != null) {
                    offerings = syncedResult.offerings
                    current = syncedResult.offerings.current
                } else if (syncedResult.error != null && current == null) {
                    val err = syncedResult.error
                    Log.w(
                        "RevenueCatPaywall",
                        "syncAttributesAndOfferingsIfNeeded failed: code=${err.code.name}, msg=${err.message}"
                    )
                    PiggyAnalytics.trackPaywallEvent(
                        "paywall_remote_unavailable",
                        "full_screen",
                        mapOf(
                            "reason" to "sync_offerings_error",
                            "error_code" to err.code.name,
                            "error_message" to err.message
                        )
                    )
                    state = RemotePaywallState.Error(
                        reason = "sync_offerings_error",
                        message = BillingErrorHandler.formatPurchasesError(context, err)
                    )
                    return@LaunchedEffect
                }
            }

            val allIds = offerings?.all?.keys?.joinToString(",").orEmpty()
            val paywallOfferings = offerings?.all?.values
                ?.filter { it.hasPaywall }
                ?.joinToString(",") { it.identifier }
                .orEmpty()

            Log.d(
                "RevenueCatPaywall",
                "Resolved offerings: appUserId=${Purchases.sharedInstance.appUserID}, " +
                    "current=${current?.identifier}, hasPaywall=${current?.hasPaywall}, " +
                    "packages=${current?.availablePackages?.size ?: 0}, all=[$allIds], withPaywall=[$paywallOfferings]"
            )

            if (current != null) {
                if (!current.hasPaywall) {
                    Log.w(
                        "RevenueCatPaywall",
                        "Current offering '${current.identifier}' has no published paywall metadata; passing to RevenueCat Paywall UI."
                    )
                }
                PiggyAnalytics.trackScreen(
                    "paywall_remote",
                    mapOf(
                        "offering_id" to current.identifier,
                        "has_paywall" to current.hasPaywall
                    )
                )
                PiggyAnalytics.trackPaywallEvent(
                    "paywall_remote_shown",
                    "full_screen",
                    mapOf(
                        "offering_id" to current.identifier,
                        "package_count" to current.availablePackages.size,
                        "has_paywall" to current.hasPaywall
                    )
                )
                state = RemotePaywallState.Remote(current)
            } else {
                Log.w(
                    "RevenueCatPaywall",
                    "No current offering returned: all=[$allIds], withPaywall=[$paywallOfferings]"
                )
                PiggyAnalytics.trackPaywallEvent(
                    "paywall_remote_unavailable",
                    "full_screen",
                    mapOf(
                        "reason" to "no_current_offering",
                        "available_offerings" to allIds,
                        "offerings_with_paywall" to paywallOfferings
                    )
                )
                state = RemotePaywallState.Error(
                    reason = "no_current_offering",
                    message = context.getString(R.string.billing_no_products)
                )
            }
        } catch (e: Exception) {
            Log.e("RevenueCatPaywall", "Exception while loading RevenueCat paywall", e)
            PiggyAnalytics.trackError(
                area = "paywall_remote",
                throwable = e,
                errorCategory = "load_offerings"
            )
            state = RemotePaywallState.Error(
                reason = "exception",
                message = BillingErrorHandler.formatThrowable(context, e)
            )
        }
    }

    when (val currentState = state) {
        is RemotePaywallState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("revenuecat_paywall_loading"),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(40.dp),
                    color = PinkPrimary
                )
            }
        }

        is RemotePaywallState.Error -> {
            RevenueCatRemotePaywallErrorView(
                message = currentState.message,
                onRetry = {
                    PiggyAnalytics.trackPaywallEvent(
                        "paywall_remote_retry_clicked",
                        "full_screen",
                        mapOf("reason" to currentState.reason)
                    )
                    retryTrigger++
                },
                onClose = currentOnClose
            )
        }

        is RemotePaywallState.Remote -> {
            val offering = currentState.offering
            var lastSelectedPackageId by remember(offering.identifier) { mutableStateOf("unknown") }

            val listener = remember(offering.identifier, context, viewModel) {
                object : PaywallListener {
                    override fun onPurchaseStarted(rcPackage: Package) {
                        lastSelectedPackageId = rcPackage.identifier
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_purchase_initiated",
                            "rc_remote",
                            mapOf(
                                "plan_id" to rcPackage.identifier,
                                "offering_id" to offering.identifier
                            )
                        )
                    }

                    override fun onPurchaseCompleted(
                        customerInfo: CustomerInfo,
                        storeTransaction: StoreTransaction
                    ) {
                        val active = customerInfo.hasActiveProEntitlement()
                        if (active) {
                            PiggyAnalytics.trackPaywallEvent(
                                "paywall_purchase_succeeded",
                                "rc_remote",
                                mapOf(
                                    "plan_id" to lastSelectedPackageId,
                                    "offering_id" to offering.identifier
                                )
                            )
                            PiggyAnalytics.updatePersonProperties(
                                mapOf(
                                    "is_pro" to true,
                                    "pro_plan" to lastSelectedPackageId,
                                    "offering_id" to offering.identifier
                                )
                            )
                            PiggyAnalytics.registerSuperProperties(mapOf("is_pro" to true))
                            viewModel.setPremiumStatus(true)
                            viewModel.triggerSubscriptionCelebration()
                            currentOnPurchaseSuccess(customerInfo)
                            ToastUtil.show(
                                context,
                                context.getString(R.string.billing_welcome_pro),
                                Toast.LENGTH_SHORT
                            )
                        } else {
                            PiggyAnalytics.trackPaywallEvent(
                                "paywall_purchase_pending_entitlement",
                                "rc_remote",
                                mapOf(
                                    "plan_id" to lastSelectedPackageId,
                                    "offering_id" to offering.identifier
                                )
                            )
                            ToastUtil.show(
                                context,
                                context.getString(R.string.billing_purchase_completed),
                                Toast.LENGTH_SHORT
                            )
                        }
                    }

                    override fun onPurchaseError(error: PurchasesError) {
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_purchase_failed",
                            "rc_remote",
                            mapOf(
                                "plan_id" to lastSelectedPackageId,
                                "offering_id" to offering.identifier,
                                "error_code" to error.code.name
                            )
                        )
                        val errorMsg = BillingErrorHandler.formatPurchasesError(context, error)
                        if (errorMsg.isNotBlank()) {
                            ToastUtil.show(context, errorMsg, Toast.LENGTH_LONG)
                        }
                    }

                    override fun onPurchaseCancelled() {
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_purchase_cancelled",
                            "rc_remote",
                            mapOf(
                                "plan_id" to lastSelectedPackageId,
                                "offering_id" to offering.identifier
                            )
                        )
                    }

                    override fun onRestoreStarted() {
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_restore_initiated",
                            "rc_remote",
                            mapOf("offering_id" to offering.identifier)
                        )
                    }

                    override fun onRestoreCompleted(customerInfo: CustomerInfo) {
                        val active = customerInfo.hasActiveProEntitlement()
                        if (active) {
                            PiggyAnalytics.trackPaywallEvent(
                                "paywall_restore_succeeded",
                                "rc_remote",
                                mapOf("offering_id" to offering.identifier)
                            )
                            PiggyAnalytics.updatePersonProperties(mapOf("is_pro" to true))
                            PiggyAnalytics.registerSuperProperties(mapOf("is_pro" to true))
                            viewModel.setPremiumStatus(true)
                            currentOnRestoreSuccess(customerInfo)
                            ToastUtil.show(
                                context,
                                context.getString(R.string.billing_pro_restored),
                                Toast.LENGTH_LONG
                            )
                        } else {
                            PiggyAnalytics.trackPaywallEvent(
                                "paywall_restore_empty",
                                "rc_remote",
                                mapOf("offering_id" to offering.identifier)
                            )
                            ToastUtil.show(
                                context,
                                context.getString(R.string.billing_no_active_sub),
                                Toast.LENGTH_LONG
                            )
                        }
                    }

                    override fun onRestoreError(error: PurchasesError) {
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_restore_failed",
                            "rc_remote",
                            mapOf(
                                "offering_id" to offering.identifier,
                                "error_code" to error.code.name
                            )
                        )
                        val errorMsg = BillingErrorHandler.formatPurchasesError(context, error)
                        if (errorMsg.isNotBlank()) {
                            ToastUtil.show(context, errorMsg, Toast.LENGTH_LONG)
                        }
                    }
                }
            }

            val hasCloseButton = onClose != null
            val options = remember(offering, hasCloseButton, listener) {
                PaywallOptions.Builder(
                    dismissRequest = { currentOnClose?.invoke() }
                )
                    .setOffering(offering)
                    .setShouldDisplayDismissButton(hasCloseButton)
                    .setListener(listener)
                    .build()
            }

            Paywall(options = options)
        }
    }
}

@Composable
internal fun RevenueCatRemotePaywallErrorView(
    message: String,
    onRetry: () -> Unit,
    onClose: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("revenuecat_paywall_error_view")
    ) {
        if (onClose != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("revenuecat_paywall_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = NavyDark
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                border = BorderStroke(1.dp, PinkPrimary.copy(alpha = 0.16f)),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(PinkPrimary.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = PinkPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    val proTitle = stringResource(R.string.piggy_ledger_pro)
                    Text(
                        text = proTitle,
                        fontSize = responsiveTitleSize(20f, proTitle),
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = message.ifBlank { stringResource(R.string.billing_error_general) },
                        fontSize = 14.sp,
                        color = TextLight,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PinkPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("revenuecat_paywall_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = stringResource(R.string.paywall_retry),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private data class OfferingsFetchResult(
    val offerings: Offerings? = null,
    val error: PurchasesError? = null
)

private suspend fun awaitOfferings(): OfferingsFetchResult =
    suspendCancellableCoroutine { cont ->
        Purchases.sharedInstance.getOfferings(
            object : ReceiveOfferingsCallback {
                override fun onReceived(offerings: Offerings) {
                    if (cont.isActive) {
                        cont.resume(OfferingsFetchResult(offerings = offerings))
                    }
                }

                override fun onError(error: PurchasesError) {
                    if (cont.isActive) {
                        cont.resume(OfferingsFetchResult(error = error))
                    }
                }
            }
        )
    }

private suspend fun awaitSyncAttributesAndOfferings(): OfferingsFetchResult =
    suspendCancellableCoroutine { cont ->
        Purchases.sharedInstance.syncAttributesAndOfferingsIfNeeded(
            object : SyncAttributesAndOfferingsCallback {
                override fun onSuccess(offerings: Offerings) {
                    if (cont.isActive) {
                        cont.resume(OfferingsFetchResult(offerings = offerings))
                    }
                }

                override fun onError(error: PurchasesError) {
                    if (cont.isActive) {
                        cont.resume(OfferingsFetchResult(error = error))
                    }
                }
            }
        )
    }

fun CustomerInfo.hasActiveProEntitlement(): Boolean {
    if (entitlements.verification == com.revenuecat.purchases.VerificationResult.FAILED) return false
    if (com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()) return false
    return entitlements.all.values.any { it.isActive } ||
        entitlements["Piggy Ledger Pro"]?.isActive == true ||
        entitlements["pro"]?.isActive == true ||
        entitlements["premium"]?.isActive == true
}
