package com.oryno.piggy_ledger.ui.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.domain.usecase.CreateTransferUseCase
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.isValidAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

data class TransferReceipt(
    val fromAccount: Account,
    val toAccount: Account,
    val sentAmount: Double,
    val receivedAmount: Double,
    val fromNewBalance: Double,
    val toNewBalance: Double,
    val isCrossCurrency: Boolean,
    val appliedRateText: String? = null
)

data class TransferUiState(
    val accounts: List<Account> = emptyList(),
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val amountText: String = "",
    val description: String = "",
    val customRateText: String = "",
    val activeExchangeRate: Double = 1.0,
    val rateInverted: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val completedReceipt: TransferReceipt? = null,
    val recentTransfers: List<JournalEntryEntity> = emptyList()
)

class TransferViewModel(
    private val repository: PiggyLedgerRepository,
    private val dao: PiggyLedgerDao
) : ViewModel() {

    private val createTransferUseCase = CreateTransferUseCase(dao)

    private fun resolveAccountSelection(
        userAccounts: List<Account>,
        currentFromId: String?,
        currentToId: String?
    ): Pair<String?, String?> {
        val validIds = userAccounts.map { it.id }.toSet()
        val resolvedFrom = currentFromId?.takeIf { it in validIds } ?: userAccounts.firstOrNull()?.id
        val resolvedTo = currentToId?.takeIf { it in validIds && it != resolvedFrom }
            ?: userAccounts.firstOrNull { it.id != resolvedFrom }?.id
        return resolvedFrom to resolvedTo
    }

    private fun computeRateState(from: Account?, to: Account?): Triple<Double, Boolean, String> {
        if (from == null || to == null || from.currency.equals(to.currency, ignoreCase = true)) {
            return Triple(1.0, false, "")
        }
        val rawRate = CurrencyConverter.convert(1.0, from.currency, to.currency) ?: 1.0
        val inverted = rawRate < 1.0 && rawRate > 0.0
        val displayRate = if (inverted) (1.0 / rawRate) else rawRate
        return Triple(rawRate, inverted, formatRateInput(displayRate))
    }

    private fun formatRateInput(rate: Double): String {
        val formatted = String.format(Locale.US, "%.4f", rate)
        return formatted.trimEnd('0').trimEnd('.')
    }

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = combine(
        _uiState,
        repository.allAccounts,
        repository.allJournalEntries
    ) { state, allAccounts, allJournalEntries ->
        val userAccounts = allAccounts.filter { !it.isSystemAccount && !it.is_deleted }
        val transfers = allJournalEntries.filter { it.type == JournalType.TRANSFER && !it.is_deleted }
        val (resolvedFrom, resolvedTo) = resolveAccountSelection(userAccounts, state.fromAccountId, state.toAccountId)
        val selectionChanged = resolvedFrom != state.fromAccountId || resolvedTo != state.toAccountId
        val fromAcc = userAccounts.find { it.id == resolvedFrom }
        val toAcc = userAccounts.find { it.id == resolvedTo }
        val isCrossCurrency = fromAcc != null && toAcc != null &&
            !fromAcc.currency.equals(toAcc.currency, ignoreCase = true)

        val (rate, inverted, rateText) = if (selectionChanged || (isCrossCurrency && state.customRateText.isEmpty() && state.activeExchangeRate == 1.0)) {
            computeRateState(fromAcc, toAcc)
        } else {
            Triple(state.activeExchangeRate, state.rateInverted, state.customRateText)
        }

        state.copy(
            accounts = userAccounts,
            fromAccountId = resolvedFrom,
            toAccountId = resolvedTo,
            activeExchangeRate = rate,
            rateInverted = inverted,
            customRateText = rateText,
            recentTransfers = transfers
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransferUiState()
    )

    init {
        viewModelScope.launch {
            repository.allAccounts.collect { allAccounts ->
                val userAccounts = allAccounts.filter { !it.isSystemAccount && !it.is_deleted }
                _uiState.update { state ->
                    val (resolvedFrom, resolvedTo) = resolveAccountSelection(
                        userAccounts,
                        state.fromAccountId,
                        state.toAccountId
                    )
                    val changed = resolvedFrom != state.fromAccountId || resolvedTo != state.toAccountId
                    val fromAcc = userAccounts.find { it.id == resolvedFrom }
                    val toAcc = userAccounts.find { it.id == resolvedTo }
                    val isCross = fromAcc != null && toAcc != null &&
                        !fromAcc.currency.equals(toAcc.currency, ignoreCase = true)

                    if (changed || (isCross && state.customRateText.isEmpty())) {
                        val (rate, inverted, rateText) = computeRateState(fromAcc, toAcc)
                        state.copy(
                            accounts = userAccounts,
                            fromAccountId = resolvedFrom,
                            toAccountId = resolvedTo,
                            activeExchangeRate = rate,
                            rateInverted = inverted,
                            customRateText = rateText
                        )
                    } else {
                        state.copy(
                            accounts = userAccounts,
                            fromAccountId = resolvedFrom,
                            toAccountId = resolvedTo
                        )
                    }
                }
            }
        }
    }

    fun selectFromAccount(id: String) {
        _uiState.update { state ->
            val currentState = uiState.value
            val accounts = currentState.accounts.ifEmpty { state.accounts }
            val prevFrom = state.fromAccountId ?: currentState.fromAccountId
            val prevTo = state.toAccountId ?: currentState.toAccountId
            val nextTo = if (prevTo == id) {
                prevFrom?.takeIf { it != id } ?: accounts.firstOrNull { it.id != id }?.id
            } else {
                prevTo
            }
            val fromAcc = accounts.find { it.id == id }
            val toAcc = accounts.find { it.id == nextTo }
            val (rate, inverted, rateText) = computeRateState(fromAcc, toAcc)
            state.copy(
                fromAccountId = id,
                toAccountId = nextTo,
                activeExchangeRate = rate,
                rateInverted = inverted,
                customRateText = rateText,
                errorMessage = null
            )
        }
    }

    fun selectToAccount(id: String) {
        _uiState.update { state ->
            val currentState = uiState.value
            val accounts = currentState.accounts.ifEmpty { state.accounts }
            val prevFrom = state.fromAccountId ?: currentState.fromAccountId
            val prevTo = state.toAccountId ?: currentState.toAccountId
            val nextFrom = if (prevFrom == id) {
                prevTo?.takeIf { it != id } ?: accounts.firstOrNull { it.id != id }?.id
            } else {
                prevFrom
            }
            val fromAcc = accounts.find { it.id == nextFrom }
            val toAcc = accounts.find { it.id == id }
            val (rate, inverted, rateText) = computeRateState(fromAcc, toAcc)
            state.copy(
                fromAccountId = nextFrom,
                toAccountId = id,
                activeExchangeRate = rate,
                rateInverted = inverted,
                customRateText = rateText,
                errorMessage = null
            )
        }
    }

    fun swapAccounts() {
        _uiState.update { state ->
            val snapshot = uiState.value
            val accounts = snapshot.accounts.ifEmpty { state.accounts }
            val oldFrom = state.fromAccountId ?: snapshot.fromAccountId
            val oldTo = state.toAccountId ?: snapshot.toAccountId
            if (oldFrom != null && oldTo != null && oldFrom != oldTo) {
                val fromAcc = accounts.find { it.id == oldTo }
                val toAcc = accounts.find { it.id == oldFrom }
                val (rate, inverted, rateText) = computeRateState(fromAcc, toAcc)
                state.copy(
                    fromAccountId = oldTo,
                    toAccountId = oldFrom,
                    activeExchangeRate = rate,
                    rateInverted = inverted,
                    customRateText = rateText,
                    errorMessage = null
                )
            } else {
                state
            }
        }
    }

    fun updateAmount(value: String) {
        if (value.isBlank() || value.matches(Regex("""^\d*(\.\d{0,6})?$"""))) {
            _uiState.update { it.copy(amountText = value, errorMessage = null) }
        }
    }

    fun clearAmount() {
        _uiState.update { it.copy(amountText = "", errorMessage = null) }
    }

    fun updateCustomRate(value: String) {
        if (value.isBlank() || value.matches(Regex("""^\d*(\.\d{0,6})?$"""))) {
            _uiState.update { state ->
                val entered = value.toDoubleOrNull()
                val nextRate = if (entered != null && entered.isFinite() && entered > 0.0) {
                    if (state.rateInverted) (1.0 / entered) else entered
                } else {
                    0.0
                }
                state.copy(
                    customRateText = value,
                    activeExchangeRate = nextRate,
                    errorMessage = null
                )
            }
        }
    }

    fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    fun resetAfterReceipt() {
        _uiState.update { state ->
            val fromAcc = state.accounts.find { it.id == state.fromAccountId }
            val toAcc = state.accounts.find { it.id == state.toAccountId }
            val (rate, inverted, rateText) = computeRateState(fromAcc, toAcc)
            state.copy(
                amountText = "",
                description = "",
                completedReceipt = null,
                activeExchangeRate = rate,
                rateInverted = inverted,
                customRateText = rateText,
                errorMessage = null,
                successMessage = null
            )
        }
    }

    fun executeTransfer(onSuccess: () -> Unit = {}) {
        if (_uiState.value.isSubmitting) return

        val derived = uiState.value
        val raw = _uiState.value
        val accounts = derived.accounts.ifEmpty { raw.accounts }
        val fromId = raw.fromAccountId ?: derived.fromAccountId
        val toId = raw.toAccountId ?: derived.toAccountId
        val amount = raw.amountText.toDoubleOrNull() ?: 0.0

        if (accounts.size < 2) {
            _uiState.update { it.copy(errorMessage = "You need at least 2 accounts to transfer funds.") }
            return
        }
        if (fromId == null || toId == null) {
            _uiState.update { it.copy(errorMessage = "Please select source and destination accounts.") }
            return
        }
        if (fromId == toId) {
            _uiState.update { it.copy(errorMessage = "Source and destination accounts must be different.") }
            return
        }
        if (!amount.isValidAmount()) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid transfer amount greater than 0.") }
            return
        }

        val fromSnapshot = accounts.find { it.id == fromId }
        val toSnapshot = accounts.find { it.id == toId }
        val isCrossCurrency = fromSnapshot != null && toSnapshot != null &&
            !fromSnapshot.currency.equals(toSnapshot.currency, ignoreCase = true)

        val effectiveRate = if (isCrossCurrency) derived.activeExchangeRate else 1.0
        if (isCrossCurrency && (!effectiveRate.isFinite() || effectiveRate <= 0.0)) {
            _uiState.update { it.copy(errorMessage = "Please enter a conversion rate higher than 0.") }
            return
        }

        val appliedRateLabel = if (isCrossCurrency && fromSnapshot != null && toSnapshot != null) {
            if (!derived.rateInverted) {
                "1 ${fromSnapshot.currency} = ${derived.customRateText.ifBlank { formatRateInput(effectiveRate) }} ${toSnapshot.currency}"
            } else {
                "1 ${toSnapshot.currency} = ${derived.customRateText.ifBlank { formatRateInput(1.0 / effectiveRate) }} ${fromSnapshot.currency}"
            }
        } else {
            null
        }

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            try {
                val result = createTransferUseCase(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    description = raw.description,
                    customExchangeRate = if (isCrossCurrency) effectiveRate else null
                )

                result.onSuccess {
                    repository.notifyExternalWriteAndSync()
                    val receivedAmount = if (isCrossCurrency) amount * effectiveRate else amount
                    val receipt = if (fromSnapshot != null && toSnapshot != null) {
                        TransferReceipt(
                            fromAccount = fromSnapshot,
                            toAccount = toSnapshot,
                            sentAmount = amount,
                            receivedAmount = receivedAmount,
                            fromNewBalance = fromSnapshot.current_balance - amount,
                            toNewBalance = toSnapshot.current_balance + receivedAmount,
                            isCrossCurrency = isCrossCurrency,
                            appliedRateText = appliedRateLabel
                        )
                    } else null

                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            amountText = "",
                            description = "",
                            completedReceipt = receipt,
                            successMessage = "Transfer completed successfully!"
                        )
                    }
                    onSuccess()
                }.onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeMessageOrDefault(
                                throwable = ex,
                                rawMessage = ex.message,
                                defaultMessage = "Transfer couldn't be completed. Please check your account balances and try again."
                            )
                        )
                    }
                }
            } catch (ex: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeMessageOrDefault(
                            throwable = ex,
                            rawMessage = ex.message,
                            defaultMessage = "Transfer couldn't be completed. Please check your account balances and try again."
                        )
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
