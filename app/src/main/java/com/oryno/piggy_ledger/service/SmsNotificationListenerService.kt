package com.oryno.piggy_ledger.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SmsNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Common SMS apps packages
    private val messagingApps = listOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.sonyericsson.conversations",
        "com.htc.sense.mms"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val packageName = sbn.packageName
        
        // Only process notifications from known SMS apps
        if (!messagingApps.contains(packageName)) return

        val notification = sbn.notification ?: return
        if (!shouldProcessNotificationFlags(notification.flags)) return

        val extras = notification.extras ?: return
        val sender = extras.getString(Notification.EXTRA_TITLE) ?: return
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return

        if (text.isBlank()) return
        if (BankNotificationListenerService.isOneTimeCode(text)) {
            Log.d("SmsNotifListener", "Ignoring OTP SMS notification")
            return
        }

        serviceScope.launch {
            try {
                val db = PiggyLedgerDatabase.getInstance(applicationContext)
                val accounts = db.piggyLedgerDao().getAllAccountsSync()
                    .filter { !it.is_deleted && !it.isSystemAccount }

                // Gather dynamic identifiers from active non-system user accounts
                val dynamicIdentifiers = mutableListOf<String>()
                accounts.forEach { account ->
                    account.provider?.takeIf { it.isNotBlank() }?.let { dynamicIdentifiers.add(it) }
                    account.name.takeIf { it.isNotBlank() }?.let { dynamicIdentifiers.add(it) }
                    account.label?.takeIf { it.isNotBlank() }?.let { dynamicIdentifiers.add(it) }
                    account.card_numbers?.takeIf { it.isNotBlank() }?.let { dynamicIdentifiers.add(it) }
                    account.bank_account_no?.takeIf { it.isNotBlank() }?.let { dynamicIdentifiers.add(it) }
                }

                // Gather user's custom keywords from UserPreferences
                val userPrefs = UserPreferences(applicationContext)
                val customJsonStr = userPrefs.customIdentifiersJson.firstOrNull() ?: "{}"
                val customKeywordsList = mutableListOf<String>()
                try {
                    val customMap = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString<Map<String, List<String>>>(customJsonStr)
                    customMap.values.forEach { customKeywordsList.addAll(it) }
                } catch (e: Exception) {
                    Log.e("SmsNotifListener", "Error parsing custom keywords", e)
                }

                val staticTokens = BankProviderRegistry.getAllKnownSmsTokens() + defaultProviders
                val exactTwoCharTokens = staticTokens
                    .map { it.trim() }
                    .filter { it.length == 2 }
                    .distinct()

                val substringTokens = (
                    staticTokens.flatMap { normalizeToken(it) } +
                    dynamicIdentifiers.flatMap { normalizeToken(it) } +
                    customKeywordsList.flatMap { normalizeToken(it) }
                ).distinct()

                val isTrusted = isTrustedSender(sender, substringTokens, exactTwoCharTokens)

                if (isTrusted) {
                    Log.d("SmsNotifListener", "Processing SMS notification from trusted sender")
                    SmsProcessor.process(applicationContext, sender, text)
                } else if (TransactionIngestor.hasTransactionIntent(text)) {
                    Log.d("SmsNotifListener", "Processing SMS notification matching financial intent")
                    SmsProcessor.process(applicationContext, sender, text)
                } else {
                    Log.d("SmsNotifListener", "Ignoring non-financial SMS notification")
                }
            } catch (e: Exception) {
                Log.e("SmsNotifListener", "Error processing incoming SMS notification", e)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
    }

    companion object {
        private val defaultProviders = listOf(
            "VF-Cash", "OrangeCash", "e&Cash", "WEPay",
            "NBE", "NationalBankOfEgypt", "NBEg", "BanqueMisr", "BM",
            "CIB", "CIBEgypt", "BanqueDuCaire", "BDC", "QNB", "QNBAlahli",
            "AlexBank", "HSBC", "HSBCEgypt", "Faisal", "FaisalBank",
            "AAIB", "ADIB", "ADIBEgypt", "CreditAgricole", "CAE",
            "EmiratesNBD", "ENBD", "HDB", "HousingDevelopmentBank",
            "EGBank", "EGB", "SAIB", "SAIBBank", "AlBaraka", "ABG",
            "Attijariwafa", "AWB", "ArabBank", "ADCB", "ADCBEgypt",
            "EBank", "EDBE", "UnitedBank", "UB", "SuezCanal", "SCB",
            "Mashreq", "MashreqBank", "Citibank", "Citi",
            "FAB", "FABEgypt", "BankAudi", "ABK", "ABKEgypt",
            "NBK", "NBKEgypt", "BankABC", "ABCBank", "aiBank", "AIBank",
            "MIDBANK", "MDB", "AgriculturalBank", "EAB", "PBDAC",
            "IDB", "IDBEgypt", "AIB", "ArabIntBank", "BlomBank", "Blom",
            "StandardChartered", "StanChart", "NasserBank", "REEB", "RealEstateBank",
            "Piraeus", "PiraeusBank", "CBE", "InstaPay", "SmartWallet", "Telda", "Nexta"
        )

        internal fun shouldProcessNotificationFlags(flags: Int): Boolean {
            if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
            if (flags and Notification.FLAG_ONGOING_EVENT != 0) return false
            if (flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return false
            return true
        }

        internal fun normalizeToken(token: String, minLen: Int = 3): List<String> {
            val clean = token.trim()
            val noSpaces = clean.replace(" ", "").replace("-", "").replace("_", "")
            val words = clean.split(" ", "-", "_").filter { it.length >= minLen }
            return (listOf(clean, noSpaces) + words).filter { it.length >= minLen }
        }

        internal fun isTrustedSender(
            sender: String,
            trustedTokens: Collection<String>,
            exactTwoCharTokens: Collection<String> = emptyList()
        ): Boolean {
            val cleanSender = sender.replace(" ", "").replace("-", "").replace("_", "")
            if (exactTwoCharTokens.any { token ->
                    cleanSender.equals(token, ignoreCase = true) || sender.equals(token, ignoreCase = true)
                }
            ) {
                return true
            }
            return trustedTokens.any { token ->
                token.length >= 3 && (
                    cleanSender.contains(token, ignoreCase = true) ||
                    sender.contains(token, ignoreCase = true)
                )
            }
        }
    }
}
