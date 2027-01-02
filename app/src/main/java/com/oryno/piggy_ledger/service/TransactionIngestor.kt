package com.oryno.piggy_ledger.service

import android.content.Context
import android.util.Log
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.PendingTransaction
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.ui.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object TransactionIngestor {

    private val ingestMutex = Mutex()

    const val SOURCE_SMS = "AUTOMATIC_SMS"
    const val SOURCE_NOTIFICATION = "AUTOMATIC_NOTIFICATION"

    private fun resolveActiveUserId(): String = try {
        com.clerk.api.Clerk.userFlow.value?.id
    } catch (_: Throwable) {
        null
    } ?: "local_user"

    suspend fun ingest(
        context: Context,
        senderLabel: String,
        rawBody: String,
        source: String,
        sourceKey: String? = null,
        notificationPackage: String? = null
    ) = withContext(Dispatchers.IO) {
        ingestMutex.withLock {
            if (isPromotional(rawBody, senderLabel)) {
                Log.d("TransactionIngestor", "Ignoring promotional content")
                return@withContext
            }

            val memory = ParserMemoryManager.getInstance(context)
            val promoSenderKey = notificationPackage ?: senderLabel
            if (memory.isConfirmedPromo(promoSenderKey, rawBody)) {
                Log.d("TransactionIngestor", "Ignoring 3rd-discard confirmed promo pattern")
                return@withContext
            }

            val parsed = SmsParser.parse(rawBody)
            val amount = parsed.amount
            val isIncome = parsed.isIncome
            val actionType = parsed.actionType

            val cachedMerchantRule = memory.lookupMerchantRule(parsed.merchant)
            val cleanParsedMerchant = parsed.merchant.substringAfter("|").trim()
            val merchant = if (cachedMerchantRule != null && cleanParsedMerchant.isNotBlank()) {
                "${cachedMerchantRule.categoryKey}|$cleanParsedMerchant"
            } else {
                parsed.merchant
            }
            val shouldRunAiForTx = cachedMerchantRule == null ||
                cachedMerchantRule.source != MerchantCategoryEntry.SOURCE_USER_OVERRIDE ||
                amount == 0.0

            Log.d(
                "TransactionIngestor",
                "Ingesting $source — pkg=$notificationPackage, parsed=${amount != 0.0}, " +
                    "income=$isIncome, action=$actionType, cachedCat=${cachedMerchantRule?.categoryKey}"
            )

            val dao = PiggyLedgerDatabase.getInstance(context).piggyLedgerDao()

            if (amount == 0.0) {
                // For app notifications, ignore non-transactional alerts (e.g. login/statement/update notices)
                if (source == SOURCE_NOTIFICATION && !hasTransactionIntent(rawBody)) {
                    Log.d("TransactionIngestor", "Ignoring non-transactional notification")
                    return@withContext
                }
                val activeUserId = resolveActiveUserId()
                val pending = PendingTransaction(
                    userId = activeUserId,
                    amount = 0.0,
                    merchant = merchant,
                    raw_sms_body = rawBody,
                    sender = senderLabel,
                    source = source,
                    notificationPackage = notificationPackage,
                    sourceKey = sourceKey,
                    reference = parsed.reference,
                    needsReview = true
                )
                dao.insertPendingTransaction(pending)
                TransactionAiEnrichmentWorker.enqueue(
                    context = context,
                    rowId = pending.id,
                    targetTable = TransactionAiEnrichmentWorker.TABLE_PENDING_TX,
                    senderLabel = senderLabel,
                    rawBody = rawBody,
                    source = source,
                    notificationPackage = notificationPackage,
                    regexParsed = parsed
                )
                SyncWorker.scheduleOneTime(context)
                showUnparsedNotification(context, senderLabel)
                return@withContext
            }

            val matchedAccount: Account? = BankProviderRegistry.resolveAccount(
                context = context,
                sender = senderLabel,
                rawBody = rawBody,
                actionType = actionType,
                notificationPackage = notificationPackage
            )

            val isInstaPay = senderLabel.contains("instapay", ignoreCase = true) ||
                (notificationPackage?.contains("instapay", ignoreCase = true) == true) ||
                rawBody.contains("instapay", ignoreCase = true) ||
                rawBody.contains("انستاباي")

            val dedup = DuplicateDetector.evaluate(
                context = context,
                incoming = DuplicateDetector.IncomingRow(
                    amount = amount,
                    isIncome = isIncome,
                    merchant = merchant,
                    timestamp = System.currentTimeMillis(),
                    source = source,
                    sourceKey = sourceKey,
                    rawText = rawBody,
                    reference = parsed.reference
                )
            )

            val activeUserId = resolveActiveUserId()
            when (dedup.action) {
                DuplicateDetector.Action.DROP_EXACT -> {
                    Log.d("TransactionIngestor", "Dropped exact repost: $sourceKey")
                    return@withContext
                }

                DuplicateDetector.Action.INSERT_FLAGGED -> {
                    val flaggedPending = PendingTransaction(
                        userId = activeUserId,
                        amount = if (isIncome) amount else -amount,
                        merchant = merchant,
                        raw_sms_body = rawBody,
                        sender = senderLabel,
                        source = source,
                        notificationPackage = notificationPackage,
                        sourceKey = sourceKey,
                        reference = parsed.reference,
                        needsReview = true,
                        duplicateGroupId = dedup.groupId
                    )
                    dao.insertPendingTransactionReturningId(flaggedPending)
                    if (dedup.matchedTable == "pending_transactions") {
                        dedup.matchedRowId?.let { existingId ->
                            dao.flagPendingDuplicate(existingId, dedup.groupId)
                        }
                    }
                    SyncWorker.scheduleOneTime(context)
                    Log.d("TransactionIngestor", "Flagged duplicate group ${dedup.groupId}")
                    return@withContext
                }

                DuplicateDetector.Action.MERGE -> {
                    val matchedTable = dedup.matchedTable ?: ""
                    val matchedId = dedup.matchedRowId

                    if (matchedTable == "pending_transactions" && matchedAccount != null && matchedId != null) {
                        val sourceCurrency = com.oryno.piggy_ledger.ui.inferCurrencyFromPendingBody(
                            rawBody,
                            matchedAccount.currency.ifBlank { "EGP" }
                        )
                        val mergedTxId = dao.mergeSmsIntoPendingTransaction(
                            pendingId = matchedId,
                            accountId = matchedAccount.id,
                            rawAmount = amount,
                            sourceCurrency = sourceCurrency,
                            merchant = merchant,
                            applyInstaPayFee = matchedAccount.insta_pay_fee && isInstaPay,
                            isIncome = isIncome,
                            source = source,
                            sourceKey = sourceKey,
                            reference = parsed.reference,
                            userId = activeUserId
                        )
                        if (mergedTxId == null) {
                            dao.flagPendingDuplicate(matchedId, dedup.groupId ?: matchedId)
                            return@withContext
                        }
                        if (shouldRunAiForTx) {
                            TransactionAiEnrichmentWorker.enqueue(
                                context = context,
                                rowId = mergedTxId,
                                targetTable = TransactionAiEnrichmentWorker.TABLE_ACCOUNT_TX,
                                senderLabel = senderLabel,
                                rawBody = rawBody,
                                source = source,
                                notificationPackage = notificationPackage,
                                regexParsed = parsed
                            )
                        }
                        com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                        com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                        SyncWorker.scheduleOneTime(context)
                        return@withContext
                    }

                    matchedId?.let {
                        dao.enrichFromDuplicate(
                            table = matchedTable,
                            id = it,
                            reference = parsed.reference,
                            rawText = rawBody
                        )
                        SyncWorker.scheduleOneTime(context)
                    }
                    Log.d("TransactionIngestor", "Merged into existing row ${dedup.matchedRowId}")
                    return@withContext
                }

                DuplicateDetector.Action.INSERT -> Unit
            }

            if (matchedAccount != null) {
                val accountCurrency = matchedAccount.currency.ifBlank { "EGP" }
                val sourceCurrency = com.oryno.piggy_ledger.ui.inferCurrencyFromPendingBody(
                    rawBody,
                    accountCurrency
                )
                val convertedAmount = com.oryno.piggy_ledger.ui.CurrencyConverter.convert(
                    amount,
                    sourceCurrency,
                    accountCurrency
                )
                if (convertedAmount == null) {
                    val pending = PendingTransaction(
                        userId = activeUserId,
                        amount = if (isIncome) amount else -amount,
                        merchant = merchant,
                        raw_sms_body = rawBody,
                        sender = senderLabel,
                        source = source,
                        notificationPackage = notificationPackage,
                        sourceKey = sourceKey,
                        reference = parsed.reference,
                        needsReview = true
                    )
                    dao.insertPendingTransaction(pending)
                    if (shouldRunAiForTx) {
                        TransactionAiEnrichmentWorker.enqueue(
                            context = context,
                            rowId = pending.id,
                            targetTable = TransactionAiEnrichmentWorker.TABLE_PENDING_TX,
                            senderLabel = senderLabel,
                            rawBody = rawBody,
                            source = source,
                            notificationPackage = notificationPackage,
                            regexParsed = parsed
                        )
                    }
                    SyncWorker.scheduleOneTime(context)
                    return@withContext
                }
                val createdTxId = dao.processSmsTransaction(
                    accountId = matchedAccount.id,
                    amount = convertedAmount,
                    merchant = merchant,
                    applyInstaPayFee = matchedAccount.insta_pay_fee && isInstaPay,
                    isIncome = isIncome,
                    source = source,
                    sourceKey = sourceKey,
                    reference = parsed.reference,
                    userId = activeUserId
                )

                if (createdTxId != null && shouldRunAiForTx) {
                    TransactionAiEnrichmentWorker.enqueue(
                        context = context,
                        rowId = createdTxId,
                        targetTable = TransactionAiEnrichmentWorker.TABLE_ACCOUNT_TX,
                        senderLabel = senderLabel,
                        rawBody = rawBody,
                        source = source,
                        notificationPackage = notificationPackage,
                        regexParsed = parsed
                    )
                }

                try {
                    NotificationHelper(context).showTransactionProcessedNotification(
                        accountName = matchedAccount.name,
                        currency = accountCurrency,
                        amount = convertedAmount,
                        actionType = actionType
                    )
                } catch (e: Exception) {
                    Log.e("TransactionIngestor", "Failed to show processed notification", e)
                }
                com.oryno.piggy_ledger.widget.HeatmapWidgetProvider.triggerUpdate(context)
                com.oryno.piggy_ledger.widget.FinancialRingsWidgetProvider.triggerUpdate(context)
                SyncWorker.scheduleOneTime(context)
            } else {
                Log.d("TransactionIngestor", "No account match → pending")
                val pending = PendingTransaction(
                    userId = activeUserId,
                    amount = if (isIncome) amount else -amount,
                    merchant = merchant,
                    raw_sms_body = rawBody,
                    sender = senderLabel,
                    source = source,
                    notificationPackage = notificationPackage,
                    sourceKey = sourceKey,
                    reference = parsed.reference
                )
                dao.insertPendingTransaction(pending)
                if (shouldRunAiForTx) {
                    TransactionAiEnrichmentWorker.enqueue(
                        context = context,
                        rowId = pending.id,
                        targetTable = TransactionAiEnrichmentWorker.TABLE_PENDING_TX,
                        senderLabel = senderLabel,
                        rawBody = rawBody,
                        source = source,
                        notificationPackage = notificationPackage,
                        regexParsed = parsed
                    )
                }
                SyncWorker.scheduleOneTime(context)
            }
        }
    }

    internal fun hasTransactionIntent(body: String): Boolean {
        if (BankNotificationListenerService.isOneTimeCode(body)) return false
        val lower = SmsParser.convertArabicDigitsAndSymbols(body).lowercase()
        val intentKeywords = listOf(
            "egp", "usd", "eur", "gbp", "sar", "aed", "kwd", "qar", "ngn", "inr",
            "$", "€", "£", "₹", "₦", "₺", "جنيه", "جم", "ج.م", "ريال", "درهم",
            "paid", "spent", "charged", "purchase", "debited", "credited", "withdrawn",
            "transfer", "sent", "received", "refund", "payment", "transaction", "deposit",
            "تم خصم", "حركة خصم", "تم تحويل", "قمت بتحويل", "استقبلت", "استلام",
            "تم سحب", "شراء", "إيداع", "ايداع", "دفع", "سداد"
        )
        return intentKeywords.any { lower.contains(it) }
    }

    internal fun isPromotional(body: String, sender: String): Boolean {
        val cleanSender = sender.lowercase()
        val cleanBody = body.lowercase()

        val promoSenders = listOf(
            "orange misr", "vodafone offers", "we offers", "etisalat offers",
            "1112", "8585", "8888"
        )
        if (promoSenders.any { cleanSender.contains(it) }) return true

        val promoKeywords = listOf(
            "offer", "promo", "promotion", "discount", "bonus", "campaign",
            "free", "cashback", "reward", "points", "coupon", "voucher",
            "exclusive", "limited time", "special offer", "enjoy", "celebrate",
            "win", "gift", "redemption", "subscribe", "opt out", "unsubscribe",
            "عرض", "عروض", "خصم", "خصومات", "كاش باك", "مكافأة", "نقاط",
            "كوبون", "هدية", "أحصل", "احصل", "فرصة", "ترقية", "كود", "رمز",
            "تخفيض", "بطاقة", "استمتع", "اشترك", "اكسب", "ربح", "مسابقة",
            "شروط", "أحكام", "وفرلي", "شحنة", "باقة", "وحدات", "تحويلية",
            "فيلوس", "اشترك واكسب", "شحن", "إلغاء", "الاشتراك", "قف", "stop"
        )

        val financialIndicators = listOf(
            "تم خصم", "حركة خصم", "تم تحويل", "قمت بتحويل", "استقبلت",
            "تم سحب", "شراء بمبلغ", "تم دفع", "تم الدفع", "تم استلام",
            "debited", "credited", "purchase with", "purchase of",
            "transfer of", "withdrawn", "you spent", "you paid", "charged",
            "you received", "you sent", "payment of"
        )

        val hasFinancialIndicator = financialIndicators.any { cleanBody.contains(it) }
        if (!hasFinancialIndicator && promoKeywords.any { cleanBody.contains(it) }) {
            return true
        }

        val promoUrls = listOf("myo.orange.eg", "web.vodafone.com.eg", "te.eg")
        if (!hasFinancialIndicator && promoUrls.any { cleanBody.contains(it) }) {
            return true
        }

        return false
    }

    private fun showUnparsedNotification(context: Context, sender: String) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as android.app.NotificationManager
            val channelId = "pending_transactions_channel"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                val channel = android.app.NotificationChannel(
                    channelId,
                    "Pending Transactions",
                    android.app.NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(channel)
            }
            val intent = android.content.Intent(
                context,
                com.oryno.piggy_ledger.MainActivity::class.java
            ).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pi = android.app.PendingIntent.getActivity(
                context,
                System.currentTimeMillis().toInt(),
                intent,
                android.app.PendingIntent.FLAG_IMMUTABLE
            )
            val notification = androidx.core.app.NotificationCompat
                .Builder(context, channelId)
                .setSmallIcon(R.drawable.img_app_logo)
                .setContentTitle(context.getString(R.string.sms_notification_unparsed_title))
                .setContentText(context.getString(R.string.sms_notification_unparsed_desc, sender))
                .setContentIntent(pi)
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            nm.notify(System.currentTimeMillis().toInt(), notification)
        } catch (e: Exception) {
            Log.e("TransactionIngestor", "Failed to show unparsed notification", e)
        }
    }
}
