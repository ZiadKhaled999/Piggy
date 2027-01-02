package com.oryno.piggy_ledger

import com.oryno.piggy_ledger.data.CustomCategoryRecord
import com.oryno.piggy_ledger.data.CustomCategoryStorage
import com.oryno.piggy_ledger.service.AiSmsClassifier
import com.oryno.piggy_ledger.service.MerchantCategoryEntry
import com.oryno.piggy_ledger.service.ParsedSms
import com.oryno.piggy_ledger.service.ParserMemoryManager
import com.oryno.piggy_ledger.service.PromoPatternEntry
import com.oryno.piggy_ledger.service.SmsActionType
import com.oryno.piggy_ledger.service.SmsParser
import com.oryno.piggy_ledger.service.SmsPiiRedactor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ParserMemoryAndAiClassifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun piiRedactor_masksCardNumbersPhonesBalancesAndRefs() {
        val raw = "Purchase of EGP 245.50 at STARBUCKS with card ending 8821. " +
            "Available balance EGP 18,400.25. Ref: TXN99881122. Call 01012345678 or visit https://bank.eg/offer"
        val redacted = SmsPiiRedactor.redactForAi(raw)

        assertFalse(redacted.contains("8821"))
        assertFalse(redacted.contains("18,400.25"))
        assertFalse(redacted.contains("TXN99881122"))
        assertFalse(redacted.contains("01012345678"))
        assertFalse(redacted.contains("https://bank.eg/offer"))
        assertTrue(redacted.contains("STARBUCKS"))
        assertTrue(redacted.contains("245.50"))
    }

    @Test
    fun aiClassifierJson_validatesClosedCategoriesAndCustomCategories() {
        val customCats = listOf(
            CustomCategoryRecord(key = "custom_coffee_runs", name = "Coffee Runs", iconName = "LocalCafe"),
            CustomCategoryRecord(key = "custom_pet_care", name = "Pet Care", iconName = "Pets")
        )
        val allowed = AiSmsClassifier.buildAllowedCategoryMap(customCats)
        val baseline = ParsedSms(
            amount = 145.0,
            merchant = "Cilantro",
            date = null,
            isIncome = false,
            actionType = SmsActionType.PURCHASE
        )

        val validCustomJson = """
            ```json
            {
              "is_transaction": true,
              "is_promo": false,
              "direction": "expense",
              "action_type": "PURCHASE",
              "amount": 145.0,
              "clean_merchant": "Cilantro",
              "category_key": "custom_coffee_runs",
              "confidence": 0.92
            }
            ```
        """.trimIndent()
        val parsedCustom = AiSmsClassifier.parseAndValidateJson(validCustomJson, allowed.keys, baseline)
        assertNotNull(parsedCustom)
        assertEquals("custom_coffee_runs", parsedCustom!!.categoryKey)
        assertEquals("Cilantro", parsedCustom.cleanMerchant)
        assertEquals("expense", parsedCustom.direction)
        assertEquals(0.92, parsedCustom.confidence, 0.001)

        val hallucinatedJson = """
            <think>thinking shouldn't leak</think>
            {
              "is_transaction": true,
              "is_promo": false,
              "direction": "expense",
              "action_type": "PURCHASE",
              "amount": null,
              "clean_merchant": "Talabat",
              "category_key": "unicorns_and_rainbows",
              "confidence": 0.85
            }
        """.trimIndent()
        val parsedHallucinated = AiSmsClassifier.parseAndValidateJson(hallucinatedJson, allowed.keys, baseline)
        assertNotNull(parsedHallucinated)
        assertEquals("other", parsedHallucinated!!.categoryKey)
    }

    @Test
    fun promoThirdDiscardRule_promotesOnThirdDiscardAndRevertsOnAcceptWithStrictMilestones() = runBlocking {
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val memoryFile = File(tempFolder.root, "parser_memory.json")
        val manager = ParserMemoryManager(memoryFile) { name, props ->
            events.add(name to props)
        }

        val sender = "BankPromoAlert"
        val promo1 = "Special offer! Get 1000 EGP cashback on card ending 4421. Visit https://bank.eg/win before 12/05/2026"
        val promo2 = "Special offer! Get 2500 EGP cashback on card ending 9912. Visit https://bank.eg/win before 18/06/2026"
        val promo3 = "Special offer! Get 500 EGP cashback on card ending 1100. Visit https://bank.eg/win before 25/07/2026"

        // Duplicate discard must NEVER advance the promo counter or fire telemetry
        val dupResult = manager.recordPendingDiscard(
            senderOrPackage = sender,
            rawBody = promo1,
            sourceChannel = "AUTOMATIC_SMS",
            isDuplicateDiscard = true
        )
        assertNull(dupResult)
        assertEquals(0, events.size)

        // 1st real discard -> learning
        assertNull(manager.recordPendingDiscard(sender, promo1, "AUTOMATIC_SMS", isDuplicateDiscard = false))
        assertFalse(manager.isConfirmedPromo(sender, promo1))
        assertEquals(0, events.size)

        // 2nd real discard -> still learning
        assertNull(manager.recordPendingDiscard(sender, promo2, "AUTOMATIC_SMS", isDuplicateDiscard = false))
        assertFalse(manager.isConfirmedPromo(sender, promo2))
        assertEquals(0, events.size)

        // 3rd real discard -> confirmed_promo + emits exactly 1 Option A milestone event
        val confirmed = manager.recordPendingDiscard(sender, promo3, "AUTOMATIC_SMS", isDuplicateDiscard = false)
        assertNotNull(confirmed)
        assertEquals(PromoPatternEntry.STATUS_CONFIRMED_PROMO, confirmed!!.status)
        assertTrue(manager.isConfirmedPromo(sender, "Special offer! Get 999 EGP cashback on card ending 7777. Visit https://other.link/a before 01/01/2027"))
        assertEquals(1, events.size)
        assertEquals("parser_learning_signal", events[0].first)
        assertEquals("promo_pattern", events[0].second["rule_type"])
        assertEquals("confirmed_promo", events[0].second["rule_status"])
        assertFalse(events[0].second["redacted_template"].toString().contains("4421"))

        // User rescues/accepts one matching item -> demotes back to reverted_real + emits 1 milestone
        manager.recordPendingAccepted(sender, promo3, "AUTOMATIC_SMS")
        assertFalse(manager.isConfirmedPromo(sender, promo3))
        assertEquals(2, events.size)
        assertEquals("reverted_real", events[1].second["rule_status"])

        // Accepting again stays reverted without duplicate PostHog event
        manager.recordPendingAccepted(sender, promo3, "AUTOMATIC_SMS")
        assertEquals(2, events.size)
    }

    @Test
    fun merchantRules_userOverrideBeatsAiAndEmitsOptionAMilestonesOnlyOnChange() = runBlocking {
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val memoryFile = File(tempFolder.root, "parser_memory.json")
        val manager = ParserMemoryManager(memoryFile) { name, props ->
            events.add(name to props)
        }

        // First AI high-confidence classification learns merchant -> emits 1 event
        manager.recordMerchantRule(
            rawMerchant = "POS STARBUCKS CAIRO",
            categoryKey = "dining",
            direction = "expense",
            actionType = "PURCHASE",
            source = MerchantCategoryEntry.SOURCE_AI_HIGH_CONFIDENCE
        )
        assertEquals(1, events.size)
        assertEquals("merchant_category", events[0].second["rule_type"])
        assertEquals("dining", events[0].second["category_key"])

        // Re-hitting same rule does NOT emit duplicate PostHog telemetry
        manager.recordMerchantRule(
            rawMerchant = "POS STARBUCKS CAIRO",
            categoryKey = "dining",
            direction = "expense",
            actionType = "PURCHASE",
            source = MerchantCategoryEntry.SOURCE_AI_HIGH_CONFIDENCE
        )
        assertEquals(1, events.size)

        // User overrides to custom category -> updates cache & emits 1 event with previous_category_key
        manager.recordMerchantRule(
            rawMerchant = "POS STARBUCKS CAIRO",
            categoryKey = "custom_coffee_runs",
            direction = "expense",
            actionType = "MANUAL_CATEGORY",
            source = MerchantCategoryEntry.SOURCE_USER_OVERRIDE,
            previousCategoryKey = "dining"
        )
        assertEquals(2, events.size)
        assertEquals("custom_coffee_runs", events[1].second["category_key"])
        assertEquals("dining", events[1].second["previous_category_key"])
        assertEquals(MerchantCategoryEntry.SOURCE_USER_OVERRIDE, events[1].second["rule_source"])

        // Later AI run must NOT overwrite user_override
        manager.recordMerchantRule(
            rawMerchant = "POS STARBUCKS CAIRO",
            categoryKey = "groceries",
            direction = "expense",
            actionType = "PURCHASE",
            source = MerchantCategoryEntry.SOURCE_AI_HIGH_CONFIDENCE
        )
        val lookedUp = manager.lookupMerchantRule("STARBUCKS CAIRO")
        assertNotNull(lookedUp)
        assertEquals("custom_coffee_runs", lookedUp!!.categoryKey)
        assertEquals(MerchantCategoryEntry.SOURCE_USER_OVERRIDE, lookedUp.source)
        assertEquals(2, events.size)
    }

    @Test
    fun customCategoryStorage_roundTripAndGluedCurrencySmsParsing() {
        val records = listOf(
            CustomCategoryRecord(
                key = CustomCategoryStorage.normalizeCustomKey("Coffee Runs"),
                name = "Coffee Runs",
                iconName = "LocalCafe"
            ),
            CustomCategoryRecord(
                key = CustomCategoryStorage.normalizeCustomKey("مصاريف القطط"),
                name = "مصاريف القطط",
                iconName = "Pets"
            )
        )
        val encoded = CustomCategoryStorage.encode(records)
        val decoded = CustomCategoryStorage.decode(encoded)
        assertEquals(records, decoded)
        assertEquals("custom_coffee_runs", records[0].key)
        assertTrue(records[1].key.startsWith("custom_"))

        val gluedEgp = SmsParser.parse("You paid EGP145.50 at Starbucks")
        assertEquals(145.50, gluedEgp.amount, 0.01)
        assertFalse(gluedEgp.isIncome)

        val gluedUsd = SmsParser.parse("Spent USD25.00 at Uber")
        assertEquals(25.0, gluedUsd.amount, 0.01)
        assertFalse(gluedUsd.isIncome)
    }
}
