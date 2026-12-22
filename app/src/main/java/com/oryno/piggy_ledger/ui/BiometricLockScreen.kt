package com.oryno.piggy_ledger.ui

import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary

@Composable
fun BiometricLockScreen(
    onUnlockClick: () -> Unit,
    modifier: Modifier = Modifier,
    statusMessage: String? = null,
    showEnrollRecovery: Boolean = false,
    onOpenSecuritySettings: (() -> Unit)? = null,
    onDisableAppLock: (() -> Unit)? = null
) {
    LaunchedEffect(Unit) {
        com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackScreen("biometric_lock")
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
            .testTag("biometric_lock_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            PinkSafeVaultCanvas(
                contentDescription = stringResource(R.string.biometric_vault_animation_desc),
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 260.dp)
                    .aspectRatio(420f / 340f)
                    .clip(RoundedCornerShape(24.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Piggy Ledger",
                fontSize = responsiveTitleSize(26f, "Piggy Ledger"),
                fontWeight = FontWeight.ExtraBold,
                color = NavyDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.app_locked_privacy_desc),
                fontSize = 14.sp,
                color = Color(0xFF64748B),
                textAlign = TextAlign.Center
            )
            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = statusMessage,
                    fontSize = 13.sp,
                    color = Color(0xFFB91C1C),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .testTag("biometric_status_message")
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = {
                    com.oryno.piggy_ledger.analytics.PiggyAnalytics.trackBiometricEvent("unlock_button_clicked")
                    onUnlockClick()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 400.dp)
                    .height(52.dp)
                    .testTag("biometric_unlock_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.unlock_with_biometrics),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            if (showEnrollRecovery && onOpenSecuritySettings != null) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenSecuritySettings,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, PinkPrimary),
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 400.dp)
                        .height(52.dp)
                        .testTag("biometric_open_settings_button")
                ) {
                    Text(
                        text = stringResource(R.string.biometric_open_security_settings),
                        color = PinkPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
            if (onDisableAppLock != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onDisableAppLock,
                    modifier = Modifier.testTag("biometric_disable_lock_button")
                ) {
                    Text(
                        text = stringResource(R.string.biometric_disable_lock_recovery),
                        color = Color(0xFF64748B),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
