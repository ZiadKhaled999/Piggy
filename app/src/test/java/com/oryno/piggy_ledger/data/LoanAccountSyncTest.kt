package com.oryno.piggy_ledger.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LoanAccountSyncTest {

    private lateinit var db: PiggyLedgerDatabase
    private lateinit var dao: PiggyLedgerDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            PiggyLedgerDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.piggyLedgerDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertLentLoan_withLinkedWallet_deductsBalanceAndLogsTransaction() = runBlocking {
        val wallet = Account(
            id = "wallet-1",
            name = "Vodafone Cash",
            type = AccountType.WALLET,
            icon_color = "#E11D48",
            currency = "EGP",
            starting_balance = 5000.0,
            current_balance = 5000.0
        )
        dao.insertAccount(wallet)

        val loan = Loan(
            id = "loan-lent-1",
            type = LoanType.LENT,
            amount = 1200.0,
            contactName = "Omar",
            note = "Cash advance",
            accountId = wallet.id
        )
        dao.insertLoanWithAccountEffect(loan)

        val updatedWallet = dao.getAccountById(wallet.id)!!
        assertEquals(3800.0, updatedWallet.current_balance, 0.001)

        val txs = dao.getActiveAccountTransactionsByReference(LoanAccountLedgerHelper.loanReference(loan.id))
        assertEquals(1, txs.size)
        assertEquals(-1200.0, txs[0].amount, 0.001)
        assertEquals("LOAN_SYNC", txs[0].source)
        assertTrue(txs[0].merchant.startsWith("cat_loans|"))
    }

    @Test
    fun insertBorrowedLoan_withLinkedCard_addsBalanceAndUpdatesAvailableCredit() = runBlocking {
        val card = Account(
            id = "card-1",
            name = "CIB Credit Card",
            type = AccountType.CARD,
            icon_color = "#0F172A",
            currency = "EGP",
            starting_balance = 1000.0,
            current_balance = 1000.0,
            available_credit = 9000.0,
            credit_limit = 10000.0
        )
        dao.insertAccount(card)

        val loan = Loan(
            id = "loan-borrowed-1",
            type = LoanType.BORROWED,
            amount = 750.0,
            contactName = "Sara",
            note = "Bridge cash",
            accountId = card.id
        )
        dao.insertLoanWithAccountEffect(loan)

        val updatedCard = dao.getAccountById(card.id)!!
        assertEquals(1750.0, updatedCard.current_balance, 0.001)
        assertEquals(9750.0, updatedCard.available_credit ?: 0.0, 0.001)

        val txs = dao.getActiveAccountTransactionsByReference(LoanAccountLedgerHelper.loanReference(loan.id))
        assertEquals(1, txs.size)
        assertEquals(750.0, txs[0].amount, 0.001)
    }

    @Test
    fun loanPayments_updateSelectedPayoffAccount_includingDifferentWallet() = runBlocking {
        val bank = Account(
            id = "bank-1",
            name = "NBE Bank",
            type = AccountType.BANK,
            icon_color = "#005B41",
            currency = "EGP",
            starting_balance = 10000.0,
            current_balance = 10000.0
        )
        val wallet = Account(
            id = "wallet-2",
            name = "Instapay Wallet",
            type = AccountType.WALLET,
            icon_color = "#DB2777",
            currency = "EGP",
            starting_balance = 1500.0,
            current_balance = 1500.0
        )
        dao.insertAccount(bank)
        dao.insertAccount(wallet)

        // Lend 2000 from bank -> bank becomes 8000
        val lentLoan = Loan(
            id = "loan-split-1",
            type = LoanType.LENT,
            amount = 2000.0,
            contactName = "Kareem",
            note = "Split dinner",
            accountId = bank.id
        )
        dao.insertLoanWithAccountEffect(lentLoan)
        assertEquals(8000.0, dao.getAccountById(bank.id)!!.current_balance, 0.001)

        // Kareem repays 600 into wallet-2 instead -> wallet-2 becomes 2100
        val payment = LoanPayment(
            id = "pay-1",
            loanId = lentLoan.id,
            amount = 600.0,
            note = "Part 1"
        )
        dao.insertLoanPaymentWithAccountEffect(payment, wallet.id)
        assertEquals(2100.0, dao.getAccountById(wallet.id)!!.current_balance, 0.001)

        // User marks remaining 1400 as paid off back into bank -> bank becomes 9400
        dao.markLoanAsPaidWithAccountEffect(lentLoan.id, bank.id, "local_user")
        assertEquals(9400.0, dao.getAccountById(bank.id)!!.current_balance, 0.001)
        val closedLoan = dao.getLoanById(lentLoan.id)!!
        assertTrue(closedLoan.isPaidOff)

        // Final payment row for 1400 should be recorded
        val allPayments = dao.getPaymentsForLoanSync(lentLoan.id)
        assertEquals(2, allPayments.size)
        assertEquals(2000.0, allPayments.sumOf { it.amount }, 0.001)

        // Idempotent second call should not move extra money
        dao.markLoanAsPaidWithAccountEffect(lentLoan.id, bank.id, "local_user")
        assertEquals(9400.0, dao.getAccountById(bank.id)!!.current_balance, 0.001)
    }

    @Test
    fun borrowedPayoff_deductsFromAccount_andDeletingPaymentOrLoanReversesBalance() = runBlocking {
        val cash = Account(
            id = "cash-1",
            name = "Cash Pocket",
            type = AccountType.CASH,
            icon_color = "#10B981",
            currency = "EGP",
            starting_balance = 2000.0,
            current_balance = 2000.0
        )
        dao.insertAccount(cash)

        // Borrow 1000 into cash -> cash becomes 3000
        val borrowedLoan = Loan(
            id = "loan-bor-2",
            type = LoanType.BORROWED,
            amount = 1000.0,
            contactName = "Mina",
            note = "Quick borrow",
            accountId = cash.id
        )
        dao.insertLoanWithAccountEffect(borrowedLoan)
        assertEquals(3000.0, dao.getAccountById(cash.id)!!.current_balance, 0.001)

        // Repay 400 from cash -> cash becomes 2600
        val pay1 = LoanPayment(
            id = "pay-bor-1",
            loanId = borrowedLoan.id,
            amount = 400.0,
            note = "First payoff"
        )
        dao.insertLoanPaymentWithAccountEffect(pay1, cash.id)
        assertEquals(2600.0, dao.getAccountById(cash.id)!!.current_balance, 0.001)

        // Delete the payment -> cash reverts back to 3000
        dao.deleteLoanPaymentWithAccountEffect(pay1.id)
        assertEquals(3000.0, dao.getAccountById(cash.id)!!.current_balance, 0.001)
        assertTrue(
            dao.getActiveAccountTransactionsByReference(LoanAccountLedgerHelper.loanPaymentReference(pay1.id)).isEmpty()
        )

        // Repay 250 again -> cash becomes 2750, then delete entire loan -> reverses both remaining payment & creation -> 2000
        val pay2 = LoanPayment(
            id = "pay-bor-2",
            loanId = borrowedLoan.id,
            amount = 250.0,
            note = "Second payoff"
        )
        dao.insertLoanPaymentWithAccountEffect(pay2, cash.id)
        assertEquals(2750.0, dao.getAccountById(cash.id)!!.current_balance, 0.001)

        dao.deleteLoanWithAccountEffect(borrowedLoan.id)
        assertEquals(2000.0, dao.getAccountById(cash.id)!!.current_balance, 0.001)
        assertNotNull(dao.getAccountById(cash.id))
        assertTrue(
            dao.getActiveAccountTransactionsByReference(LoanAccountLedgerHelper.loanReference(borrowedLoan.id)).isEmpty()
        )
    }
}
