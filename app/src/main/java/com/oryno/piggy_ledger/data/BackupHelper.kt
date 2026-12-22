package com.oryno.piggy_ledger.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupHelper {

    fun escapeCsv(value: Any?): String {
        if (value == null) return ""
        if (value is Number) return value.toString()
        var str = value.toString()
        if (str.startsWith("=") || str.startsWith("+") || str.startsWith("-") || str.startsWith("@")) {
            str = "'$str"
        }
        if (str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r")) {
            return "\"" + str.replace("\"", "\"\"") + "\""
        }
        return str
    }

    internal fun unescapeCsvField(value: String): String {
        return if (value.length >= 2 && value[0] == '\'' && value[1] in charArrayOf('=', '+', '-', '@')) {
            value.substring(1)
        } else {
            value
        }
    }

    fun parseCsvContent(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < content.length) {
            val c = content[i]
            if (c == '"') {
                if (inQuotes && i + 1 < content.length && content[i + 1] == '"') {
                    currentField.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (c == ',' && !inQuotes) {
                currentRow.add(currentField.toString())
                currentField.setLength(0)
            } else if ((c == '\n' || c == '\r') && !inQuotes) {
                if (c == '\r' && i + 1 < content.length && content[i + 1] == '\n') {
                    i++
                }
                currentRow.add(currentField.toString())
                currentField.setLength(0)
                if (currentRow.isNotEmpty() && currentRow.any { it.isNotBlank() }) {
                    rows.add(currentRow.toList())
                }
                currentRow.clear()
            } else {
                currentField.append(c)
            }
            i++
        }
        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            if (currentRow.any { it.isNotBlank() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    fun generateFullCsv(
        goals: List<Goal>,
        transactions: List<Transaction>,
        loans: List<Loan>,
        loanPayments: List<LoanPayment>,
        accounts: List<Account>,
        accountTransactions: List<AccountTransaction>,
        pendingTransactions: List<PendingTransaction>,
        streakDates: Set<String>,
        assets: List<AssetEntity> = emptyList(),
        subscriptions: List<SubscriptionEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList(),
        postings: List<PostingEntity> = emptyList()
    ): String {
        val sb = java.lang.StringBuilder()
        
        // Header
        sb.append("RECORD_TYPE,FIELD_1,FIELD_2,FIELD_3,FIELD_4,FIELD_5,FIELD_6,FIELD_7,FIELD_8,FIELD_9,FIELD_10,FIELD_11,FIELD_12,FIELD_13,FIELD_14,FIELD_15,FIELD_16,FIELD_17,FIELD_18,FIELD_19\n")
        
        // 1. Goals
        for (g in goals) {
            sb.append("GOAL,")
                .append(escapeCsv(g.id)).append(",")
                .append(escapeCsv(g.name)).append(",")
                .append(escapeCsv(g.targetAmount)).append(",")
                .append(escapeCsv(g.createdAt)).append(",")
                .append(escapeCsv(g.backedByAssetId ?: ""))
                .append("\n")
        }
        
        // 2. Transactions
        for (t in transactions) {
            sb.append("TRANSACTION,")
                .append(escapeCsv(t.id)).append(",")
                .append(escapeCsv(t.goalId)).append(",")
                .append(escapeCsv(t.amount)).append(",")
                .append(escapeCsv(t.note)).append(",")
                .append(escapeCsv(t.timestamp)).append(",")
                .append(escapeCsv(t.deadline ?: ""))
                .append("\n")
        }
        
        // 3. Loans
        for (l in loans) {
            sb.append("LOAN,")
                .append(escapeCsv(l.id)).append(",")
                .append(escapeCsv(l.type.name)).append(",")
                .append(escapeCsv(l.amount)).append(",")
                .append(escapeCsv(l.contactName)).append(",")
                .append(escapeCsv(l.phone ?: "")).append(",")
                .append(escapeCsv(l.email ?: "")).append(",")
                .append(escapeCsv(l.photoUri ?: "")).append(",")
                .append(escapeCsv(l.social ?: "")).append(",")
                .append(escapeCsv(l.note)).append(",")
                .append(escapeCsv(l.isPaidOff)).append(",")
                .append(escapeCsv(l.timestamp)).append(",")
                .append(escapeCsv(l.deadline ?: "")).append(",")
                .append(escapeCsv(l.accountId ?: ""))
                .append("\n")
        }

        // 3.1 Loan Payments
        for (lp in loanPayments) {
            sb.append("LOAN_PAYMENT,")
                .append(escapeCsv(lp.id)).append(",")
                .append(escapeCsv(lp.loanId)).append(",")
                .append(escapeCsv(lp.amount)).append(",")
                .append(escapeCsv(lp.timestamp)).append(",")
                .append(escapeCsv(lp.note ?: ""))
                .append("\n")
        }
        
        // 4. Accounts
        for (a in accounts) {
            sb.append("ACCOUNT,")
                .append(escapeCsv(a.id)).append(",")
                .append(escapeCsv(a.name)).append(",")
                .append(escapeCsv(a.type.name)).append(",")
                .append(escapeCsv(a.icon_color)).append(",")
                .append(escapeCsv(a.icon_name)).append(",")
                .append(escapeCsv(a.logo_url ?: "")).append(",")
                .append(escapeCsv(a.local_logo_path ?: "")).append(",")
                .append(escapeCsv(a.currency)).append(",")
                .append(escapeCsv(a.starting_balance)).append(",")
                .append(escapeCsv(a.current_balance)).append(",")
                .append(escapeCsv(a.exclude_from_all)).append(",")
                .append(escapeCsv(a.credit_limit ?: "")).append(",")
                .append(escapeCsv(a.available_credit ?: "")).append(",")
                .append(escapeCsv(a.payment_due_day ?: "")).append(",")
                .append(escapeCsv(a.card_numbers ?: "")).append(",")
                .append(escapeCsv(a.bank_account_no ?: "")).append(",")
                .append(escapeCsv(a.provider ?: "")).append(",")
                .append(escapeCsv(a.insta_pay_fee)).append(",")
                .append(escapeCsv(a.label ?: ""))
                .append("\n")
        }
        
        // 5. Account Transactions
        for (at in accountTransactions) {
            sb.append("ACCOUNT_TRANSACTION,")
                .append(escapeCsv(at.id)).append(",")
                .append(escapeCsv(at.account_id)).append(",")
                .append(escapeCsv(at.amount)).append(",")
                .append(escapeCsv(at.merchant)).append(",")
                .append(escapeCsv(at.timestamp)).append(",")
                .append(escapeCsv(at.source))
                .append("\n")
        }
        
        // 6. Pending Transactions
        for (pt in pendingTransactions) {
            sb.append("PENDING_TRANSACTION,")
                .append(escapeCsv(pt.id)).append(",")
                .append(escapeCsv(pt.amount)).append(",")
                .append(escapeCsv(pt.merchant)).append(",")
                .append(escapeCsv(pt.raw_sms_body)).append(",")
                .append(escapeCsv(pt.sender)).append(",")
                .append(escapeCsv(pt.timestamp))
                .append("\n")
        }
        
        // 7. Streak Dates
        for (sd in streakDates) {
            sb.append("STREAK_DATE,")
                .append(escapeCsv(sd))
                .append("\n")
        }

        // 8. Assets
        for (asset in assets) {
            sb.append("ASSET,")
                .append(escapeCsv(asset.id)).append(",")
                .append(escapeCsv(asset.type.name)).append(",")
                .append(escapeCsv(asset.name)).append(",")
                .append(escapeCsv(asset.weightGrams)).append(",")
                .append(escapeCsv(asset.purity)).append(",")
                .append(escapeCsv(asset.principalAmount)).append(",")
                .append(escapeCsv(asset.annualRate)).append(",")
                .append(escapeCsv(asset.purchasePrice)).append(",")
                .append(escapeCsv(asset.startDate)).append(",")
                .append(escapeCsv(asset.maturityDate ?: ""))
                .append("\n")
        }

        // 9. Subscriptions
        for (sub in subscriptions) {
            sb.append("SUBSCRIPTION,")
                .append(escapeCsv(sub.id)).append(",")
                .append(escapeCsv(sub.name)).append(",")
                .append(escapeCsv(sub.logoUrl ?: "")).append(",")
                .append(escapeCsv(sub.amount)).append(",")
                .append(escapeCsv(sub.currency)).append(",")
                .append(escapeCsv(sub.billingCycle)).append(",")
                .append(escapeCsv(sub.nextRenewalDate)).append(",")
                .append(escapeCsv(sub.accountId)).append(",")
                .append(escapeCsv(sub.autoDebit)).append(",")
                .append(escapeCsv(sub.isActive)).append(",")
                .append(escapeCsv(sub.category)).append(",")
                .append(escapeCsv(sub.status)).append(",")
                .append(escapeCsv(sub.hasFreeTrial)).append(",")
                .append(escapeCsv(sub.trialDays)).append(",")
                .append(escapeCsv(sub.trialEndsAt)).append(",")
                .append(escapeCsv(sub.totalPaidCount)).append(",")
                .append(escapeCsv(sub.totalSpent)).append(",")
                .append(escapeCsv(sub.reminderEnabled)).append(",")
                .append(escapeCsv(sub.reminderLeadDays)).append(",")
                .append(escapeCsv(sub.reminderDailyRepeat))
                .append("\n")
        }

        // 10. Journal Entries
        for (je in journalEntries) {
            sb.append("JOURNAL_ENTRY,")
                .append(escapeCsv(je.id)).append(",")
                .append(escapeCsv(je.date)).append(",")
                .append(escapeCsv(je.description)).append(",")
                .append(escapeCsv(je.type.name))
                .append("\n")
        }

        // 11. Postings
        for (p in postings) {
            sb.append("POSTING,")
                .append(escapeCsv(p.id)).append(",")
                .append(escapeCsv(p.journalEntryId)).append(",")
                .append(escapeCsv(p.accountId)).append(",")
                .append(escapeCsv(p.amount)).append(",")
                .append(escapeCsv(p.isDebit))
                .append("\n")
        }
        
        return sb.toString()
    }

    private fun safeBackupDouble(raw: String?, fallback: Double = 0.0): Double {
        val parsed = raw?.toDoubleOrNull() ?: return fallback
        return if (parsed.isFinite()) parsed else fallback
    }

    fun parseFullCsv(csvString: String): FullBackupData {
        val goals = mutableListOf<Goal>()
        val transactions = mutableListOf<Transaction>()
        val loans = mutableListOf<Loan>()
        val loanPayments = mutableListOf<LoanPayment>()
        val accounts = mutableListOf<Account>()
        val accountTransactions = mutableListOf<AccountTransaction>()
        val pendingTransactions = mutableListOf<PendingTransaction>()
        val streakDates = mutableSetOf<String>()
        val assets = mutableListOf<AssetEntity>()
        val subscriptions = mutableListOf<SubscriptionEntity>()
        val journalEntries = mutableListOf<JournalEntryEntity>()
        val postings = mutableListOf<PostingEntity>()
        
        val rows = parseCsvContent(csvString)
        for (rawRow in rows) {
            if (rawRow.isEmpty()) continue
            val row = rawRow.map(::unescapeCsvField)
            val type = row[0]
            try {
                when (type) {
                    "GOAL" -> {
                        if (row.size >= 4) {
                            goals.add(
                                Goal(
                                    id = row[1],
                                    name = row[2],
                                    targetAmount = safeBackupDouble(row[3]),
                                    createdAt = row.getOrNull(4)?.toLongOrNull() ?: System.currentTimeMillis(),
                                    backedByAssetId = row.getOrNull(5)?.takeIf { it.isNotEmpty() }
                                )
                            )
                        }
                    }
                    "TRANSACTION" -> {
                        if (row.size >= 6) {
                            transactions.add(
                                Transaction(
                                    id = row[1],
                                    goalId = row[2],
                                    amount = safeBackupDouble(row[3]),
                                    note = row[4],
                                    timestamp = row[5].toLongOrNull() ?: System.currentTimeMillis(),
                                    deadline = row.getOrNull(6)?.toLongOrNull()
                                )
                            )
                        }
                    }
                    "LOAN" -> {
                        if (row.size >= 12) {
                            loans.add(
                                Loan(
                                    id = row[1],
                                    type = if (row[2] == "LENT") LoanType.LENT else LoanType.BORROWED,
                                    amount = safeBackupDouble(row[3]),
                                    contactName = row[4],
                                    phone = row[5].takeIf { it.isNotEmpty() },
                                    email = row[6].takeIf { it.isNotEmpty() },
                                    photoUri = row[7].takeIf { it.isNotEmpty() },
                                    social = row[8].takeIf { it.isNotEmpty() },
                                    note = row[9],
                                    isPaidOff = row[10].toBooleanStrictOrNull() ?: false,
                                    timestamp = row[11].toLongOrNull() ?: System.currentTimeMillis(),
                                    deadline = row.getOrNull(12)?.toLongOrNull(),
                                    accountId = row.getOrNull(13)?.takeIf { it.isNotEmpty() }
                                )
                            )
                        }
                    }
                    "LOAN_PAYMENT" -> {
                        if (row.size >= 5) {
                            loanPayments.add(
                                LoanPayment(
                                    id = row[1],
                                    loanId = row[2],
                                    amount = row[3].toDoubleOrNull() ?: 0.0,
                                    timestamp = row[4].toLongOrNull() ?: System.currentTimeMillis(),
                                    note = row.getOrNull(5)?.takeIf { it.isNotEmpty() }
                                )
                            )
                        }
                    }
                    "ACCOUNT" -> {
                        if (row.size >= 19) {
                            accounts.add(
                                Account(
                                    id = row[1],
                                    name = row[2],
                                    type = AccountType.valueOf(row[3]),
                                    icon_color = row[4],
                                    icon_name = row[5],
                                    logo_url = row[6].takeIf { it.isNotEmpty() },
                                    local_logo_path = row[7].takeIf { it.isNotEmpty() },
                                    currency = row[8],
                                    starting_balance = row[9].toDoubleOrNull() ?: 0.0,
                                    current_balance = row[10].toDoubleOrNull() ?: 0.0,
                                    exclude_from_all = row[11].toBooleanStrictOrNull() ?: false,
                                    credit_limit = row[12].toDoubleOrNull(),
                                    available_credit = row[13].toDoubleOrNull(),
                                    payment_due_day = row[14].toIntOrNull(),
                                    card_numbers = row[15].takeIf { it.isNotEmpty() },
                                    bank_account_no = row[16].takeIf { it.isNotEmpty() },
                                    provider = row[17].takeIf { it.isNotEmpty() },
                                    insta_pay_fee = row[18].toBooleanStrictOrNull() ?: false,
                                    label = row.getOrNull(19)?.takeIf { it.isNotEmpty() }
                                )
                            )
                        }
                    }
                    "ACCOUNT_TRANSACTION" -> {
                        if (row.size >= 7) {
                            accountTransactions.add(
                                AccountTransaction(
                                    id = row[1],
                                    account_id = row[2],
                                    amount = row[3].toDoubleOrNull() ?: 0.0,
                                    merchant = row[4],
                                    timestamp = row[5].toLongOrNull() ?: System.currentTimeMillis(),
                                    source = row[6]
                                )
                            )
                        }
                    }
                    "PENDING_TRANSACTION" -> {
                        if (row.size >= 7) {
                            pendingTransactions.add(
                                PendingTransaction(
                                    id = row[1],
                                    amount = row[2].toDoubleOrNull() ?: 0.0,
                                    merchant = row[3],
                                    raw_sms_body = row[4],
                                    sender = row[5],
                                    timestamp = row[6].toLongOrNull() ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }
                    "STREAK_DATE" -> {
                        if (row.size >= 2) {
                            streakDates.add(row[1])
                        }
                    }
                    "ASSET" -> {
                        if (row.size >= 10) {
                            val assetType = try { AssetType.valueOf(row[2]) } catch (_: Exception) { AssetType.GOLD }
                            assets.add(
                                AssetEntity(
                                    id = row[1],
                                    type = assetType,
                                    name = row[3],
                                    weightGrams = safeBackupDouble(row[4]),
                                    purity = row[5].ifBlank { "21k" },
                                    principalAmount = safeBackupDouble(row[6]),
                                    annualRate = safeBackupDouble(row[7]),
                                    purchasePrice = safeBackupDouble(row[8]),
                                    startDate = row[9].toLongOrNull() ?: System.currentTimeMillis(),
                                    maturityDate = row.getOrNull(10)?.toLongOrNull()
                                )
                            )
                        }
                    }
                    "SUBSCRIPTION" -> {
                        if (row.size >= 10) {
                            subscriptions.add(
                                SubscriptionEntity(
                                    id = row[1],
                                    name = row[2],
                                    logoUrl = row[3].takeIf { it.isNotEmpty() },
                                    amount = safeBackupDouble(row[4]),
                                    currency = row[5].ifBlank { "EGP" },
                                    billingCycle = row[6].ifBlank { "MONTHLY" },
                                    nextRenewalDate = row[7].toLongOrNull() ?: System.currentTimeMillis(),
                                    accountId = row[8],
                                    autoDebit = row[9].toBooleanStrictOrNull() ?: false,
                                    isActive = row.getOrNull(10)?.toBooleanStrictOrNull() ?: true,
                                    category = row.getOrNull(11)?.ifBlank { "subscriptions" } ?: "subscriptions",
                                    status = row.getOrNull(12)?.ifBlank { "ACTIVE" } ?: "ACTIVE",
                                    hasFreeTrial = row.getOrNull(13)?.toBooleanStrictOrNull() ?: false,
                                    trialDays = row.getOrNull(14)?.toIntOrNull() ?: 0,
                                    trialEndsAt = row.getOrNull(15)?.toLongOrNull() ?: 0L,
                                    totalPaidCount = row.getOrNull(16)?.toIntOrNull() ?: 0,
                                    totalSpent = safeBackupDouble(row.getOrNull(17)),
                                    reminderEnabled = row.getOrNull(18)?.toBooleanStrictOrNull() ?: true,
                                    reminderLeadDays = row.getOrNull(19)?.toIntOrNull() ?: 2,
                                    reminderDailyRepeat = row.getOrNull(20)?.toBooleanStrictOrNull() ?: false
                                )
                            )
                        }
                    }
                    "JOURNAL_ENTRY" -> {
                        if (row.size >= 5) {
                            val jType = try { JournalType.valueOf(row[4]) } catch (_: Exception) { JournalType.EXPENSE }
                            journalEntries.add(
                                JournalEntryEntity(
                                    id = row[1],
                                    date = row[2].toLongOrNull() ?: System.currentTimeMillis(),
                                    description = row[3],
                                    type = jType
                                )
                            )
                        }
                    }
                    "POSTING" -> {
                        if (row.size >= 6) {
                            postings.add(
                                PostingEntity(
                                    id = row[1],
                                    journalEntryId = row[2],
                                    accountId = row[3],
                                    amount = safeBackupDouble(row[4]),
                                    isDebit = row[5].toBooleanStrictOrNull() ?: true
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                // Ignore corrupt rows gracefully
            }
        }
        
        return FullBackupData(
            goals = goals,
            transactions = transactions,
            loans = loans,
            loanPayments = loanPayments,
            accounts = accounts,
            accountTransactions = accountTransactions,
            pendingTransactions = pendingTransactions,
            streakDates = streakDates,
            assets = assets,
            subscriptions = subscriptions,
            journalEntries = journalEntries,
            postings = postings
        )
    }

    private fun escapeXml(value: Any?): String {
        if (value == null) return ""
        val str = value.toString()
        return str.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    fun generateBeautifulExcel(
        goals: List<Goal>,
        transactions: List<Transaction>,
        loans: List<Loan>,
        loanPayments: List<LoanPayment>,
        accounts: List<Account>,
        accountTransactions: List<AccountTransaction>,
        pendingTransactions: List<PendingTransaction>,
        streakDates: Set<String>,
        assets: List<AssetEntity> = emptyList(),
        subscriptions: List<SubscriptionEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList(),
        postings: List<PostingEntity> = emptyList()
    ): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        
        val totalAssets = accounts.filter { !it.exclude_from_all }.sumOf { it.current_balance }
        val lentTotal = loans.filter { it.type == LoanType.LENT && !it.isPaidOff }.sumOf { it.amount }
        val borrowedTotal = loans.filter { it.type == LoanType.BORROWED && !it.isPaidOff }.sumOf { it.amount }
        val netWorth = totalAssets + lentTotal - borrowedTotal

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:o="urn:schemas-microsoft-com:office:office"
 xmlns:x="urn:schemas-microsoft-com:office:excel"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:html="http://www.w3.org/TR/REC-html40">
 <Styles>
   <Style ss:ID="Default" ss:Name="Normal">
     <Alignment ss:Vertical="Bottom"/>
     <Borders/>
     <Font ss:FontName="Segoe UI" x:CharSet="1" x:Family="Swiss" ss:Size="11" ss:Color="#1E293B"/>
     <Interior/>
     <NumberFormat/>
     <Protection/>
   </Style>
   <Style ss:ID="Title">
     <Font ss:FontName="Segoe UI" ss:Size="18" ss:Bold="1" ss:Color="#1E293B"/>
     <Alignment ss:Vertical="Center"/>
   </Style>
   <Style ss:ID="Subtitle">
     <Font ss:FontName="Segoe UI" ss:Size="11" ss:Italic="1" ss:Color="#64748B"/>
   </Style>
   <Style ss:ID="HeaderPink">
     <Font ss:FontName="Segoe UI" ss:Size="11" ss:Bold="1" ss:Color="#FFFFFF"/>
     <Interior ss:Color="#E91E63" ss:Pattern="Solid"/>
     <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CCCCCC"/>
     </Borders>
   </Style>
   <Style ss:ID="HeaderNavy">
     <Font ss:FontName="Segoe UI" ss:Size="11" ss:Bold="1" ss:Color="#FFFFFF"/>
     <Interior ss:Color="#1E293B" ss:Pattern="Solid"/>
     <Alignment ss:Horizontal="Center" ss:Vertical="Center"/>
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#CCCCCC"/>
     </Borders>
   </Style>
   <Style ss:ID="CardHeader">
     <Font ss:FontName="Segoe UI" ss:Size="12" ss:Bold="1" ss:Color="#1E293B"/>
     <Interior ss:Color="#F1F5F9" ss:Pattern="Solid"/>
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
     </Borders>
   </Style>
   <Style ss:ID="DataCell">
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
     </Borders>
   </Style>
   <Style ss:ID="DataCellBold">
     <Font ss:FontName="Segoe UI" ss:Size="11" ss:Bold="1" ss:Color="#1E293B"/>
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
     </Borders>
   </Style>
   <Style ss:ID="DataCellNumber">
     <NumberFormat ss:Format="#,##0.00"/>
     <Borders>
       <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Left" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Right" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
       <Border ss:Position="Top" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E2E8F0"/>
     </Borders>
   </Style>
 </Styles>
""")

        // SHEET 1: Summary Dashboard
        sb.append(""" <Worksheet ss:Name="Financial Summary">
   <Table ss:ExpandedColumnCount="5" ss:ExpandedRowCount="18" x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="200"/>
     <Column ss:Width="150"/>
     <Column ss:Width="40"/>
     <Column ss:Width="150"/>
     <Column ss:Width="120"/>
     <Row ss:Height="30">
       <Cell><Data ss:Type="String" ss:StyleID="Title">Piggy Ledger Dashboard</Data></Cell>
     </Row>
     <Row ss:Height="20">
       <Cell><Data ss:Type="String" ss:StyleID="Subtitle">Automated financial snapshot exported on ${dateFormat.format(Date())}</Data></Cell>
     </Row>
     <Row ss:Height="15"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="CardHeader"><Data ss:Type="String">Metric Description</Data></Cell>
       <Cell ss:StyleID="CardHeader"><Data ss:Type="String">Value</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="CardHeader"><Data ss:Type="String">Quick Stats</Data></Cell>
       <Cell ss:StyleID="CardHeader"><Data ss:Type="String">Count</Data></Cell>
     </Row>
     <Row>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Total Liquid Assets (Accounts)</Data></Cell>
       <Cell ss:StyleID="DataCellNumber"><Data ss:Type="Number">$totalAssets</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Total Accounts Registered</Data></Cell>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="Number">${accounts.size}</Data></Cell>
     </Row>
     <Row>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Total Receivables (Lent to others)</Data></Cell>
       <Cell ss:StyleID="DataCellNumber"><Data ss:Type="Number">$lentTotal</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Active Goals Running</Data></Cell>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="Number">${goals.size}</Data></Cell>
     </Row>
     <Row>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Total Payables (Borrowed from others)</Data></Cell>
       <Cell ss:StyleID="DataCellNumber"><Data ss:Type="Number">$borrowedTotal</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Active Loans Registered</Data></Cell>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="Number">${loans.size}</Data></Cell>
     </Row>
     <Row>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="String">Estimated Net Worth</Data></Cell>
       <Cell ss:StyleID="DataCellNumber"><Data ss:Type="Number">$netWorth</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Unresolved SMS in Routing Queue</Data></Cell>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="Number">${pendingTransactions.size}</Data></Cell>
     </Row>
     <Row>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Total Money Saved in Goals</Data></Cell>
       <Cell ss:StyleID="DataCellNumber"><Data ss:Type="Number">${transactions.sumOf { it.amount }}</Data></Cell>
       <Cell/>
       <Cell ss:StyleID="DataCell"><Data ss:Type="String">Streak Active Days</Data></Cell>
       <Cell ss:StyleID="DataCellBold"><Data ss:Type="Number">${streakDates.size}</Data></Cell>
     </Row>
   </Table>
 </Worksheet>
""")

        // SHEET 2: Accounts
        sb.append(""" <Worksheet ss:Name="Accounts">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="50"/>
     <Column ss:Width="160"/>
     <Column ss:Width="100"/>
     <Column ss:Width="60"/>
     <Column ss:Width="120"/>
     <Column ss:Width="120"/>
     <Column ss:Width="80"/>
     <Column ss:Width="120"/>
     <Column ss:Width="120"/>
     <Column ss:Width="80"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Account Name</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Type</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Currency</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Starting Balance</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Current Balance</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Excluded</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Account / Card No</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Provider</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">InstaPay Fee</Data></Cell>
     </Row>
""")
        for (a in accounts) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(a.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(a.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(a.type.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(a.currency)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${a.starting_balance}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${a.current_balance}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (a.exclude_from_all) "Yes" else "No"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(a.card_numbers ?: a.bank_account_no ?: "-")}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(a.provider ?: "-")}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (a.insta_pay_fee) "Yes" else "No"}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 3: Account Transactions
        sb.append(""" <Worksheet ss:Name="Account Transactions">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="50"/>
     <Column ss:Width="140"/>
     <Column ss:Width="100"/>
     <Column ss:Width="180"/>
     <Column ss:Width="140"/>
     <Column ss:Width="100"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Account Name</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Amount (EGP)</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Merchant / Description</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Date &amp; Time</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Source</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Account ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Timestamp (Epoch ms)</Data></Cell>
     </Row>
""")
        val accountMap = accounts.associateBy { it.id }
        for (at in accountTransactions) {
            val accountName = accountMap[at.account_id]?.name ?: "Account #${at.account_id}"
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(at.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(accountName)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${at.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(at.merchant)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(at.timestamp))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(at.source)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(at.account_id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${at.timestamp}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 4: Goals
        sb.append(""" <Worksheet ss:Name="Goals">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="80"/>
     <Column ss:Width="180"/>
     <Column ss:Width="120"/>
     <Column ss:Width="120"/>
     <Column ss:Width="100"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Goal Name</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Target Amount</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Total Saved</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Completion (%)</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Created At</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Created At (Epoch ms)</Data></Cell>
     </Row>
""")
        val savedMap = transactions.groupBy { it.goalId }.mapValues { (_, txs) -> txs.sumOf { it.amount } }
        for (g in goals) {
            val totalSaved = savedMap[g.id] ?: 0.0
            val pct = if (g.targetAmount > 0) (totalSaved / g.targetAmount) * 100 else 0.0
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(g.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(g.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${g.targetAmount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">$totalSaved</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">$pct</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(g.createdAt))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${g.createdAt}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 5: Goal Transactions
        sb.append(""" <Worksheet ss:Name="Goal Transactions">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="80"/>
     <Column ss:Width="180"/>
     <Column ss:Width="100"/>
     <Column ss:Width="200"/>
     <Column ss:Width="140"/>
     <Column ss:Width="140"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Goal Name</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Amount</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Note</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Date &amp; Time</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Deadline</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Goal ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Timestamp (Epoch ms)</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Deadline (Epoch ms)</Data></Cell>
     </Row>
""")
        val goalsMap = goals.associateBy { it.id }
        for (t in transactions) {
            val goalName = goalsMap[t.goalId]?.name ?: "Goal #${t.goalId}"
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(t.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(goalName)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${t.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(t.note)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(t.timestamp))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${t.deadline?.let { dateFormat.format(Date(it)) } ?: "-"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(t.goalId)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${t.timestamp}</Data></Cell>\n")
            if (t.deadline != null) {
                sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${t.deadline}</Data></Cell>\n")
            } else {
                sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\"></Data></Cell>\n")
            }
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 6: Loans
        sb.append(""" <Worksheet ss:Name="Loans">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="80"/>
     <Column ss:Width="100"/>
     <Column ss:Width="120"/>
     <Column ss:Width="100"/>
     <Column ss:Width="180"/>
     <Column ss:Width="120"/>
     <Column ss:Width="80"/>
     <Column ss:Width="140"/>
     <Column ss:Width="140"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Loan Type</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Contact Name</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Amount</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Note</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Phone/Email/Social</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Paid Off</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Date &amp; Time</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Deadline</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Account ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Timestamp (Epoch ms)</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Deadline (Epoch ms)</Data></Cell>
     </Row>
""")
        for (l in loans) {
            val contactInfo = listOfNotNull(l.phone, l.email, l.social).joinToString(" | ")
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(l.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${l.type.name}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(l.contactName)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${l.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(l.note)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(contactInfo.ifEmpty { "-" })}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (l.isPaidOff) "Paid Off" else "Active"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(l.timestamp))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${l.deadline?.let { dateFormat.format(Date(it)) } ?: "-"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(l.accountId ?: "")}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${l.timestamp}</Data></Cell>\n")
            if (l.deadline != null) {
                sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${l.deadline}</Data></Cell>\n")
            } else {
                sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\"></Data></Cell>\n")
            }
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 6.5: Loan Payments
        sb.append(""" <Worksheet ss:Name="Loan Payments">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="80"/>
     <Column ss:Width="100"/>
     <Column ss:Width="120"/>
     <Column ss:Width="180"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Loan ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Amount Paid</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Note</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Timestamp</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Timestamp (Epoch ms)</Data></Cell>
     </Row>
""")
        for (lp in loanPayments) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(lp.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(lp.loanId)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${lp.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(lp.note ?: "-")}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(lp.timestamp))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${lp.timestamp}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 7: Pending SMS Transactions
        sb.append(""" <Worksheet ss:Name="Pending SMS Queue">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="50"/>
     <Column ss:Width="100"/>
     <Column ss:Width="100"/>
     <Column ss:Width="120"/>
     <Column ss:Width="250"/>
     <Column ss:Width="140"/>
     <Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Sender</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Amount</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Extracted Merchant</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Raw SMS Body</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Received At</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Timestamp (Epoch ms)</Data></Cell>
     </Row>
""")
        for (pt in pendingTransactions) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(pt.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(pt.sender)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${pt.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(pt.merchant)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(pt.raw_sms_body)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${dateFormat.format(Date(pt.timestamp))}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${pt.timestamp}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("""   </Table>
 </Worksheet>
""")

        // SHEET 8: Assets
        sb.append(""" <Worksheet ss:Name="Assets">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Column ss:Width="80"/><Column ss:Width="90"/><Column ss:Width="150"/><Column ss:Width="80"/>
     <Column ss:Width="70"/><Column ss:Width="110"/><Column ss:Width="80"/><Column ss:Width="110"/>
     <Column ss:Width="120"/><Column ss:Width="120"/>
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Type</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Name</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Weight (g)</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Purity</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Principal</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Annual Rate</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Purchase Price</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Start Date (Epoch ms)</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Maturity Date (Epoch ms)</Data></Cell>
     </Row>
""")
        for (asset in assets) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(asset.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(asset.type.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(asset.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${asset.weightGrams}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(asset.purity)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${asset.principalAmount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${asset.annualRate}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${asset.purchasePrice}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${asset.startDate}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${asset.maturityDate?.toString() ?: ""}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("   </Table>\n </Worksheet>\n")

        // SHEET 9: Subscriptions
        sb.append(""" <Worksheet ss:Name="Subscriptions">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Name</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Amount</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Currency</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Billing Cycle</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Next Renewal (Epoch ms)</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Account ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Auto Debit</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Active</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Category</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Status</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Trial Days</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Logo URL</Data></Cell>
     </Row>
""")
        for (sub in subscriptions) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellBold\"><Data ss:Type=\"String\">${escapeXml(sub.name)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${sub.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.currency)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.billingCycle)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${sub.nextRenewalDate}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.accountId)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (sub.autoDebit) "Yes" else "No"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (sub.isActive) "Yes" else "No"}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.category)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.status)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${sub.trialDays}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sub.logoUrl ?: "")}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("   </Table>\n </Worksheet>\n")

        // SHEET 10: Journal Entries
        sb.append(""" <Worksheet ss:Name="Journal Entries">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Date (Epoch ms)</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Description</Data></Cell>
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Type</Data></Cell>
     </Row>
""")
        for (je in journalEntries) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(je.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"Number\">${je.date}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(je.description)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(je.type.name)}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("   </Table>\n </Worksheet>\n")

        // SHEET 11: Postings
        sb.append(""" <Worksheet ss:Name="Postings">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Journal Entry ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Account ID</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Amount</Data></Cell>
       <Cell ss:StyleID="HeaderPink"><Data ss:Type="String">Is Debit</Data></Cell>
     </Row>
""")
        for (p in postings) {
            sb.append("     <Row>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(p.id)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(p.journalEntryId)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(p.accountId)}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCellNumber\"><Data ss:Type=\"Number\">${p.amount}</Data></Cell>\n")
            sb.append("       <Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${if (p.isDebit) "Yes" else "No"}</Data></Cell>\n")
            sb.append("     </Row>\n")
        }
        sb.append("   </Table>\n </Worksheet>\n")

        // SHEET 12: Streak Dates
        sb.append(""" <Worksheet ss:Name="Streak Dates">
   <Table x:FullColumns="1" x:FullRows="1" ss:DefaultRowHeight="20">
     <Row ss:Height="25">
       <Cell ss:StyleID="HeaderNavy"><Data ss:Type="String">Date</Data></Cell>
     </Row>
""")
        for (sd in streakDates) {
            sb.append("     <Row><Cell ss:StyleID=\"DataCell\"><Data ss:Type=\"String\">${escapeXml(sd)}</Data></Cell></Row>\n")
        }
        sb.append("   </Table>\n </Worksheet>\n")

        sb.append("</Workbook>\n")
        return sb.toString()
    }

    fun parseFullJson(jsonString: String): FullBackupData {
        val goals = mutableListOf<Goal>()
        val transactions = mutableListOf<Transaction>()
        val loans = mutableListOf<Loan>()
        val loanPayments = mutableListOf<LoanPayment>()
        val accounts = mutableListOf<Account>()
        val accountTransactions = mutableListOf<AccountTransaction>()
        val pendingTransactions = mutableListOf<PendingTransaction>()
        val streakDates = mutableSetOf<String>()
        val assets = mutableListOf<AssetEntity>()
        val subscriptions = mutableListOf<SubscriptionEntity>()
        val journalEntries = mutableListOf<JournalEntryEntity>()
        val postings = mutableListOf<PostingEntity>()

        try {
            val root = org.json.JSONObject(jsonString)

            if (root.has("goals")) {
                val arr = root.getJSONArray("goals")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    goals.add(
                        Goal(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            name = obj.optString("name", "Goal"),
                            targetAmount = obj.optDouble("targetAmount", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            backedByAssetId = obj.optString("backedByAssetId", "").takeIf { it.isNotEmpty() },
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            if (root.has("transactions")) {
                val arr = root.getJSONArray("transactions")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    transactions.add(
                        Transaction(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            goalId = obj.optString("goalId", ""),
                            amount = obj.optDouble("amount", 0.0),
                            note = obj.optString("note", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            deadline = if (obj.has("deadline") && !obj.isNull("deadline")) obj.optLong("deadline") else null
                        )
                    )
                }
            }

            if (root.has("loans")) {
                val arr = root.getJSONArray("loans")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val typeStr = obj.optString("type", "LENT")
                    loans.add(
                        Loan(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            type = if (typeStr == "BORROWED") LoanType.BORROWED else LoanType.LENT,
                            amount = obj.optDouble("amount", 0.0),
                            contactName = obj.optString("contactName", "Contact"),
                            phone = obj.optString("phone", "").takeIf { it.isNotEmpty() },
                            email = obj.optString("email", "").takeIf { it.isNotEmpty() },
                            photoUri = obj.optString("photoUri", "").takeIf { it.isNotEmpty() },
                            social = obj.optString("social", "").takeIf { it.isNotEmpty() },
                            note = obj.optString("note", ""),
                            isPaidOff = obj.optBoolean("isPaidOff", false),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            deadline = if (obj.has("deadline") && !obj.isNull("deadline")) obj.optLong("deadline") else null,
                            accountId = obj.optString("accountId", "").takeIf { it.isNotEmpty() }
                        )
                    )
                }
            }

            if (root.has("loanPayments")) {
                val arr = root.getJSONArray("loanPayments")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    loanPayments.add(
                        LoanPayment(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            loanId = obj.optString("loanId", ""),
                            amount = obj.optDouble("amount", 0.0),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            note = obj.optString("note", "").takeIf { it.isNotEmpty() }
                        )
                    )
                }
            }

            if (root.has("accounts")) {
                val arr = root.getJSONArray("accounts")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val typeStr = obj.optString("type", "CASH")
                    val accType = try { AccountType.valueOf(typeStr) } catch (e: Exception) { AccountType.CASH }
                    accounts.add(
                        Account(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            name = obj.optString("name", "Account"),
                            type = accType,
                            icon_color = obj.optString("icon_color", "0xFFE91E63"),
                            icon_name = obj.optString("icon_name", "AccountBalanceWallet"),
                            logo_url = obj.optString("logo_url", "").takeIf { it.isNotEmpty() },
                            local_logo_path = obj.optString("local_logo_path", "").takeIf { it.isNotEmpty() },
                            currency = obj.optString("currency", "EGP"),
                            starting_balance = obj.optDouble("starting_balance", 0.0),
                            current_balance = obj.optDouble("current_balance", 0.0),
                            exclude_from_all = obj.optBoolean("exclude_from_all", false),
                            credit_limit = if (obj.has("credit_limit") && !obj.isNull("credit_limit")) obj.optDouble("credit_limit") else null,
                            available_credit = if (obj.has("available_credit") && !obj.isNull("available_credit")) obj.optDouble("available_credit") else null,
                            payment_due_day = if (obj.has("payment_due_day") && !obj.isNull("payment_due_day")) obj.optInt("payment_due_day") else null,
                            card_numbers = obj.optString("card_numbers", "").takeIf { it.isNotEmpty() },
                            bank_account_no = obj.optString("bank_account_no", "").takeIf { it.isNotEmpty() },
                            provider = obj.optString("provider", "").takeIf { it.isNotEmpty() },
                            insta_pay_fee = obj.optBoolean("insta_pay_fee", false),
                            label = obj.optString("label", "").takeIf { it.isNotEmpty() }
                        )
                    )
                }
            }

            if (root.has("accountTransactions")) {
                val arr = root.getJSONArray("accountTransactions")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    accountTransactions.add(
                        AccountTransaction(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            account_id = obj.optString("account_id", ""),
                            amount = obj.optDouble("amount", 0.0),
                            merchant = obj.optString("merchant", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            source = obj.optString("source", "MANUAL")
                        )
                    )
                }
            }

            if (root.has("pendingTransactions")) {
                val arr = root.getJSONArray("pendingTransactions")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    pendingTransactions.add(
                        PendingTransaction(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            amount = obj.optDouble("amount", 0.0),
                            merchant = obj.optString("merchant", ""),
                            raw_sms_body = obj.optString("raw_sms_body", ""),
                            sender = obj.optString("sender", ""),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            }

            if (root.has("streakDates")) {
                val arr = root.getJSONArray("streakDates")
                for (i in 0 until arr.length()) {
                    streakDates.add(arr.getString(i))
                }
            }

            if (root.has("assets")) {
                val arr = root.getJSONArray("assets")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val assetType = try { AssetType.valueOf(obj.optString("type", "GOLD")) } catch (_: Exception) { AssetType.GOLD }
                    assets.add(
                        AssetEntity(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            type = assetType,
                            name = obj.optString("name", "Asset"),
                            weightGrams = obj.optDouble("weightGrams", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            purity = obj.optString("purity", "21k"),
                            principalAmount = obj.optDouble("principalAmount", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            annualRate = obj.optDouble("annualRate", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            purchasePrice = obj.optDouble("purchasePrice", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            startDate = obj.optLong("startDate", System.currentTimeMillis()),
                            maturityDate = if (obj.has("maturityDate") && !obj.isNull("maturityDate")) obj.optLong("maturityDate") else null
                        )
                    )
                }
            }

            if (root.has("subscriptions")) {
                val arr = root.getJSONArray("subscriptions")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    subscriptions.add(
                        SubscriptionEntity(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            name = obj.optString("name", "Subscription"),
                            logoUrl = obj.optString("logoUrl", "").takeIf { it.isNotEmpty() },
                            amount = obj.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            currency = obj.optString("currency", "EGP"),
                            billingCycle = obj.optString("billingCycle", "MONTHLY"),
                            nextRenewalDate = obj.optLong("nextRenewalDate", System.currentTimeMillis()),
                            accountId = obj.optString("accountId", ""),
                            autoDebit = obj.optBoolean("autoDebit", false),
                            isActive = obj.optBoolean("isActive", true),
                            category = obj.optString("category", "subscriptions"),
                            status = obj.optString("status", "ACTIVE"),
                            hasFreeTrial = obj.optBoolean("hasFreeTrial", false),
                            trialDays = obj.optInt("trialDays", 0),
                            trialEndsAt = obj.optLong("trialEndsAt", 0L),
                            totalPaidCount = obj.optInt("totalPaidCount", 0),
                            totalSpent = obj.optDouble("totalSpent", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            reminderEnabled = obj.optBoolean("reminderEnabled", true),
                            reminderLeadDays = obj.optInt("reminderLeadDays", 2),
                            reminderDailyRepeat = obj.optBoolean("reminderDailyRepeat", false)
                        )
                    )
                }
            }

            if (root.has("journalEntries")) {
                val arr = root.getJSONArray("journalEntries")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val jType = try { JournalType.valueOf(obj.optString("type", "EXPENSE")) } catch (_: Exception) { JournalType.EXPENSE }
                    journalEntries.add(
                        JournalEntryEntity(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            date = obj.optLong("date", System.currentTimeMillis()),
                            description = obj.optString("description", ""),
                            type = jType
                        )
                    )
                }
            }

            if (root.has("postings")) {
                val arr = root.getJSONArray("postings")
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    postings.add(
                        PostingEntity(
                            id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                            journalEntryId = obj.optString("journalEntryId", ""),
                            accountId = obj.optString("accountId", ""),
                            amount = obj.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0,
                            isDebit = obj.optBoolean("isDebit", true)
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Error handling fallback
        }

        return FullBackupData(
            goals = goals,
            transactions = transactions,
            loans = loans,
            loanPayments = loanPayments,
            accounts = accounts,
            accountTransactions = accountTransactions,
            pendingTransactions = pendingTransactions,
            streakDates = streakDates,
            assets = assets,
            subscriptions = subscriptions,
            journalEntries = journalEntries,
            postings = postings
        )
    }

    private fun unescapeXml(value: String): String {
        return value
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .trim()
    }

    private fun parseExcelRowCells(rowContent: String): List<String> {
        val cellRegex = Regex("<Cell\\b([^>]*?)(?:/>|>(.*?)</Cell>)", RegexOption.DOT_MATCHES_ALL)
        val indexAttrRegex = Regex("ss:Index=\"(\\d+)\"")
        val dataRegex = Regex("<Data[^>]*>(.*?)</Data>", RegexOption.DOT_MATCHES_ALL)
        val cells = mutableListOf<String>()
        for (cellMatch in cellRegex.findAll(rowContent)) {
            val attrs = cellMatch.groupValues[1]
            val explicitIndex = indexAttrRegex.find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (explicitIndex != null) {
                while (cells.size < explicitIndex - 1) {
                    cells.add("")
                }
            }
            val body = cellMatch.groupValues.getOrElse(2) { "" }
            val text = dataRegex.find(body)?.groupValues?.getOrNull(1)?.let(::unescapeXml) ?: ""
            cells.add(text)
        }
        return cells
    }

    private fun parseLegacyDateMs(raw: String?): Long? {
        val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() && it != "-" } ?: return null
        return try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(cleaned)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun parseFullExcelXml(xmlString: String): FullBackupData {
        val goals = mutableListOf<Goal>()
        val transactions = mutableListOf<Transaction>()
        val loans = mutableListOf<Loan>()
        val loanPayments = mutableListOf<LoanPayment>()
        val accounts = mutableListOf<Account>()
        val accountTransactions = mutableListOf<AccountTransaction>()
        val pendingTransactions = mutableListOf<PendingTransaction>()
        val streakDates = mutableSetOf<String>()
        val assets = mutableListOf<AssetEntity>()
        val subscriptions = mutableListOf<SubscriptionEntity>()
        val journalEntries = mutableListOf<JournalEntryEntity>()
        val postings = mutableListOf<PostingEntity>()
        val warnings = mutableListOf<BackupImportWarning>()
        var isLossy = false
        var ambiguousMatchCount = 0

        try {
            val worksheetRegex = Regex("<Worksheet\\s+ss:Name=\"([^\"]+)\">(.*?)</Worksheet>", RegexOption.DOT_MATCHES_ALL)
            val rowRegex = Regex("<Row[^>]*>(.*?)</Row>", RegexOption.DOT_MATCHES_ALL)
            val sheets = linkedMapOf<String, List<List<String>>>()

            for (match in worksheetRegex.findAll(xmlString)) {
                val sheetName = unescapeXml(match.groupValues[1])
                val rows = rowRegex.findAll(match.groupValues[2])
                    .map { parseExcelRowCells(it.groupValues[1]) }
                    .toList()
                sheets[sheetName] = rows
            }

            fun sheetCell(
                row: List<String>,
                headerIndex: Map<String, Int>,
                headerName: String,
                fallbackIdx: Int? = null
            ): String? {
                val idx = headerIndex[headerName.lowercase(Locale.US)] ?: fallbackIdx ?: return null
                return row.getOrNull(idx)
            }

            fun hasHeader(headerIndex: Map<String, Int>, headerName: String): Boolean {
                return headerIndex.containsKey(headerName.lowercase(Locale.US))
            }

            val priorityOrder = listOf(
                "Accounts",
                "Goals",
                "Loans",
                "Assets",
                "Subscriptions",
                "Journal Entries",
                "Account Transactions",
                "Goal Transactions",
                "Loan Payments",
                "Postings",
                "Pending SMS Queue",
                "Streak Dates"
            )
            val orderedSheets = priorityOrder.filter { sheets.containsKey(it) } +
                sheets.keys.filter { it !in priorityOrder }

            for (sheetName in orderedSheets) {
                val rows = sheets[sheetName] ?: continue
                if (rows.size <= 1) continue
                val headers = rows.first()
                val headerIndex = headers.withIndex().associate { (idx, h) -> h.trim().lowercase(Locale.US) to idx }
                val dataRows = rows.drop(1)

                when (sheetName) {
                    "Accounts" -> {
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                ?: java.util.UUID.randomUUID().toString()
                            val name = sheetCell(r, headerIndex, "Account Name", 1) ?: "Account"
                            val typeStr = sheetCell(r, headerIndex, "Type", 2) ?: "CASH"
                            accounts.add(
                                Account(
                                    id = id,
                                    name = name,
                                    type = try { AccountType.valueOf(typeStr) } catch (_: Exception) { AccountType.CASH },
                                    icon_color = "0xFF3B82F6",
                                    currency = sheetCell(r, headerIndex, "Currency", 3)?.takeIf { it.isNotBlank() } ?: "EGP",
                                    starting_balance = sheetCell(r, headerIndex, "Starting Balance", 4)?.toDoubleOrNull() ?: 0.0,
                                    current_balance = sheetCell(r, headerIndex, "Current Balance", 5)?.toDoubleOrNull() ?: 0.0,
                                    exclude_from_all = sheetCell(r, headerIndex, "Excluded", 6)?.equals("Yes", ignoreCase = true) == true,
                                    card_numbers = sheetCell(r, headerIndex, "Account / Card No", 7)?.takeIf { it.isNotBlank() && it != "-" },
                                    provider = sheetCell(r, headerIndex, "Provider", 8)?.takeIf { it.isNotBlank() && it != "-" },
                                    insta_pay_fee = sheetCell(r, headerIndex, "InstaPay Fee", 9)?.equals("Yes", ignoreCase = true) == true
                                )
                            )
                        }
                    }
                    "Goals" -> {
                        val hasEpochCol = hasHeader(headerIndex, "Created At (Epoch ms)")
                        if (!hasEpochCol) isLossy = true
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val createdMs = sheetCell(r, headerIndex, "Created At (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Created At", 5))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            goals.add(
                                Goal(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    name = sheetCell(r, headerIndex, "Goal Name", 1) ?: "Goal",
                                    targetAmount = sheetCell(r, headerIndex, "Target Amount", 2)?.toDoubleOrNull() ?: 0.0,
                                    createdAt = createdMs
                                )
                            )
                        }
                    }
                    "Loans" -> {
                        val hasEpochCol = hasHeader(headerIndex, "Timestamp (Epoch ms)")
                        if (!hasEpochCol) isLossy = true
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val typeStr = sheetCell(r, headerIndex, "Loan Type", 1) ?: "LENT"
                            val timestampMs = sheetCell(r, headerIndex, "Timestamp (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Date & Time", 7))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            val deadlineMs = sheetCell(r, headerIndex, "Deadline (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Deadline", 8))
                            loans.add(
                                Loan(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    type = if (typeStr == "BORROWED") LoanType.BORROWED else LoanType.LENT,
                                    contactName = sheetCell(r, headerIndex, "Contact Name", 2) ?: "Contact",
                                    amount = sheetCell(r, headerIndex, "Amount", 3)?.toDoubleOrNull() ?: 0.0,
                                    note = sheetCell(r, headerIndex, "Note", 4) ?: "",
                                    isPaidOff = sheetCell(r, headerIndex, "Paid Off", 6)?.equals("Paid Off", ignoreCase = true) == true,
                                    timestamp = timestampMs,
                                    deadline = deadlineMs,
                                    accountId = sheetCell(r, headerIndex, "Account ID")?.takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                    "Account Transactions" -> {
                        val hasAccountIdCol = hasHeader(headerIndex, "Account ID")
                        val hasEpochCol = hasHeader(headerIndex, "Timestamp (Epoch ms)")
                        if (!hasAccountIdCol || !hasEpochCol) isLossy = true
                        val accountsById = accounts.associateBy { it.id }
                        val accountsByName = accounts.groupBy { it.name.trim() }
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val txId = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                ?: java.util.UUID.randomUUID().toString()
                            val rawAccountId = sheetCell(r, headerIndex, "Account ID")?.takeIf { it.isNotBlank() }
                            val accountName = sheetCell(r, headerIndex, "Account Name", 1)?.trim() ?: ""
                            val resolvedAccountId = when {
                                rawAccountId != null && accountsById.containsKey(rawAccountId) -> rawAccountId
                                rawAccountId != null && accounts.isEmpty() -> rawAccountId
                                rawAccountId != null -> {
                                    isLossy = true
                                    ambiguousMatchCount++
                                    warnings.add(
                                        BackupImportWarning(
                                            sheet = sheetName,
                                            rowId = txId,
                                            message = "Unknown account ID '$rawAccountId' skipped to prevent orphan restore",
                                            isAmbiguous = true
                                        )
                                    )
                                    null
                                }
                                else -> {
                                    isLossy = true
                                    val matches = accountsByName[accountName].orEmpty()
                                    when (matches.size) {
                                        1 -> matches.first().id
                                        0 -> {
                                            ambiguousMatchCount++
                                            warnings.add(
                                                BackupImportWarning(
                                                    sheet = sheetName,
                                                    rowId = txId,
                                                    message = "Unmatched account '$accountName' skipped to prevent orphan restore",
                                                    isAmbiguous = true
                                                )
                                            )
                                            null
                                        }
                                        else -> {
                                            ambiguousMatchCount++
                                            warnings.add(
                                                BackupImportWarning(
                                                    sheet = sheetName,
                                                    rowId = txId,
                                                    message = "Ambiguous account name '$accountName' (${matches.size} accounts)",
                                                    isAmbiguous = true
                                                )
                                            )
                                            null
                                        }
                                    }
                                }
                            }
                            if (resolvedAccountId == null) continue
                            val timestampMs = sheetCell(r, headerIndex, "Timestamp (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Date & Time", 4))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            val amountVal = sheetCell(r, headerIndex, "Amount (EGP)", 2)
                                ?: sheetCell(r, headerIndex, "Amount", 2)
                            accountTransactions.add(
                                AccountTransaction(
                                    id = txId,
                                    account_id = resolvedAccountId,
                                    amount = amountVal?.toDoubleOrNull() ?: 0.0,
                                    merchant = sheetCell(r, headerIndex, "Merchant / Description", 3) ?: "",
                                    timestamp = timestampMs,
                                    source = sheetCell(r, headerIndex, "Source", 5)?.takeIf { it.isNotBlank() } ?: "EXCEL_IMPORT"
                                )
                            )
                        }
                    }
                    "Goal Transactions" -> {
                        val hasGoalIdCol = hasHeader(headerIndex, "Goal ID")
                        val hasEpochCol = hasHeader(headerIndex, "Timestamp (Epoch ms)")
                        if (!hasGoalIdCol || !hasEpochCol) isLossy = true
                        val goalsById = goals.associateBy { it.id }
                        val goalsByName = goals.groupBy { it.name.trim() }
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val txId = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                ?: java.util.UUID.randomUUID().toString()
                            val rawGoalId = sheetCell(r, headerIndex, "Goal ID")?.takeIf { it.isNotBlank() }
                            val goalName = sheetCell(r, headerIndex, "Goal Name", 1)?.trim() ?: ""
                            val resolvedGoalId = when {
                                rawGoalId != null && goalsById.containsKey(rawGoalId) -> rawGoalId
                                rawGoalId != null && goals.isEmpty() -> rawGoalId
                                rawGoalId != null -> {
                                    isLossy = true
                                    ambiguousMatchCount++
                                    warnings.add(
                                        BackupImportWarning(
                                            sheet = sheetName,
                                            rowId = txId,
                                            message = "Unknown goal ID '$rawGoalId' skipped",
                                            isAmbiguous = true
                                        )
                                    )
                                    null
                                }
                                else -> {
                                    isLossy = true
                                    val matches = goalsByName[goalName].orEmpty()
                                    when (matches.size) {
                                        1 -> matches.first().id
                                        0 -> {
                                            ambiguousMatchCount++
                                            warnings.add(
                                                BackupImportWarning(
                                                    sheet = sheetName,
                                                    rowId = txId,
                                                    message = "Unmatched goal '$goalName' skipped",
                                                    isAmbiguous = true
                                                )
                                            )
                                            null
                                        }
                                        else -> {
                                            ambiguousMatchCount++
                                            warnings.add(
                                                BackupImportWarning(
                                                    sheet = sheetName,
                                                    rowId = txId,
                                                    message = "Ambiguous goal name '$goalName' (${matches.size} goals)",
                                                    isAmbiguous = true
                                                )
                                            )
                                            null
                                        }
                                    }
                                }
                            }
                            if (resolvedGoalId == null) continue
                            val timestampMs = sheetCell(r, headerIndex, "Timestamp (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Date & Time", 4))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            val deadlineMs = sheetCell(r, headerIndex, "Deadline (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Deadline", 5))
                            transactions.add(
                                Transaction(
                                    id = txId,
                                    goalId = resolvedGoalId,
                                    amount = sheetCell(r, headerIndex, "Amount", 2)?.toDoubleOrNull() ?: 0.0,
                                    note = sheetCell(r, headerIndex, "Note", 3) ?: "",
                                    timestamp = timestampMs,
                                    deadline = deadlineMs
                                )
                            )
                        }
                    }
                    "Loan Payments" -> {
                        val hasEpochCol = hasHeader(headerIndex, "Timestamp (Epoch ms)")
                        if (!hasEpochCol) isLossy = true
                        val loansById = loans.associateBy { it.id }
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val lpId = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                ?: java.util.UUID.randomUUID().toString()
                            val loanId = sheetCell(r, headerIndex, "Loan ID", 1)?.trim() ?: ""
                            if (loanId.isBlank() || (loans.isNotEmpty() && !loansById.containsKey(loanId))) {
                                isLossy = true
                                ambiguousMatchCount++
                                warnings.add(
                                    BackupImportWarning(
                                        sheet = sheetName,
                                        rowId = lpId,
                                        message = "Unknown loan ID '$loanId' skipped",
                                        isAmbiguous = true
                                    )
                                )
                                continue
                            }
                            val timestampMs = sheetCell(r, headerIndex, "Timestamp (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Timestamp", 4))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            loanPayments.add(
                                LoanPayment(
                                    id = lpId,
                                    loanId = loanId,
                                    amount = safeBackupDouble(sheetCell(r, headerIndex, "Amount Paid", 2)),
                                    note = sheetCell(r, headerIndex, "Note", 3)?.takeIf { it.isNotBlank() && it != "-" },
                                    timestamp = timestampMs
                                )
                            )
                        }
                    }
                    "Pending SMS Queue" -> {
                        val hasEpochCol = hasHeader(headerIndex, "Timestamp (Epoch ms)")
                        if (!hasEpochCol) isLossy = true
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val timestampMs = sheetCell(r, headerIndex, "Timestamp (Epoch ms)")?.toLongOrNull()
                                ?: parseLegacyDateMs(sheetCell(r, headerIndex, "Received At", 5))
                                ?: run {
                                    isLossy = true
                                    System.currentTimeMillis()
                                }
                            pendingTransactions.add(
                                PendingTransaction(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    sender = sheetCell(r, headerIndex, "Sender", 1) ?: "",
                                    amount = safeBackupDouble(sheetCell(r, headerIndex, "Amount", 2)),
                                    merchant = sheetCell(r, headerIndex, "Extracted Merchant", 3) ?: "",
                                    raw_sms_body = sheetCell(r, headerIndex, "Raw SMS Body", 4) ?: "",
                                    timestamp = timestampMs
                                )
                            )
                        }
                    }
                    "Assets" -> {
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val assetType = try {
                                AssetType.valueOf(sheetCell(r, headerIndex, "Type", 1) ?: "GOLD")
                            } catch (_: Exception) {
                                AssetType.GOLD
                            }
                            assets.add(
                                AssetEntity(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    type = assetType,
                                    name = sheetCell(r, headerIndex, "Name", 2) ?: "Asset",
                                    weightGrams = safeBackupDouble(sheetCell(r, headerIndex, "Weight (g)", 3)),
                                    purity = sheetCell(r, headerIndex, "Purity", 4)?.ifBlank { "21k" } ?: "21k",
                                    principalAmount = safeBackupDouble(sheetCell(r, headerIndex, "Principal", 5)),
                                    annualRate = safeBackupDouble(sheetCell(r, headerIndex, "Annual Rate", 6)),
                                    purchasePrice = safeBackupDouble(sheetCell(r, headerIndex, "Purchase Price", 7)),
                                    startDate = sheetCell(r, headerIndex, "Start Date (Epoch ms)", 8)?.toLongOrNull()
                                        ?: System.currentTimeMillis(),
                                    maturityDate = sheetCell(r, headerIndex, "Maturity Date (Epoch ms)", 9)?.toLongOrNull()
                                )
                            )
                        }
                    }
                    "Subscriptions" -> {
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            subscriptions.add(
                                SubscriptionEntity(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    name = sheetCell(r, headerIndex, "Name", 1) ?: "Subscription",
                                    amount = safeBackupDouble(sheetCell(r, headerIndex, "Amount", 2)),
                                    currency = sheetCell(r, headerIndex, "Currency", 3)?.ifBlank { "EGP" } ?: "EGP",
                                    billingCycle = sheetCell(r, headerIndex, "Billing Cycle", 4)?.ifBlank { "MONTHLY" } ?: "MONTHLY",
                                    nextRenewalDate = sheetCell(r, headerIndex, "Next Renewal (Epoch ms)", 5)?.toLongOrNull()
                                        ?: System.currentTimeMillis(),
                                    accountId = sheetCell(r, headerIndex, "Account ID", 6) ?: "",
                                    autoDebit = sheetCell(r, headerIndex, "Auto Debit", 7)?.equals("Yes", ignoreCase = true) == true,
                                    isActive = sheetCell(r, headerIndex, "Active", 8)?.equals("No", ignoreCase = true) != true,
                                    category = sheetCell(r, headerIndex, "Category", 9)?.ifBlank { "subscriptions" } ?: "subscriptions",
                                    status = sheetCell(r, headerIndex, "Status", 10)?.ifBlank { "ACTIVE" } ?: "ACTIVE",
                                    trialDays = sheetCell(r, headerIndex, "Trial Days", 11)?.toIntOrNull() ?: 0,
                                    logoUrl = sheetCell(r, headerIndex, "Logo URL", 12)?.takeIf { it.isNotBlank() }
                                )
                            )
                        }
                    }
                    "Journal Entries" -> {
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val jType = try {
                                JournalType.valueOf(sheetCell(r, headerIndex, "Type", 3) ?: "EXPENSE")
                            } catch (_: Exception) {
                                JournalType.EXPENSE
                            }
                            journalEntries.add(
                                JournalEntryEntity(
                                    id = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                        ?: java.util.UUID.randomUUID().toString(),
                                    date = sheetCell(r, headerIndex, "Date (Epoch ms)", 1)?.toLongOrNull()
                                        ?: System.currentTimeMillis(),
                                    description = sheetCell(r, headerIndex, "Description", 2) ?: "",
                                    type = jType
                                )
                            )
                        }
                    }
                    "Postings" -> {
                        val journalsById = journalEntries.associateBy { it.id }
                        for (r in dataRows) {
                            if (r.isEmpty() || r.all { it.isBlank() }) continue
                            val pId = sheetCell(r, headerIndex, "ID", 0)?.takeIf { it.isNotBlank() }
                                ?: java.util.UUID.randomUUID().toString()
                            val jId = sheetCell(r, headerIndex, "Journal Entry ID", 1)?.trim() ?: ""
                            if (jId.isBlank() || (journalEntries.isNotEmpty() && !journalsById.containsKey(jId))) {
                                isLossy = true
                                ambiguousMatchCount++
                                warnings.add(
                                    BackupImportWarning(
                                        sheet = sheetName,
                                        rowId = pId,
                                        message = "Unknown journal ID '$jId' skipped",
                                        isAmbiguous = true
                                    )
                                )
                                continue
                            }
                            postings.add(
                                PostingEntity(
                                    id = pId,
                                    journalEntryId = jId,
                                    accountId = sheetCell(r, headerIndex, "Account ID", 2) ?: "",
                                    amount = safeBackupDouble(sheetCell(r, headerIndex, "Amount", 3)),
                                    isDebit = sheetCell(r, headerIndex, "Is Debit", 4)?.equals("No", ignoreCase = true) != true
                                )
                            )
                        }
                    }
                    "Streak Dates" -> {
                        for (r in dataRows) {
                            val d = sheetCell(r, headerIndex, "Date", 0)?.trim()
                            if (!d.isNullOrBlank()) streakDates.add(d)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback gracefully
        }

        return FullBackupData(
            goals = goals,
            transactions = transactions,
            loans = loans,
            loanPayments = loanPayments,
            accounts = accounts,
            accountTransactions = accountTransactions,
            pendingTransactions = pendingTransactions,
            streakDates = streakDates,
            assets = assets,
            subscriptions = subscriptions,
            journalEntries = journalEntries,
            postings = postings,
            isLossy = isLossy,
            warnings = warnings,
            ambiguousMatchCount = ambiguousMatchCount
        )
    }

    fun parseBackupFile(content: String, format: String): FullBackupData {
        val trimmed = content.trim()
        return when {
            trimmed.startsWith("{") || format.equals("JSON", ignoreCase = true) -> {
                parseFullJson(trimmed)
            }
            trimmed.contains("<Workbook") || format.equals("EXCEL", ignoreCase = true) -> {
                val excelData = parseFullExcelXml(trimmed)
                val hasExcelData = excelData.accounts.isNotEmpty() ||
                    excelData.goals.isNotEmpty() ||
                    excelData.loans.isNotEmpty() ||
                    excelData.transactions.isNotEmpty() ||
                    excelData.loanPayments.isNotEmpty() ||
                    excelData.accountTransactions.isNotEmpty() ||
                    excelData.pendingTransactions.isNotEmpty() ||
                    excelData.assets.isNotEmpty() ||
                    excelData.subscriptions.isNotEmpty() ||
                    excelData.journalEntries.isNotEmpty() ||
                    excelData.postings.isNotEmpty() ||
                    excelData.streakDates.isNotEmpty() ||
                    excelData.warnings.isNotEmpty()
                if (hasExcelData) {
                    excelData
                } else {
                    parseFullCsv(trimmed)
                }
            }
            else -> {
                parseFullCsv(trimmed)
            }
        }
    }
}

data class BackupImportWarning(
    val sheet: String,
    val rowId: String,
    val message: String,
    val isAmbiguous: Boolean = false
)

data class FullBackupData(
    val goals: List<Goal>,
    val transactions: List<Transaction>,
    val loans: List<Loan>,
    val loanPayments: List<LoanPayment> = emptyList(),
    val accounts: List<Account>,
    val accountTransactions: List<AccountTransaction>,
    val pendingTransactions: List<PendingTransaction>,
    val streakDates: Set<String>,
    val assets: List<AssetEntity> = emptyList(),
    val subscriptions: List<SubscriptionEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val postings: List<PostingEntity> = emptyList(),
    val isLossy: Boolean = false,
    val warnings: List<BackupImportWarning> = emptyList(),
    val ambiguousMatchCount: Int = 0
)

data class BackupExportOptions(
    val includePending: Boolean = true,
    val includeBalances: Boolean = true,
    val includeGoals: Boolean = true
)

internal fun applyExportFilters(
    backup: FullBackupData,
    options: BackupExportOptions
): FullBackupData = backup.copy(
    goals = if (options.includeGoals) backup.goals else emptyList(),
    transactions = if (options.includeGoals) backup.transactions else emptyList(),
    accounts = if (options.includeBalances) backup.accounts else emptyList(),
    accountTransactions = if (options.includeBalances) backup.accountTransactions else emptyList(),
    assets = if (options.includeBalances) backup.assets else emptyList(),
    subscriptions = if (options.includeBalances) backup.subscriptions else emptyList(),
    journalEntries = if (options.includeBalances) backup.journalEntries else emptyList(),
    postings = if (options.includeBalances) backup.postings else emptyList(),
    pendingTransactions = if (options.includePending) backup.pendingTransactions else emptyList()
)

internal fun applyJsonExportFilters(
    backup: BackupData,
    options: BackupExportOptions
): BackupData = backup.copy(
    goals = if (options.includeGoals) backup.goals else emptyList(),
    transactions = if (options.includeGoals) backup.transactions else emptyList(),
    accounts = if (options.includeBalances) backup.accounts else emptyList(),
    accountTransactions = if (options.includeBalances) backup.accountTransactions else emptyList(),
    assets = if (options.includeBalances) backup.assets else emptyList(),
    subscriptions = if (options.includeBalances) backup.subscriptions else emptyList(),
    journalEntries = if (options.includeBalances) backup.journalEntries else emptyList(),
    postings = if (options.includeBalances) backup.postings else emptyList(),
    pendingTransactions = if (options.includePending) backup.pendingTransactions else emptyList()
)
