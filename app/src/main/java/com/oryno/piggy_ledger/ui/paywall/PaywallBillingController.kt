package com.oryno.piggy_ledger.ui.paywall

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.ui.BillingErrorHandler
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.oryno.piggy_ledger.ui.ToastUtil
import com.oryno.piggy_ledger.ui.findActivity
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.models.StoreTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PaywallBillingUiState(
    val plans: List<PaywallPlanOption> = emptyList(),
    val selectedPlanId: String = PLAN_ID_YEARLY,
    val isLoadingOfferings: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    val statusMessage: String? = null
) {
    companion object {
        const val PLAN_ID_MONTHLY = "monthly"
        const val PLAN_ID_YEARLY = "yearly"
    }
}

class PaywallBillingController(
    private val context: Context,
    private val viewModel: PiggyLedgerViewModel
) {
    private val _state = MutableStateFlow(
        PaywallBillingUiState(plans = buildPlanOptions(offerings = null))
    )
    val state: StateFlow<PaywallBillingUiState> = _state.asStateFlow()

    private var monthlyPackage: Package? = null
    private var yearlyPackage: Package? = null
    private var cachedPackages: List<Package> = emptyList()

    fun loadOfferings() {
        _state.value = _state.value.copy(
            isLoadingOfferings = true,
            statusMessage = null
        )
        try {
            if (Purchases.isConfigured) {
                Purchases.sharedInstance.getOfferings(object : ReceiveOfferingsCallback {
                    override fun onReceived(offerings: Offerings) {
                        val packagesList = offerings.current?.availablePackages?.takeIf { it.isNotEmpty() }
                            ?: offerings.all.values.flatMap { it.availablePackages }
                        cachedPackages = packagesList
                        monthlyPackage = packagesList.find {
                            it.packageType == PackageType.MONTHLY ||
                                it.identifier.contains("month", ignoreCase = true) ||
                                it.product.id.contains("month", ignoreCase = true)
                        }

                        yearlyPackage = packagesList.find {
                            it.packageType == PackageType.ANNUAL ||
                                it.identifier.contains("year", ignoreCase = true) ||
                                it.identifier.contains("annual", ignoreCase = true) ||
                                it.product.id.contains("year", ignoreCase = true) ||
                                it.product.id.contains("annual", ignoreCase = true)
                        }

                        _state.value = _state.value.copy(
                            plans = buildPlanOptions(offerings),
                            isLoadingOfferings = false,
                            statusMessage = null
                        )
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_offerings_loaded",
                            "sheet_controller",
                            mapOf("package_count" to packagesList.size)
                        )
                    }

                    override fun onError(error: PurchasesError) {
                        PiggyAnalytics.trackPaywallEvent(
                            "paywall_offerings_failed",
                            "sheet_controller",
                            mapOf("error_code" to error.code.name)
                        )
                        _state.value = _state.value.copy(
                            plans = buildPlanOptions(null),
                            isLoadingOfferings = false,
                            statusMessage = BillingErrorHandler.formatPurchasesError(context, error)
                        )
                    }
                })
            } else {
                _state.value = _state.value.copy(
                    plans = buildPlanOptions(null),
                    isLoadingOfferings = false
                )
            }
        } catch (e: Exception) {
            PiggyAnalytics.trackError("paywall_offerings", e, errorCategory = "billing_offerings_exception")
            _state.value = _state.value.copy(
                plans = buildPlanOptions(null),
                isLoadingOfferings = false,
                statusMessage = BillingErrorHandler.formatThrowable(context, e)
            )
        }
    }

    fun selectPlan(planId: String) {
        if (_state.value.selectedPlanId != planId) {
            PiggyAnalytics.trackPaywallEvent(
                "paywall_plan_selected",
                "sheet_controller",
                mapOf("plan_id" to planId)
            )
        }
        _state.value = _state.value.copy(selectedPlanId = planId, statusMessage = null)
    }

    fun clearStatusMessage() {
        _state.value = _state.value.copy(statusMessage = null)
    }

    fun purchaseSelectedPlan(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.isPurchasing || current.isRestoring) return

        if (!BillingErrorHandler.isOnline(context)) {
            PiggyAnalytics.trackPaywallEvent(
                "paywall_purchase_blocked_offline",
                "sheet_controller",
                mapOf("plan_id" to current.selectedPlanId)
            )
            val offlineMsg = context.getString(R.string.billing_error_offline)
            _state.value = current.copy(statusMessage = offlineMsg)
            ToastUtil.show(context, offlineMsg, Toast.LENGTH_LONG)
            return
        }

        val packageToBuy = when (current.selectedPlanId) {
            PaywallBillingUiState.PLAN_ID_MONTHLY -> monthlyPackage
            PaywallBillingUiState.PLAN_ID_YEARLY -> yearlyPackage
            else -> null
        }

        val activity: Activity? = context.findActivity()
        if (packageToBuy != null && activity != null && Purchases.isConfigured) {
            try {
                PiggyAnalytics.trackPaywallEvent(
                    "paywall_purchase_initiated",
                    "sheet_controller",
                    mapOf("plan_id" to current.selectedPlanId)
                )
                _state.value = current.copy(isPurchasing = true, statusMessage = null)
                Purchases.sharedInstance.purchase(
                    PurchaseParams.Builder(activity, packageToBuy).build(),
                    object : PurchaseCallback {
                        override fun onCompleted(
                            storeTransaction: StoreTransaction,
                            customerInfo: CustomerInfo
                        ) {
                            _state.value = _state.value.copy(isPurchasing = false)
                            if (hasActiveProEntitlement(customerInfo)) {
                                PiggyAnalytics.trackPaywallEvent(
                                    "paywall_purchase_succeeded",
                                    "sheet_controller",
                                    mapOf("plan_id" to current.selectedPlanId)
                                )
                                PiggyAnalytics.updatePersonProperties(mapOf("is_pro" to true))
                                PiggyAnalytics.registerSuperProperties(mapOf("is_pro" to true))
                                viewModel.setPremiumStatus(true)
                                viewModel.triggerSubscriptionCelebration()
                                ToastUtil.show(
                                    context,
                                    context.getString(R.string.billing_welcome_pro),
                                    Toast.LENGTH_SHORT
                                )
                                onSuccess()
                            } else {
                                PiggyAnalytics.trackPaywallEvent(
                                    "paywall_purchase_completed_no_entitlement",
                                    "sheet_controller",
                                    mapOf("plan_id" to current.selectedPlanId)
                                )
                                ToastUtil.show(
                                    context,
                                    context.getString(R.string.billing_purchase_completed),
                                    Toast.LENGTH_SHORT
                                )
                            }
                        }

                        override fun onError(error: PurchasesError, userCancelled: Boolean) {
                            _state.value = _state.value.copy(isPurchasing = false)
                            if (userCancelled) {
                                PiggyAnalytics.trackPaywallEvent(
                                    "paywall_purchase_cancelled",
                                    "sheet_controller",
                                    mapOf("plan_id" to current.selectedPlanId)
                                )
                            } else {
                                PiggyAnalytics.trackPaywallEvent(
                                    "paywall_purchase_failed",
                                    "sheet_controller",
                                    mapOf(
                                        "plan_id" to current.selectedPlanId,
                                        "error_code" to error.code.name
                                    )
                                )
                                val errorMsg = BillingErrorHandler.formatPurchasesError(context, error)
                                if (errorMsg.isNotBlank()) {
                                    _state.value = _state.value.copy(statusMessage = errorMsg)
                                    ToastUtil.show(context, errorMsg, Toast.LENGTH_LONG)
                                }
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                PiggyAnalytics.trackError("paywall_purchase", e, errorCategory = "billing_purchase_exception")
                val msg = BillingErrorHandler.formatThrowable(context, e)
                _state.value = _state.value.copy(isPurchasing = false, statusMessage = msg)
                ToastUtil.show(context, msg, Toast.LENGTH_LONG)
            }
        } else {
            PiggyAnalytics.trackPaywallEvent(
                "paywall_purchase_unavailable",
                "sheet_controller",
                mapOf(
                    "plan_id" to current.selectedPlanId,
                    "is_configured" to Purchases.isConfigured,
                    "packages_empty" to cachedPackages.isEmpty()
                )
            )
            val msg = when {
                !Purchases.isConfigured -> context.getString(R.string.billing_initializing)
                current.isLoadingOfferings -> context.getString(R.string.billing_loading_plans)
                cachedPackages.isEmpty() -> context.getString(R.string.billing_no_products)
                else -> context.getString(R.string.billing_error_product_unavailable)
            }
            _state.value = current.copy(statusMessage = msg)
            ToastUtil.show(context, msg, Toast.LENGTH_LONG)
            loadOfferings()
        }
    }

    fun restorePurchases(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.isRestoring || current.isPurchasing) return

        if (!BillingErrorHandler.isOnline(context)) {
            PiggyAnalytics.trackPaywallEvent("paywall_restore_blocked_offline", "sheet_controller")
            val offlineMsg = context.getString(R.string.billing_error_offline)
            _state.value = current.copy(statusMessage = offlineMsg)
            ToastUtil.show(context, offlineMsg, Toast.LENGTH_LONG)
            return
        }

        if (!Purchases.isConfigured) {
            PiggyAnalytics.trackPaywallEvent("paywall_restore_unavailable", "sheet_controller")
            val msg = context.getString(R.string.billing_not_available)
            _state.value = current.copy(statusMessage = msg)
            ToastUtil.show(context, msg, Toast.LENGTH_LONG)
            return
        }

        try {
            PiggyAnalytics.trackPaywallEvent("paywall_restore_initiated", "sheet_controller")
            _state.value = current.copy(isRestoring = true, statusMessage = null)
            Purchases.sharedInstance.restorePurchases(object : ReceiveCustomerInfoCallback {
                override fun onReceived(info: CustomerInfo) {
                    _state.value = _state.value.copy(isRestoring = false)
                    if (hasActiveProEntitlement(info)) {
                        PiggyAnalytics.trackPaywallEvent("paywall_restore_succeeded", "sheet_controller")
                        PiggyAnalytics.updatePersonProperties(mapOf("is_pro" to true))
                        PiggyAnalytics.registerSuperProperties(mapOf("is_pro" to true))
                        viewModel.setPremiumStatus(true)
                        ToastUtil.show(
                            context,
                            context.getString(R.string.billing_pro_restored),
                            Toast.LENGTH_LONG
                        )
                        onSuccess()
                    } else {
                        PiggyAnalytics.trackPaywallEvent("paywall_restore_empty", "sheet_controller")
                        val msg = context.getString(R.string.billing_no_active_sub)
                        _state.value = _state.value.copy(statusMessage = msg)
                        ToastUtil.show(context, msg, Toast.LENGTH_LONG)
                    }
                }

                override fun onError(error: PurchasesError) {
                    PiggyAnalytics.trackPaywallEvent(
                        "paywall_restore_failed",
                        "sheet_controller",
                        mapOf("error_code" to error.code.name)
                    )
                    val errorMsg = BillingErrorHandler.formatPurchasesError(context, error)
                    _state.value = _state.value.copy(isRestoring = false, statusMessage = errorMsg)
                    ToastUtil.show(context, errorMsg, Toast.LENGTH_LONG)
                }
            })
        } catch (e: Exception) {
            PiggyAnalytics.trackError("paywall_restore", e, errorCategory = "billing_restore_exception")
            val errorMsg = BillingErrorHandler.formatThrowable(context, e)
            _state.value = _state.value.copy(isRestoring = false, statusMessage = errorMsg)
            ToastUtil.show(context, errorMsg, Toast.LENGTH_LONG)
        }
    }

    private fun hasActiveProEntitlement(info: CustomerInfo): Boolean {
        if (info.entitlements.verification == com.revenuecat.purchases.VerificationResult.FAILED) return false
        if (com.oryno.piggy_ledger.security.AppIntegrityChecker.isCurrentInstallTampered()) return false
        return info.entitlements.all.values.any { it.isActive } ||
            info.entitlements["Piggy Ledger Pro"]?.isActive == true ||
            info.entitlements["pro"]?.isActive == true ||
            info.entitlements["premium"]?.isActive == true
    }

    private fun buildPlanOptions(offerings: Offerings?): List<PaywallPlanOption> {
        val packagesList = offerings?.current?.availablePackages?.takeIf { it.isNotEmpty() }
            ?: offerings?.all?.values?.flatMap { it.availablePackages }.orEmpty()

        val foundMonthly = packagesList.find {
            it.packageType == PackageType.MONTHLY ||
                it.identifier.contains("month", ignoreCase = true) ||
                it.product.id.contains("month", ignoreCase = true)
        } ?: packagesList.getOrNull(0)

        val foundYearly = packagesList.find {
            it.packageType == PackageType.ANNUAL ||
                it.identifier.contains("year", ignoreCase = true) ||
                it.identifier.contains("annual", ignoreCase = true) ||
                it.product.id.contains("year", ignoreCase = true) ||
                it.product.id.contains("annual", ignoreCase = true)
        } ?: packagesList.find { it != foundMonthly }

        val monthlyRawPrice = foundMonthly?.product?.price?.formatted ?: "$4.99"
        val yearlyRawPrice = foundYearly?.product?.price?.formatted ?: "$49.99"

        val monthlyOption = PaywallPlanOption(
            id = PaywallBillingUiState.PLAN_ID_MONTHLY,
            label = context.getString(R.string.plan_monthly),
            priceFormatted = if (monthlyRawPrice.contains("/")) monthlyRawPrice else "$monthlyRawPrice / mo",
            badgeText = null,
            legalText = context.getString(R.string.plan_monthly_renew, monthlyRawPrice),
            isRecommended = false
        )

        val yearlyOption = PaywallPlanOption(
            id = PaywallBillingUiState.PLAN_ID_YEARLY,
            label = context.getString(R.string.plan_yearly),
            priceFormatted = if (yearlyRawPrice.contains("/")) yearlyRawPrice else "$yearlyRawPrice / yr",
            badgeText = context.getString(R.string.save_17_percent),
            legalText = context.getString(R.string.plan_yearly_renew, yearlyRawPrice),
            isRecommended = true
        )

        return listOf(yearlyOption, monthlyOption)
    }
}
