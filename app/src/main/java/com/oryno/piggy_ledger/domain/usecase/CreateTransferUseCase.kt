package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.isValidAmount
import java.util.UUID

class InsufficientFundsException(message: String) : Exception(message)

class CreateTransferUseCase(private val dao: PiggyLedgerDao) {

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    suspend operator fun invoke(
        fromAccountId: String,
        toAccountId: String,
        amount: Double,
        description: String = "",
        date: Long = System.currentTimeMillis(),
        customExchangeRate: Double? = null
    ): Result<JournalEntryEntity> {
        if (!amount.isValidAmount()) {
            return Result.failure(IllegalArgumentException("Transfer amount must be greater than zero."))
        }
        if (fromAccountId == toAccountId) {
            return Result.failure(IllegalArgumentException("Source and destination accounts cannot be the same."))
        }

        return try {
            val journalEntry = dao.executeValidatedTransfer(
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                description = description,
                date = date,
                userIdFallback = resolveActiveUserId(),
                customExchangeRate = customExchangeRate
            )
            Result.success(journalEntry)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
