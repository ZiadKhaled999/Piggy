package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import java.util.UUID

class SellAssetUseCase(private val dao: PiggyLedgerDao) {

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    suspend operator fun invoke(
        assetId: String,
        quantitySoldGrams: Double,
        actualSaleAmount: Double,
        destinationAccountId: String
    ): Result<Boolean> {
        val asset = dao.getAssetByIdSync(assetId)
            ?: return Result.failure(IllegalArgumentException("Asset not found."))

        val destinationAccount = dao.getAccountByIdSync(destinationAccountId)
            ?: return Result.failure(IllegalArgumentException("Destination account not found."))

        SystemAccountsHelper.ensureSystemAccountsCreated(dao)

        val resolvedUserId = asset.userId.ifBlank {
            destinationAccount.userId.ifBlank { resolveActiveUserId() }
        }
        val totalQuantity = if (asset.type == AssetType.CERTIFICATE) 1.0 else asset.weightGrams
        val validQuantitySold = if (asset.type == AssetType.CERTIFICATE) 1.0 else minOf(quantitySoldGrams, totalQuantity)

        val costBasisSold = if (totalQuantity > 0) (asset.purchasePrice / totalQuantity) * validQuantitySold else asset.purchasePrice
        val realizedProfit = actualSaleAmount - costBasisSold

        val journalEntryId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val journalEntry = JournalEntryEntity(
            id = journalEntryId,
            userId = resolvedUserId,
            date = now,
            description = "Sold asset: ${asset.name}",
            type = JournalType.INCOME
        )

        // Posting 1: Debit destination cash account (+actualSaleAmount)
        val debitDestination = PostingEntity(
            userId = resolvedUserId,
            journalEntryId = journalEntryId,
            accountId = destinationAccountId,
            amount = actualSaleAmount,
            isDebit = true
        )

        // Posting 2: Credit asset (-costBasisSold)
        val creditAsset = PostingEntity(
            userId = resolvedUserId,
            journalEntryId = journalEntryId,
            accountId = asset.id,
            amount = costBasisSold,
            isDebit = false
        )

        // Posting 3: Credit realized gain (if >= 0) or Debit realized loss (if < 0) with positive amount
        val gainOrLossPosting = PostingEntity(
            userId = resolvedUserId,
            journalEntryId = journalEntryId,
            accountId = SystemAccountsHelper.SYS_UNCAT_INCOME_ID,
            amount = kotlin.math.abs(realizedProfit),
            isDebit = realizedProfit < 0.0
        )

        val updatedAvailableCredit = if (destinationAccount.type == com.oryno.piggy_ledger.data.AccountType.CARD && destinationAccount.available_credit != null) {
            destinationAccount.available_credit + actualSaleAmount
        } else {
            destinationAccount.available_credit
        }
        val updatedBank = destinationAccount.copy(
            current_balance = destinationAccount.current_balance + actualSaleAmount,
            available_credit = updatedAvailableCredit,
            isSynced = false,
            updatedAt = now
        )

        val remainingGrams = totalQuantity - validQuantitySold
        val shouldDelete = remainingGrams <= 0.001 || asset.type == AssetType.CERTIFICATE
        val updatedAsset = if (shouldDelete) null else {
            val remainingRatio = remainingGrams / totalQuantity
            asset.copy(
                weightGrams = remainingGrams,
                purchasePrice = asset.purchasePrice * remainingRatio,
                updatedAt = now,
                isSynced = false
            )
        }

        dao.executeAssetSale(
            assetId = assetId,
            updatedAsset = updatedAsset,
            deleteAsset = shouldDelete,
            journalEntry = journalEntry,
            postings = listOf(debitDestination, creditAsset, gainOrLossPosting),
            updatedDestinationAccount = updatedBank,
            now = now
        )

        return Result.success(true)
    }
}
