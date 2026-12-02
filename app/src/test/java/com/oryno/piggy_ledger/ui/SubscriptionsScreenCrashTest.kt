package com.oryno.piggy_ledger.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.data.Account
import com.oryno.piggy_ledger.data.AccountType
import com.oryno.piggy_ledger.data.PiggyLedgerDatabase
import com.oryno.piggy_ledger.data.SubscriptionEntity
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class SubscriptionsScreenCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun enterSubscriptionsScreen_emptyDb_rendersWithoutCrashing() {
        composeRule.setContent {
            PiggyLedgerTheme {
                SubscriptionsScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sub_back_btn").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun enterSubscriptionsScreen_withSubscriptions_compactWidth_rendersAndSwitchesViews() {
        val context = RuntimeEnvironment.getApplication()
        val db = PiggyLedgerDatabase.getInstance(context)
        val dao = db.piggyLedgerDao()
        runBlocking {
            dao.insertAccount(
                Account(
                    id = "acc_1",
                    name = "Main Wallet",
                    type = AccountType.CASH,
                    icon_color = "#EC4899",
                    currency = "EGP",
                    starting_balance = 5000.0,
                    current_balance = 5000.0
                )
            )
            val now = System.currentTimeMillis()
            dao.insertSubscription(
                SubscriptionEntity(
                    id = "sub_1",
                    name = "Netflix",
                    amount = 250.0,
                    currency = "EGP",
                    billingCycle = "MONTHLY",
                    nextRenewalDate = now + 86_400_000L,
                    accountId = "acc_1",
                    category = "entertainment",
                    status = "ACTIVE",
                    isActive = true
                )
            )
        }

        composeRule.setContent {
            PiggyLedgerTheme {
                SubscriptionsScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()

        val calendarDesc = context.getString(R.string.sub_nav_calendar)
        composeRule.onNodeWithContentDescription(calendarDesc).performClick()
        composeRule.waitForIdle()
    }
}
