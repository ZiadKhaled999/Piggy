package com.oryno.piggy_ledger.ui.wealth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.LiveMarketRatesEntity
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PortfolioHistoryEntity
import com.oryno.piggy_ledger.data.repository.MarketRatesRepository
import com.oryno.piggy_ledger.domain.usecase.AcquireAssetUseCase
import com.oryno.piggy_ledger.domain.usecase.CalculatePortfolioValueUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WealthUiState(
    val liveRates: LiveMarketRatesEntity = LiveMarketRatesEntity(),
    val isLoadingPrices: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val selectedCountry: SupportedMarketCountry = MarketCountries.DefaultCountry,
    val marketCurrency: String = MarketCountries.DefaultCountry.currency,
    val assets: List<AssetEntity> = emptyList(),
    val bankAccounts: List<Account> = emptyList(),
    val portfolioHistory: List<PortfolioHistoryEntity> = emptyList(),
    val assetValuations: Map<String, Double> = emptyMap(),
    val totalWealthValue: Double = 0.0,
    val totalPurchasePrice: Double = 0.0,
    val overallGainLoss: Double = 0.0,
    val overallGainLossPercentage: Double = 0.0,
    val goldTotalValue: Double = 0.0,
    val silverTotalValue: Double = 0.0,
    val certificatesTotalValue: Double = 0.0
)

class WealthViewModel(
    private val dao: PiggyLedgerDao,
    private val context: android.content.Context? = null
) : ViewModel() {

    private val marketRatesRepository = MarketRatesRepository(dao)
    private val calculatePortfolioValueUseCase = CalculatePortfolioValueUseCase()
    private val acquireAssetUseCase = AcquireAssetUseCase(dao)

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    private fun triggerSync() {
        context?.let { com.oryno.piggy_ledger.service.SyncWorker.scheduleOneTime(it.applicationContext ?: it) }
    }

    private val _uiState = MutableStateFlow(WealthUiState())
    val uiState: StateFlow<WealthUiState> = combine(
        _uiState,
        dao.getAllAssetsFlow(),
        dao.getLiveMarketRatesFlow(),
        dao.getAllAccounts(),
        dao.getPortfolioHistoryFlow()
    ) { state, assetsList, rates, accounts, history ->
        val currentRates = rates ?: state.liveRates
        val valuation = calculatePortfolioValueUseCase(assetsList, currentRates)

        val totalCost = assetsList.filter { !it.is_deleted }.sumOf {
            if (it.type == AssetType.CERTIFICATE) it.principalAmount else it.purchasePrice
        }
        val totalVal = valuation.totalValue
        val gainLoss = totalVal - totalCost
        val gainLossPct = if (totalCost > 0) (gainLoss / totalCost) * 100.0 else 0.0

        val liquidAccounts = accounts.filter { !it.isSystemAccount && !it.is_deleted }

        state.copy(
            liveRates = currentRates,
            assets = assetsList,
            bankAccounts = liquidAccounts,
            portfolioHistory = history,
            assetValuations = valuation.assetValuations,
            totalWealthValue = totalVal,
            totalPurchasePrice = totalCost,
            overallGainLoss = gainLoss,
            overallGainLossPercentage = gainLossPct,
            goldTotalValue = valuation.goldValue,
            silverTotalValue = valuation.silverValue,
            certificatesTotalValue = valuation.certificateValue
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WealthUiState()
    )

    private val userPrefs = context?.let { com.oryno.piggy_ledger.data.UserPreferences(it) }

    init {
        viewModelScope.launch {
            userPrefs?.marketCountryCode?.collect { savedCode ->
                val country = MarketCountries.findByCode(savedCode)
                if (country.code != _uiState.value.selectedCountry.code) {
                    _uiState.update { it.copy(selectedCountry = country, marketCurrency = country.currency) }
                    fetchLivePrices(countryCode = country.code)
                }
            }
        }
        startPeriodicPriceRefresh()
    }

    private fun startPeriodicPriceRefresh() {
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(50000) // 50 seconds
                fetchLivePrices(countryCode = _uiState.value.selectedCountry.code)
            }
        }
    }

    fun selectMarketCountry(country: SupportedMarketCountry) {
        _uiState.update { it.copy(selectedCountry = country, marketCurrency = country.currency) }
        viewModelScope.launch {
            userPrefs?.saveMarketCountryCode(country.code)
        }
        fetchLivePrices(countryCode = country.code, forceRefresh = true)
    }

    fun fetchLivePrices(countryCode: String? = null, forceRefresh: Boolean = false) {
        val targetCountry = countryCode ?: _uiState.value.selectedCountry.code
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPrices = true, errorMessage = null) }
            try {
                val rates = marketRatesRepository.getOrFetchMarketRates(targetCountry, forceRefresh)
                val repoCurrency = marketRatesRepository.currentMarketCurrency
                _uiState.update {
                    it.copy(
                        liveRates = rates,
                        marketCurrency = if (repoCurrency.isNotBlank() && repoCurrency != "???") repoCurrency else it.selectedCountry.currency,
                        isLoadingPrices = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingPrices = false,
                        errorMessage = "Failed to load live rates. Using cached rates."
                    )
                }
            }
        }
    }

    fun addGoldAsset(
        name: String,
        grams: Double,
        karat: Int = 21,
        purchasePriceOverride: Double? = null,
        purchaseDateMs: Long = System.currentTimeMillis(),
        fundingAccountId: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isSubmitting) return
        if (grams <= 0.0 || (purchasePriceOverride != null && purchasePriceOverride <= 0.0)) {
            val msg = "Weight and purchase price must be greater than zero."
            _uiState.update { it.copy(errorMessage = msg) }
            onError(msg)
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val current = uiState.value
                val purityStr = "${karat}k"
                val rates = current.liveRates
                val rateForKarat = when (karat) {
                    24 -> rates.gold24k
                    18 -> rates.gold18k
                    else -> rates.gold21k
                }
                val calculatedPrice = grams * rateForKarat
                val finalPurchasePrice = purchasePriceOverride ?: calculatedPrice

                val asset = AssetEntity(
                    userId = resolveActiveUserId(),
                    type = AssetType.GOLD,
                    name = name.ifBlank { "Gold ($grams g, ${karat}K)" },
                    weightGrams = grams,
                    purity = purityStr,
                    purchasePrice = finalPurchasePrice,
                    startDate = purchaseDateMs,
                    createdAt = purchaseDateMs
                )

                val result = acquireAssetUseCase(asset, fundingAccountId, current.marketCurrency)
                result.onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    triggerSync()
                    onSuccess()
                }.onFailure { ex ->
                    val msg = ex.message ?: "Failed to acquire asset"
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                    onError(msg)
                }
            } catch (ex: Exception) {
                val msg = ex.message ?: "Failed to acquire asset"
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun addSilverAsset(
        name: String,
        grams: Double,
        purity: String = "999",
        purchasePriceOverride: Double? = null,
        purchaseDateMs: Long = System.currentTimeMillis(),
        fundingAccountId: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isSubmitting) return
        if (grams <= 0.0 || (purchasePriceOverride != null && purchasePriceOverride <= 0.0)) {
            val msg = "Weight and purchase price must be greater than zero."
            _uiState.update { it.copy(errorMessage = msg) }
            onError(msg)
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val current = uiState.value
                val rates = current.liveRates
                val rateForPurity = when (purity) {
                    "925" -> rates.silver925
                    "900" -> rates.silver900
                    else -> rates.silver999
                }
                val calculatedPrice = grams * rateForPurity
                val finalPurchasePrice = purchasePriceOverride ?: calculatedPrice

                val asset = AssetEntity(
                    userId = resolveActiveUserId(),
                    type = AssetType.SILVER,
                    name = name.ifBlank { "Silver ($grams g)" },
                    weightGrams = grams,
                    purity = purity,
                    purchasePrice = finalPurchasePrice,
                    startDate = purchaseDateMs,
                    createdAt = purchaseDateMs
                )

                val result = acquireAssetUseCase(asset, fundingAccountId, current.marketCurrency)
                result.onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    triggerSync()
                    onSuccess()
                }.onFailure { ex ->
                    val msg = ex.message ?: "Failed to acquire asset"
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                    onError(msg)
                }
            } catch (ex: Exception) {
                val msg = ex.message ?: "Failed to acquire asset"
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun addCertificateAsset(
        bankName: String,
        principal: Double,
        annualInterestRate: Double,
        purchaseDateMs: Long = System.currentTimeMillis(),
        fundingAccountId: String? = null,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isSubmitting) return
        if (principal <= 0.0 || annualInterestRate < 0.0 || fundingAccountId.isNullOrBlank()) {
            val msg = if (fundingAccountId.isNullOrBlank()) {
                "Please select a funding account for this certificate."
            } else {
                "Please enter a valid principal amount and interest rate."
            }
            _uiState.update { it.copy(errorMessage = msg) }
            onError(msg)
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val marketCurrency = uiState.value.marketCurrency
                val asset = AssetEntity(
                    userId = resolveActiveUserId(),
                    type = AssetType.CERTIFICATE,
                    name = "$bankName Certificate (${annualInterestRate}%)",
                    principalAmount = principal,
                    annualRate = annualInterestRate,
                    purchasePrice = principal,
                    startDate = purchaseDateMs,
                    createdAt = purchaseDateMs
                )

                val result = acquireAssetUseCase(asset, fundingAccountId, marketCurrency)
                result.onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    triggerSync()
                    onSuccess()
                }.onFailure { ex ->
                    val msg = ex.message ?: "Failed to acquire asset"
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                    onError(msg)
                }
            } catch (ex: Exception) {
                val msg = ex.message ?: "Failed to acquire asset"
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun updateAssetPurchaseDate(assetId: String, newTimestamp: Long) {
        viewModelScope.launch {
            val asset = dao.getAssetByIdSync(assetId)
            if (asset != null) {
                val updated = asset.copy(
                    startDate = newTimestamp,
                    createdAt = newTimestamp,
                    updatedAt = System.currentTimeMillis(),
                    isSynced = false
                )
                dao.updateAsset(updated)
                triggerSync()
            }
        }
    }

    private val sellAssetUseCase = com.oryno.piggy_ledger.domain.usecase.SellAssetUseCase(dao)

    fun sellAsset(
        assetId: String,
        gramsSold: Double,
        actualSaleAmount: Double,
        destinationAccountId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_uiState.value.isSubmitting) return
        if (actualSaleAmount <= 0.0 || destinationAccountId.isBlank()) {
            val msg = "Please enter valid sale proceeds and destination account."
            _uiState.update { it.copy(errorMessage = msg) }
            onError(msg)
            return
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val result = sellAssetUseCase(
                    assetId = assetId,
                    quantitySoldGrams = gramsSold,
                    actualSaleAmount = actualSaleAmount,
                    destinationAccountId = destinationAccountId,
                    saleCurrency = uiState.value.marketCurrency
                )
                result.onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    triggerSync()
                    onSuccess()
                }.onFailure { ex ->
                    val msg = ex.message ?: "Failed to sell asset"
                    _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                    onError(msg)
                }
            } catch (ex: Exception) {
                val msg = ex.message ?: "Failed to sell asset"
                _uiState.update { it.copy(isSubmitting = false, errorMessage = msg) }
                onError(msg)
            }
        }
    }

    fun deleteAsset(assetId: String) {
        viewModelScope.launch {
            dao.deleteAssetById(assetId)
            triggerSync()
        }
    }
}
