package com.oryno.piggy_ledger.fuzz

import com.oryno.piggy_ledger.data.AssetEntity
import com.oryno.piggy_ledger.data.AssetType
import com.oryno.piggy_ledger.data.LiveMarketRatesEntity
import com.oryno.piggy_ledger.data.LoanAccountLedgerHelper
import com.oryno.piggy_ledger.data.LoanType
import com.oryno.piggy_ledger.domain.usecase.CalculatePortfolioValueUseCase
import com.oryno.piggy_ledger.service.SmsActionType
import com.oryno.piggy_ledger.service.SmsParser
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.availableCurrencies
import com.oryno.piggy_ledger.ui.inferCurrencyFromPendingBody
import com.oryno.piggy_ledger.ui.parseAccountDecimalInput
import com.oryno.piggy_ledger.ui.sanitizeAccountDecimalInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

/**
 * Seeded JVM property/fuzz test suite targeting a 500K-case budget
 * (5 property tests * FUZZ_ITERATIONS, default 100_000 each = 500_000 total cases).
 *
 * Override iteration count per property via `FUZZ_ITERATIONS` env var
 * or `-Dfuzz.iterations=<n>` JVM system property.
 */
class FinancialPropertyFuzzTest {

    private companion object {
        private const val BASE_SEED = 0x5016670L
        private const val DEFAULT_ITERATIONS = 100_000

        private val CURRENCY_CODES_CONVERTIBLE = listOf(
            "USD", "EUR", "GBP", "JPY", "CNY", "CAD", "AUD", "CHF", "INR", "BRL",
            "RUB", "KRW", "SGD", "HKD", "NZD", "MXN", "TRY", "ZAR", "SEK", "NOK",
            "DKK", "PLN", "EGP", "SAR", "AED", "KWD", "QAR", "BHD", "OMR", "JOD",
            "IQD", "LBP", "MAD", "DZD", "TND", "LYD", "SDG", "ILS", "PKR", "BDT",
            "IDR", "MYR", "PHP", "THB", "VND", "NGN", "KES", "GHS"
        )

        private val SMS_CURRENCY_TOKENS = listOf(
            "EGP" to "EGP",
            "LE" to "EGP",
            "L.E." to "EGP",
            "ج.م" to "EGP",
            "جنيه" to "EGP",
            "USD" to "USD",
            "$" to "USD",
            "EUR" to "EUR",
            "€" to "EUR",
            "GBP" to "GBP",
            "£" to "GBP",
            "SAR" to "SAR",
            "ريال" to "SAR",
            "AED" to "AED",
            "درهم" to "AED",
            "KWD" to "KWD",
            "QAR" to "QAR"
        )

        private val ARABIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

        private val FUZZ_TOKENS = listOf(
            "CIB", "NBE", "Banque Misr", "QNB", "Vodafone Cash", "Orange Cash", "e& Cash",
            "InstaPay", "Telda", "Fawry", "ATM", "POS", "EGP", "LE", "L.E.", "USD", "EUR",
            "SAR", "AED", "ج.م", "جنيه", "ريال", "درهم", "تم خصم", "تم استلام", "شراء",
            "سحب", "تحويل", "استرداد", "رصيدك", "مبلغ", "بقيمة", "من", "إلى", "لدى",
            "paid", "spent", "charged", "purchase", "received", "credited", "debited",
            "refund", "refunded", "reversal", "transfer", "withdrawn", "balance", "ref:",
            "at Spinneys", "at Carrefour", "on 27/12/2026", "01012345678", "1234", "999999999.99",
            "1,234.56", "١٬٢٣٤٫٥٠", "٢٥٠,٠٠", "1.500,75", "0.00", "-10.00", "NaN", "Infinity",
            "\u200F", "\u200E", "\u202B", "\u202C", "\u2066", "\u2069", "\u061C", "\u00A0",
            "", " ", "\n", "\t", "///", "(((", ")))", "***", "...", ",,,", "،،،", "٫٫", "--"
        )

        private val GOLD_PURITIES = listOf("24k", "22k", "21k", "18k", "14k", "9k", "24", "21", "18", "16k", "unknown")
        private val SILVER_PURITIES = listOf("999", "925", "900", "800")

        fun resolveIterations(): Int {
            val raw = System.getenv("FUZZ_ITERATIONS")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: System.getProperty("fuzz.iterations")?.trim()?.takeIf { it.isNotEmpty() }
            val parsed = raw?.toIntOrNull()
            return if (parsed != null && parsed > 0) parsed else DEFAULT_ITERATIONS
        }

        fun toArabicIndicDigits(value: String): String {
            val sb = StringBuilder(value.length)
            for (ch in value) {
                when {
                    ch in '0'..'9' -> sb.append(ARABIC_DIGITS[ch - '0'])
                    ch == '.' -> sb.append('٫')
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }
    }

    @Test
    fun fuzzEgyptianBankAndWalletSmsParser_neverCrashesAndPreservesInvariants() {
        val iterations = resolveIterations()
        val rng = Random(BASE_SEED + 1L)
        val merchants = listOf("Spinneys", "Carrefour", "Talabat", "Uber", "Amazon EG", "Ahmed Ali", "محمد علي")
        val senders = listOf("CIB", "NBE", "VF-Cash", "OrangeCash", "InstaPay", "QNB", "Telda", "BM")

        for (i in 0 until iterations) {
            val mode = i % 4
            when (mode) {
                0 -> {
                    // Valid English Egyptian bank / wallet purchase or transfer
                    val cents = rng.nextInt(1, 50_000_000) // 0.01 .. 500,000.00
                    val expectedAmount = cents / 100.0
                    val formatted = String.format(Locale.US, "%.2f", expectedAmount)
                    val formattedWithCommas = String.format(Locale.US, "%,.2f", expectedAmount)
                    val (curToken, expectedCur) = SMS_CURRENCY_TOKENS[rng.nextInt(SMS_CURRENCY_TOKENS.size)]
                    val sender = senders[rng.nextInt(senders.size)]
                    val merchant = merchants[rng.nextInt(merchants.size)]
                    val useComma = rng.nextBoolean()
                    val amtText = if (useComma) formattedWithCommas else formatted
                    val sms = if (rng.nextBoolean()) {
                        "$sender: You paid $curToken $amtText at $merchant on 27/12/2026. Available balance: $curToken 12,345.00"
                    } else {
                        "$sender: Purchase of $amtText $curToken at $merchant. Balance: 9,876.50 $curToken"
                    }

                    val parsed = SmsParser.parse(sms)
                    assertTrue("iter=$i invalid amount for '$sms': ${parsed.amount}", parsed.amount.isFinite() && parsed.amount >= 0.0)
                    assertTrue("iter=$i blank merchant for '$sms'", parsed.merchant.isNotBlank())
                    assertEquals("iter=$i amount mismatch for '$sms'", expectedAmount, parsed.amount, 0.02)
                    assertEquals("iter=$i currency mismatch for '$sms'", expectedCur, inferCurrencyFromPendingBody(sms))
                }

                1 -> {
                    // Arabic / RTL numerals & Egyptian wallet / InstaPay templates
                    val whole = rng.nextInt(1, 250_000)
                    val frac = rng.nextInt(0, 100)
                    val expectedAmount = whole + (frac / 100.0)
                    val ascii = String.format(Locale.US, "%d.%02d", whole, frac)
                    val numStr = if (rng.nextBoolean()) toArabicIndicDigits(ascii) else ascii
                    val isRefund = rng.nextInt(5) == 0
                    val bidiPrefix = if (rng.nextBoolean()) "\u200F" else "\u202B"
                    val bidiSuffix = if (rng.nextBoolean()) "\u202C" else ""
                    val sms = when {
                        isRefund -> "${bidiPrefix}تم استرداد مبلغ $numStr جنيه إلى حسابك$bidiSuffix"
                        rng.nextBoolean() -> "${bidiPrefix}تم خصم مبلغ $numStr ج.م لدى كارفور يوم 27/12/2026 رصيدك المتاح 5000 ج.م$bidiSuffix"
                        else -> "${bidiPrefix}لقد استقبلت تحويل لحظي بمبلغ $numStr جنيه من محمد احمد رقم العملية TXN123456$bidiSuffix"
                    }

                    val parsed = SmsParser.parse(sms)
                    assertTrue("iter=$i Arabic amount invalid for '$sms': ${parsed.amount}", parsed.amount.isFinite() && parsed.amount >= 0.0)
                    assertTrue("iter=$i Arabic merchant blank for '$sms'", parsed.merchant.isNotBlank())
                    assertEquals("iter=$i Arabic amount mismatch for '$sms'", expectedAmount, parsed.amount, 0.02)
                    if (isRefund) {
                        assertEquals("iter=$i refund actionType for '$sms'", SmsActionType.DEPOSIT, parsed.actionType)
                        assertTrue("iter=$i refund isIncome for '$sms'", parsed.isIncome)
                    }
                }

                2 -> {
                    // Arbitrary malformed / concatenated / truncated token salad
                    val count = rng.nextInt(0, 14)
                    val sb = StringBuilder()
                    repeat(count) {
                        sb.append(FUZZ_TOKENS[rng.nextInt(FUZZ_TOKENS.size)])
                        if (rng.nextBoolean()) sb.append(' ')
                    }
                    val raw = sb.toString()
                    val truncated = if (raw.isNotEmpty() && rng.nextBoolean()) {
                        raw.substring(0, rng.nextInt(0, raw.length + 1))
                    } else {
                        raw
                    }
                    val parsed = SmsParser.parse(truncated)
                    assertTrue("iter=$i malformed amount not finite: ${parsed.amount} for '$truncated'", parsed.amount.isFinite())
                    assertTrue("iter=$i malformed amount negative: ${parsed.amount} for '$truncated'", parsed.amount >= 0.0)
                    assertNotNull("iter=$i merchant null", parsed.merchant)
                    assertTrue("iter=$i merchant blank for '$truncated'", parsed.merchant.isNotBlank())
                }

                else -> {
                    // Phone-number trap & random Unicode/ASCII stress
                    val len = rng.nextInt(0, 64)
                    val chars = CharArray(len) {
                        when (rng.nextInt(6)) {
                            0 -> ('0' + rng.nextInt(10))
                            1 -> ARABIC_DIGITS[rng.nextInt(10)]
                            2 -> ".,،٬٫:/\\-+*EGP$€£ ".random(rng)
                            3 -> ('\u0621' + rng.nextInt(40))
                            4 -> ('a' + rng.nextInt(26))
                            else -> listOf('\u200E', '\u200F', '\u202A', '\u202C', '\u00A0', '\n', '\r', '\t')[rng.nextInt(8)]
                        }
                    }
                    val fuzz = if (rng.nextInt(4) == 0) {
                        "Call 010${rng.nextInt(10_000_000, 99_999_999)} for info"
                    } else {
                        String(chars)
                    }
                    val parsed = SmsParser.parse(fuzz)
                    assertTrue("iter=$i fuzz amount invalid: ${parsed.amount}", parsed.amount.isFinite() && parsed.amount >= 0.0)
                    assertTrue("iter=$i fuzz merchant blank", parsed.merchant.isNotBlank())
                    val inferred = inferCurrencyFromPendingBody(fuzz, fallbackCurrency = "EGP")
                    assertTrue("iter=$i blank inferred currency", inferred.isNotBlank())
                }
            }
        }
    }

    @Test
    fun fuzzMultiCurrencyFxAndRounding_preservesInvariants() {
        val iterations = resolveIterations()
        val rng = Random(BASE_SEED + 2L)
        val n = CURRENCY_CODES_CONVERTIBLE.size

        // Explicit edge checks once
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { bad ->
            assertNull("Non-finite $bad must return null", CurrencyConverter.convert(bad, "USD", "EGP"))
        }
        assertNull(CurrencyConverter.convert(100.0, "ZZZ", "USD"))
        assertNull(CurrencyConverter.convert(100.0, "USD", ""))
        assertTrue(availableCurrencies.isNotEmpty())

        for (i in 0 until iterations) {
            val from = CURRENCY_CODES_CONVERTIBLE[rng.nextInt(n)]
            val mid = CURRENCY_CODES_CONVERTIBLE[rng.nextInt(n)]
            val to = CURRENCY_CODES_CONVERTIBLE[rng.nextInt(n)]

            if (i % 20 == 0) {
                assertEquals(0.0, CurrencyConverter.convert(0.0, from, to)!!, 0.0)
                continue
            }

            // Span tiny cents to large institutional amounts (0.01 .. 10,000,000)
            val exp = rng.nextDouble(-2.0, 7.0)
            val mag = 10.0.pow(exp)
            val amount = if (rng.nextInt(5) == 0) -mag else mag

            // Identity
            assertEquals("iter=$i identity $from", amount, CurrencyConverter.convert(amount, from, from)!!, 0.0)

            // Sign preservation & finiteness
            val converted = CurrencyConverter.convert(amount, from, to)
            assertNotNull("iter=$i null for $from->$to amount=$amount", converted)
            converted!!
            assertTrue("iter=$i non-finite $from->$to amount=$amount", converted.isFinite())
            if (amount > 0.0) assertTrue("iter=$i sign lost >0", converted > 0.0)
            if (amount < 0.0) assertTrue("iter=$i sign lost <0", converted < 0.0)

            // Round-trip invariant: a -> b -> a == a
            val roundTrip = CurrencyConverter.convert(converted, to, from)!!
            val relErrRoundTrip = abs(roundTrip - amount) / abs(amount)
            assertTrue(
                "iter=$i round-trip error $relErrRoundTrip for $amount $from->$to->$from",
                relErrRoundTrip < 1e-9
            )

            // Transitivity invariant: a -> mid -> to == a -> to
            val leg1 = CurrencyConverter.convert(amount, from, mid)!!
            val leg2 = CurrencyConverter.convert(leg1, mid, to)!!
            val relErrTrans = abs(leg2 - converted) / abs(converted)
            assertTrue(
                "iter=$i transitivity error $relErrTrans for $amount $from->$mid->$to",
                relErrTrans < 1e-9
            )

            // HALF_UP cent-rounding idempotence
            val rounded1 = BigDecimal.valueOf(abs(converted)).setScale(2, RoundingMode.HALF_UP)
            val rounded2 = rounded1.setScale(2, RoundingMode.HALF_UP)
            assertEquals("iter=$i rounding not idempotent", rounded1, rounded2)
            assertTrue("iter=$i rounded negative", rounded1.signum() >= 0)
        }
    }

    @Test
    fun fuzzGoldAndSilverGramValuationAndCertificates_preservesInvariants() {
        val iterations = resolveIterations()
        val rng = Random(BASE_SEED + 3L)
        val useCase = CalculatePortfolioValueUseCase()
        val dayMs = 86_400_000L

        for (i in 0 until iterations) {
            val g24 = rng.nextDouble(10.0, 15_000.0)
            val g21 = g24 * (21.0 / 24.0)
            val g18 = g24 * (18.0 / 24.0)
            val s999 = rng.nextDouble(1.0, 500.0)
            val s925 = s999 * 0.925
            val s900 = s999 * 0.900
            val ratesAvailable = rng.nextInt(10) != 0

            val rates = LiveMarketRatesEntity(
                gold24k = if (ratesAvailable) g24 else 0.0,
                gold21k = if (ratesAvailable) g21 else 0.0,
                gold18k = if (ratesAvailable) g18 else 0.0,
                silver999 = if (ratesAvailable) s999 else 0.0,
                silver925 = if (ratesAvailable) s925 else 0.0,
                silver900 = if (ratesAvailable) s900 else 0.0,
                currency = if (ratesAvailable) "EGP" else "",
                countryCode = "eg",
                lastUpdated = 1_700_000_000_000L
            )

            val goldGrams = when (i % 17) {
                0 -> 0.0
                1 -> -rng.nextDouble(0.1, 100.0)
                2 -> Double.NaN
                3 -> Double.POSITIVE_INFINITY
                else -> rng.nextDouble(0.01, 5_000.0)
            }
            val silverGrams = if (i % 13 == 0) 0.0 else rng.nextDouble(0.01, 10_000.0)
            val goldPurity = GOLD_PURITIES[rng.nextInt(GOLD_PURITIES.size)]
            val silverPurity = SILVER_PURITIES[rng.nextInt(SILVER_PURITIES.size)]

            val startDate = 1_700_000_000_000L
            val maturityDays = rng.nextInt(30, 1825)
            val maturityDate = startDate + maturityDays * dayMs
            val nowOffsetDays = rng.nextInt(-30, maturityDays + 180)
            val nowDate = startDate + nowOffsetDays * dayMs
            val principal = rng.nextDouble(100.0, 2_000_000.0)
            val annualRate = rng.nextDouble(0.0, 35.0)

            val goldAsset = AssetEntity(
                id = "g-$i",
                type = AssetType.GOLD,
                name = "Gold",
                weightGrams = goldGrams,
                purity = goldPurity
            )
            val silverAsset = AssetEntity(
                id = "s-$i",
                type = AssetType.SILVER,
                name = "Silver",
                weightGrams = silverGrams,
                purity = silverPurity
            )
            val deletedGold = goldAsset.copy(id = "del-$i", is_deleted = true, weightGrams = 999.0)
            val certAsset = AssetEntity(
                id = "c-$i",
                type = AssetType.CERTIFICATE,
                name = "CD",
                principalAmount = principal,
                annualRate = annualRate,
                startDate = startDate,
                maturityDate = maturityDate
            )

            val valuation = useCase(listOf(goldAsset, silverAsset, deletedGold, certAsset), rates, nowDate)

            // Deleted asset must never be included
            assertNull("iter=$i deleted asset leaked", valuation.assetValuations[deletedGold.id])

            // Total invariants
            assertTrue("iter=$i total not finite", valuation.totalValue.isFinite())
            assertTrue("iter=$i gold negative", valuation.goldValue >= 0.0)
            assertTrue("iter=$i silver negative", valuation.silverValue >= 0.0)
            assertTrue("iter=$i cert negative", valuation.certificateValue >= 0.0)
            val sumByType = valuation.goldValue + valuation.silverValue + valuation.certificateValue
            assertEquals("iter=$i type sum mismatch", sumByType, valuation.totalValue, 1e-6)
            assertEquals("iter=$i map sum mismatch", valuation.assetValuations.values.sum(), valuation.totalValue, 1e-6)

            if (!ratesAvailable) {
                assertEquals("iter=$i offline gold must be 0", 0.0, valuation.goldValue, 0.0)
                assertEquals("iter=$i offline silver must be 0", 0.0, valuation.silverValue, 0.0)
                assertTrue("iter=$i offline flag missing", valuation.hasUnavailableRates)
            } else {
                // Invalid weights must evaluate to 0.0
                if (!goldGrams.isFinite() || goldGrams <= 0.0) {
                    assertEquals("iter=$i invalid gold grams ($goldGrams)", 0.0, valuation.goldValue, 0.0)
                } else {
                    // Linearity invariant on gold 2x grams (checked periodically to stay well within budget)
                    if (i % 5 == 0) {
                        val doubled = useCase(listOf(goldAsset.copy(id = "g2-$i", weightGrams = goldGrams * 2.0)), rates, nowDate)
                        assertEquals("iter=$i gold linearity", valuation.goldValue * 2.0, doubled.goldValue, 1e-6 + valuation.goldValue * 1e-12)
                    }
                }

                // Karat ordering invariant: 24k >= 22k >= 21k >= 18k >= 14k >= 9k
                if (i % 10 == 0) {
                    val unitGrams = 10.0
                    val k24 = useCase(listOf(AssetEntity(id = "k24", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "24k")), rates, nowDate).goldValue
                    val k22 = useCase(listOf(AssetEntity(id = "k22", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "22k")), rates, nowDate).goldValue
                    val k21 = useCase(listOf(AssetEntity(id = "k21", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "21k")), rates, nowDate).goldValue
                    val k18 = useCase(listOf(AssetEntity(id = "k18", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "18k")), rates, nowDate).goldValue
                    val k14 = useCase(listOf(AssetEntity(id = "k14", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "14k")), rates, nowDate).goldValue
                    val k9 = useCase(listOf(AssetEntity(id = "k9", type = AssetType.GOLD, name = "g", weightGrams = unitGrams, purity = "9k")), rates, nowDate).goldValue
                    assertTrue("iter=$i karat ordering", k24 + 1e-9 >= k22 && k22 + 1e-9 >= k21 && k21 + 1e-9 >= k18 && k18 + 1e-9 >= k14 && k14 + 1e-9 >= k9)

                    val p999 = useCase(listOf(AssetEntity(id = "p999", type = AssetType.SILVER, name = "s", weightGrams = unitGrams, purity = "999")), rates, nowDate).silverValue
                    val p925 = useCase(listOf(AssetEntity(id = "p925", type = AssetType.SILVER, name = "s", weightGrams = unitGrams, purity = "925")), rates, nowDate).silverValue
                    val p900 = useCase(listOf(AssetEntity(id = "p900", type = AssetType.SILVER, name = "s", weightGrams = unitGrams, purity = "900")), rates, nowDate).silverValue
                    assertTrue("iter=$i silver ordering", p999 + 1e-9 >= p925 && p925 + 1e-9 >= p900)
                }
            }

            // Certificate bounds: principal <= value <= principal at maturity
            assertTrue("iter=$i cert below principal", valuation.certificateValue + 1e-9 >= principal)
            if (nowDate <= startDate) {
                assertEquals("iter=$i cert before startDate", principal, valuation.certificateValue, 1e-9)
            }
            if (nowDate >= maturityDate && i % 10 == 0) {
                val atMaturity = useCase(listOf(certAsset), rates, maturityDate).certificateValue
                assertEquals("iter=$i cert did not cap at maturity", atMaturity, valuation.certificateValue, 1e-9)
            }
        }
    }

    @Test
    fun fuzzDebtAndLoanAmortization_preservesLedgerAndScheduleInvariants() {
        val iterations = resolveIterations()
        val rng = Random(BASE_SEED + 4L)

        // Non-finite guards
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0).forEach { bad ->
            assertEquals(0.0, LoanAccountLedgerHelper.computeLoanCreationSignedAmount(LoanType.LENT, bad), 0.0)
            assertEquals(0.0, LoanAccountLedgerHelper.computeLoanCreationSignedAmount(LoanType.BORROWED, bad), 0.0)
            assertEquals(0.0, LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(LoanType.LENT, bad), 0.0)
            assertEquals(0.0, LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(LoanType.BORROWED, bad), 0.0)
        }

        for (i in 0 until iterations) {
            val principal = rng.nextDouble(1.0, 500_000.0)
            val startingBalance = rng.nextDouble(-50_000.0, 1_000_000.0)
            val type = if (rng.nextBoolean()) LoanType.LENT else LoanType.BORROWED

            // Signed ledger invariants
            val createSigned = LoanAccountLedgerHelper.computeLoanCreationSignedAmount(type, principal)
            val createSignedNeg = LoanAccountLedgerHelper.computeLoanCreationSignedAmount(type, -principal)
            assertEquals("iter=$i symmetry create", createSigned, createSignedNeg, 0.0)
            assertEquals("iter=$i magnitude create", principal, abs(createSigned), 1e-9)

            val paySigned = LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(type, principal)
            assertEquals("iter=$i opposite create/pay signs", -createSigned, paySigned, 0.0)

            // Mirror PiggyLedgerDao partial payoff + final payoff + full reversal invariant
            var balance = startingBalance + createSigned
            var totalPaid = 0.0
            var isPaidOff = false
            val deltas = mutableListOf(createSigned)
            val installments = rng.nextInt(1, 7)

            for (step in 0 until installments) {
                if (isPaidOff) break
                val remaining = (principal - totalPaid).coerceAtLeast(0.0)
                val payment = if (step == installments - 1) {
                    remaining // Final payoff clears remaining balance
                } else {
                    rng.nextDouble(0.01, remaining + 0.01).coerceAtMost(remaining)
                }
                val signedPay = LoanAccountLedgerHelper.computeLoanPaymentSignedAmount(type, payment)
                balance += signedPay
                deltas.add(signedPay)
                totalPaid += payment
                if (totalPaid >= principal - 0.0001) {
                    isPaidOff = true
                }
                assertTrue("iter=$i remaining negative", principal - totalPaid >= -1e-6)
            }
            assertTrue("iter=$i final payoff must mark paid off", isPaidOff)
            assertEquals("iter=$i net loan balance delta should be ~0", startingBalance, balance, 1e-6 + abs(principal) * 1e-11)

            // Reversing every delta must restore original account balance
            var reversed = balance
            for (d in deltas.asReversed()) reversed -= d
            assertEquals("iter=$i reversal failed", startingBalance, reversed, 1e-6 + abs(startingBalance) * 1e-11)

            // Standard reducing-balance amortization invariant (executed on 10% of cases to keep runtime snappy)
            if (i % 10 == 0) {
                val periods = rng.nextInt(2, 61)
                val annualRatePct = if (rng.nextInt(6) == 0) 0.0 else rng.nextDouble(0.5, 42.0)
                val periodicRate = (annualRatePct / 100.0) / 12.0
                val pmt = if (periodicRate == 0.0) {
                    principal / periods
                } else {
                    val factor = (1.0 + periodicRate).pow(periods)
                    principal * (periodicRate * factor) / (factor - 1.0)
                }
                assertTrue("iter=$i pmt finite & positive", pmt.isFinite() && pmt > 0.0)

                var rem = principal
                var totalInterest = 0.0
                var totalPaidSched = 0.0
                for (p in 1..periods) {
                    val interest = rem * periodicRate
                    val principalPart = if (p == periods) rem else (pmt - interest)
                    val paymentApplied = principalPart + interest
                    assertTrue("iter=$i principalPart must be positive", principalPart > -1e-9)
                    rem -= principalPart
                    totalInterest += interest
                    totalPaidSched += paymentApplied
                }
                assertEquals("iter=$i amort final balance not zero", 0.0, rem, 1e-5 + principal * 1e-10)
                assertEquals("iter=$i totalPaid != principal + interest", principal + totalInterest, totalPaidSched, 1e-5 + principal * 1e-10)
                if (annualRatePct == 0.0) {
                    assertEquals("iter=$i zero APR interest must be 0", 0.0, totalInterest, 1e-9)
                }
            }
        }
    }

    @Test
    fun fuzzAccountDecimalSanitizerAndParser_neverCrashesAndProducesFiniteValues() {
        val iterations = resolveIterations()
        val rng = Random(BASE_SEED + 5L)
        val alphabet = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            '٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩',
            '.', '٫', ',', '٬', '،', '-', ' ', '\u00A0', 'a', 'E', 'G', 'P', '$'
        )

        for (i in 0 until iterations) {
            val len = rng.nextInt(0, 28)
            val raw = String(CharArray(len) { alphabet[rng.nextInt(alphabet.size)] })
            val allowNegative = rng.nextBoolean()

            val sanitized = sanitizeAccountDecimalInput(raw, allowNegative = allowNegative)
            assertTrue("iter=$i >1 dot in '$sanitized' from '$raw'", sanitized.count { it == '.' } <= 1)
            if (!allowNegative) {
                assertFalse("iter=$i unexpected '-' in '$sanitized'", sanitized.contains('-'))
            } else if (sanitized.contains('-')) {
                assertEquals("iter=$i '-' must only be leading in '$sanitized'", 0, sanitized.indexOf('-'))
                assertEquals("iter=$i multiple '-' in '$sanitized'", 1, sanitized.count { it == '-' })
            }

            val parsedSanitized = parseAccountDecimalInput(sanitized)
            if (parsedSanitized != null) {
                assertTrue("iter=$i non-finite parsed value for '$sanitized'", parsedSanitized.isFinite())
                if (!allowNegative) {
                    assertTrue("iter=$i negative when disallowed for '$sanitized'", parsedSanitized >= 0.0)
                }
            }

            val parsedRaw = parseAccountDecimalInput(raw)
            if (parsedRaw != null) {
                assertTrue("iter=$i non-finite raw parsed value for '$raw'", parsedRaw.isFinite())
            }
        }
    }
}
