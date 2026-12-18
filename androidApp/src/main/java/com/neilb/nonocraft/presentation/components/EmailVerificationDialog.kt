package com.neilb.nonocraft.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.screens.auth.verify.EmailVerificationViewModel
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import org.koin.androidx.compose.koinViewModel

/**
 * The inline 6-digit code dialog (D§12), shown over Publish or Comment when the server answers
 * `EMAIL_NOT_VERIFIED`. It mails a code as it opens and checks it on the sixth digit; [onVerified]
 * lets the caller retry what the user was doing.
 */
@Composable
fun EmailVerificationDialog(onVerified: () -> Unit, onDismiss: () -> Unit) {
    val viewModel: EmailVerificationViewModel = koinViewModel(key = "email-verification")
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { viewModel.start() }
    LaunchedEffect(state.isVerified) { if (state.isVerified) onVerified() }
    LaunchedEffect(state.codeSent) { if (state.codeSent) runCatching { focus.requestFocus() } }

    AlertDialog(
        onDismissRequest = { if (!state.isVerifying) onDismiss() },
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.verify_email_title), color = TextPrimary, fontFamily = AppFont) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (state.email != null) stringResource(R.string.verify_email_body, state.email!!)
                    else stringResource(R.string.verify_email_body_generic),
                    color = TextSecondary, fontFamily = AppFont,
                )
                if (!state.codeSent && state.isSending) {
                    CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(24.dp))
                }
                if (state.codeSent) {
                    OutlinedTextField(
                        value = state.code,
                        onValueChange = viewModel::onCodeChange,
                        label = { Text(stringResource(R.string.verify_email_code_label)) },
                        singleLine = true,
                        // Read-only, not disabled, while checking: a disabled field drops focus and the keyboard.
                        readOnly = state.isVerifying,
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, letterSpacing = 8.sp, color = TextPrimary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus)
                            .semantics { contentType = ContentType.SmsOtpCode },
                    )
                }
                state.error?.let { code ->
                    Text(
                        if (code == ErrorCode.INVALID_CODE) stringResource(R.string.verify_email_wrong_code) else code.toMessage(context),
                        color = DangerRed, fontFamily = AppFont, fontSize = 13.sp,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (state.codeSent) {
                    TextButton(onClick = viewModel::resend, enabled = state.canResend) {
                        Text(
                            if (state.resendInSeconds > 0) stringResource(R.string.verify_email_resend_in, state.resendInSeconds)
                            else stringResource(R.string.verify_email_resend),
                            fontFamily = AppFont,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = viewModel::submit,
                enabled = state.canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = BackgroundDark),
            ) {
                if (state.isVerifying) CircularProgressIndicator(Modifier.size(18.dp), color = BackgroundDark, strokeWidth = 2.dp)
                else Text(stringResource(R.string.verify_email_verify), fontFamily = AppFont)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isVerifying) {
                Text(stringResource(R.string.common_cancel), fontFamily = AppFont)
            }
        },
    )
}
