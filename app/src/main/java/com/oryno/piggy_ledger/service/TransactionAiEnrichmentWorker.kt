package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.UserPreferences
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.inferCurrencyFromPendingBody
import java.util.concurrent.TimeUnit

class TransactionAiEnrichmentWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "TxAiEnrichmentWorker"
        const val KEY_ROW_ID = "row_id"
        const val KEY_TARGET_TABLE = "target_table"
        const val KEY_SENDER = "sender_label"
        const val KEY_RAW_BODY = "raw_body"
        const val KEY_SOURCE = "source"
        const val KEY_PACKAGE = "notification_package"
        const val KEY_REGEX_AMOUNT = "regex_amount"
        const val KEY_REGEX_IS_INCOME = "regex_is_income"
        const val KEY_REGEX_ACTION = "regex_action"
        const val KEY_REGEX_MERCHANT = "regex_merchant"

        const val TABLE_ACCOUNT_TX = "account_transactions"
        const val TABLE_PENDING_TX = "pending_transactions"

        private const val MAX_RETRY_ATTEMPTS = 4
        private const val CONFIDENCE_HIGH = 0.70
        private const val CONFIDENCE_DIRECTION = 0.75
        private const val CONFIDENCE_LOW_REVIEW = 0.55

        fun enqueue(
            context: Context,
            rowId: String,
            targetTable: String,
            senderLabel: String,
            rawBody: String,
            source: String,
            notificationPackage: String?,
            regexParsed: ParsedSms
        ) {
            if (rowId.isBlank() || rawBody.isBlank()) return
            try {
                val input = workDataOf(
                    KEY_ROW_ID to rowId,
                    KEY_TARGET_TABLE to targetTable,
                    KEY_SENDER to senderLabel.take(120),
                    KEY_RAW_BODY to rawBody.take(1500),
                    KEY_SOURCE to source,
                    KEY_PACKAGE to notificationPackage,
                    KEY_REGEX_AMOUNT to regexParsed.amount,
                    KEY_REGEX_IS_INCOME to regexParsed.isIncome,
                    KEY_REGEX_ACTION to regexParsed.actionType.name,
                    KEY_REGEX_MERCHANT to regexParsed.merchant.take(120)
                )

                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()

                val request = OneTimeWorkRequestBuilder<TransactionAiEnrichmentWorker>()
                    .setInputData(input)
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                    .build()

                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(
                        "tx_ai_enrich_${targetTable}_$rowId",
                        ExistingWorkPolicy.KEEP,
                        request
                    )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to enqueue AI enrichment worker (ignored in unit tests): ${t.message}")
            }
        }
    }

    override suspend fun doWork(): Result {
        val rowId = inputData.getString(KEY_ROW_ID)?.takeIf { it.isNotBlank() } ?: return Result.success()
        val targetTable = inputData.getString(KEY_TARGET_TABLE) ?: return Result.success()
        val senderLabel = inputData.getString(KEY_SENDER).orEmpty()
        val rawBody = inputData.getString(KEY_RAW_BODY)?.takeIf { it.isNotBlank() } ?: return Result.success()
        val source = inputData.getString(KEY_SOURCE) ?: TransactionIngestor.SOURCE_SMS
        val notificationPackage = inputData.getString(KEY_PACKAGE)
        val regexAmount = inputData.getDouble(KEY_REGEX_AMOUNT, 0.0)
        val regexIsIncome = inputData.getBoolean(KEY_REGEX_IS_INCOME, false)
        val regexActionName = inputData.getString(KEY_REGEX_ACTION) ?: SmsActionType.UNKNOWN.name
        val regexMerchant = inputData.getString(KEY_REGEX_MERCHANT).orEmpty()

        val userPrefs = UserPreferences(applicationContext)
        val memory = ParserMemoryManager.getInstance(applicationContext)
        if (memory.isTransactionUserEdited(rowId) || memory.isRowAiEnriched(rowId)) {
            return Result.success()
        }

        val dao = PiggyLedgerDatabase.getInstance(applicationContext).piggyLedgerDao()

        if (targetTable == TABLE_ACCOUNT_TX) {
            val existingTx = dao.getAccountTransactionById(rowId) ?: return Result.success()
            if (existingTx.is_deleted) return Result.success()
        } else {
            val existingPending = dao.getPendingTransactionById(rowId) ?: return Result.success()
            if (existingPending.is_deleted) return Result.success()
        }

        val regexAction = try {
            SmsActionType.valueOf(regexActionName)
        } catch (_: Exception) {
            SmsActionType.UNKNOWN
        }
        val regexBaseline = ParsedSms(
            amount = regexAmount,
            merchant = regexMerchant,
            date = null,
            isIncome = regexIsIncome,
            actionType = regexAction
        )

        val customCategories = userPrefs.getCustomCategoriesSnapshot()
        val (merchantHints, promoHints) = memory.getPromptHints()

        val outcome = AiSmsClassifier.classify(
            context = applicationContext,
            rawBody = rawBody,
            senderLabel = senderLabel,
            sourceChannel = source,
            notificationPackage = notificationPackage,
            regexBaseline = regexBaseline,
            customCategories = customCategories,
            merchantHints = merchantHints,
            promoHints = promoHints
        )

        return when (outcome) {
            is AiSmsClassificationOutcome.RetryableFailure -> {
                Log.d(TAG, "Retryable failure classifying $rowId: ${outcome.reason}")
                if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
            }

            is AiSmsClassificationOutcome.NonRetryableFailure -> {
                Log.w(TAG, "Non-retryable failure classifying $rowId: ${outcome.reason}")
                Result.success()
            }

            is AiSmsClassificationOutcome.Success -> {
                applyClassificationResult(
                    dao = dao,
                    memory = memory,
                    rowId = rowId,
                    targetTable = targetTable,
                    senderLabel = senderLabel,
                    rawBody = rawBody,
                    source = source,
                    notificationPackage = notificationPackage,
                    regexBaseline = regexBaseline,
                    ai = outcome.result
                )
                Result.success()
            }
        }
    }

    private suspend fun applyClassificationResult(
        dao: com.oryno.piggy_ledger.data.PiggyLedgerDao,
        memory: ParserMemoryManager,
        rowId: String,
        targetTable: String,
        senderLabel: String,
        rawBody: String,
        source: String,
        notificationPackage: String?,
        regexBaseline: ParsedSms,
        ai: AiSmsClassification
    ) {
        if (memory.isTransactionUserEdited(rowId)) return

        val senderKey = notificationPackage ?: senderLabel
        val isFlaggedPromoOrNonTx = ai.isPromo || !ai.isTransaction

        if (isFlaggedPromoOrNonTx) {
            memory.recordAiPromoSignal(
                senderOrPackage = senderKey,
                rawBody = rawBody,
                aiPredictedPromo = true,
                aiConfidence = ai.confidence
            )
            if (targetTable == TABLE_ACCOUNT_TX) {
                val movedPendingId = dao.moveAccountTransactionToPendingForReview(
                    txId = rowId,
                    rawSmsBody = rawBody,
                    senderLabel = senderLabel,
                    notificationPackage = notificationPackage,
                    needsReview = true
                )
                if (movedPendingId != null) {
                    memory.markRowAiEnriched(movedPendingId)
                }
            } else {
                val pending = dao.getPendingTransactionById(rowId)
                if (pending != null && !pending.is_deleted) {
                    dao.updatePendingTransactionAfterAi(
                        pendingId = rowId,
                        newMerchant = pending.merchant,
                        needsReview = true
                    )
                }
            }
            memory.markRowAiEnriched(rowId)
            SyncWorker.scheduleOneTime(applicationContext)
            com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(applicationContext)
            com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(applicationContext)
            return
        }

        val cleanMerchant = ai.cleanMerchant
            ?.takeIf { it.isNotBlank() }
            ?: regexBaseline.merchant.substringAfter("|").trim().ifBlank { "Transaction" }

        val effectiveRule = memory.lookupMerchantRule(cleanMerchant)
        val chosenCategoryKey = when {
            effectiveRule != null && effectiveRule.source == MerchantCategoryEntry.SOURCE_USER_OVERRIDE ->
                effectiveRule.categoryKey
            ai.confidence >= CONFIDENCE_HIGH -> ai.categoryKey
            effectiveRule != null -> effectiveRule.categoryKey
            else -> "other"
        }

        val effectiveIsIncome = if (ai.confidence >= CONFIDENCE_DIRECTION) {
            ai.direction == "income"
        } else {
            regexBaseline.isIncome
        }

        val formattedMerchant = "$chosenCategoryKey|$cleanMerchant"

        if (targetTable == TABLE_ACCOUNT_TX) {
            val tx = dao.getAccountTransactionById(rowId) ?: return
            if (tx.is_deleted || memory.isTransactionUserEdited(rowId)) return

            if (ai.confidence < CONFIDENCE_LOW_REVIEW) {
                val movedId = dao.moveAccountTransactionToPendingForReview(
                    txId = rowId,
                    rawSmsBody = rawBody,
                    senderLabel = senderLabel,
                    notificationPackage = notificationPackage,
                    needsReview = true
                )
                if (movedId != null) {
                    dao.updatePendingTransactionAfterAi(
                        pendingId = movedId,
                        newMerchant = formattedMerchant,
                        needsReview = true
                    )
                    memory.markRowAiEnriched(movedId)
                }
                memory.markRowAiEnriched(rowId)
                SyncWorker.scheduleOneTime(applicationContext)
                return
            }

            val account = dao.getAccountById(tx.account_id)
            var updatedSignedAmount: Double? = null
            if (regexBaseline.amount == 0.0 && ai.amount != null && ai.amount > 0.0 && account != null) {
                val sourceCurrency = inferCurrencyFromPendingBody(rawBody, account.currency.ifBlank { "EGP" })
                val converted = CurrencyConverter.convert(ai.amount, sourceCurrency, account.currency.ifBlank { "EGP" })
                if (converted != null && converted > 0.0) {
                    updatedSignedAmount = if (effectiveIsIncome) converted else -converted
                }
            } else if ((tx.amount > 0) != effectiveIsIncome) {
                val absAmt = kotlin.math.abs(tx.amount)
                updatedSignedAmount = if (effectiveIsIncome) absAmt else -absAmt
            }

            dao.applyAiEnrichmentToAccountTransaction(
                txId = rowId,
                newMerchant = formattedMerchant,
                newSignedAmount = updatedSignedAmount
            )
        } else {
            val pending = dao.getPendingTransactionById(rowId) ?: return
            if (pending.is_deleted) return

            val absExisting = kotlin.math.abs(pending.amount)
            val resolvedAbs = if (absExisting == 0.0 && ai.amount != null && ai.amount > 0.0) {
                ai.amount
            } else {
                absExisting
            }
            val newSigned = if (resolvedAbs > 0.0) {
                if (effectiveIsIncome) resolvedAbs else -resolvedAbs
            } else {
                0.0
            }
            dao.updatePendingTransactionAfterAi(
                pendingId = rowId,
                newMerchant = formattedMerchant,
                newSignedAmount = newSigned,
                needsReview = if (ai.confidence < CONFIDENCE_HIGH) true else pending.needsReview
            )
        }

        if (ai.confidence >= CONFIDENCE_HIGH && chosenCategoryKey != "other") {
            memory.recordMerchantRule(
                rawMerchant = cleanMerchant,
                categoryKey = chosenCategoryKey,
                direction = if (effectiveIsIncome) "income" else if (ai.direction == "transfer") "transfer" else "expense",
                actionType = ai.actionType,
                source = MerchantCategoryEntry.SOURCE_AI_HIGH_CONFIDENCE
            )
        }

        memory.markRowAiEnriched(rowId)
        SyncWorker.scheduleOneTime(applicationContext)
        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(applicationContext)
        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(applicationContext)
    }
}
