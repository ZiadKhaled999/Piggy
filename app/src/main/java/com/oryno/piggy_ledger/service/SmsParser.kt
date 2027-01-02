package com.oryno.piggy_ledger.service

data class ParsedSms(
    val amount: Double,
    val merchant: String,
    val date: String?,
    val isIncome: Boolean = false,
    val actionType: SmsActionType = SmsActionType.UNKNOWN,
    val reference: String? = null
)

object SmsParser {
    fun convertArabicDigitsAndSymbols(input: String): String {
        var result = input
        val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        for (i in 0..9) {
            result = result.replace(arabicDigits[i], '0' + i)
        }
        result = result.replace('٫', '.')
        return result
    }

    fun parse(rawBody: String): ParsedSms {
        val body = convertArabicDigitsAndSymbols(rawBody)

        // ===== AMOUNT EXTRACTION (PRIORITIZED) =====
        val alphaCurrencies = """EGP|LE|USD|EUR|GBP|AED|SAR|KWD|QAR|BHD|OMR|CAD|AUD|CHF|TRY|NGN|INR"""
        val currencyTokens = """(?:\b(?:$alphaCurrencies)(?=\b|\d)|(?<=\d)(?:$alphaCurrencies)\b)|L\.E\.|\$|€|£|₩|₺|₦|₹|ج\.م|جم|جنيه|جنيها|جنيهًا|ريال|درهم|دينار"""
        val numGroup = """(?!01\d{7,}|00\d{8,})([\d,،]+(?:\.\d{1,2})?)"""
        val txKeywords = """amount|paid|spent|charged|purchase|pay|debited|credited|transfer|sent|received|withdrawn|payment|سداد|دفع|دفعت|مبلغ|بمبلغ|بقيمة|قيمة|تحويل|تم تحويل|استقبلت|استلام|تم استلام|خصم|تم خصم|حركة خصم|سحب|تم سحب|شراء|إيداع|ايداع"""

        // 1. Transaction keyword directly introducing a currency-adjacent amount (skips counts / card digits)
        var amountMatch = Regex("""(?i)(?:$txKeywords)(?:\s*(?:is|of|for|with|value|to|from|مبلغ|بقيمة|بمبلغ|قيمة|:)\s*|\s+)(?:(?:$currencyTokens)\s*$numGroup|$numGroup\s*(?:$currencyTokens))""").find(body)

        // 2. Any currency-prefixed or currency-suffixed number (preferring non-balance occurrences first)
        if (amountMatch == null) {
            val nonBalanceBody = body.replace(
                Regex("""(?i)(?:available\s+balance|balance|الرصيد(?:\s+المتاح)?|رصيدك(?:\s+الحالي)?)(?:\s*(?:is|هو|:)\s*|\s+)(?:$currencyTokens)?\s*[\d,،]+(?:\.\d{1,2})?\s*(?:$currencyTokens)?"""),
                " "
            )
            val currencyAdjacentRegex = Regex("""(?i)(?:$currencyTokens)\s*$numGroup|$numGroup\s*(?:$currencyTokens)""")
            amountMatch = currencyAdjacentRegex.find(nonBalanceBody) ?: currencyAdjacentRegex.find(body)
        }

        // 3. Transaction keywords with optional connectors followed by a number without explicit currency (excluding phones)
        if (amountMatch == null) {
            amountMatch = Regex("""(?i)(?:$txKeywords)(?:\s*(?:is|of|for|with|value|to|from|مبلغ|بقيمة|بمبلغ|قيمة|:)\s*|\s+)$numGroup""").find(body)
        }

        // 4. Try balance / for / of as fallback
        if (amountMatch == null) {
            amountMatch = Regex("""(?i)(?:for|of|balance|رصيد|رصيدك)(?:\s*is|:|\s*)\s*$numGroup""").find(body)
        }

        // 5. Fallback: standard currency decimal pattern (e.g. 1500.00)
        if (amountMatch == null) {
            amountMatch = Regex("""\b([\d,،]{1,9}\.\d{1,2})\b""").find(body)
        }

        val amountStr = amountMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }

        val amount = parseAmount(amountStr)

        // ===== REFUND / REVERSAL CHECK (PRECEDENCE) =====
        val isRefund = body.contains("refund", ignoreCase = true) ||
            body.contains("refunded", ignoreCase = true) ||
            body.contains("reversal", ignoreCase = true) ||
            body.contains("reversed", ignoreCase = true) ||
            body.contains("استرداد", ignoreCase = true) ||
            body.contains("رد مبلغ", ignoreCase = true) ||
            body.contains("إلغاء خصم", ignoreCase = true)

        // ===== ACTION TYPE DETECTION =====
        val actionType = when {
            isRefund -> SmsActionType.DEPOSIT

            // Incoming transfers / deposits
            body.contains("استقبلت تحويل لحظي", ignoreCase = true) ||
            body.contains("لقد استقبلت", ignoreCase = true) ||
            body.contains("تم استلام", ignoreCase = true) ||
            body.contains("you received", ignoreCase = true) ||
            body.contains("credited", ignoreCase = true) ||
            body.contains("deposit", ignoreCase = true) -> SmsActionType.DEPOSIT

            // Outgoing transfers
            body.contains("قمت بتحويل لحظي", ignoreCase = true) ||
            body.contains("تم تحويل", ignoreCase = true) ||
            body.contains("you sent", ignoreCase = true) ||
            body.contains("transfer", ignoreCase = true) -> SmsActionType.TRANSFER_OUT

            // WITHDRAWAL (ATM cash)
            body.contains("سحب", ignoreCase = true) ||
            body.contains("withdrawal", ignoreCase = true) ||
            body.contains("withdrawn", ignoreCase = true) ||
            body.contains("cash withdrawal", ignoreCase = true) -> SmsActionType.WITHDRAWAL

            // PURCHASE (card / wallet payments / shopping)
            body.contains("شراء", ignoreCase = true) ||
            body.contains("purchase", ignoreCase = true) ||
            body.contains("spent", ignoreCase = true) ||
            body.contains("charged", ignoreCase = true) ||
            body.contains("paid", ignoreCase = true) ||
            body.contains("payment", ignoreCase = true) ||
            body.contains("دفعت", ignoreCase = true) ||
            body.contains("تم دفع", ignoreCase = true) ||
            body.contains("تم الدفع", ignoreCase = true) ||
            body.contains(Regex("""(?i)\bpos\b""")) -> SmsActionType.PURCHASE

            else -> SmsActionType.UNKNOWN
        }

        // ===== INCOME vs EXPENSE DETECTION =====
        var isIncome = false

        if (isRefund) {
            isIncome = true
        } else if (body.contains("تم خصم", ignoreCase = true) ||
            body.contains("حركة خصم", ignoreCase = true) ||
            body.contains("خصم", ignoreCase = true) ||
            body.contains("سحب", ignoreCase = true) ||
            body.contains("دفعت", ignoreCase = true) ||
            body.contains("تم دفع", ignoreCase = true) ||
            body.contains("debited", ignoreCase = true) ||
            body.contains("withdrawn", ignoreCase = true) ||
            body.contains("spent", ignoreCase = true) ||
            body.contains("charged", ignoreCase = true) ||
            body.contains("you sent", ignoreCase = true) ||
            body.contains("قمت بتحويل", ignoreCase = true) ||
            actionType == SmsActionType.PURCHASE ||
            actionType == SmsActionType.WITHDRAWAL) {
            isIncome = false
        }
        // Then check for INCOME patterns
        else if (body.contains("استقبلت تحويل لحظي", ignoreCase = true) ||
                 body.contains("لقد استقبلت", ignoreCase = true) ||
                 body.contains("تم اضافة", ignoreCase = true) ||
                 body.contains("تم إضافة", ignoreCase = true) ||
                 body.contains("ايداع", ignoreCase = true) ||
                 body.contains("إيداع", ignoreCase = true) ||
                 body.contains("credited", ignoreCase = true) ||
                 body.contains("deposit", ignoreCase = true) ||
                 body.contains("you received", ignoreCase = true) ||
                 body.contains("لحسابكم", ignoreCase = true) ||
                 body.contains("لحسابك", ignoreCase = true)) {
            isIncome = true
        } else {
            val incomeKeywords = listOf("استقبلت", "تم استلام", "ايداع", "إيداع", "إضافة", "اضافة", "استرداد", "received", "credited", "refunded", "deposit", "added")
            isIncome = incomeKeywords.any { body.contains(it, ignoreCase = true) }
        }

        // ===== MERCHANT / PERSON NAME EXTRACTION =====
        var merchant = ""

        val merchantRegex = Regex("""(?i)(?:طرف تاجر|طرف|تاجر|لدى|\bat\b|\bto\b|\bfrom\b|إلى|الي)\s*:?\s*([A-Za-z0-9\s\u0600-\u06FF\-.',&]{2,40}?)(?:\s+on\b|\s+value\b|\s+with\b|\s+for\b|\.|,|،|\s+بتاريخ|\s+يوم|\d{1,2}/\d{1,2}|\$|\s*الرصيد|\s*رصيدك|\s*available|$)""")
        val merchantMatch = merchantRegex.find(body)
        merchant = merchantMatch?.groups?.get(1)?.value?.trim()?.trimEnd(',', '،', '.', '-', ' ', ':', '/') ?: ""

        if (merchant.contains("حسابك") || merchant.contains("فروع البنك") || merchant.contains("ماكينة")) {
            merchant = ""
        }

        if (merchant.isBlank()) {
            val channelRegex = Regex("""/\s*([A-Za-z0-9\s]{2,20})(?:\s*\(|$)""")
            val channelMatch = channelRegex.find(body)
            if (channelMatch != null) {
                merchant = channelMatch.groups[1]?.value?.trim() ?: ""
            }
        }

        if (merchant.isBlank()) {
            val instaPayNameRegex = Regex("""(?:من|إلى|الي)\s+([\u0600-\u06FF\s]{3,40}?)(?:\s+يوم|\s+في|\s+رقم|\s+عبر|\s+على)""")
            val instaPayMatch = instaPayNameRegex.find(body)
            if (instaPayMatch != null) {
                merchant = instaPayMatch.groups[1]?.value?.trim() ?: ""
            }
        }

        if (merchant.isBlank() && (actionType == SmsActionType.WITHDRAWAL || body.contains("ATM", ignoreCase = true))) {
            merchant = "ATM Cash Withdrawal"
        }

        if (merchant.isBlank()) {
            merchant = if (isIncome) "Incoming Transfer" else "Card / Bank Transaction"
        }

        // ===== DATE EXTRACTION =====
        val dateRegex = Regex("""(\d{1,2}[/-]\d{1,2}([/-]\d{2,4})?)""")
        val dateMatch = dateRegex.find(body)
        val date = dateMatch?.value

        val reference = Regex("""(?i)(?:\b(?:ref(?:erence)?|rrn|txn|transaction)|رقم العملية|المرجع)\s*[:#]?\s*((?=.*\d)[A-Za-z0-9\-_]{6,25})""")
            .find(body)
            ?.groupValues
            ?.getOrNull(1)
            ?.trimEnd('-', '_')

        return ParsedSms(amount, merchant, date, isIncome, actionType, reference)
    }

    private fun parseAmount(amountStr: String?): Double {
        if (amountStr == null) return 0.0
        var s = amountStr.replace(Regex("""\s+\d{1,2}/\d{1,2}/\d{2,4}.*"""), "").trim()
        if (s.isBlank()) return 0.0
        // Exclude phone numbers or account numbers (10+ digits starting with 0)
        if (s.matches(Regex("""^0\d{8,}$"""))) return 0.0

        if ((s.contains(',') || s.contains('،')) && s.contains('.')) {
            val lastComma = maxOf(s.lastIndexOf(','), s.lastIndexOf('،'))
            val lastDot = s.lastIndexOf('.')
            s = if (lastDot > lastComma) {
                // standard 1,500.50 -> strip commas
                s.replace(",", "").replace("،", "")
            } else {
                // European 1.500,50 -> strip dots, replace comma with dot
                s.replace(".", "").replace(",", ".").replace("،", ".")
            }
        } else if (s.contains(',') || s.contains('،')) {
            // Check if comma is decimal (e.g. 100,50 or 50,5)
            s = if (s.matches(Regex("""^\d+[,،]\d{1,2}$"""))) {
                s.replace(',', '.').replace('،', '.')
            } else {
                s.replace(",", "").replace("،", "")
            }
        }
        return s.toDoubleOrNull() ?: 0.0
    }
}
