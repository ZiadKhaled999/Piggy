package com.oryno.piggy_ledger.ui.auth

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.clerk.api.Clerk
import com.clerk.api.network.model.error.ClerkErrorResponse
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.signin.SignIn
import com.clerk.api.signup.SignUp
import com.clerk.api.user.User
import com.clerk.api.user.reload
import com.clerk.api.user.setProfileImage
import com.clerk.api.user.update
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.PiggyLedgerViewModel
import com.oryno.piggy_ledger.ui.extractClerkBirthDate
import com.oryno.piggy_ledger.ui.extractClerkCreatedAtMillis
import com.oryno.piggy_ledger.ui.extractClerkPhone
import com.oryno.piggy_ledger.ui.photoeditor.PhotoEditorBitmapEngine
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.FileOutputStream
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

@Serializable
data object AuthWelcomeRoute

@Serializable
data object AuthSignInGraph

@Serializable
data object SignInEmailStepRoute

@Serializable
data object SignInOtpStepRoute

@Serializable
data object AuthSignUpGraph

@Serializable
data object SignUpNameStepRoute

@Serializable
data object SignUpEmailStepRoute

@Serializable
data object SignUpPasswordStepRoute

@Serializable
data object SignUpOtpStepRoute

@Serializable
data object SignUpAvatarStepRoute

@Serializable
data object SignUpPhoneStepRoute

@Serializable
data object SignUpBirthDateStepRoute

@Stable
internal class AuthFlowState {
    var siEmail by mutableStateOf("")

    var suName by mutableStateOf("")
    var suEmail by mutableStateOf("")
    var suPassword by mutableStateOf("")
    var suOtp by mutableStateOf("")

    var suAvatarUri by mutableStateOf<Uri?>(null)
    var suAvatarScale by mutableFloatStateOf(1f)
    var suAvatarOffset by mutableStateOf(Offset.Zero)
    var suAvatarViewportPx by mutableIntStateOf(0)

    var suPhone by mutableStateOf("")
    var suBirthDate by mutableStateOf(defaultBirthDateIso())

    var activeSignUp by mutableStateOf<SignUp?>(null)
    var activeSignIn by mutableStateOf<SignIn?>(null)

    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var isCompletingProfile by mutableStateOf(false)
}

internal fun defaultBirthDateIso(): String {
    val defaultYear = (Calendar.getInstance().get(Calendar.YEAR) - 25).coerceAtLeast(1920)
    return formatBirthDateIso(defaultYear, 1, 1)
}

internal fun formatBirthDateIso(year: Int, month: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

internal fun formatBirthDateDisplay(
    year: Int,
    month: Int,
    day: Int,
    locale: Locale = Locale.getDefault()
): String {
    val monthName = DateFormatSymbols.getInstance(locale).months.getOrNull(month - 1)
        ?.takeIf { it.isNotBlank() }
        ?: month.toString()
    return "$day $monthName $year"
}

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

internal fun isValidEmailInput(rawEmail: String): Boolean {
    return EMAIL_PATTERN.matches(rawEmail.trim())
}

internal fun isValidOptionalPhone(rawPhone: String): Boolean {
    val trimmed = rawPhone.trim()
    if (trimmed.isEmpty()) return true
    if (!trimmed.all { it.isDigit() || it in charArrayOf('+', ' ', '-', '(', ')') }) {
        return false
    }
    val digitCount = trimmed.count { it.isDigit() }
    return digitCount in 7..16
}

internal fun buildClerkProfileMetadataJson(
    existingMetadata: Map<String, JsonElement>?,
    phone: String,
    birthDate: String
): String {
    val trimmedPhone = phone.trim()
    val trimmedBirthDate = birthDate.trim()
    return buildJsonObject {
        existingMetadata?.forEach { (key, value) ->
            put(key, value)
        }
        if (trimmedPhone.isNotBlank()) {
            put("phone", JsonPrimitive(trimmedPhone))
            put("phoneNumber", JsonPrimitive(trimmedPhone))
        }
        if (trimmedBirthDate.isNotBlank()) {
            put("birthDate", JsonPrimitive(trimmedBirthDate))
            put("birthday", JsonPrimitive(trimmedBirthDate))
        }
    }.toString()
}

internal fun calculatePasswordStrength(password: String): Int {
    if (password.isEmpty()) return 0
    var strength = 0
    if (password.length >= 8) strength++
    if (password.any { it.isLowerCase() }) strength++
    if (password.any { it.isUpperCase() }) strength++
    if (password.any { it.isDigit() }) strength++
    if (password.any { !it.isLetterOrDigit() }) strength++
    return minOf(4, strength)
}

internal suspend fun saveAuthProfileToClerkAndComplete(
    context: Context,
    viewModel: PiggyLedgerViewModel,
    state: AuthFlowState,
    clerkUserSnapshot: User?,
    saveBirthDate: Boolean,
    onAuthSuccess: () -> Unit
) {
    state.isLoading = true
    state.errorMessage = null

    val trimmedPhone = state.suPhone.trim()
    val trimmedBirthDate = if (saveBirthDate) state.suBirthDate.trim() else ""

    if (!isValidOptionalPhone(trimmedPhone)) {
        state.isLoading = false
        state.errorMessage = context.getString(R.string.auth_error_invalid_phone)
        PiggyAnalytics.trackAuthError("signup", "profile_save", "invalid_phone")
        return
    }

    try {
        val currentUser = Clerk.userFlow.value ?: Clerk.user ?: clerkUserSnapshot

        // Upload cropped/transformed profile image if the user picked one
        val avatarUri = state.suAvatarUri
        if (currentUser != null && avatarUri != null) {
            val avatarScale = state.suAvatarScale
            val avatarOffset = state.suAvatarOffset
            val avatarViewportPx = state.suAvatarViewportPx
            withContext(Dispatchers.IO) {
                val tempFile = File(context.cacheDir, "clerk_avatar_${System.currentTimeMillis()}.jpg")
                val clerkCompressedFile = File(context.cacheDir, "compressed_${tempFile.name}")
                try {
                    val rendered = renderTransformedAvatarJpeg(
                        context = context,
                        avatarUri = avatarUri,
                        scale = avatarScale,
                        offset = avatarOffset,
                        viewportPx = avatarViewportPx,
                        outFile = tempFile
                    )
                    if (!rendered) {
                        if (avatarUri.scheme == "file" && !avatarUri.path.isNullOrBlank()) {
                            File(avatarUri.path!!).takeIf { it.exists() }?.copyTo(tempFile, overwrite = true)
                        } else {
                            context.contentResolver.openInputStream(avatarUri)?.use { input ->
                                FileOutputStream(tempFile).use { output ->
                                    input.copyTo(output)
                                }
                            }
                        }
                    }
                    if (tempFile.exists() && tempFile.length() > 0L) {
                        currentUser.setProfileImage(tempFile)
                    }
                } catch (e: Exception) {
                    Log.e("AuthScreen", "Failed to upload avatar to Clerk", e)
                    PiggyAnalytics.trackError("auth_avatar_upload", e, errorCategory = "clerk_avatar_upload_failed")
                } finally {
                    if (tempFile.exists()) tempFile.delete()
                    if (clerkCompressedFile.exists()) clerkCompressedFile.delete()
                }
            }
        }

        // Save phone & birthDate to Clerk unsafeMetadata exactly like ProfileSettingsView
        if (currentUser != null &&
            (trimmedPhone.isNotBlank() || trimmedBirthDate.isNotBlank())
        ) {
            val metadataJson = buildClerkProfileMetadataJson(
                existingMetadata = currentUser.unsafeMetadata,
                phone = trimmedPhone,
                birthDate = trimmedBirthDate
            )
            val updateResult = withContext(Dispatchers.IO) {
                currentUser.update(User.UpdateParams(unsafeMetadata = metadataJson))
            }
            if (updateResult is ClerkResult.Failure<*>) {
                state.isLoading = false
                state.errorMessage = context.getString(
                    R.string.auth_error_save_profile_failed,
                    getClerkAuthErrorMessage(context, updateResult)
                )
                PiggyAnalytics.trackAuthError("signup", "profile_save", "clerk_metadata_update_failed")
                return
            }
            withContext(Dispatchers.IO) {
                try {
                    currentUser.reload()
                } catch (e: Exception) {
                    Log.w("AuthScreen", "Clerk reload after profile update failed: ${e.message}")
                }
            }
        } else if (currentUser != null && avatarUri != null) {
            withContext(Dispatchers.IO) {
                try {
                    currentUser.reload()
                } catch (_: Exception) {}
            }
        }

        val refreshed = Clerk.userFlow.value ?: Clerk.user ?: currentUser
        val email = refreshed?.primaryEmailAddress?.emailAddress ?: state.suEmail.trim()
        val name = listOfNotNull(refreshed?.firstName, refreshed?.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { state.suName.trim().ifBlank { "User" } }
        val photoUrl = refreshed?.imageUrl?.ifBlank { avatarUri?.toString() ?: "" }
            ?: avatarUri?.toString()
            ?: ""
        val clerkUserId = refreshed?.id ?: ""
        val resolvedPhone = trimmedPhone.ifBlank { extractClerkPhone(refreshed) }
        val resolvedBirthDate = trimmedBirthDate.ifBlank { extractClerkBirthDate(refreshed) }

        state.isCompletingProfile = false
        viewModel.setAuthUser(
            email = email,
            name = name,
            photoUrl = photoUrl,
            clerkUserId = clerkUserId,
            phone = resolvedPhone,
            birthDate = resolvedBirthDate,
            createdAtMillis = extractClerkCreatedAtMillis(refreshed)
        )
        viewModel.triggerCloudSync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(
                context = context,
                force = true,
                explicitEmail = email
            )
        }
        PiggyAnalytics.trackAuthAction(
            flow = "signup",
            stepName = "complete",
            action = "profile_completed",
            extra = mapOf(
                "has_avatar" to (avatarUri != null),
                "has_phone" to resolvedPhone.isNotBlank(),
                "has_birth_date" to resolvedBirthDate.isNotBlank()
            )
        )
        com.oryno.piggy_ledger.data.StreakManager.recordAction(context)
        com.oryno.piggy_ledger.data.StreakManager.markPendingWelcomeSheet(context)
        viewModel.refreshStreak()
        state.isLoading = false
        onAuthSuccess()
    } catch (e: Exception) {
        Log.e("AuthScreen", "Failed saving auth profile to Clerk", e)
        PiggyAnalytics.trackError("auth_profile_complete", e, errorCategory = "unexpected_error")
        state.isLoading = false
        state.errorMessage = context.getString(
            R.string.auth_error_save_profile_failed,
            com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeOrFallback(
                context = context,
                throwable = e,
                rawMessage = e.message,
                fallbackRes = R.string.auth_error_generic
            )
        )
    }
}

internal fun getClerkAuthErrorMessage(context: Context, err: Any?): String {
    var rawMessage = ""
    var rawCode = ""
    var rawThrowable: Throwable? = null
    if (err is ClerkResult.Failure<*>) {
        val errorResponse = err.error as? ClerkErrorResponse
        val clerkError = errorResponse?.errors?.firstOrNull()
        rawCode = clerkError?.code ?: ""
        rawThrowable = err.throwable
        rawMessage = clerkError?.longMessage ?: clerkError?.message ?: err.throwable?.message ?: ""
    } else if (err is Throwable) {
        rawThrowable = err
        rawMessage = err.message ?: ""
    } else if (err is String) {
        rawMessage = err
    } else if (err != null) {
        rawMessage = err.toString()
    }

    val lowerMsg = rawMessage.lowercase()
    val lowerCode = rawCode.lowercase()

    // Check network / DNS / TLS / timeout / server availability first so users never see raw hostnames.
    val errorKind = com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.classify(
        throwable = rawThrowable,
        rawMessage = rawMessage
    )
    if (errorKind != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNKNOWN &&
        errorKind != com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.ErrorKind.UNAUTHORIZED
    ) {
        return context.getString(com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.stringResFor(errorKind))
    }

    return when {
        lowerCode.contains("pwned") || lowerMsg.contains("breach") || lowerMsg.contains("pwned") || lowerMsg.contains("compromised") || lowerMsg.contains("data breach") ->
            context.getString(R.string.clerk_error_password_pwned)
        lowerCode.contains("too_short") || (lowerMsg.contains("password") && (lowerMsg.contains("short") || lowerMsg.contains("at least 8") || lowerMsg.contains("minimum 8") || lowerMsg.contains("length"))) ->
            context.getString(R.string.clerk_error_password_too_short)
        lowerCode.contains("lowercase") || (lowerMsg.contains("password") && lowerMsg.contains("lowercase")) ->
            context.getString(R.string.clerk_error_password_lowercase)
        lowerCode.contains("uppercase") || (lowerMsg.contains("password") && lowerMsg.contains("uppercase")) ->
            context.getString(R.string.clerk_error_password_uppercase)
        lowerCode.contains("digit") || lowerCode.contains("number") || (lowerMsg.contains("password") && (lowerMsg.contains("digit") || lowerMsg.contains("number"))) ->
            context.getString(R.string.clerk_error_password_number)
        lowerCode.contains("special") || lowerCode.contains("symbol") || (lowerMsg.contains("password") && (lowerMsg.contains("symbol") || lowerMsg.contains("special"))) ->
            context.getString(R.string.clerk_error_password_special)
        lowerCode.contains("identifier_exists") || lowerCode.contains("already_exists") || lowerMsg.contains("already exists") || lowerMsg.contains("taken") ->
            context.getString(R.string.clerk_error_identifier_exists)
        lowerCode.contains("identifier_invalid") || lowerCode.contains("email_address_invalid") || lowerMsg.contains("invalid email") || lowerMsg.contains("enter a valid email") ->
            context.getString(R.string.clerk_error_invalid_email)
        lowerCode.contains("password_incorrect") || lowerMsg.contains("incorrect password") || lowerMsg.contains("wrong password") || lowerMsg.contains("invalid password") || lowerMsg.contains("password is wrong") ->
            context.getString(R.string.clerk_error_password_incorrect)
        lowerCode.contains("code_incorrect") || lowerMsg.contains("incorrect code") || lowerMsg.contains("invalid code") || lowerMsg.contains("verification code is incorrect") || lowerMsg.contains("incorrect verification") ->
            context.getString(R.string.clerk_error_code_incorrect)
        lowerCode.contains("code_expired") || lowerMsg.contains("code has expired") || lowerMsg.contains("code expired") ->
            context.getString(R.string.clerk_error_code_expired)
        lowerCode.contains("too_many") || lowerCode.contains("rate_limit") || lowerMsg.contains("too many") || lowerMsg.contains("rate limit") || lowerMsg.contains("try again later") ->
            context.getString(R.string.clerk_error_too_many_attempts)
        lowerCode.contains("session_exists") || lowerMsg.contains("session already exists") || lowerMsg.contains("already signed in") ->
            context.getString(R.string.clerk_error_session_exists)
        else -> com.oryno.piggy_ledger.ui.UserFriendlyErrorMapper.sanitizeOrFallback(
            context = context,
            throwable = rawThrowable,
            rawMessage = rawMessage,
            fallbackRes = R.string.auth_error_generic
        )
    }
}

internal fun openEmailClientApp(context: Context) {
    val pm = context.packageManager
    val gmailIntent = pm.getLaunchIntentForPackage("com.google.android.gm")?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (gmailIntent != null) {
        val launched = runCatching { context.startActivity(gmailIntent) }.isSuccess
        if (launched) return
    }
    val emailAppIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_APP_EMAIL)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(emailAppIntent)
    }.onFailure {
        Toast.makeText(
            context,
            context.getString(R.string.auth_otp_gmail_not_found),
            Toast.LENGTH_SHORT
        ).show()
    }
}

internal fun renderTransformedAvatarJpeg(
    context: Context,
    avatarUri: Uri,
    scale: Float,
    offset: Offset,
    viewportPx: Int,
    outFile: File,
    outSizePx: Int = 600
): Boolean {
    val source = PhotoEditorBitmapEngine.loadOrientedBitmap(context, avatarUri, maxDimension = 1600) ?: return false
    val output = Bitmap.createBitmap(outSizePx, outSizePx, Bitmap.Config.ARGB_8888)
    return try {
        val bmpW = source.width.toFloat().coerceAtLeast(1f)
        val bmpH = source.height.toFloat().coerceAtLeast(1f)
        val effectiveViewport = if (viewportPx > 0) viewportPx.toFloat() else outSizePx.toFloat()
        val baseCropScale = maxOf(effectiveViewport / bmpW, effectiveViewport / bmpH)
        val outScale = outSizePx.toFloat() / effectiveViewport
        val clampedScale = scale.coerceIn(1f, 5f)
        val totalScale = baseCropScale * clampedScale * outScale

        val matrix = Matrix().apply {
            postTranslate(-bmpW / 2f, -bmpH / 2f)
            postScale(totalScale, totalScale)
            postTranslate(
                outSizePx / 2f + offset.x * outScale,
                outSizePx / 2f + offset.y * outScale
            )
        }

        val canvas = Canvas(output)
        canvas.drawColor(android.graphics.Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)

        FileOutputStream(outFile).use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        true
    } finally {
        source.recycle()
        output.recycle()
    }
}
