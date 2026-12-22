package com.oryno.piggy_ledger.domain.usecase

import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.JournalEntryEntity
import com.oryno.piggy_ledger.data.JournalType
import com.oryno.piggy_ledger.data.PiggyLedgerDao
import com.oryno.piggy_ledger.data.PostingEntity
import com.oryno.piggy_ledger.data.SystemAccountsHelper
import com.oryno.piggy_ledger.ui.isValidAmount
import com.oryno.piggy_ledger.ui.isValidNonNegativeAmount
import java.util.UUID

class AcquireAssetUseCase(private val dao: PiggyLedgerDao) {

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    suspend operator fun invoke(
        asset: AssetEntity,
        fundingAccountId: String? = null,
        marketCurrency: String = "EGP"
    ): Result<AssetEntity> {
        if (!asset.purchasePrice.isValidAmount()) {
            return Result.failure(IllegalArgumentException("Purchase price must be greater than zero."))
        }
        if (asset.type != com.oryno.piggy_ledger.data.AssetType.CERTIFICATE && !asset.weightGrams.isValidAmount()) {
            return Result.failure(IllegalArgumentException("Asset weight must be greater than zero."))
        }
        if (asset.type == com.oryno.piggy_ledger.data.AssetType.CERTIFICATE) {
            if (!asset.principalAmount.isValidAmount() || !asset.annualRate.isValidNonNegativeAmount()) {
                return Result.failure(IllegalArgumentException("Certificate principal and rate must be valid numbers."))
            }
            if (fundingAccountId.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("A funding account is required to purchase a certificate."))
            }
        }

        SystemAccountsHelper.ensureSystemAccountsCreated(dao)
        return try {
            val saved = dao.executeValidatedAssetAcquisition(
                asset = asset,
                fundingAccountId = fundingAccountId,
                marketCurrency = marketCurrency.ifBlank { "EGP" },
                userIdFallback = resolveActiveUserId()
            )
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
