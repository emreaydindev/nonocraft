package com.neilb.nonocraft.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.openInCustomTab
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary

/**
 * Asks once whether usage statistics may be sent (D§18). Both answers look the same on purpose: consent
 * only counts when saying no is as easy as saying yes. Without an answer nothing is sent.
 */
@Composable
fun AnalyticsQuestionDialog(onAnswer: (Boolean) -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = {},
        containerColor = SurfaceDark,
        title = { Text(stringResource(R.string.analytics_question_title), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.analytics_question_body), color = TextMuted, fontFamily = AppFont)
                TextButton(onClick = { context.openInCustomTab(Constants.PRIVACY_POLICY_URL) }, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.common_privacy_policy), color = NeonCyan, fontFamily = AppFont)
                }
            }
        },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for ((label, isAllowed) in listOf(R.string.analytics_question_no to false, R.string.analytics_question_yes to true)) {
                    Button(
                        onClick = { onAnswer(isAllowed) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark, contentColor = TextPrimary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(stringResource(label), fontFamily = AppFont, fontWeight = FontWeight.Bold) }
                }
            }
        },
    )
}
