package com.oryno.piggy_ledger.ui.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PiggyLedgerRepository
import com.oryno.piggy_ledger.domain.usecase.CreateTransferUseCase
import com.oryno.piggy_ledger.ui.isValidAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TransferUiState(
    val accounts: List<Account> = emptyList(),
    val fromAccountId: String? = null,
    val toAccountId: String? = null,
    val amountText: String = "",
    val description: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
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

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = combine(
        _uiState,
        repository.allAccounts,
        repository.allJournalEntries
    ) { state, allAccounts, allJournalEntries ->
        val userAccounts = allAccounts.filter { !it.isSystemAccount && !it.is_deleted }
        val transfers = allJournalEntries.filter { it.type == JournalType.TRANSFER && !it.is_deleted }
        val (resolvedFrom, resolvedTo) = resolveAccountSelection(userAccounts, state.fromAccountId, state.toAccountId)

        state.copy(
            accounts = userAccounts,
            fromAccountId = resolvedFrom,
            toAccountId = resolvedTo,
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
                    state.copy(
                        accounts = userAccounts,
                        fromAccountId = resolvedFrom,
                        toAccountId = resolvedTo
                    )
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
            state.copy(
                fromAccountId = id,
                toAccountId = nextTo,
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
            state.copy(
                fromAccountId = nextFrom,
                toAccountId = id,
                errorMessage = null
            )
        }
    }

    fun swapAccounts() {
        _uiState.update { state ->
            val snapshot = uiState.value
            val oldFrom = state.fromAccountId ?: snapshot.fromAccountId
            val oldTo = state.toAccountId ?: snapshot.toAccountId
            if (oldFrom != null && oldTo != null && oldFrom != oldTo) {
                state.copy(fromAccountId = oldTo, toAccountId = oldFrom, errorMessage = null)
            } else {
                state
            }
        }
    }

    fun updateAmount(value: String) {
        if (value.isBlank() || value.matches(Regex("""^\d*(\.\d{0,2})?$"""))) {
            _uiState.update { it.copy(amountText = value, errorMessage = null) }
        }
    }

    fun updateDescription(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    fun executeTransfer(onSuccess: () -> Unit) {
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

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            try {
                val result = createTransferUseCase(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amount = amount,
                    description = raw.description
                )

                result.onSuccess {
                    repository.notifyExternalWriteAndSync()
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            amountText = "",
                            description = "",
                            successMessage = "Transfer completed successfully!"
                        )
                    }
                    onSuccess()
                }.onFailure { ex ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = ex.message ?: "Transfer failed. Please check account balances."
                        )
                    }
                }
            } catch (ex: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ex.message ?: "Transfer failed. Please check account balances."
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
