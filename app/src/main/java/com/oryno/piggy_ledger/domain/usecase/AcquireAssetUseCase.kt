package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import java.util.UUID

class AcquireAssetUseCase(private val dao: PiggyLedgerDao) {

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    suspend operator fun invoke(
        asset: AssetEntity,
        fundingAccountId: String? = null
    ): Result<AssetEntity> {
        if (asset.purchasePrice < 0) {
            return Result.failure(IllegalArgumentException("Purchase price cannot be negative."))
        }

        SystemAccountsHelper.ensureSystemAccountsCreated(dao)
        val journalEntryId = UUID.randomUUID().toString()
        val resolvedUserId = asset.userId.ifBlank { resolveActiveUserId() }
        val normalizedAsset = if (asset.userId.isBlank()) asset.copy(userId = resolvedUserId) else asset

        if (!fundingAccountId.isNullOrBlank()) {
            // Scenario A: Bought with a tracked Bank/Cash/Card account
            val bankAccount = dao.getAccountByIdSync(fundingAccountId)
                ?: return Result.failure(IllegalArgumentException("Funding account not found."))

            when (bankAccount.type) {
                AccountType.CARD -> {
                    val availableCredit = bankAccount.available_credit
                        ?: ((bankAccount.credit_limit ?: 0.0) + bankAccount.current_balance)
                    if (bankAccount.credit_limit != null || bankAccount.available_credit != null) {
                        if (availableCredit + 0.0001 < normalizedAsset.purchasePrice) {
                            return Result.failure(
                                InsufficientFundsException("Insufficient available credit in ${bankAccount.name}. Available: $availableCredit ${bankAccount.currency}")
                            )
                        }
                    }
                }
                AccountType.LIABILITY -> Unit
                else -> {
                    if (bankAccount.current_balance + 0.0001 < normalizedAsset.purchasePrice) {
                        return Result.failure(
                            InsufficientFundsException("Insufficient funds in ${bankAccount.name}. Available: ${bankAccount.current_balance} ${bankAccount.currency}")
                        )
                    }
                }
            }

            val journalEntry = JournalEntryEntity(
                id = journalEntryId,
                userId = resolvedUserId,
                date = normalizedAsset.startDate,
                description = "Acquired asset: ${normalizedAsset.name}",
                type = JournalType.ASSET_BUY
            )

            // Double-entry postings: Debit Asset (+), Credit Bank (-)
            val debitAsset = PostingEntity(
                userId = resolvedUserId,
                journalEntryId = journalEntryId,
                accountId = normalizedAsset.id,
                amount = normalizedAsset.purchasePrice,
                isDebit = true
            )
            val creditBank = PostingEntity(
                userId = resolvedUserId,
                journalEntryId = journalEntryId,
                accountId = fundingAccountId,
                amount = normalizedAsset.purchasePrice,
                isDebit = false
            )

            val updatedAvailableCredit = if (bankAccount.type == AccountType.CARD && bankAccount.available_credit != null) {
                bankAccount.available_credit - normalizedAsset.purchasePrice
            } else {
                bankAccount.available_credit
            }
            val updatedAccount = bankAccount.copy(
                current_balance = bankAccount.current_balance - normalizedAsset.purchasePrice,
                available_credit = updatedAvailableCredit,
                isSynced = false,
                updatedAt = System.currentTimeMillis()
            )

            dao.executeAssetAcquisition(
                asset = normalizedAsset,
                journalEntry = journalEntry,
                postings = listOf(debitAsset, creditBank),
                updatedFundingAccount = updatedAccount
            )
        } else {
            // Scenario B: Pre-owned / External (Gift / Inheritance)
            val journalEntry = JournalEntryEntity(
                id = journalEntryId,
                userId = resolvedUserId,
                date = normalizedAsset.startDate,
                description = "Pre-owned asset registered: ${normalizedAsset.name}",
                type = JournalType.ASSET_BUY
            )

            val debitAsset = PostingEntity(
                userId = resolvedUserId,
                journalEntryId = journalEntryId,
                accountId = normalizedAsset.id,
                amount = normalizedAsset.purchasePrice,
                isDebit = true
            )
            val creditEquity = PostingEntity(
                userId = resolvedUserId,
                journalEntryId = journalEntryId,
                accountId = SystemAccountsHelper.SYS_OPENING_BALANCE_ID,
                amount = normalizedAsset.purchasePrice,
                isDebit = false
            )

            dao.executeAssetAcquisition(
                asset = normalizedAsset,
                journalEntry = journalEntry,
                postings = listOf(debitAsset, creditEquity),
                updatedFundingAccount = null
            )
        }

        return Result.success(normalizedAsset)
    }
}
