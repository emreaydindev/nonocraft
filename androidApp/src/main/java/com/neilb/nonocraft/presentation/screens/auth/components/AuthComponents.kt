package com.neilb.nonocraft.presentation.screens.auth.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.neilb.nonocraft.presentation.theme.logoRes
import com.neilb.nonocraft.presentation.theme.LocalAppIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import com.neilb.nonocraft.presentation.theme.BackgroundDark as BrandBackground // To avoid confusion if needed, though not strictly necessary here

@Composable
fun AuthLogoRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(NeonCyan.copy(alpha = 0.10f))
                .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(LocalAppIcon.current.logoRes()),
                contentDescription = null,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
            )
        }

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = TextPrimary)) { append("Nono") }
                withStyle(SpanStyle(color = NeonCyan))    { append("craft") }
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
        )
    }
}
@Composable
fun AuthBackRow(
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                tint = TextPrimary
            )
        }
    }
}

@Composable
fun GoogleSignInButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
) {
    val loadingLabel = stringResource(R.string.common_loading)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (!isLoading) SurfaceDark else SurfaceDark.copy(alpha = 0.35f))
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
            .clickable(enabled = !isLoading, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                if (isLoading) {
                    contentDescription = label
                    stateDescription = loadingLabel
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Color(0xFFB8B4B4),
                strokeWidth = 4.dp
            )
        } else {
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(16.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_google),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = label,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFont,
                    letterSpacing = 0.3.sp
                )
            }
        }
    }
}

@Composable
fun AuthDivider(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(BorderDark))
        Text(label, color = TextSecondary, fontSize = 12.sp, fontFamily = AppFont)
        Box(Modifier.weight(1f).height(1.dp).background(BorderDark))
    }
}

@Composable
fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val borderColor = when {
        isError -> DangerRed.copy(alpha = 0.70f)
        value.isNotEmpty() -> NeonCyan.copy(alpha = 0.40f)
        else -> BorderDark
    }

    Column(modifier = modifier) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 11.sp,
            letterSpacing = 0.3.sp,
            fontFamily = AppFont,
            modifier = Modifier.padding(bottom = 5.dp),
        )

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
            cursorBrush = SolidColor(NeonCyan),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            singleLine = true,
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(SurfaceDark)
                        .border(1.dp, borderColor, RoundedCornerShape(13.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) {
                            Text(
                                placeholder,
                                color = TextMuted,
                                fontSize = 13.sp,
                                fontFamily = AppFont
                            )
                        }
                        innerTextField()
                    }

                    if (trailingIcon != null) {
                        Spacer(Modifier.width(8.dp))
                        trailingIcon()
                    }
                }
            },
        )

        if (isError && errorMessage != null) {
            Text(
                text = "⚠ $errorMessage",
                color = DangerRed,
                fontSize = 11.sp,
                fontFamily = AppFont,
                modifier = Modifier.padding(start = 4.dp, top = 5.dp),
            )
        }
    }
}

@Composable
fun AuthPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "••••••••",
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var visible by remember { mutableStateOf(false) }

    AuthTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        modifier = modifier,
        isError = isError,
        errorMessage = errorMessage,
        keyboardOptions = keyboardOptions.copy(
            keyboardType = KeyboardType.Password,
        ),
        keyboardActions = keyboardActions,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible)
                        Icons.Filled.VisibilityOff
                    else
                        Icons.Filled.Visibility,
                    contentDescription = if (visible)
                        stringResource(R.string.auth_password_hide)
                    else
                        stringResource(R.string.auth_password_show),
                    tint = TextMuted,
                )
            }
        },
    )
}

enum class PasswordStrength { WEAK, MEDIUM, STRONG }

fun evaluatePasswordStrength(password: String): PasswordStrength {
    if (password.length < 6) return PasswordStrength.WEAK
    val hasUpper  = password.any { it.isUpperCase() }
    val hasDigit  = password.any { it.isDigit() }
    val hasSymbol = password.any { !it.isLetterOrDigit() }
    val score = listOf(hasUpper, hasDigit, hasSymbol).count { it }
    return when {
        password.length >= 8 && score >= 2 -> PasswordStrength.STRONG
        score >= 1 -> PasswordStrength.MEDIUM
        else -> PasswordStrength.WEAK
    }
}

@Composable
fun PasswordStrengthBar(
    password: String,
    modifier: Modifier = Modifier,
) {
    val strength = evaluatePasswordStrength(password)
    val (filledSegments, barColor, label) = when (strength) {
        PasswordStrength.WEAK   -> Triple(1, DangerRed,       stringResource(R.string.auth_strength_weak))
        PasswordStrength.MEDIUM -> Triple(2, GameGold,         stringResource(R.string.auth_strength_medium))
        PasswordStrength.STRONG -> Triple(3, NeonCyan,         stringResource(R.string.auth_strength_strong))
    }

    Column(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
        ) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx < filledSegments) barColor else SurfaceVariantDark),
                )
            }
        }
        Text(
            text = label,
            color = barColor.copy(alpha = 0.80f),
            fontSize = 11.sp,
            fontFamily = AppFont,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

@Composable
fun PasswordRequirementRow(text: String, met: Boolean) {
    val metDescription = stringResource(if (met) R.string.auth_requirement_met else R.string.auth_requirement_not_met)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(vertical = 3.dp)
            .clearAndSetSemantics {
                contentDescription = text
                stateDescription = metDescription
            },
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(
                    if (met) NeonCyan.copy(alpha = 0.15f) else SurfaceVariantDark
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (met) "✓" else "·",
                color = if (met) NeonCyan else TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = text,
            color = if (met) NeonCyan.copy(alpha = 0.85f) else TextMuted,
            fontSize = 12.sp,
            fontFamily = AppFont,
        )
    }
}

@Composable
fun PrimaryAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
) {
    val loadingLabel = stringResource(R.string.common_loading)

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) NeonCyan else NeonCyan.copy(alpha = 0.35f))
            .clickable(
                enabled = enabled && !isLoading,
                role = Role.Button,
                onClick = onClick,
                interactionSource = interactionSource,
                indication = ripple(color = Color(0xFF0D0D10))
            )
            .semantics(mergeDescendants = true) {
                if (isLoading) {
                    contentDescription = text
                    stateDescription = loadingLabel
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = OnNeon,
                strokeWidth = 4.dp
            )
        } else {
            Text(
                text = text,
                color = if (enabled) OnNeon else TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
                letterSpacing = 0.5.sp,
            )
        }
    }
}

@Composable
fun OutlineAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, NeonCyan.copy(alpha = 0.50f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = NeonCyan,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = AppFont,
            letterSpacing = 0.3.sp,
        )
    }
}

@Composable
fun GhostAuthButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, BorderDark, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = AppFont,
        )
    }
}

@Composable
fun InfoBanner(
    message: String,
    modifier: Modifier = Modifier,
    subMessage: String? = null,
    isError: Boolean = false,
) {
    val bgColor   = if (isError) DangerRed.copy(alpha = 0.10f) else NeonCyan.copy(alpha = 0.08f)
    val brdColor  = if (isError) DangerRed.copy(alpha = 0.35f) else NeonCyan.copy(alpha = 0.30f)
    val textColor = if (isError) DangerRed                      else NeonCyan

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(bgColor)
            .border(1.dp, brdColor, RoundedCornerShape(13.dp))
            // Read out when it appears (errors and confirmations after submitting a form).
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(if (isError) "⚠" else "✓", color = textColor, fontSize = 15.sp, modifier = Modifier.clearAndSetSemantics { })
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = message,
                color = textColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = AppFont,
            )
            if (subMessage != null) {
                Text(
                    text = subMessage,
                    color = textColor.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontFamily = AppFont,
                )
            }
        }
    }
}

/** Clickable with the app ripple, read by TalkBack as a button. */
fun Modifier.rippleClickable(onClick: () -> Unit): Modifier = rippleClickable(Role.Button, onClick)

/** Clickable with the app ripple, read by TalkBack as [role] (null for none). */
fun Modifier.rippleClickable(role: Role?, onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = MutableInteractionSource(),
    indication = ripple(color = Color(0xFF0D0D10)),
    role = role,
    onClick = onClick,
)
/**
 * A sign-in page under the back row: [content] centred, [footer] (the main button) at the bottom. Both scroll
 * together, so with the keyboard up the button waits below the fields instead of covering them.
 */
@Composable
fun ColumnScope.AuthPage(footer: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val pageHeight = maxHeight
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = pageHeight).padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(Modifier.height(0.dp))
            Column(Modifier.fillMaxWidth(), content = content)
            Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, content = footer)
        }
    }
}
