package com.oryno.piggy_ledger.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oryno.piggy_ledger.domain.usecase.AcquireAssetUseCase
import com.oryno.piggy_ledger.domain.usecase.CreateTransferUseCase
import com.oryno.piggy_ledger.domain.usecase.SellAssetUseCase
import com.oryno.piggy_ledger.service.SubscriptionAutoDebitHelper
import com.oryno.piggy_ledger.ui.CurrencyConverter
import com.oryno.piggy_ledger.ui.subscription.SubscriptionViewModel
import com.oryno.piggy_ledger.ui.transfer.TransferViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Batch3MoneyAndTransactionsTest {

    private lateinit var context: Context
    private lateinit var db: PiggyLedgerDatabase
    private lateinit var dao: PiggyLedgerDao
    private lateinit var repository: PiggyLedgerRepository
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PiggyLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.piggyLedgerDao()
        repository = PiggyLedgerRepository(dao, context)
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun pendingTransaction_concurrentResolve_claimsOnceConvertsFxAndRollsBackOnMissingAccount() = runBlocking {
        dao.insertAccount(
            Account(
                id = "acc_egp",
                name = "CIB EGP",
                type = AccountType.BANK,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 5000.0,
                current_balance = 5000.0
            )
        )
        dao.insertPendingTransaction(
            PendingTransaction(
                id = "pend_1",
                amount = -10.0,
                merchant = "AMAZON US",
                raw_sms_body = "Purchase of USD 10.00 at AMAZON US",
                sender = "CIB",
                timestamp = 1_700_000_000_000L
            )
        )

        // First test rollback when target account does not exist
        val missingFailed = dao.resolvePendingTransaction("pend_1", "missing_acc", "EGP")
        assertFalse(missingFailed)
        assertFalse(dao.getAllPendingTransactionsSync().first { it.id == "pend_1" }.is_deleted)

        // Now resolve concurrently from two coroutines on Dispatchers.IO
        val results = withTimeout(10_000) {
            listOf(
                async(Dispatchers.IO) { dao.resolvePendingTransaction("pend_1", "acc_egp", "EGP") },
                async(Dispatchers.IO) { dao.resolvePendingTransaction("pend_1", "acc_egp", "EGP") }
            ).awaitAll()
        }

        assertEquals(1, results.count { it })
        assertEquals(1, results.count { !it })

        val expectedDebitEgp = CurrencyConverter.convert(10.0, "USD", "EGP")!!
        val updatedAcc = dao.getAccountByIdSync("acc_egp")!!
        assertEquals(5000.0 - expectedDebitEgp, updatedAcc.current_balance, 0.01)

        val txs = dao.getAllAccountTransactionsSync().filter { !it.is_deleted && it.account_id == "acc_egp" }
        assertEquals(1, txs.size)
        assertEquals(-expectedDebitEgp, txs.first().amount, 0.01)
    }

    @Test
    fun transfer_atomicConcurrentOverdraftRejected_andFxConverted() = runBlocking {
        dao.insertAccount(
            Account(
                id = "src_egp",
                name = "Source EGP",
                type = AccountType.CASH,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 1000.0,
                current_balance = 1000.0
            )
        )
        dao.insertAccount(
            Account(
                id = "dst_usd",
                name = "Dest USD",
                type = AccountType.CASH,
                icon_color = "#3B82F6",
                currency = "USD",
                starting_balance = 10.0,
                current_balance = 10.0
            )
        )

        val useCase = CreateTransferUseCase(dao)
        // Fire two 800 EGP transfers concurrently against 1000 EGP balance; only ONE can succeed
        val outcomes = withTimeout(10_000) {
            listOf(
                async(Dispatchers.IO) { useCase("src_egp", "dst_usd", 800.0, "T1") },
                async(Dispatchers.IO) { useCase("src_egp", "dst_usd", 800.0, "T2") }
            ).awaitAll()
        }

        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(1, outcomes.count { it.isFailure })

        val srcAfter = dao.getAccountByIdSync("src_egp")!!
        val dstAfter = dao.getAccountByIdSync("dst_usd")!!
        val expectedUsdCredit = CurrencyConverter.convert(800.0, "EGP", "USD")!!
        assertEquals(200.0, srcAfter.current_balance, 0.01)
        assertEquals(10.0 + expectedUsdCredit, dstAfter.current_balance, 0.01)
    }

    @Test
    fun transferViewModel_synchronousGuardPreventsDoubleSubmit() = runBlocking {
        dao.insertAccount(
            Account(
                id = "a1",
                name = "Wallet 1",
                type = AccountType.CASH,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 5000.0,
                current_balance = 5000.0
            )
        )
        dao.insertAccount(
            Account(
                id = "a2",
                name = "Wallet 2",
                type = AccountType.CASH,
                icon_color = "#10B981",
                currency = "EGP",
                starting_balance = 0.0,
                current_balance = 0.0
            )
        )
        val vm = TransferViewModel(repository, dao)
        val collector = launch { vm.uiState.collect {} }
        try {
            vm.uiState.first { it.accounts.size == 2 }
            vm.selectFromAccount("a1")
            vm.selectToAccount("a2")
            vm.updateAmount("500")

            var callbackCount = 0
            vm.executeTransfer { callbackCount++ }
            // Second tap immediately after first should be ignored cleanly
            vm.executeTransfer { callbackCount++ }

            kotlinx.coroutines.delay(300)
            assertEquals(1, callbackCount)
            assertEquals(4500.0, dao.getAccountByIdSync("a1")!!.current_balance, 0.01)
            assertEquals(500.0, dao.getAccountByIdSync("a2")!!.current_balance, 0.01)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun assets_validationFxConversionAndAtomicDoubleSellPrevention() = runBlocking {
        dao.insertAccount(
            Account(
                id = "fund_usd",
                name = "USD Bank",
                type = AccountType.BANK,
                icon_color = "#10B981",
                currency = "USD",
                starting_balance = 1000.0,
                current_balance = 1000.0
            )
        )

        val acquire = AcquireAssetUseCase(dao)
        val sell = SellAssetUseCase(dao)

        // Reject invalid inputs and un-funded certificates
        assertTrue(
            acquire(
                AssetEntity(type = AssetType.GOLD, name = "Gold", weightGrams = 0.0, purity = "24K", purchasePrice = 100.0),
                fundingAccountId = "fund_usd"
            ).isFailure
        )
        assertTrue(
            acquire(
                AssetEntity(type = AssetType.GOLD, name = "Gold", weightGrams = 5.0, purity = "24K", purchasePrice = 0.0),
                fundingAccountId = "fund_usd"
            ).isFailure
        )
        assertTrue(
            acquire(
                AssetEntity(type = AssetType.CERTIFICATE, name = "Cert", principalAmount = 1000.0, annualRate = 20.0, purchasePrice = 1000.0, purity = "EGP"),
                fundingAccountId = null
            ).isFailure
        )

        // Acquire Gold priced in EGP funded from USD account -> should convert EGP to USD cleanly
        val acqResult = acquire(
            asset = AssetEntity(
                type = AssetType.GOLD,
                name = "Gold 24K",
                weightGrams = 10.0,
                purity = "24K",
                purchasePrice = 5000.0
            ),
            fundingAccountId = "fund_usd",
            marketCurrency = "EGP"
        )
        assertTrue(acqResult.isSuccess)
        val expectedUsdDebit = CurrencyConverter.convert(5000.0, "EGP", "USD")!!
        assertEquals(1000.0 - expectedUsdDebit, dao.getAccountByIdSync("fund_usd")!!.current_balance, 0.01)

        val createdAsset = dao.getAllAssetsSync().first { !it.is_deleted }
        // Reject invalid sale quantities/proceeds
        assertTrue(sell(createdAsset.id, 0.0, 1000.0, "fund_usd", "EGP").isFailure)
        assertTrue(sell(createdAsset.id, 10.0, 0.0, "fund_usd", "EGP").isFailure)
        assertTrue(sell(createdAsset.id, 12.0, 1000.0, "fund_usd", "EGP").isFailure)

        // Concurrent full liquidation -> only ONE succeeds
        val sellResults = withTimeout(10_000) {
            listOf(
                async(Dispatchers.IO) { sell(createdAsset.id, 10.0, 5500.0, "fund_usd", "EGP") },
                async(Dispatchers.IO) { sell(createdAsset.id, 10.0, 5500.0, "fund_usd", "EGP") }
            ).awaitAll()
        }
        assertEquals(1, sellResults.count { it.isSuccess })
        assertEquals(1, sellResults.count { it.isFailure })

        val expectedUsdCredit = CurrencyConverter.convert(5500.0, "EGP", "USD")!!
        assertEquals(
            1000.0 - expectedUsdDebit + expectedUsdCredit,
            dao.getAccountByIdSync("fund_usd")!!.current_balance,
            0.01
        )
    }

    @Test
    fun subscriptions_quarterlyMathFutureStartDateCalendarAndPayNowValidation() = runBlocking {
        dao.insertAccount(
            Account(
                id = "sub_acc",
                name = "Sub Card",
                type = AccountType.BANK,
                icon_color = "#EC4899",
                currency = "EGP",
                starting_balance = 3000.0,
                current_balance = 3000.0
            )
        )

        val vm = SubscriptionViewModel(repository, dao, context)

        // Future start date 10 days from now
        val futureStart = System.currentTimeMillis() + 10L * 24 * 60 * 60 * 1000L
        vm.addSubscription(
            name = "Quarterly Pro",
            domain = "example.com",
            amount = 300.0,
            currency = "EGP",
            billingCycle = "QUARTERLY",
            accountId = "sub_acc",
            startDateMs = futureStart,
            endDateMs = null
        )
        kotlinx.coroutines.delay(250)

        val quarterlySub = dao.getAllSubscriptionsSync().first { it.name == "Quarterly Pro" }
        assertEquals(futureStart, quarterlySub.nextRenewalDate)

        // Verify next cycle calculation adds 3 months for QUARTERLY
        val baseCal = Calendar.getInstance().apply { set(2026, Calendar.JANUARY, 15, 10, 0, 0) }
        val nextQuarter = SubscriptionAutoDebitHelper.calculateNextCycleTimestamp(baseCal.timeInMillis, "QUARTERLY")
        val nextQuarterCal = Calendar.getInstance().apply { timeInMillis = nextQuarter }
        assertEquals(Calendar.APRIL, nextQuarterCal.get(Calendar.MONTH))

        val collector = launch { vm.uiState.collect {} }
        try {
            // Monthly cost for 300/quarter should be 100.0/month
            val state = withTimeout(10_000) {
                vm.uiState.first { it.activeSubscriptions.any { s -> s.id == quarterlySub.id } }
            }
            assertEquals(100.0, state.totalMonthlyCost, 0.01)

            // Calendar filtering: yearly sub on Dec 15 2026 must NOT show in Oct/Nov 2026, ONLY in Dec 2026
            val dec15 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 15, 12, 0, 0) }.timeInMillis
            val yearlySub = SubscriptionEntity(
                id = "sub_yearly",
                name = "Annual Cloud",
                amount = 1200.0,
                currency = "EGP",
                billingCycle = "YEARLY",
                nextRenewalDate = dec15,
                accountId = "sub_acc",
                isActive = true,
                status = "ACTIVE"
            )
            val octMap = SubscriptionAutoDebitHelper.getSubscriptionsForCalendarMonth(listOf(yearlySub), 2026, Calendar.OCTOBER)
            val decMap = SubscriptionAutoDebitHelper.getSubscriptionsForCalendarMonth(listOf(yearlySub), 2026, Calendar.DECEMBER)
            assertTrue(octMap.isEmpty())
            assertEquals(1, decMap[15]?.size)

            // payNow with already-paid/stale cycle returns errorMessage instead of paymentSuccessMessage
            val paidOnce = dao.executeSubscriptionPayment(
                subscriptionId = quarterlySub.id,
                targetAccountId = "sub_acc",
                cycleRenewalTs = quarterlySub.nextRenewalDate,
                amountInAccountCurrency = 300.0,
                amountInSubCurrency = 300.0,
                nextRenewalDate = SubscriptionAutoDebitHelper.calculateNextCycleTimestamp(quarterlySub.nextRenewalDate, "QUARTERLY"),
                now = System.currentTimeMillis()
            )
            assertTrue(paidOnce)

            // Calling payNow with the stale snapshot of quarterlySub will receive paid == false from DAO
            vm.payNow(quarterlySub, "sub_acc", context)
            val afterStalePay = withTimeout(10_000) {
                vm.uiState.first { !it.isSubmitting && it.errorMessage != null }
            }
            assertNull(afterStalePay.paymentSuccessMessage)
            assertNotNull(afterStalePay.errorMessage)
            assertFalse(afterStalePay.isSubmitting)
        } finally {
            collector.cancel()
        }
    }
}
