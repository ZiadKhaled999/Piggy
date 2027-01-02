package com.oryno.piggy_ledger.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.clerk.api.Clerk
import com.oryno.piggy_ledger.R
import com.oryno.piggy_ledger.ui.auth.AuthFlowState
import com.oryno.piggy_ledger.ui.auth.AuthOtpVerificationStep
import com.oryno.piggy_ledger.ui.auth.AuthSignInGraph
import com.oryno.piggy_ledger.ui.auth.AuthSignUpGraph
import com.oryno.piggy_ledger.ui.auth.AuthWelcomeRoute
import com.oryno.piggy_ledger.ui.auth.AuthWelcomeShowcase
import com.oryno.piggy_ledger.ui.auth.SIGN_UP_TOTAL_STEPS
import com.oryno.piggy_ledger.ui.auth.SignInEmailStep
import com.oryno.piggy_ledger.ui.auth.SignInEmailStepRoute
import com.oryno.piggy_ledger.ui.auth.SignInOtpStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpAvatarStep
import com.oryno.piggy_ledger.ui.auth.SignUpAvatarStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpBirthDateStep
import com.oryno.piggy_ledger.ui.auth.SignUpBirthDateStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpEmailStep
import com.oryno.piggy_ledger.ui.auth.SignUpEmailStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpNameStep
import com.oryno.piggy_ledger.ui.auth.SignUpNameStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpOtpStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpPasswordStep
import com.oryno.piggy_ledger.ui.auth.SignUpPasswordStepRoute
import com.oryno.piggy_ledger.ui.auth.SignUpPhoneStep
import com.oryno.piggy_ledger.ui.auth.SignUpPhoneStepRoute
import com.oryno.piggy_ledger.ui.auth.saveAuthProfileToClerkAndComplete
import com.oryno.piggy_ledger.ui.theme.NavyDark
import com.oryno.piggy_ledger.ui.theme.PinkPrimary
import com.oryno.piggy_ledger.ui.theme.TextLight
import com.oryno.piggy_ledger.analytics.PiggyAnalytics
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    viewModel: PiggyLedgerViewModel,
    onAuthSuccess: () -> Unit
) {
    val user by Clerk.userFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val authState = remember { AuthFlowState() }
    var showActionSheet by remember { mutableStateOf(false) }

    // Auto-complete login when a Clerk session already exists outside multi-step onboarding
    LaunchedEffect(user, authState.isCompletingProfile) {
        if (user != null && !authState.isCompletingProfile) {
            val email = user?.primaryEmailAddress?.emailAddress ?: ""
            val name = listOfNotNull(user?.firstName, user?.lastName)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { user?.firstName ?: "" }
            val photoUrl = user?.imageUrl ?: authState.suAvatarUri?.toString() ?: ""
            val clerkUserId = user?.id ?: ""
            val phone = extractClerkPhone(user)
            val birthDate = extractClerkBirthDate(user)
            viewModel.setAuthUser(
                email = email,
                name = name,
                photoUrl = photoUrl,
                clerkUserId = clerkUserId,
                phone = phone,
                birthDate = birthDate,
                createdAtMillis = extractClerkCreatedAtMillis(user)
            )
            viewModel.triggerCloudSync()
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                com.oryno.piggy_ledger.service.FcmTokenManager.syncTokenWithBackendIfSignedIn(
                    context = context,
                    force = true,
                    explicitEmail = email
                )
            }
            PiggyAnalytics.trackAuthAction(
                flow = "session",
                stepName = "auto_complete",
                action = "session_restored"
            )
            onAuthSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = AuthWelcomeRoute,
            enterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(280)
                ) + fadeIn(tween(220))
            },
            exitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(280)
                ) + fadeOut(tween(180))
            },
            popEnterTransition = {
                slideIntoContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(280)
                ) + fadeIn(tween(220))
            },
            popExitTransition = {
                slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(280)
                ) + fadeOut(tween(180))
            }
        ) {
            composable<AuthWelcomeRoute> {
                LaunchedEffect(Unit) {
                    PiggyAnalytics.trackAuthStepViewed(flow = "welcome", stepIndex = 0, stepName = "welcome")
                }
                AuthWelcomeShowcase(
                    onGetStartedClick = {
                        PiggyAnalytics.trackAuthAction(flow = "welcome", stepName = "welcome", action = "get_started_clicked")
                        showActionSheet = true
                    }
                )
            }

            // Sign In Multi-Step Flow (Step 1: Email -> Step 2: Verification Code)
            navigation<AuthSignInGraph>(startDestination = SignInEmailStepRoute) {
                composable<SignInEmailStepRoute> {
                    SignInEmailStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onNavigateToOtp = {
                            navController.navigate(SignInOtpStepRoute) {
                                launchSingleTop = true
                            }
                        },
                        onSwitchToSignUp = {
                            authState.suEmail = authState.siEmail
                            authState.errorMessage = null
                            navController.navigate(AuthSignUpGraph) {
                                popUpTo(AuthSignInGraph) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignInOtpStepRoute> {
                    AuthOtpVerificationStep(
                        state = authState,
                        totalSteps = 2,
                        currentStep = 2,
                        isSignUpMode = false,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onSignUpVerified = {}
                    )
                }
            }

            // Sign Up Multi-Step Flow (1: Name -> 2: Email -> 3: Password -> 4: OTP -> 5: Photo -> 6: Phone & Birth Date)
            navigation<AuthSignUpGraph>(startDestination = SignUpNameStepRoute) {
                composable<SignUpNameStepRoute> {
                    SignUpNameStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onContinueToEmail = {
                            navController.navigate(SignUpEmailStepRoute) {
                                launchSingleTop = true
                            }
                        },
                        onSwitchToSignIn = {
                            authState.siEmail = authState.suEmail
                            authState.isCompletingProfile = false
                            authState.errorMessage = null
                            navController.navigate(AuthSignInGraph) {
                                popUpTo(AuthSignUpGraph) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpEmailStepRoute> {
                    SignUpEmailStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onContinueToPassword = {
                            navController.navigate(SignUpPasswordStepRoute) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpPasswordStepRoute> {
                    SignUpPasswordStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onNavigateToOtp = {
                            navController.navigate(SignUpOtpStepRoute) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateToAvatarDirectly = {
                            navController.navigate(SignUpAvatarStepRoute) {
                                popUpTo(SignUpNameStepRoute) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpOtpStepRoute> {
                    AuthOtpVerificationStep(
                        state = authState,
                        totalSteps = SIGN_UP_TOTAL_STEPS,
                        currentStep = 4,
                        isSignUpMode = true,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onSignUpVerified = {
                            navController.navigate(SignUpAvatarStepRoute) {
                                popUpTo(SignUpNameStepRoute) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpAvatarStepRoute> {
                    SignUpAvatarStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onContinueToPhone = {
                            authState.errorMessage = null
                            navController.navigate(SignUpPhoneStepRoute) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpPhoneStepRoute> {
                    SignUpPhoneStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onContinueToBirthDate = {
                            authState.errorMessage = null
                            navController.navigate(SignUpBirthDateStepRoute) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<SignUpBirthDateStepRoute> {
                    SignUpBirthDateStep(
                        state = authState,
                        onBack = {
                            authState.errorMessage = null
                            navController.safePopBackStack()
                        },
                        onSubmitProfile = { saveBirthDate ->
                            scope.launch {
                                saveAuthProfileToClerkAndComplete(
                                    context = context,
                                    viewModel = viewModel,
                                    state = authState,
                                    clerkUserSnapshot = user,
                                    saveBirthDate = saveBirthDate,
                                    onAuthSuccess = onAuthSuccess
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    if (showActionSheet) {
        LaunchedEffect(Unit) {
            PiggyAnalytics.trackAuthAction(flow = "welcome", stepName = "action_sheet", action = "opened")
        }
        val actionSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                PiggyAnalytics.trackAuthAction(flow = "welcome", stepName = "action_sheet", action = "dismissed")
                showActionSheet = false
            },
            sheetState = actionSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                val isCompactSheet = maxWidth < 360.dp
                Column(
                    modifier = Modifier
                        .widthIn(max = 480.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isCompactSheet) 20.dp else 24.dp,
                            vertical = 18.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.lchr_logo_fit),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.auth_sheet_title),
                        fontSize = if (isCompactSheet) 21.sp else 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = NavyDark,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(R.string.auth_welcome_tagline),
                        fontSize = if (isCompactSheet) 13.5.sp else 14.5.sp,
                        color = TextLight,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            onClick = {
                                PiggyAnalytics.trackAuthAction(flow = "welcome", stepName = "action_sheet", action = "choose_signup")
                                showActionSheet = false
                                authState.errorMessage = null
                                navController.navigate(AuthSignUpGraph) {
                                    launchSingleTop = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("auth_sheet_signup_button"),
                            shape = RoundedCornerShape(100.dp),
                            color = PinkPrimary,
                            contentColor = Color.White,
                            shadowElevation = 2.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_sign_up_btn),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                PiggyAnalytics.trackAuthAction(flow = "welcome", stepName = "action_sheet", action = "choose_signin")
                                showActionSheet = false
                                authState.errorMessage = null
                                navController.navigate(AuthSignInGraph) {
                                    launchSingleTop = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("auth_sheet_signin_button"),
                            shape = RoundedCornerShape(100.dp),
                            color = Color.White,
                            contentColor = NavyDark,
                            border = BorderStroke(1.2.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 1.dp
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.auth_sign_in_btn),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp,
                                    color = NavyDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}
