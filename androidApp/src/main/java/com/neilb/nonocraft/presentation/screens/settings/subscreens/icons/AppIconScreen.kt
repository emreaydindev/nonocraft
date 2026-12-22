package com.neilb.nonocraft.presentation.screens.settings.subscreens.icons

import androidx.compose.runtime.saveable.rememberSaveable
import com.neilb.nonocraft.presentation.screens.settings.subscreens.MatchDialog
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.domain.model.AppIconStyle
import com.neilb.nonocraft.presentation.screens.settings.SettingsViewModel
import com.neilb.nonocraft.presentation.screens.settings.subscreens.titleRes
import org.koin.androidx.compose.koinViewModel
import androidx.compose.ui.semantics.contentDescription
import com.neilb.nonocraft.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.*

@Composable
fun AppIconScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    // The picked icon while the player is asked about its theme.
    var pending by rememberSaveable { mutableStateOf<AppIconStyle?>(null) }
    pending?.let { icon ->
        val theme = appearance.matchingTheme(icon) ?: return@let
        MatchDialog(theme, pickedTheme = false) { both ->
            pending = null
            viewModel.selectAppIcon(icon)
            if (both) viewModel.selectTheme(theme)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark).navigationBarsPadding()) {
        GridBackground()

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
                Text(
                    text = stringResource(R.string.settings_icon),
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() }
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(18.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(AppIconStyle.entries) { icon ->
                    AppIconCard(
                        option = icon,
                        isSelected = appearance.icon == icon,
                        isLocked = appearance.isLocked(icon),
                        // A locked Pro icon opens the paywall instead (D§3).
                        onClick = {
                            if (appearance.matchingTheme(icon) != null) pending = icon
                            else if (!viewModel.selectAppIcon(icon)) onNavigateToPremium()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconCard(
    option: AppIconStyle,
    isSelected: Boolean,
    isLocked: Boolean,
    onClick: () -> Unit
) {
    val premiumLabel = stringResource(R.string.common_premium)
    val lockedLabel = stringResource(R.string.common_locked)
    val name = stringResource(option.titleRes())

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) NeonCyan.copy(alpha = 0.1f) else SurfaceDark)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) NeonCyan else BorderDark,
                shape = RoundedCornerShape(20.dp)
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(
                    name,
                    premiumLabel.takeIf { option.isPro },
                    lockedLabel.takeIf { isLocked },
                ).joinToString(", ")
            }
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, BorderDark, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(AppIconSwitcher.preview(option)), contentDescription = null, modifier = Modifier.fillMaxSize())
            if (isLocked) {
                Box(
                    modifier = Modifier.fillMaxSize().background(BackgroundDark.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = lockedLabel, tint = TextMuted, modifier = Modifier.size(28.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = name,
            color = if (isSelected) NeonCyan else TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = AppFont,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (isSelected) {
            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(NeonCyan), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = BackgroundDark, modifier = Modifier.size(16.dp))
            }
        } else if (option.isPro) {
            Text(text = stringResource(R.string.common_premium_badge), color = GameGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
        } else {
            Box(modifier = Modifier.size(24.dp))
        }
    }
}