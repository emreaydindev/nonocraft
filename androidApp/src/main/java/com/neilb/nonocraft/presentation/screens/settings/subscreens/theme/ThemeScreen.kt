package com.neilb.nonocraft.presentation.screens.settings.subscreens.theme

import androidx.compose.runtime.saveable.rememberSaveable
import com.neilb.nonocraft.presentation.screens.settings.subscreens.MatchDialog
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Lock
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.domain.model.AppTheme
import com.neilb.nonocraft.domain.model.Appearance
import com.neilb.nonocraft.domain.model.ThemePalette
import com.neilb.nonocraft.domain.model.ThemePalettes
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.SectionLabel
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.theme.*

@Composable
fun ThemeScreen(
    onNavigateBack: () -> Unit,
    onNavigateToPremium: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    // A locked Pro theme opens the paywall instead (D§3).
    // The picked theme while the player is asked about its icon.
    var pending by rememberSaveable { mutableStateOf<AppTheme?>(null) }
    val select: (AppTheme) -> Unit = {
        if (appearance.matchingIcon(it) != null) pending = it
        else if (!viewModel.selectTheme(it)) onNavigateToPremium()
    }
    pending?.let { theme ->
        val icon = appearance.matchingIcon(theme)
        MatchDialog(theme, pickedTheme = true) { both ->
            pending = null
            viewModel.selectTheme(theme)
            if (both && icon != null) viewModel.selectAppIcon(icon)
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
                    text = stringResource(R.string.settings_theme),
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.semantics { heading() }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // ÜCRETSİZ TEMALAR
                Column {
                    SectionLabel(text = stringResource(R.string.theme_standard), modifier = Modifier.padding(start = 4.dp))
                    DashboardCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20) {
                        Column {
                            AppTheme.entries.filter { !it.isPro }.forEachIndexed { i, theme ->
                                if (i > 0) Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderDark))
                                ThemeOptionRow(theme, appearance, select)
                            }
                        }
                    }
                }

                // PREMIUM TEMALAR
                Column {
                    SectionLabel(text = stringResource(R.string.theme_exclusive), modifier = Modifier.padding(start = 4.dp))
                    DashboardCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20) {
                        Column {
                            AppTheme.entries.filter { it.isPro }.forEachIndexed { i, theme ->
                                if (i > 0) Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(BorderDark))
                                ThemeOptionRow(theme, appearance, select)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    appearance: Appearance,
    onSelect: (AppTheme) -> Unit,
) {
    val title = stringResource(theme.titleRes())
    val isPremium = theme.isPro
    val isLocked = appearance.isLocked(theme)
    val premiumTitle = listOfNotNull(
        stringResource(R.string.theme_premium_a11y, title),
        stringResource(R.string.common_locked).takeIf { isLocked },
    ).joinToString(", ")
    val isSelected = theme == appearance.theme
    val onClick = { onSelect(theme) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .clearAndSetSemantics { contentDescription = if (isPremium) premiumTitle else title }
            .background(if (isSelected) NeonCyan.copy(alpha = 0.05f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isPremium) {
                Icon(Icons.Rounded.WorkspacePremium, contentDescription = stringResource(R.string.common_premium), tint = GameGold, modifier = Modifier.size(20.dp))
            }
            ThemeSwatch(ThemePalettes.of(theme, isSystemInDarkTheme()))
            Text(
                text = title,
                color = if (isSelected) NeonCyan else TextPrimary,
                fontSize = 16.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontFamily = AppFont
            )
        }

        if (isLocked) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
        } else if (isSelected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(2.dp, BorderDark, CircleShape)
            )
        }
    }
}

/** Background, surface and the two accents of a theme, so the row shows what it switches to. */
@Composable
private fun ThemeSwatch(palette: ThemePalette) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(palette.background))
            .border(1.dp, BorderDark, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        listOf(palette.surface, palette.primary, palette.accent).forEach {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(it)))
        }
    }
}
