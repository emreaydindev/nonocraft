package com.neilb.nonocraft.presentation.screens.auth.login

import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.semantics.heading
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.message
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.common.buildGoogleCredentialRequest
import com.neilb.nonocraft.common.showToast
import com.neilb.nonocraft.common.signInWithGoogle
import com.neilb.nonocraft.presentation.screens.auth.AuthViewModel
import com.neilb.nonocraft.presentation.screens.auth.components.AuthBackRow
import com.neilb.nonocraft.presentation.screens.auth.components.AuthDivider
import com.neilb.nonocraft.presentation.screens.auth.components.AuthPasswordField
import com.neilb.nonocraft.presentation.screens.auth.components.AuthTextField
import com.neilb.nonocraft.presentation.screens.auth.components.GoogleSignInButton
import com.neilb.nonocraft.presentation.screens.auth.components.InfoBanner
import com.neilb.nonocraft.presentation.screens.auth.components.PrimaryAuthButton
import com.neilb.nonocraft.presentation.screens.auth.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onNavigateBack: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
    authViewModel: AuthViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val authState by authViewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var identifier by remember { mutableStateOf("") }
    var password   by remember { mutableStateOf("") }

    LaunchedEffect(state.isSuccess) {
        if (state.isSuccess) {
            onLoginSuccess()
        }
    }

    LaunchedEffect(authState.isSuccess) {
        if (authState.isSuccess) {
            onLoginSuccess()
        }
    }

    if (state.confirmMerge) {
        AlertDialog(
            onDismissRequest = viewModel::cancelMerge,
            containerColor = SurfaceDark,
            title = { Text(stringResource(R.string.auth_guest_merge_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.auth_guest_merge_message), color = TextMuted, fontFamily = AppFont) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmMerge) {
                    Text(stringResource(R.string.auth_guest_merge_confirm), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelMerge) {
                    Text(stringResource(R.string.common_cancel), color = TextMuted, fontFamily = AppFont)
                }
            },
        )
    }

    val credentialManager = remember { CredentialManager.create(context) }
    val request = remember { buildGoogleCredentialRequest() }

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

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.auth_login_title),
                    color = TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.auth_login_subtitle),
                    color = TextSecondary,
                    fontSize = 15.sp,
                    fontFamily = AppFont,
                )
                if (state.guestHasProgress) {
                    // D§12: logging in from a guest adds its progress to that account.
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.auth_guest_merge_note),
                        color = NeonCyan,
                        fontSize = 14.sp,
                        fontFamily = AppFont,
                    )
                }
                Spacer(Modifier.height(32.dp))

                GoogleSignInButton(
                    label = stringResource(R.string.auth_sign_in_with_google),
                    onClick = {
                        scope.launch {
                            authViewModel.changeLoadingState(true)
                            signInWithGoogle(context, credentialManager, request)
                                .onSuccess { idToken -> authViewModel.googleLogin(idToken) }
                                .onFailure { e ->
                                    context.showToast(ErrorCode.GOOGLE_SIGN_IN_FAILED.toMessage(context))
                                    authViewModel.changeLoadingState(false)
                                }
                        }
                    },
                    isLoading = authState.isLoading
                )

                AuthDivider(label = stringResource(R.string.auth_or_with_email))

                if (state.error != null) {
                    InfoBanner(
                        message = stringResource(R.string.auth_login_failed),
                        subMessage = state.error!!.message(ErrorContext.LOGIN),
                        isError = true,
                        modifier = Modifier.padding(bottom = 14.dp),
                    )
                }

                AuthTextField(
                    value = identifier,
                    onValueChange = {
                        identifier = it.trim()
                    },
                    label = stringResource(R.string.auth_email_or_username),
                    placeholder = stringResource(R.string.auth_email_or_username_placeholder),
                    isError = state.error != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                )
                Spacer(Modifier.height(12.dp))

                AuthPasswordField(
                    value = password,
                    onValueChange = {
                        password = it
                    },
                    label = stringResource(R.string.auth_password),
                    isError = state.error != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = stringResource(R.string.auth_forgot_password_link),
                        color = NeonCyan,
                        fontSize = 13.sp,
                        fontFamily = AppFont,
                        modifier = Modifier.rippleClickable(onNavigateToForgotPassword),
                    )
                }

                Spacer(Modifier.height(24.dp))
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PrimaryAuthButton(
                    text = stringResource(R.string.auth_sign_in),
                    enabled = identifier.isNotEmpty() && password.isNotEmpty() && !state.isLoading,
                    isLoading = state.isLoading,
                    onClick = {
                        viewModel.login(identifier, password)
                    },
                )

                Spacer(Modifier.height(24.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = TextSecondary)) { append(stringResource(R.string.auth_no_account_prefix)) }
                        withStyle(SpanStyle(color = NeonCyan, fontWeight = FontWeight.SemiBold)) { append(stringResource(R.string.auth_sign_up)) }
                    },
                    fontSize = 13.sp,
                    fontFamily = AppFont,
                    modifier = Modifier.rippleClickable(onNavigateToRegister),
                )
            }
        }
    }
}