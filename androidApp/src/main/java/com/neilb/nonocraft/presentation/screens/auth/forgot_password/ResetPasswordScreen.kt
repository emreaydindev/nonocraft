package com.neilb.nonocraft.presentation.screens.auth.forgot_password

import androidx.compose.material3.TextButton
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.screens.auth.components.AuthPage
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.semantics.heading
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.common.showToast
import com.neilb.nonocraft.presentation.screens.auth.components.*
import com.neilb.nonocraft.presentation.theme.*

@Composable
fun ResetPasswordScreen(
    email: String,
    onNavigateBack: () -> Unit,
    onResetSuccess: () -> Unit,
    viewModel: ResetPasswordViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var code      by remember { mutableStateOf("") }
    var password  by remember { mutableStateOf("") }
    var confirm   by remember { mutableStateOf("") }

    val isCodeValid  = code.length == 6
    val hasMinLength = password.length >= 8
    val hasUpper     = password.any { it.isUpperCase() }
    val hasDigit     = password.any { it.isDigit() }
    val passwordsMatch = password.isNotEmpty() && password == confirm
    val allRequirementsMet = hasMinLength && hasUpper && hasDigit

    val canSubmit = isCodeValid && allRequirementsMet && passwordsMatch && !state.isLoading

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            context.showToast(context.getString(R.string.auth_password_updated), isError = false)
            onResetSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        GridBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            AuthBackRow(onBack = onNavigateBack)

            AuthPage(footer = {
                PrimaryAuthButton(
                    text = stringResource(R.string.auth_update_password),
                    enabled = canSubmit,
                    isLoading = state.isLoading,
                    onClick = { viewModel.resetPassword(email, code, password) },
                )
            }) {
                Text(
                    text = stringResource(R.string.auth_reset_title),
                    color = TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.auth_reset_sent_to, email),
                    color = TextSecondary,
                    fontSize = 15.sp,
                    fontFamily = AppFont,
                    lineHeight = 22.sp,
                )
                Spacer(Modifier.height(32.dp))

                AuthTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter { ch -> ch.isDigit() }.take(6)
                    },
                    label = stringResource(R.string.auth_verification_code),
                    placeholder = "000000",
                    isError = state.error != null,
                    errorMessage = state.error?.message(ErrorContext.RESET_PASSWORD),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.NumberPassword,
                        imeAction = ImeAction.Next,
                    ),
                )

                TextButton(onClick = { viewModel.resend(email) }, enabled = state.canResend, modifier = Modifier.align(Alignment.End)) {
                    Text(
                        text = when {
                            state.resendInSeconds > 0 && state.wasResent ->
                                stringResource(R.string.auth_reset_resent) + " · " + stringResource(R.string.verify_email_resend_in, state.resendInSeconds)
                            state.resendInSeconds > 0 -> stringResource(R.string.verify_email_resend_in, state.resendInSeconds)
                            else -> stringResource(R.string.verify_email_resend)
                        },
                        color = if (state.canResend) NeonCyan else TextMuted,
                        fontSize = 13.sp,
                        fontFamily = AppFont,
                    )
                }

                Spacer(Modifier.height(8.dp))

                AuthPasswordField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.auth_new_password),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                    ),
                )

                if (password.isNotEmpty()) {
                    PasswordStrengthBar(
                        password = password,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                Spacer(Modifier.height(12.dp))

                AuthPasswordField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = stringResource(R.string.auth_confirm_password),
                    isError = confirm.isNotEmpty() && !passwordsMatch,
                    errorMessage = if (confirm.isNotEmpty() && !passwordsMatch) stringResource(R.string.auth_passwords_dont_match) else null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                )

                if (passwordsMatch) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.auth_passwords_match),
                        color = NeonCyan.copy(alpha = 0.80f),
                        fontSize = 11.sp,
                        fontFamily = AppFont,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(SurfaceDark)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.auth_requirements),
                            color = TextMuted,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp,
                            fontFamily = AppFont,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        PasswordRequirementRow(stringResource(R.string.auth_req_min_length),   met = hasMinLength)
                        PasswordRequirementRow(stringResource(R.string.auth_req_uppercase), met = hasUpper)
                        PasswordRequirementRow(stringResource(R.string.auth_req_digit),      met = hasDigit)
                    }
                }
            }
        }
    }
}