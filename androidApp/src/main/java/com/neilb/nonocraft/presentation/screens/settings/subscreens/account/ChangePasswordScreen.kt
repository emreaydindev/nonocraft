package com.neilb.nonocraft.presentation.screens.settings.subscreens.account

import com.neilb.nonocraft.common.showToast
import androidx.compose.ui.platform.LocalContext
import com.neilb.nonocraft.presentation.text.ErrorContext
import com.neilb.nonocraft.presentation.text.toMessage
import com.neilb.nonocraft.presentation.theme.DangerRed
import androidx.compose.ui.semantics.heading
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.*

@Composable
fun ChangePasswordScreen(
    onNavigateBack: () -> Unit,
    viewModel: ChangePasswordViewModel = koinViewModel()
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val canSubmit = currentPassword.isNotEmpty() && newPassword.length >= 8 && newPassword == confirmPassword && !isLoading

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            isLoading = event is ChangePasswordUiEvent.Loading
            when (event) {
                is ChangePasswordUiEvent.Success -> {
                    context.showToast(context.getString(R.string.settings_password_changed), isError = false)
                    onNavigateBack()
                }
                is ChangePasswordUiEvent.Error -> context.showToast(event.code.toMessage(context, ErrorContext.CHANGE_PASSWORD))
                is ChangePasswordUiEvent.Loading -> Unit
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .navigationBarsPadding()
    ) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.settings_change_password), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, modifier = Modifier.semantics { heading() })
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                CustomTextField(value = currentPassword, onValueChange = { currentPassword = it }, label = stringResource(R.string.change_password_current), isPassword = true)
                CustomTextField(value = newPassword, onValueChange = { newPassword = it }, label = stringResource(R.string.change_password_new), isPassword = true)
                CustomTextField(value = confirmPassword, onValueChange = { confirmPassword = it }, label = stringResource(R.string.change_password_repeat), isPassword = true)

                if (confirmPassword.isNotEmpty() && newPassword != confirmPassword) {
                    Text(stringResource(R.string.auth_passwords_dont_match), color = DangerRed, fontSize = 13.sp, fontFamily = AppFont)
                } else if (newPassword.isNotEmpty() && newPassword.length < 8) {
                    Text(stringResource(R.string.auth_req_min_length), color = TextMuted, fontSize = 13.sp, fontFamily = AppFont)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(NeonCyan.copy(alpha = if (canSubmit) 1f else 0.4f))
                        .rippleClickable {
                            if (canSubmit) {
                                viewModel.changePassword(currentPassword, newPassword)
                            }
                        }
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.change_password_submit), color = BackgroundDark, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
                }
            }
        }
    }
}