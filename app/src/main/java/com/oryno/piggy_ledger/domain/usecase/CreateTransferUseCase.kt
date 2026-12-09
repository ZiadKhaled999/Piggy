package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.ui.CurrencyConverter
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
        date: Long = System.currentTimeMillis()
    ): Result<JournalEntryEntity> {
        if (amount <= 0) {
            return Result.failure(IllegalArgumentException("Transfer amount must be greater than zero."))
        }
        if (fromAccountId == toAccountId) {
            return Result.failure(IllegalArgumentException("Source and destination accounts cannot be the same."))
        }

        val fromAccount = dao.getAccountByIdSync(fromAccountId)
            ?: return Result.failure(IllegalArgumentException("Source account not found."))
        val toAccount = dao.getAccountByIdSync(toAccountId)
            ?: return Result.failure(IllegalArgumentException("Destination account not found."))

        // Insufficient funds / credit limit guardrails
        when (fromAccount.type) {
            AccountType.CARD -> {
                val availableCredit = fromAccount.available_credit
                    ?: ((fromAccount.credit_limit ?: 0.0) + fromAccount.current_balance)
                if (fromAccount.credit_limit != null || fromAccount.available_credit != null) {
                    if (availableCredit + 0.0001 < amount) {
                        return Result.failure(
                            InsufficientFundsException("Insufficient available credit in ${fromAccount.name}. Available: $availableCredit ${fromAccount.currency}")
                        )
                    }
                }
            }
            AccountType.LIABILITY -> Unit // Liability accounts represent debt sources
            else -> {
                if (fromAccount.current_balance + 0.0001 < amount) {
                    return Result.failure(
                        InsufficientFundsException("Insufficient balance in ${fromAccount.name}. Available: ${fromAccount.current_balance} ${fromAccount.currency}")
                    )
                }
            }
        }

        val creditedAmount = CurrencyConverter.convert(amount, fromAccount.currency, toAccount.currency)
        val isCrossCurrency = !fromAccount.currency.equals(toAccount.currency, ignoreCase = true)

        val resolvedUserId = fromAccount.userId.ifBlank {
            toAccount.userId.ifBlank { resolveActiveUserId() }
        }
        val journalEntryId = UUID.randomUUID().toString()
        val baseDesc = description.ifBlank { "Transfer from ${fromAccount.name} to ${toAccount.name}" }
        val desc = if (isCrossCurrency) {
            "$baseDesc (${String.format(java.util.Locale.US, "%.2f", amount)} ${fromAccount.currency} → ${String.format(java.util.Locale.US, "%.2f", creditedAmount)} ${toAccount.currency})"
        } else {
            baseDesc
        }

        val journalEntry = JournalEntryEntity(
            id = journalEntryId,
            userId = resolvedUserId,
            date = date,
            description = desc,
            type = JournalType.TRANSFER
        )

        // Double-entry postings: Debit ToAccount (+creditedAmount), Credit FromAccount (-amount)
        val debitPosting = PostingEntity(
            userId = resolvedUserId,
            journalEntryId = journalEntryId,
            accountId = toAccountId,
            amount = creditedAmount,
            isDebit = true
        )

        val creditPosting = PostingEntity(
            userId = resolvedUserId,
            journalEntryId = journalEntryId,
            accountId = fromAccountId,
            amount = amount,
            isDebit = false
        )

        val now = System.currentTimeMillis()
        val updatedFromAvailable = if (fromAccount.type == AccountType.CARD && fromAccount.available_credit != null) {
            fromAccount.available_credit - amount
        } else {
            fromAccount.available_credit
        }
        val updatedToAvailable = if (toAccount.type == AccountType.CARD && toAccount.available_credit != null) {
            toAccount.available_credit + creditedAmount
        } else {
            toAccount.available_credit
        }

        val updatedFrom = fromAccount.copy(
            current_balance = fromAccount.current_balance - amount,
            available_credit = updatedFromAvailable,
            isSynced = false,
            updatedAt = now
        )
        val updatedTo = toAccount.copy(
            current_balance = toAccount.current_balance + creditedAmount,
            available_credit = updatedToAvailable,
            isSynced = false,
            updatedAt = now
        )

        dao.executeAtomicTransfer(
            journalEntry = journalEntry,
            postings = listOf(debitPosting, creditPosting),
            updatedFromAccount = updatedFrom,
            updatedToAccount = updatedTo
        )

        return Result.success(journalEntry)
    }
}
