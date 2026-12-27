package com.oryno.piggy_ledger.ui.auth

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.clerk.api.Clerk
import com.clerk.api.network.serialization.onFailure
import com.clerk.api.network.serialization.onSuccess
import com.clerk.api.signup.SignUp
import com.clerk.api.signup.sendEmailCode
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.ImageCropEditorDialog
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.PinkPrimaryContainer
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import kotlinx.coroutines.launch
import java.io.File

internal const val SIGN_UP_TOTAL_STEPS = 7

@Composable
internal fun SignUpNameStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onContinueToEmail: () -> Unit,
    onSwitchToSignIn: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 1, "name")
    }

    fun submitName() {
        if (state.isLoading) return
        focusManager.clearFocus()
        if (state.suName.isBlank()) {
            state.errorMessage = context.getString(R.string.auth_error_enter_name)
            PiggyAnalytics.trackAuthError("signup", "name", "empty_name")
            return
        }
        state.errorMessage = null
        PiggyAnalytics.trackAuthAction("signup", "name", "completed")
        onContinueToEmail()
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 1,
        title = stringResource(R.string.auth_signup_name_title),
        subtitle = stringResource(R.string.auth_signup_name_subtitle),
        primaryButtonText = stringResource(R.string.auth_btn_next),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "name", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitName() },
        primaryEnabled = state.suName.isNotBlank(),
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        secondaryActionText = stringResource(R.string.auth_already_have_account),
        onSecondaryActionClick = {
            PiggyAnalytics.trackAuthAction("signup", "name", "switch_to_signin")
            state.errorMessage = null
            onSwitchToSignIn()
        },
        primaryButtonTestTag = "auth_signup_name_next_button",
        secondaryButtonTestTag = "auth_switch_to_signin_button"
    ) {
        AuthMinimalTextField(
            value = state.suName,
            onValueChange = {
                state.suName = it
                state.errorMessage = null
            },
            placeholder = stringResource(R.string.auth_fullname_placeholder),
            fontSize = 23.sp,
            autoFocus = true,
            showUnderline = false,
            trailingContent = { playTrigger ->
                UseAnimationsLottieIcon(
                    assetFileName = "userPlus.json",
                    tint = if (state.suName.isNotBlank()) PinkPrimary else TextLight.copy(alpha = 0.5f),
                    playTrigger = playTrigger,
                    modifier = Modifier.size(20.dp)
                )
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = {
                    if (state.suName.isNotBlank()) submitName()
                },
                onDone = {
                    if (state.suName.isNotBlank()) submitName()
                }
            ),
            inputTestTag = "auth_signup_name_input",
            isError = state.errorMessage != null,
            modifier = Modifier
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        )
    }
}

@Composable
internal fun SignUpEmailStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onContinueToPassword: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 2, "email")
    }

    fun submitEmail() {
        if (state.isLoading) return
        focusManager.clearFocus()
        val trimmed = state.suEmail.trim()
        if (trimmed.isEmpty()) {
            state.errorMessage = context.getString(R.string.auth_error_enter_email)
            PiggyAnalytics.trackAuthError("signup", "email", "empty_email")
            return
        }
        if (!isValidEmailInput(trimmed)) {
            state.errorMessage = context.getString(R.string.auth_error_invalid_email_format)
            PiggyAnalytics.trackAuthError("signup", "email", "invalid_email_format")
            return
        }
        state.suEmail = trimmed
        state.errorMessage = null
        PiggyAnalytics.trackAuthAction("signup", "email", "completed")
        onContinueToPassword()
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 2,
        title = stringResource(R.string.auth_signup_email_title),
        subtitle = stringResource(R.string.auth_signup_email_subtitle),
        primaryButtonText = stringResource(R.string.auth_btn_next),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "email", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitEmail() },
        primaryEnabled = isValidEmailInput(state.suEmail),
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        primaryButtonTestTag = "auth_signup_email_next_button"
    ) {
        AuthMinimalTextField(
            value = state.suEmail,
            onValueChange = {
                state.suEmail = it
                state.errorMessage = null
            },
            placeholder = stringResource(R.string.auth_email_placeholder),
            fontSize = 23.sp,
            autoFocus = true,
            showUnderline = false,
            trailingContent = { playTrigger ->
                UseAnimationsLottieIcon(
                    assetFileName = "mail.json",
                    tint = if (isValidEmailInput(state.suEmail)) PinkPrimary else TextLight.copy(alpha = 0.5f),
                    playTrigger = playTrigger,
                    modifier = Modifier.size(20.dp)
                )
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = {
                    if (isValidEmailInput(state.suEmail)) submitEmail()
                },
                onDone = {
                    if (isValidEmailInput(state.suEmail)) submitEmail()
                }
            ),
            inputTestTag = "auth_signup_email_input",
            isError = state.errorMessage != null,
            modifier = Modifier
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        )
    }
}

@Composable
internal fun SignUpPasswordStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onNavigateToOtp: () -> Unit,
    onNavigateToAvatarDirectly: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var pwdVisible by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 3, "password")
    }

    fun submitPasswordAndRegister() {
        if (state.isLoading) return
        focusManager.clearFocus()
        if (state.suName.isBlank() || state.suEmail.isBlank() || state.suPassword.isBlank()) {
            state.errorMessage = context.getString(R.string.auth_error_enter_password)
            PiggyAnalytics.trackAuthError("signup", "password", "empty_password")
            return
        }
        PiggyAnalytics.trackAuthAction(
            "signup",
            "password",
            "submitted",
            mapOf("password_strength_tier" to calculatePasswordStrength(state.suPassword))
        )
        state.isCompletingProfile = true
        state.isLoading = true
        state.errorMessage = null
        scope.launch {
            try {
                val parts = state.suName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                val first = parts.firstOrNull() ?: state.suName.trim()
                val last = if (parts.size > 1) parts.drop(1).joinToString(" ") else ""

                Clerk.auth.signUp {
                    email = state.suEmail.trim()
                    password = state.suPassword
                    firstName = first
                    if (last.isNotBlank()) {
                        lastName = last
                    }
                }.onSuccess { su ->
                    state.activeSignUp = su
                    state.activeSignIn = null
                    if (su.status == SignUp.Status.COMPLETE) {
                        val sid = su.createdSessionId
                        if (!sid.isNullOrBlank()) {
                            Clerk.auth.setActive(sid)
                                .onSuccess {
                                    state.isLoading = false
                                    PiggyAnalytics.trackAuthAction("signup", "password", "instant_complete")
                                    onNavigateToAvatarDirectly()
                                }
                                .onFailure { setActiveErr ->
                                    state.isLoading = false
                                    PiggyAnalytics.trackAuthError("signup", "password", "set_active_failed")
                                    state.errorMessage = getClerkAuthErrorMessage(context, setActiveErr)
                                }
                        } else {
                            state.isLoading = false
                            PiggyAnalytics.trackAuthError("signup", "password", "missing_session_id")
                            state.errorMessage = context.getString(R.string.auth_error_signin_incomplete)
                        }
                    } else {
                        su.sendEmailCode()
                            .onSuccess {
                                state.suOtp = ""
                                state.isLoading = false
                                PiggyAnalytics.trackAuthAction("signup", "password", "otp_sent")
                                onNavigateToOtp()
                            }
                            .onFailure { err ->
                                state.isLoading = false
                                val errMsg = getClerkAuthErrorMessage(context, err)
                                val isConnErr = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
                                    throwable = (err as? com.clerk.api.network.serialization.ClerkResult.Failure<*>)?.throwable,
                                    rawMessage = errMsg
                                ) != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN
                                PiggyAnalytics.trackAuthError("signup", "password", if (isConnErr) "network_error" else "send_otp_failed")
                                state.errorMessage = if (isConnErr) {
                                    errMsg
                                } else {
                                    context.getString(R.string.auth_error_send_otp_failed, errMsg)
                                }
                            }
                    }
                }.onFailure { err ->
                    state.isLoading = false
                    PiggyAnalytics.trackAuthError("signup", "password", "signup_rejected")
                    state.errorMessage = getClerkAuthErrorMessage(context, err)
                }
            } catch (e: Exception) {
                state.isLoading = false
                PiggyAnalytics.trackError("auth_signup_password", e, errorCategory = "unexpected_error")
                state.errorMessage = getClerkAuthErrorMessage(context, e)
            }
        }
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 3,
        title = stringResource(R.string.auth_signup_password_title),
        subtitle = stringResource(R.string.auth_signup_password_subtitle),
        primaryButtonText = stringResource(R.string.auth_btn_next),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "password", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitPasswordAndRegister() },
        primaryEnabled = state.suPassword.isNotBlank(),
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        primaryButtonTestTag = "auth_signup_password_next_button"
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        ) {
            AuthMinimalTextField(
            value = state.suPassword,
            onValueChange = {
                state.suPassword = it
                state.errorMessage = null
            },
            placeholder = stringResource(R.string.auth_password_placeholder),
            fontSize = 23.sp,
            autoFocus = true,
            showUnderline = false,
            visualTransformation = if (pwdVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingContent = { _ ->
                IconButton(
                    onClick = { pwdVisible = !pwdVisible },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (pwdVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.auth_password_label),
                        tint = TextLight
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (state.suPassword.isNotBlank() && !state.isLoading) {
                        submitPasswordAndRegister()
                    }
                }
            ),
            inputTestTag = "auth_signup_password_input",
            isError = state.errorMessage != null
        )
        }

        AnimatedVisibility(visible = state.suPassword.isNotEmpty()) {
            val strength = calculatePasswordStrength(state.suPassword)
            val strengthColor = when (strength) {
                1 -> PinkPrimary
                2 -> Color(0xFFF59E0B)
                3 -> Color(0xFF3B82F6)
                4 -> Color(0xFF10B981)
                else -> Color.Transparent
            }
            val strengthText = when (strength) {
                1 -> stringResource(R.string.auth_strength_weak)
                2 -> stringResource(R.string.auth_strength_fair)
                3 -> stringResource(R.string.auth_strength_good)
                4 -> stringResource(R.string.auth_strength_strong)
                else -> ""
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        for (i in 1..4) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (strength >= i) strengthColor else Color(0xFFE2E8F0)
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = strengthText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = strengthColor
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignUpAvatarStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onContinueToPhone: () -> Unit
) {
    val context = LocalContext.current
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var selectedRawUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var avatarIconTrigger by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 5, "avatar")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedRawUri = uri
            PiggyAnalytics.trackAuthAction("signup", "avatar", "gallery_image_selected")
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempCameraCaptureUri != null) {
            selectedRawUri = tempCameraCaptureUri
            PiggyAnalytics.trackAuthAction("signup", "avatar", "camera_photo_captured")
        }
    }

    if (showPhotoSourceSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle(color = NavyDark.copy(alpha = 0.2f)) },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 8.dp, bottom = 36.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.profile_photo_sheet_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark
                    )
                    IconButton(
                        onClick = { showPhotoSourceSheet = false },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.close_btn),
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    onClick = {
                        PiggyAnalytics.trackAuthAction("signup", "avatar", "choose_gallery")
                        showPhotoSourceSheet = false
                        try {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        } catch (e: Exception) {
                            Log.e("AuthScreen", "Failed to launch picker", e)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFF1F5F9))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(PinkPrimary.copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = PinkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(R.string.choose_from_gallery),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyDark,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    onClick = {
                        PiggyAnalytics.trackAuthAction("signup", "avatar", "choose_camera")
                        showPhotoSourceSheet = false
                        try {
                            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
                            val tempFile = File(sharedDir, "camera_signup_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                tempFile
                            )
                            tempCameraCaptureUri = uri
                            cameraLauncher.launch(uri)
                        } catch (e: Exception) {
                            Log.e("AuthScreen", "Failed to launch camera", e)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFF1F5F9))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color(0xFF3B82F6).copy(alpha = 0.12f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF3B82F6),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(R.string.take_photo),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyDark,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (selectedRawUri != null) {
        ImageCropEditorDialog(
            imageUri = selectedRawUri!!,
            onDismiss = { selectedRawUri = null },
            onConfirm = { croppedUri ->
                selectedRawUri = null
                state.suAvatarUri = croppedUri
                state.suAvatarScale = 1f
                state.suAvatarOffset = Offset.Zero
                PiggyAnalytics.trackAuthAction("signup", "avatar", "photo_cropped")
            }
        )
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 5,
        title = stringResource(R.string.auth_avatar_title),
        subtitle = stringResource(R.string.auth_avatar_subtitle),
        primaryButtonText = stringResource(R.string.auth_btn_next),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "avatar", "back_clicked")
            onBack()
        },
        onPrimaryClick = {
            if (!state.isLoading && state.suAvatarUri != null) {
                PiggyAnalytics.trackAuthAction("signup", "avatar", "next_clicked", mapOf("has_avatar" to true))
                onContinueToPhone()
            }
        },
        primaryEnabled = state.suAvatarUri != null,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        headerIconAsset = "camera.json",
        headerIconPlayTrigger = avatarIconTrigger,
        onHeaderIconClick = { avatarIconTrigger++ },
        primaryButtonTestTag = "auth_avatar_next_button"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .size(204.dp)
                    .onSizeChanged { if (it.width > 0) state.suAvatarViewportPx = it.width }
                    .clip(CircleShape)
                    .background(Color(0xFFF8FAFC))
                    .border(2.5.dp, PinkPrimaryContainer, CircleShape)
                    .clickable {
                        avatarIconTrigger++
                        showPhotoSourceSheet = true
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            state.suAvatarScale = (state.suAvatarScale * zoom).coerceIn(1f, 5f)
                            state.suAvatarOffset += pan
                        }
                    }
                    .testTag("auth_avatar_picker_circle"),
                contentAlignment = Alignment.Center
            ) {
                if (state.suAvatarUri != null) {
                    AsyncImage(
                        model = state.suAvatarUri,
                        contentDescription = stringResource(R.string.auth_avatar_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = state.suAvatarScale,
                                scaleY = state.suAvatarScale,
                                translationX = state.suAvatarOffset.x,
                                translationY = state.suAvatarOffset.y
                            )
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = stringResource(R.string.auth_avatar_choose),
                            modifier = Modifier.size(48.dp),
                            tint = PinkPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.auth_avatar_choose),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextLight,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedButton(
                onClick = {
                    avatarIconTrigger++
                    showPhotoSourceSheet = true
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("auth_avatar_choose_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = PinkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (state.suAvatarUri != null) R.string.auth_avatar_change
                            else R.string.auth_avatar_choose
                        ),
                        color = NavyDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun SignUpPhoneStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onContinueToBirthDate: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val isPhoneEnteredAndValid = state.suPhone.isNotBlank() && isValidOptionalPhone(state.suPhone)

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 6, "phone")
    }

    fun submitPhone() {
        if (state.isLoading) return
        focusManager.clearFocus()
        val trimmed = state.suPhone.trim()
        if (trimmed.isEmpty() || !isValidOptionalPhone(trimmed)) {
            state.errorMessage = context.getString(R.string.auth_error_invalid_phone)
            PiggyAnalytics.trackAuthError("signup", "phone", "invalid_phone")
            return
        }
        state.suPhone = trimmed
        state.errorMessage = null
        PiggyAnalytics.trackAuthAction("signup", "phone", "completed")
        onContinueToBirthDate()
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 6,
        title = stringResource(R.string.auth_signup_phone_title),
        subtitle = stringResource(R.string.auth_signup_phone_subtitle),
        primaryButtonText = stringResource(R.string.auth_btn_next),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "phone", "back_clicked")
            onBack()
        },
        onPrimaryClick = { submitPhone() },
        primaryEnabled = isPhoneEnteredAndValid,
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        secondaryActionText = stringResource(R.string.auth_avatar_skip),
        onSecondaryActionClick = {
            if (state.isLoading) return@AuthMultiStepScaffold
            PiggyAnalytics.trackAuthAction("signup", "phone", "skipped")
            focusManager.clearFocus()
            state.suPhone = ""
            state.errorMessage = null
            onContinueToBirthDate()
        },
        primaryButtonTestTag = "auth_signup_phone_next_button",
        secondaryButtonTestTag = "auth_signup_phone_skip_button"
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        ) {
            AuthMinimalTextField(
                value = state.suPhone,
                onValueChange = { next ->
                    state.suPhone = next
                    state.errorMessage = null
                },
                placeholder = stringResource(R.string.auth_phone_input_placeholder),
                fontSize = 23.sp,
                autoFocus = true,
                showUnderline = false,
                trailingContent = { playTrigger ->
                    UseAnimationsLottieIcon(
                        assetFileName = "phone.json",
                        tint = if (isPhoneEnteredAndValid) PinkPrimary else TextLight.copy(alpha = 0.5f),
                        playTrigger = playTrigger,
                        modifier = Modifier.size(20.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { if (isPhoneEnteredAndValid) submitPhone() },
                    onDone = { if (isPhoneEnteredAndValid) submitPhone() }
                ),
                inputTestTag = "auth_phone_input",
                isError = state.suPhone.isNotBlank() && !isValidOptionalPhone(state.suPhone)
            )
        }
    }
}

@Composable
internal fun SignUpBirthDateStep(
    state: AuthFlowState,
    onBack: () -> Unit,
    onSubmitProfile: (saveBirthDate: Boolean) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var formattedBirthDisplay by remember { mutableStateOf("") }
    var wheelIconTrigger by remember { mutableIntStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        PiggyAnalytics.trackAuthStepViewed("signup", 7, "birthdate")
    }

    AuthMultiStepScaffold(
        totalSteps = SIGN_UP_TOTAL_STEPS,
        currentStep = 7,
        title = stringResource(R.string.auth_signup_age_title),
        subtitle = stringResource(R.string.auth_signup_age_subtitle),
        primaryButtonText = stringResource(R.string.auth_avatar_finish),
        onBackClick = {
            PiggyAnalytics.trackAuthAction("signup", "birthdate", "back_clicked")
            onBack()
        },
        onPrimaryClick = {
            if (!state.isLoading && state.suBirthDate.isNotBlank()) {
                PiggyAnalytics.trackAuthAction("signup", "birthdate", "finished_with_birthdate")
                focusManager.clearFocus()
                onSubmitProfile(true)
            }
        },
        primaryEnabled = state.suBirthDate.isNotBlank(),
        isLoading = state.isLoading,
        errorMessage = state.errorMessage,
        primaryButtonTestTag = "auth_signup_age_finish_button"
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { wheelIconTrigger++ },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UseAnimationsLottieIcon(
                    assetFileName = "calendar.json",
                    tint = PinkPrimary,
                    playTrigger = wheelIconTrigger,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.auth_birthdate_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextLight
                )
            }

            if (formattedBirthDisplay.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = PinkPrimaryContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = formattedBirthDisplay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PinkPrimary,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .piggyReplayMask()
                            .testTag("auth_birthdate_preview")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
        ) {
            AuthInlineBirthDateWheel(
                birthDateIso = state.suBirthDate,
                onBirthDateChanged = { iso, display ->
                    state.suBirthDate = iso
                    formattedBirthDisplay = display
                },
                onWheelInteracted = { wheelIconTrigger++ }
            )
        }
    }
}
