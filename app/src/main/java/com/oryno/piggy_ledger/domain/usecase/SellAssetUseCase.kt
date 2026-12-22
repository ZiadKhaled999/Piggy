package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import com.oryno.piggy_ledger.ui.isValidAmount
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
        destinationAccountId: String,
        saleCurrency: String = "EGP"
    ): Result<Boolean> {
        if (!actualSaleAmount.isValidAmount()) {
            return Result.failure(IllegalArgumentException("Sale proceeds must be greater than zero."))
        }
        if (!quantitySoldGrams.isValidAmount()) {
            return Result.failure(IllegalArgumentException("Sale quantity must be greater than zero."))
        }
        if (destinationAccountId.isBlank()) {
            return Result.failure(IllegalArgumentException("Destination account is required."))
        }

        SystemAccountsHelper.ensureSystemAccountsCreated(dao)
        return try {
            val sold = dao.executeValidatedAssetSale(
                assetId = assetId,
                quantitySoldGrams = quantitySoldGrams,
                actualSaleAmount = actualSaleAmount,
                destinationAccountId = destinationAccountId,
                saleCurrency = saleCurrency.ifBlank { "EGP" },
                userIdFallback = resolveActiveUserId()
            )
            Result.success(sold)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
