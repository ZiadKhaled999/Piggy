package com.oryno.piggy_ledger.ui
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.oryno.piggy_ledger.R


import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.ui.theme.SlateDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.analytics.piggyAutocaptureIgnore
import com.oryno.piggy_ledger.analytics.piggyReplayMask
import androidx.compose.material.icons.filled.CheckCircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGoalScreen(
    onGoalCreated: (String, Double) -> Unit,
    onBack: () -> Unit,
    appCurrency: String = "USD"
) {
    val context = LocalContext.current
    val currencySymbol = getCurrencySymbol(appCurrency)
    val responsive = rememberResponsiveSpec()
    var goalName by remember { mutableStateOf("") }
    var targetAmount by remember { mutableStateOf("") }
    var isOpenedBalance by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = responsive.horizontalPadding, vertical = 16.dp)
            .testTag("create_goal_screen")
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.offset(x = (-12).dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_icon), tint = NavyDark)
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(stringResource(R.string.new_goal), fontSize = responsive.sp(28f, min = 22f), fontWeight = FontWeight.ExtraBold, color = NavyDark)
        Text(stringResource(R.string.new_goal_subtitle), fontSize = responsive.sp(16f, min = 13f), color = TextLight)
        
        Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 20.dp else 32.dp))
        
        OutlinedTextField(
            value = goalName,
            onValueChange = { goalName = it },
            label = { Text(stringResource(R.string.what_are_you_saving_for), fontWeight = FontWeight.Bold) },
            placeholder = { Text(stringResource(R.string.goal_name_placeholder)) },
            textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold, color = NavyDark, fontSize = 16.sp),
            modifier = Modifier
                .fillMaxWidth()
                .piggyReplayMask()
                .piggyAutocaptureIgnore()
                .testTag("create_goal_name_field"),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = PinkPrimary.copy(alpha = 0.5f),
                focusedBorderColor = PinkPrimary,
                focusedLabelColor = PinkPrimary,
                unfocusedLabelColor = TextLight,
                cursorColor = PinkPrimary,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )
        
        Spacer(modifier = Modifier.height(20.dp))

        Text(stringResource(R.string.goal_type), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NavyDark)
        Spacer(modifier = Modifier.height(8.dp))
        
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val targetSelected = !isOpenedBalance
            val openedSelected = isOpenedBalance

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isOpenedBalance = false },
                shape = RoundedCornerShape(16.dp),
                color = if (targetSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                border = androidx.compose.foundation.BorderStroke(
                    width = if (targetSelected) 2.5.dp else 1.2.dp,
                    color = if (targetSelected) PinkPrimary else Color(0xFFE2E8F0)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.target_goal_title),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (targetSelected) PinkPrimary else NavyDark,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.target_goal_desc),
                            fontSize = 12.sp,
                            color = if (targetSelected) NavyDark.copy(alpha = 0.8f) else TextLight
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    if (targetSelected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.selected_badge),
                            tint = PinkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(1.2.dp, Color(0xFFCBD5E1), androidx.compose.foundation.shape.CircleShape)
                        )
                    }
                }
            }
            
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isOpenedBalance = true },
                shape = RoundedCornerShape(16.dp),
                color = if (openedSelected) PinkPrimary.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                border = androidx.compose.foundation.BorderStroke(
                    width = if (openedSelected) 2.5.dp else 1.2.dp,
                    color = if (openedSelected) PinkPrimary else Color(0xFFE2E8F0)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.open_savings),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (openedSelected) PinkPrimary else NavyDark,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.open_savings_desc),
                            fontSize = 12.sp,
                            color = if (openedSelected) NavyDark.copy(alpha = 0.8f) else TextLight
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    if (openedSelected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = stringResource(R.string.selected_badge),
                            tint = PinkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .border(1.2.dp, Color(0xFFCBD5E1), androidx.compose.foundation.shape.CircleShape)
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        if (!isOpenedBalance) {
            OutlinedTextField(
                value = targetAmount,
                onValueChange = { input ->
                    if (input.all { it.isDigit() || it == '.' }) {
                        targetAmount = input
                    }
                },
                leadingIcon = {
                    Text(
                        text = currencySymbol,
                        fontWeight = FontWeight.Bold,
                        color = NavyDark,
                        modifier = Modifier.padding(start = 16.dp)
                    )
                },
                label = { Text(stringResource(R.string.how_much_do_you_need), fontWeight = FontWeight.Bold) },
                placeholder = { Text(stringResource(R.string.zero_amount)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold, color = NavyDark, fontSize = 16.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .piggyReplayMask()
                    .piggyAutocaptureIgnore()
                    .testTag("create_goal_amount_field"),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedBorderColor = PinkPrimary.copy(alpha = 0.5f),
                    focusedBorderColor = PinkPrimary,
                    focusedLabelColor = PinkPrimary,
                    unfocusedLabelColor = TextLight,
                    cursorColor = PinkPrimary,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White
                )
            )
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF1F5F9))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.open_savings_hint),
                        fontSize = 13.sp,
                        color = SlateDark,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(if (responsive.isCompactHeight) 24.dp else 40.dp))
        
        Button(
            onClick = { 
                if (isSubmitting) return@Button
                try {
                    com.posthog.PostHog.capture(event = "button_clicked", properties = mapOf("button_name" to "Create Goal", "screen" to "CreateGoalScreen"))
                } catch (_: Exception) {}
                val trimmedName = goalName.trim()
                if (trimmedName.isBlank()) {
                    com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.error_enter_goal_name), Toast.LENGTH_SHORT)
                    return@Button
                }
                if (isOpenedBalance) {
                    isSubmitting = true
                    com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_goal_created), Toast.LENGTH_SHORT)
                    onGoalCreated(trimmedName, 0.0)
                } else {
                    val sanitized = targetAmount
                        .replace(currencySymbol, "", ignoreCase = true)
                        .replace(appCurrency, "", ignoreCase = true)
                        .replace(Regex("[^0-9.-]"), "")
                    val amount = sanitized.toDoubleOrNull()
                    if (amount != null && amount.isValidAmount()) {
                        isSubmitting = true
                        com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.toast_goal_created), Toast.LENGTH_SHORT)
                        onGoalCreated(trimmedName, amount)
                    } else {
                        com.oryno.piggy_ledger.ui.ToastUtil.show(context, context.getString(R.string.error_enter_valid_target_amount), Toast.LENGTH_SHORT)
                    }
                }
            },
            enabled = !isSubmitting,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .testTag("create_goal_submit"),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PinkPrimary)
        ) {
            Text(stringResource(R.string.lets_get_saving), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
