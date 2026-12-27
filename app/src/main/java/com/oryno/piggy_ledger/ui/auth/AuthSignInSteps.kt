package com.oryno.piggy_ledger.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clerk.api.Clerk
import com.clerk.api.auth.types.VerificationType
import com.clerk.api.network.serialization.onFailure
import com.clerk.api.network.serialization.onSuccess
import com.clerk.api.signin.sendCode
import com.clerk.api.signin.verifyCode
import com.clerk.api.signup.SignUp
import com.clerk.api.signup.sendEmailCode
import com.clerk.api.signup.verifyCode
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PinkPrimaryContainer
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SignInEmailStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onNavigateToOtp: () -> Unit,
    onSwitchToSignUp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed(flow = "signin", stepIndex = 1, stepName = "email")
    }

    fun submitSignInEmail() {
        if (state.isLoading) return
        focusManager.clearFocus()
        val trimmedEmail = state.siEmail.trim()
        if (trimmedEmail.isBlank()) {
            state.errorMessage = context.getString(R.string.auth_error_enter_email)
            PiggyAnalytics.trackAuthError("signin", "email", "empty_email")
            return
        }
        PiggyAnalytics.trackAuthAction("signin", "email", "submitted")
        state.isLoading = true
        state.isCompletingProfile = false
        state.errorMessage = null
        scope.launch {
            try {
                state.suEmail = trimmedEmail
                Clerk.auth.signIn {
                    email = trimmedEmail
                }.onSuccess { res ->
                    state.activeSignIn = res
                    state.activeSignUp = null
                    val sid = res.createdSessionId
                    if (!sid.isNullOrBlank()) {
                        PiggyAnalytics.trackAuthAction("signin", "email", "instant_session")
                        Clerk.auth.setActive(sid).onFailure { setActiveErr ->
                            state.isLoading = false
                            state.errorMessage = getClerkAuthErrorMessage(context, setActiveErr)
                            PiggyAnalytics.trackAuthError("signin", "email", "set_active_failed")
                        }
                    } else {
                        res.sendCode {
                            email = trimmedEmail
                        }.onSuccess { preparedSi ->
                            state.activeSignIn = preparedSi
                            state.suOtp = ""
                            state.isLoading = false
                            PiggyAnalytics.trackAuthAction("signin", "email", "otp_sent")
                            onNavigateToOtp()
                        }.onFailure { sendErr ->
                            state.isLoading = false
                            val errMsg = getClerkAuthErrorMessage(context, sendErr)
                            val isConnErr = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
                                throwable = (sendErr as? com.clerk.api.network.serialization.ClerkResult.Failure<*>)?.throwable,
                                rawMessage = errMsg
                            ) != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN
                            PiggyAnalytics.trackAuthError("signin", "email", if (isConnErr) "network_error" else "send_otp_failed")
                            state.errorMessage = if (isConnErr) {
                                errMsg
                            } else {
                                context.getString(R.string.auth_error_send_otp_failed, errMsg)
                            }
                        }
                    }
                }.onFailure { signInErr ->
                    state.isLoading = false
                    val errMessage = getClerkAuthErrorMessage(context, signInErr)
                    val isNetworkFailure = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
                        throwable = (signInErr as? com.clerk.api.network.serialization.ClerkResult.Failure<*>)?.throwable,
                        rawMessage = errMessage
                    ) != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN
                    if (isNetworkFailure) {
                        PiggyAnalytics.trackAuthError("signin", "email", "network_error")
                        state.errorMessage = errMessage
                    } else if (errMessage.contains("identifier is invalid", ignoreCase = true) ||
                        errMessage.contains("not found", ignoreCase = true)
                    ) {
                        PiggyAnalytics.trackAuthError("signin", "email", "account_not_found")
                        state.errorMessage = context.getString(R.string.auth_account_not_found)
                    } else {
                        PiggyAnalytics.trackAuthError("signin", "email", "signin_failed")
                        state.errorMessage = context.getString(R.string.auth_error_signin_failed, errMessage)
                    }
                }
            } catch (e: Exception) {
                state.isLoading = false
                PiggyAnalytics.trackError("auth_signin_email", e, errorCategory = "unexpected_error")
                state.errorMessage = getClerkAuthErrorMessage(context, e)
            }
        }
    }

    AuthMultiStepScaffold(
        totalSteps = 2,
        currentStep = 1,
        title = stringResource(R.string.auth_signin_title),
        subtitle = stringResource(R.string.auth_signin_subtitle),
        primaryButtonText = stringResource(R.string.auth_signin_send_code),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signin", "email", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitSignInEmail() },
        primaryEnabled = state.siEmail.isNotBlank(),
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        secondaryActionText = stringResource(R.string.auth_dont_have_account),
        onSecondaryActionClick = {
            if (state.isLoading) return@AuthMultiStepScaffold
            PiggyAnalytics.trackAuthAction("signin", "email", "switch_to_signup")
            state.errorMessage = null
            onSwitchToSignUp()
        },
        primaryButtonTestTag = "auth_signin_continue_button",
        secondaryButtonTestTag = "auth_switch_to_signup_button"
    ) {
        AuthMinimalTextField(
            value = state.siEmail,
            onValueChange = {
                state.siEmail = it
                state.errorMessage = null
            },
            placeholder = stringResource(R.string.auth_email_placeholder),
            fontSize = 23.sp,
            autoFocus = true,
            showUnderline = false,
            trailingContent = { playTrigger ->
                UseAnimationsLottieIcon(
                    assetFileName = "mail.json",
                    tint = if (state.siEmail.isNotBlank()) PinkPrimary else TextLight.copy(alpha = 0.5f),
                    playTrigger = playTrigger,
                    modifier = Modifier.size(20.dp)
                )
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (state.siEmail.isNotBlank() && !state.isLoading) {
                        submitSignInEmail()
                    }
                }
            ),
            inputTestTag = "auth_signin_email_input",
            isError = state.errorMessage != null,
            modifier = Modifier
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        )
    }
}

@Composable
internal fun AuthOtpVerificationStep(
    state: AuthFlowState,
    totalSteps: Int,
    currentStep: Int,
    isSignUpMode: Boolean,
    onBack: () -> Unit,
    onSignUpVerified: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var resendTimer by remember { mutableIntStateOf(30) }
    var otpIconTrigger by remember { mutableIntStateOf(0) }
    val otpInteractionSource = remember { MutableInteractionSource() }

    val flowName = if (isSignUpMode) "signup" else "signin"
    LaunchedEffect(isSignUpMode) {
        PiggyAnalytics.trackAuthStepViewed(flow = flowName, stepIndex = currentStep, stepName = "otp")
    }
    LaunchedEffect(Unit) {
        while (resendTimer > 0) {
            delay(1000)
            resendTimer--
        }
    }
    LaunchedEffect(otpInteractionSource) {
        otpInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Press) {
                otpIconTrigger++
            }
        }
    }

    val targetDisplayEmail = state.suEmail.trim().ifBlank { state.siEmail.trim() }

    fun submitOtp() {
        if (state.isLoading) return
        focusManager.clearFocus()
        if (state.suOtp.length < 6) {
            state.errorMessage = context.getString(R.string.auth_otp_error_length)
            PiggyAnalytics.trackAuthError(flowName, "otp", "otp_too_short")
            return
        }
        PiggyAnalytics.trackAuthAction(flowName, "otp", "submitted")
        state.isLoading = true
        state.errorMessage = null
        scope.launch {
            if (isSignUpMode && state.activeSignUp != null) {
                state.activeSignUp?.verifyCode(state.suOtp, VerificationType.EMAIL)
                    ?.onSuccess { su ->
                        state.activeSignUp = su
                        if (su.status == SignUp.Status.COMPLETE) {
                            val sid = su.createdSessionId
                            if (!sid.isNullOrBlank()) {
                                Clerk.auth.setActive(sid)
                                    .onSuccess {
                                        PiggyAnalytics.trackAuthAction("signup", "otp", "verified")
                                        state.isLoading = false
                                        onSignUpVerified()
                                    }
                                    .onFailure { setActiveErr ->
                                        state.isLoading = false
                                        PiggyAnalytics.trackAuthError("signup", "otp", "set_active_failed")
                                        state.errorMessage = getClerkAuthErrorMessage(context, setActiveErr)
                                    }
                            } else {
                                state.isLoading = false
                                PiggyAnalytics.trackAuthError("signup", "otp", "missing_session_id")
                                state.errorMessage = context.getString(R.string.auth_error_signin_incomplete)
                            }
                        } else {
                            PiggyAnalytics.trackAuthAction("signup", "otp", "verified")
                            state.isLoading = false
                            onSignUpVerified()
                        }
                    }?.onFailure { err ->
                        state.isLoading = false
                        val errMsg = getClerkAuthErrorMessage(context, err)
                        val isConnErr = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
                            throwable = (err as? com.clerk.api.network.serialization.ClerkResult.Failure<*>)?.throwable,
                            rawMessage = errMsg
                        ) != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN
                        PiggyAnalytics.trackAuthError("signup", "otp", if (isConnErr) "network_error" else "invalid_or_expired_otp")
                        state.errorMessage = if (isConnErr) errMsg else context.getString(R.string.auth_otp_error_invalid, errMsg)
                    }
            } else if (state.activeSignIn != null) {
                state.activeSignIn?.verifyCode(state.suOtp)
                    ?.onSuccess { si ->
                        state.activeSignIn = si
                        val sid = si.createdSessionId
                        if (!sid.isNullOrBlank()) {
                            PiggyAnalytics.trackAuthAction("signin", "otp", "verified")
                            Clerk.auth.setActive(sid)
                                .onSuccess {
                                    state.isLoading = false
                                }
                                .onFailure { setActiveErr ->
                                    state.isLoading = false
                                    PiggyAnalytics.trackAuthError("signin", "otp", "set_active_failed")
                                    state.errorMessage = getClerkAuthErrorMessage(context, setActiveErr)
                                }
                        } else {
                            state.isLoading = false
                            PiggyAnalytics.trackAuthError("signin", "otp", "signin_incomplete")
                            state.errorMessage = context.getString(R.string.auth_error_signin_incomplete)
                        }
                    }?.onFailure { err ->
                        state.isLoading = false
                        val errMsg = getClerkAuthErrorMessage(context, err)
                        val isConnErr = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
                            throwable = (err as? com.clerk.api.network.serialization.ClerkResult.Failure<*>)?.throwable,
                            rawMessage = errMsg
                        ) != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN
                        PiggyAnalytics.trackAuthError("signin", "otp", if (isConnErr) "network_error" else "invalid_or_expired_otp")
                        state.errorMessage = if (isConnErr) errMsg else context.getString(R.string.auth_otp_error_invalid, errMsg)
                    }
            } else {
                state.isLoading = false
                PiggyAnalytics.trackAuthError(flowName, "otp", "missing_active_auth_object")
                state.errorMessage = context.getString(R.string.auth_error_generic)
            }
        }
    }

    AuthMultiStepScaffold(
        totalSteps = totalSteps,
        currentStep = currentStep,
        title = stringResource(R.string.auth_otp_title),
        subtitle = stringResource(R.string.auth_otp_subtitle, targetDisplayEmail),
        primaryButtonText = stringResource(
            if (isSignUpMode) R.string.auth_btn_next else R.string.auth_signin_submit
        ),
        onBackClick = {
            PiggyAnalytics.trackAuthAction(flowName, "otp", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitOtp() },
        primaryEnabled = state.suOtp.length == 6,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        headerIconAsset = "lock.json",
        headerIconPlayTrigger = otpIconTrigger,
        onHeaderIconClick = { otpIconTrigger++ },
        primaryButtonTestTag = "auth_otp_verify_button"
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isVeryNarrowOtp = maxWidth < 310.dp
            val otpSpacing = if (isVeryNarrowOtp) 6.dp else 10.dp
            val otpFontSize = if (isVeryNarrowOtp) 20.sp else 23.sp
            BasicTextField(
                value = state.suOtp,
                onValueChange = { next ->
                    if (next.length <= 6 && next.all { char -> char.isDigit() }) {
                        state.suOtp = next
                        state.errorMessage = null
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (state.suOtp.length == 6 && !state.isLoading) {
                            submitOtp()
                        }
                    }
                ),
                interactionSource = otpInteractionSource,
                cursorBrush = SolidColor(PinkPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore()
                    .testTag("auth_otp_input"),
                decorationBox = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(otpSpacing),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(6) { index ->
                            val char = if (index < state.suOtp.length) state.suOtp[index].toString() else ""
                            val isFocused = index == state.suOtp.length
                            val isFilled = index < state.suOtp.length
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.86f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isFocused -> PinkPrimaryContainer.copy(alpha = 0.35f)
                                            isFilled -> Color(0xFFF8FAFC)
                                            else -> Color(0xFFF8FAFC)
                                        }
                                    )
                                    .border(
                                        width = if (isFocused) 2.dp else 1.dp,
                                        color = when {
                                            isFocused -> PinkPrimary
                                            isFilled -> PinkPrimary.copy(alpha = 0.45f)
                                            else -> Color(0xFFE2E8F0)
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = char,
                                    fontSize = otpFontSize,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyDark
                                )
                            }
                        }
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        val resendText = if (resendTimer > 0) {
            stringResource(R.string.auth_otp_resend_timer, resendTimer)
        } else {
            stringResource(R.string.auth_otp_resend)
        }
        val longestResendText = stringResource(R.string.auth_otp_resend_timer, 30)
        val readyResendText = stringResource(R.string.auth_otp_resend)
        val gmailText = stringResource(R.string.auth_otp_open_gmail)

        val onResendClick: () -> Unit = {
            if (resendTimer == 0 && !state.isLoading) {
                PiggyAnalytics.trackAuthAction(flowName, "otp", "resend_clicked")
                state.isLoading = true
                scope.launch {
                    if (isSignUpMode && state.activeSignUp != null) {
                        state.activeSignUp?.sendEmailCode()
                            ?.onSuccess {
                                state.isLoading = false
                                resendTimer = 30
                                state.errorMessage = null
                                PiggyAnalytics.trackAuthAction("signup", "otp", "resend_success")
                            }?.onFailure {
                                state.isLoading = false
                                PiggyAnalytics.trackAuthError("signup", "otp", "resend_failed")
                                state.errorMessage = context.getString(
                                    R.string.auth_otp_error_resend,
                                    getClerkAuthErrorMessage(context, it)
                                )
                            }
                    } else if (state.activeSignIn != null) {
                        val targetEmail = targetDisplayEmail.ifBlank {
                            state.activeSignIn?.identifier ?: ""
                        }
                        state.activeSignIn?.sendCode {
                            email = targetEmail
                        }?.onSuccess {
                            state.isLoading = false
                            resendTimer = 30
                            state.errorMessage = null
                            PiggyAnalytics.trackAuthAction("signin", "otp", "resend_success")
                        }?.onFailure {
                            state.isLoading = false
                            PiggyAnalytics.trackAuthError("signin", "otp", "resend_failed")
                            state.errorMessage = context.getString(
                                R.string.auth_otp_error_resend,
                                getClerkAuthErrorMessage(context, it)
                            )
                        }
                    } else {
                        state.isLoading = false
                    }
                }
            }
        }

        val onOpenGmailClick: () -> Unit = {
            PiggyAnalytics.trackAuthAction(flowName, "otp", "open_email_app_clicked")
            openEmailClientApp(context)
        }

        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_otp_actions_row")
        ) {
            val buttonFontSize = if (maxWidth < 310.dp) 12.5.sp else 13.5.sp
            val measureStyle = TextStyle(
                fontSize = buttonFontSize,
                fontWeight = FontWeight.SemiBold
            )

            val resendLongestWidthDp = with(density) {
                maxOf(
                    textMeasurer.measure(text = longestResendText, style = measureStyle, maxLines = 1, softWrap = false).size.width,
                    textMeasurer.measure(text = readyResendText, style = measureStyle, maxLines = 1, softWrap = false).size.width
                ).toDp()
            }
            val gmailTextWidthDp = with(density) {
                textMeasurer.measure(text = gmailText, style = measureStyle, maxLines = 1, softWrap = false).size.width.toDp()
            }

            // Icon (16-18dp) + gap (6-7dp) + horizontal pill padding (24dp) + safety buffer (8dp)
            val resendMinPillWidth = resendLongestWidthDp + 54.dp
            val gmailMinPillWidth = gmailTextWidthDp + 57.dp
            val rowGap = 10.dp
            val canFitSideBySide = (resendMinPillWidth + gmailMinPillWidth + rowGap) <= maxWidth
            val canUseEqualSplit = maxOf(resendMinPillWidth, gmailMinPillWidth) <= (maxWidth - rowGap) / 2f

            @Composable
            fun ResendButton(modifier: Modifier) {
                Surface(
                    onClick = onResendClick,
                    enabled = resendTimer == 0 && !state.isLoading,
                    shape = RoundedCornerShape(100.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (resendTimer == 0) {
                            PinkPrimary.copy(alpha = 0.35f)
                        } else {
                            Color(0xFFE2E8F0)
                        }
                    ),
                    modifier = modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("auth_otp_resend_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (resendTimer > 0) Icons.Default.HourglassEmpty else Icons.Default.Refresh,
                            contentDescription = null,
                            tint = if (resendTimer > 0) TextLight else PinkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = resendText,
                            fontSize = buttonFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = if (resendTimer > 0) TextLight else PinkPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            @Composable
            fun OpenGmailButton(modifier: Modifier) {
                Surface(
                    onClick = onOpenGmailClick,
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("auth_otp_open_gmail_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_gmail_logo),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = gmailText,
                            fontSize = buttonFontSize,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyDark,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (canFitSideBySide) {
                val resendWeight = if (canUseEqualSplit) 1f else resendMinPillWidth.value.coerceAtLeast(1f)
                val gmailWeight = if (canUseEqualSplit) 1f else gmailMinPillWidth.value.coerceAtLeast(1f)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ResendButton(
                        modifier = Modifier
                            .weight(resendWeight)
                            .fillMaxHeight()
                    )
                    OpenGmailButton(
                        modifier = Modifier
                            .weight(gmailWeight)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ResendButton(modifier = Modifier.fillMaxWidth())
                    OpenGmailButton(modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
