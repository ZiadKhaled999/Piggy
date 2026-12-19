package com.oryno.piggy_ledger.ui

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.oryno.piggy_ledger.ui.auth.AuthFlowState
import com.oryno.piggy_ledger.ui.auth.AuthOtpVerificationStep
import com.oryno.piggy_ledger.ui.auth.SignInEmailStep
import com.oryno.piggy_ledger.ui.auth.SignUpAvatarStep
import com.oryno.piggy_ledger.ui.auth.SignUpBirthDateStep
import com.oryno.piggy_ledger.ui.auth.SignUpEmailStep
import com.oryno.piggy_ledger.ui.auth.SignUpNameStep
import com.oryno.piggy_ledger.ui.auth.SignUpPasswordStep
import com.oryno.piggy_ledger.ui.auth.SignUpPhoneStep
import com.oryno.piggy_ledger.ui.auth.buildClerkProfileMetadataJson
import com.oryno.piggy_ledger.ui.auth.formatBirthDateDisplay
import com.oryno.piggy_ledger.ui.auth.formatBirthDateIso
import com.oryno.piggy_ledger.ui.auth.isValidEmailInput
import com.oryno.piggy_ledger.ui.auth.isValidOptionalPhone
import com.oryno.piggy_ledger.ui.theme.PiggyLedgerTheme
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class AuthMultiStepFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emailValidation_acceptsValidAndRejectsInvalid() {
        assertTrue(isValidEmailInput("alex@example.com"))
        assertTrue(isValidEmailInput("  user.name+tag@domain.co "))
        assertFalse(isValidEmailInput(""))
        assertFalse(isValidEmailInput("alex"))
        assertFalse(isValidEmailInput("alex@domain"))
    }

    @Test
    fun phoneValidation_acceptsBlankAndStandardFormats_rejectsMalformed() {
        assertTrue(isValidOptionalPhone(""))
        assertTrue(isValidOptionalPhone("   "))
        assertTrue(isValidOptionalPhone("+1 (555) 012-3456"))
        assertTrue(isValidOptionalPhone("+20 100 123 4567"))
        assertFalse(isValidOptionalPhone("123"))
        assertFalse(isValidOptionalPhone("+1 555 abc 1234"))
    }

    @Test
    fun clerkMetadataJson_preservesExistingAndWritesPhoneAndBirthDateKeys() {
        val raw = buildClerkProfileMetadataJson(
            existingMetadata = mapOf("theme" to JsonPrimitive("pink")),
            phone = " +1 (555) 012-3456 ",
            birthDate = "1999-10-17"
        )
        val parsed = Json.parseToJsonElement(raw).jsonObject
        assertEquals("pink", parsed["theme"]?.jsonPrimitive?.content)
        assertEquals("+1 (555) 012-3456", parsed["phone"]?.jsonPrimitive?.content)
        assertEquals("+1 (555) 012-3456", parsed["phoneNumber"]?.jsonPrimitive?.content)
        assertEquals("1999-10-17", parsed["birthDate"]?.jsonPrimitive?.content)
        assertEquals("1999-10-17", parsed["birthday"]?.jsonPrimitive?.content)
    }

    @Test
    fun birthDateFormatting_producesIsoAndLocalizedDisplay() {
        assertEquals("2001-10-17", formatBirthDateIso(2001, 10, 17))
        assertEquals("17 October 2001", formatBirthDateDisplay(2001, 10, 17, Locale.US))
    }

    @Test
    fun signInEmailStep_showsSegmentedProgressAndEnablesContinueAfterEmailTyped() {
        val state = AuthFlowState()
        composeRule.setContent {
            PiggyLedgerTheme {
                SignInEmailStep(
                    state = state,
                    onBack = {},
                    onNavigateToOtp = {},
                    onSwitchToSignUp = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_step_title").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_signin_continue_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("auth_signin_email_input").performTextInput("alex@example.com")
        composeRule.onNodeWithTag("auth_signin_continue_button").assertIsEnabled()
    }

    @Test
    fun signUpNameStep_rendersSingleNameFieldAndAdvancesOnNext() {
        val state = AuthFlowState()
        var continued = 0
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpNameStep(
                    state = state,
                    onBack = {},
                    onContinueToEmail = { continued++ },
                    onSwitchToSignIn = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_signup_name_next_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("auth_signup_email_input").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_signup_password_input").assertDoesNotExist()

        composeRule.onNodeWithTag("auth_signup_name_input").performTextInput("Alex Morgan")
        composeRule.onNodeWithTag("auth_signup_name_next_button").assertIsEnabled()
        composeRule.onNodeWithTag("auth_signup_name_next_button").performClick()
        assertEquals(1, continued)
    }

    @Test
    fun signUpEmailStep_rendersSingleEmailFieldAndAdvancesWhenValid() {
        val state = AuthFlowState()
        var continued = 0
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpEmailStep(
                    state = state,
                    onBack = {},
                    onContinueToPassword = { continued++ }
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_signup_email_next_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("auth_signup_name_input").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_signup_password_input").assertDoesNotExist()

        composeRule.onNodeWithTag("auth_signup_email_input").performTextInput("alex@example.com")
        composeRule.onNodeWithTag("auth_signup_email_next_button").assertIsEnabled()
        composeRule.onNodeWithTag("auth_signup_email_next_button").performClick()
        assertEquals(1, continued)
    }

    @Test
    fun signUpPasswordStep_rendersSinglePasswordFieldAndEnablesNextAfterInput() {
        val state = AuthFlowState()
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpPasswordStep(
                    state = state,
                    onBack = {},
                    onNavigateToOtp = {},
                    onNavigateToAvatarDirectly = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_signup_password_next_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("auth_signup_name_input").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_signup_email_input").assertDoesNotExist()

        composeRule.onNodeWithTag("auth_signup_password_input").performTextInput("StrongP@ss1")
        composeRule.onNodeWithTag("auth_signup_password_next_button").assertIsEnabled()
    }

    @Test
    fun signUpAvatarStep_requiresAvatarAndHasNoSkipButton() {
        val state = AuthFlowState()
        var continuedCount = 0
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpAvatarStep(
                    state = state,
                    onBack = {},
                    onContinueToPhone = { continuedCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("auth_avatar_picker_circle").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_avatar_skip_button").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_avatar_next_button").assertIsNotEnabled()

        state.suAvatarUri = Uri.parse("file:///tmp/avatar.jpg")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_avatar_next_button").assertIsEnabled()
        composeRule.onNodeWithTag("auth_avatar_next_button").performClick()
        assertEquals(1, continuedCount)
    }

    @Test
    fun signUpPhoneStep_validatesPhoneAndSupportsSkip() {
        val state = AuthFlowState()
        var continued = 0
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpPhoneStep(
                    state = state,
                    onBack = {},
                    onContinueToBirthDate = { continued++ }
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_phone_input").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_birthdate_wheel").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_signup_phone_next_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("auth_phone_input").performClick()
        composeRule.onNodeWithTag("auth_phone_input").performTextInput("12")
        composeRule.onNodeWithTag("auth_signup_phone_next_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("auth_phone_input").performTextInput("3456789")
        composeRule.onNodeWithTag("auth_signup_phone_next_button").assertIsEnabled()
        composeRule.onNodeWithTag("auth_signup_phone_next_button").performClick()
        assertEquals(1, continued)
        assertEquals("123456789", state.suPhone)

        composeRule.onNodeWithTag("auth_signup_phone_skip_button").performClick()
        assertEquals(2, continued)
        assertEquals("", state.suPhone)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun signUpBirthDateStep_rendersWheelPickerAndSubmitsWithoutSkipOnCompactScreen() {
        val state = AuthFlowState()
        val submittedFlags = mutableListOf<Boolean>()
        composeRule.setContent {
            PiggyLedgerTheme {
                SignUpBirthDateStep(
                    state = state,
                    onBack = {},
                    onSubmitProfile = { saveBirthDate ->
                        submittedFlags.add(saveBirthDate)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("auth_step_progress_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_phone_input").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_birthdate_wheel").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_wheel_day").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_wheel_month").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_wheel_year").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_signup_age_skip_button").assertDoesNotExist()
        composeRule.onNodeWithTag("auth_signup_age_finish_button").assertIsEnabled()

        composeRule.onNodeWithTag("auth_birthdate_wheel").performClick()
        composeRule.onNodeWithTag("auth_signup_age_finish_button").performClick()

        assertEquals(listOf(true), submittedFlags)
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun otpStep_resendAndOpenGmailButtonsDoNotOverlapAndMeetMinHeightOnCompactScreen() {
        val state = AuthFlowState().apply { siEmail = "alex@example.com" }
        composeRule.setContent {
            PiggyLedgerTheme {
                AuthOtpVerificationStep(
                    state = state,
                    totalSteps = 2,
                    currentStep = 2,
                    isSignUpMode = false,
                    onBack = {},
                    onSignUpVerified = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_otp_actions_row").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_otp_resend_button").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_otp_open_gmail_button").assertIsDisplayed()

        val resendBounds = composeRule.onNodeWithTag("auth_otp_resend_button").fetchSemanticsNode().boundsInRoot
        val gmailBounds = composeRule.onNodeWithTag("auth_otp_open_gmail_button").fetchSemanticsNode().boundsInRoot
        val overlaps = resendBounds.left < gmailBounds.right &&
            resendBounds.right > gmailBounds.left &&
            resendBounds.top < gmailBounds.bottom &&
            resendBounds.bottom > gmailBounds.top
        assertFalse("OTP action buttons must not overlap", overlaps)

        with(composeRule.density) {
            assertTrue(resendBounds.height.toDp() >= 48.dp)
            assertTrue(gmailBounds.height.toDp() >= 48.dp)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h580dp")
    fun birthdayWheelPickerSheet_rendersTimeoutStyleControlsAndConfirmsIsoDate() {
        var confirmedDate = ""
        composeRule.setContent {
            PiggyLedgerTheme {
                BirthdayWheelPickerSheet(
                    initialDate = "1998-05-14",
                    onDismiss = {},
                    onConfirm = { confirmedDate = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("birthday_wheel_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("birthday_wheel_cancel_button").assertIsDisplayed()
        composeRule.onNodeWithTag("birthday_wheel_save_button").assertIsDisplayed()
        composeRule.onNodeWithTag("birthday_wheel_day").assertIsDisplayed()
        composeRule.onNodeWithTag("birthday_wheel_month").assertIsDisplayed()
        composeRule.onNodeWithTag("birthday_wheel_year").assertIsDisplayed()

        composeRule.onNodeWithTag("birthday_wheel_save_button").performClick()
        assertEquals("1998-05-14", confirmedDate)
    }
}
