package com.neilb.nonocraft.presentation.screens.dashboard.playground

import com.neilb.nonocraft.presentation.components.PullToReload
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.ui.graphics.vector.ImageVector
import com.neilb.nonocraft.presentation.theme.AppLogo
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import com.neilb.nonocraft.domain.model.DailyDayStatus
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalConfiguration
import android.text.format.DateFormat
import androidx.compose.ui.res.stringResource
import com.neilb.nonocraft.presentation.text.boardSizeText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Timer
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
import androidx.compose.foundation.horizontalScroll
import com.neilb.nonocraft.presentation.adaptive.AdaptiveRow
import com.neilb.nonocraft.presentation.adaptive.isLargeFontScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.GameDraft
import com.neilb.nonocraft.domain.model.GameMode
import androidx.compose.ui.platform.LocalContext
import com.neilb.nonocraft.presentation.navigation.LocalGameLauncher
import com.neilb.nonocraft.presentation.screens.gameplay.components.countdownSpeech
import com.neilb.nonocraft.presentation.screens.gameplay.components.formatCountdown
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.screens.dashboard.playground.components.RandomPuzzleDialog
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.DangerRed
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PlaygroundScreen(
    onNavigateToGame: (String) -> Unit,
    onNavigateToPremium: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToTutorial: () -> Unit,
    onNavigateToCampaignMap: () -> Unit,
    onNavigateToDailyCalendar: () -> Unit,
    onNavigateToLeaderboard: () -> Unit = {},
    viewModel: PlaygroundViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Back from a game (or the app): the daily strip and the wallet may have changed.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(PlaygroundUiEvent.Refresh)
        onPauseOrDispose { }
    }

    PlaygroundContent(
        state = uiState,
        onEvent = viewModel::onEvent,
        onReload = viewModel::reloadAll,
        onNavigateToGame = onNavigateToGame,
        onNavigateToPremium = onNavigateToPremium,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToTutorial = onNavigateToTutorial,
        onNavigateToCampaignMap = onNavigateToCampaignMap,
        onNavigateToDailyCalendar = onNavigateToDailyCalendar,
        onNavigateToLeaderboard = onNavigateToLeaderboard,
    )
}

@Composable
fun PlaygroundContent(
    state: PlaygroundUiState,
    onEvent: (PlaygroundUiEvent) -> Unit,
    onNavigateToGame: (String) -> Unit,
    onNavigateToPremium: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToTutorial: () -> Unit,
    onNavigateToCampaignMap: () -> Unit = {},
    onNavigateToDailyCalendar: () -> Unit = {},
    onNavigateToLeaderboard: () -> Unit = {},
    onReload: suspend () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
    ) {
        GridBackground()

        val topCards: @Composable () -> Unit = {
            PlaygroundHeader(
                onNavigateToSettings = onNavigateToSettings,
                onNavigateToTutorial = onNavigateToTutorial
            )

            WalletStrip(
                stars = state.stars,
                hasWallet = state.hasWallet,
                crystals = state.crystals,
                crystalCap = state.crystalCap,
                unlimitedCrystals = state.unlimitedCrystals,
                hints = if (state.unlimitedHints) null else state.hints,
                refillSecondsLeft = state.crystalRefillSecondsLeft,
                onOpenLeaderboard = onNavigateToLeaderboard,
            )

            DailyChallengeCard(
                date = state.today,
                isSolved = state.isDailySolved,
                isLoading = state.isDailyLoading,
                statusOf = state::dailyStatusOf,
                canPlay = state::canPlayDaily,
                streakCount = state.streakCount,
                streakFreezes = state.streakFreezes,
                streakFreezeCap = state.streakFreezeCap,
                onOpenCalendar = onNavigateToDailyCalendar,
                onPlayToday = { onNavigateToGame("daily-today") },
                // Days over five days back are the Pro archive (D§7): everyone else gets the paywall.
                onPlayPast = { date -> if (state.canPlayDaily(date)) onNavigateToGame("daily-$date") else onNavigateToPremium() },
            )
        }

        var showRandomDialog by remember { mutableStateOf(false) }
        if (showRandomDialog) {
            val gameLauncher = LocalGameLauncher.current
            RandomPuzzleDialog(
                isPro = state.isPro,
                onDismiss = { showRandomDialog = false },
                onGenerate = { mode, size -> gameLauncher.start("random-$size", mode) }
            )
        }

        val bottomCards: @Composable () -> Unit = {
            val launcher = LocalGameLauncher.current
            // The draft continues in its own mode, from the resume row or the level card's "Continue".
            val resumeDraft = { state.draftGameId?.let { launcher.resume(it, GameMode.fromApi(state.draftMode)) } }
            LevelProgressCard(
                currentLevel = state.currentLevelNumber,
                isCampaignFinished = state.isCampaignFinished,
                isDraftOfCurrentLevel = state.isDraftOfCurrentLevel,
                hasDraft = state.hasDraft,
                draftSize = boardSizeText(state.draftSize),
                draftProgress = state.draftProgress,
                onContinue = { if (state.isDraftOfCurrentLevel) resumeDraft() else state.currentLevelId?.let(onNavigateToGame) },
                onResumeDraft = { resumeDraft() },
                onOpenMap = onNavigateToCampaignMap,
            )

            RandomPuzzleButton(
                onClick = { showRandomDialog = true }
            )
        }

        // The level cards sit at the bottom when everything fits; on short screens and at large font
        // scales the whole page scrolls instead of cutting the daily card.
        PullToReload(onReload, Modifier.fillMaxSize()) { BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 18.dp)
                    .padding(top = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { topCards() }
                Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) { bottomCards() }
            }
        } }
    }
}


@Composable
private fun LevelProgressCard(
    currentLevel: Int?,
    isCampaignFinished: Boolean,
    isDraftOfCurrentLevel: Boolean,
    hasDraft: Boolean,
    draftSize: String,
    draftProgress: Int,
    onContinue: () -> Unit,
    onResumeDraft: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val currentLevelDescription = when {
        isCampaignFinished -> stringResource(R.string.playground_campaign_done)
        currentLevel != null -> stringResource(R.string.playground_current_level_a11y, currentLevel)
        else -> stringResource(R.string.playground_current_level)
    }
    DashboardCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20,
        borderColor = NeonCyan.copy(alpha = 0.22f),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            AdaptiveRow(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = currentLevelDescription
                        heading()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.playground_current_level),
                        color = TextMuted,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        fontFamily = AppFont,
                    )
                    Text(
                        // Unknown while loading or offline.
                        text = currentLevel?.toString() ?: "–",
                        color = NeonCyan,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFont,
                        lineHeight = 36.sp,
                    )
                }

                if (isCampaignFinished) {
                    Text(
                        text = stringResource(R.string.playground_campaign_done),
                        color = TextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = AppFont,
                    )
                } else if (currentLevel != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonCyan)
                            .rippleClickable(onContinue)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 18.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(if (isDraftOfCurrentLevel) R.string.common_continue else R.string.common_start),
                            color = OnNeon,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont,
                        )
                    }
                }
            }

            // The chapter map (D§8): every level with its best rating.
            Spacer(Modifier.height(12.dp))
            CardLink(Icons.Rounded.Map, stringResource(R.string.campaign_open_map), onOpenMap)

            if (hasDraft) {
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(BorderDark),
                )
                Spacer(Modifier.height(14.dp))
                // The unfinished game on this device (S4 restores its board).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .rippleClickable(onResumeDraft)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = PurpleAccent,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = stringResource(R.string.playground_draft, draftSize, draftProgress),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontFamily = AppFont,
                    )
                }
            }
        }
    }
}

/** Wordmark with help and settings, the same structure as the iOS toolbar. */
@Composable
private fun PlaygroundHeader(
    onNavigateToSettings: () -> Unit,
    onNavigateToTutorial: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLogo(Modifier.size(34.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = TextPrimary)) { append("Nono") }
                    withStyle(SpanStyle(color = NeonCyan)) { append("craft") }
                },
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont,
                modifier = Modifier.semantics { heading() },
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onNavigateToTutorial) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = stringResource(R.string.playground_how_to_play),
                    tint = PurpleAccent,
                )
            }
            IconButton(onClick = onNavigateToSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.common_settings),
                    tint = PurpleAccent,
                )
            }
        }
    }
}

/** Ranking stars and the crystal fail pool (D§7) on one slim row; the timer ticks in the view model. */
@Composable
internal fun WalletStrip(
    stars: Int,
    /** Guests and signed-out players have no wallet (they only play offline): no crystal counter. */
    hasWallet: Boolean,
    crystals: Int,
    crystalCap: Int,
    unlimitedCrystals: Boolean,
    /** Null with Pro: hints are unlimited there and need no counter. */
    hints: Int?,
    refillSecondsLeft: Long?,
    onOpenLeaderboard: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val starsDescription = pluralStringResource(R.plurals.playground_stars_a11y, stars, stars)
    val crystalsDescription = if (unlimitedCrystals) stringResource(R.string.crystals_unlimited_a11y)
        else pluralStringResource(R.plurals.playground_crystals_a11y, crystalCap, crystals, crystalCap)
    val counters: @Composable RowScope.(showBars: Boolean) -> Unit = { showBars ->
            // Stars open the leaderboard (D§9); a trophy marks the chip as a button.
            val leaderboardLabel = stringResource(R.string.leaderboard_title)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .rippleClickable(Role.Button, onOpenLeaderboard)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp)
                    .clearAndSetSemantics {
                        contentDescription = "$starsDescription, $leaderboardLabel"
                        role = Role.Button
                        onClick(label = leaderboardLabel) { onOpenLeaderboard(); true }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(imageVector = Icons.Rounded.Star, contentDescription = null, tint = GameGold, modifier = Modifier.size(18.dp))
                Text(text = "$stars", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, maxLines = 1, softWrap = false)
                Icon(imageVector = Icons.Rounded.EmojiEvents, contentDescription = null, tint = GameGold.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
            }

            if (hasWallet) {
            Box(modifier = Modifier.width(1.dp).height(22.dp).background(BorderDark))

            Row(
                modifier = Modifier.clearAndSetSemantics { contentDescription = crystalsDescription },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(imageVector = Icons.Rounded.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Text(
                    text = if (unlimitedCrystals) "∞" else "$crystals/$crystalCap",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    maxLines = 1,
                    softWrap = false,
                )
                if (showBars && !unlimitedCrystals) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(crystalCap) { index ->
                            Box(
                                modifier = Modifier
                                    .width(10.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(if (index < crystals) NeonCyan else SurfaceVariantDark),
                            )
                        }
                    }
                }
            }

            if (hints != null) {
                val hintsDescription = pluralStringResource(R.plurals.playground_hints_a11y, hints, hints)
                Row(
                    modifier = Modifier.clearAndSetSemantics { contentDescription = hintsDescription },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Lightbulb, contentDescription = null, tint = PurpleAccent, modifier = Modifier.size(18.dp))
                    Text(text = "$hints", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont, maxLines = 1, softWrap = false)
                }
            }
            }
    }
    val timer: @Composable () -> Unit = {
            if (hasWallet && !unlimitedCrystals && refillSecondsLeft != null && crystals < crystalCap) {
                val timerColor = if (crystals == 0) DangerRed else TextSecondary
                val refillDescription = stringResource(R.string.crystals_next_in, countdownSpeech(resources, refillSecondsLeft))
                Row(
                    modifier = Modifier.clearAndSetSemantics { contentDescription = refillDescription },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Timer, contentDescription = null, tint = timerColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = formatCountdown(refillSecondsLeft),
                        color = timerColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = AppFont,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
    }
    val row = Modifier.fillMaxWidth()
    val gap = Arrangement.spacedBy(12.dp)
    DashboardCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18,
    ) {
        // Narrow phones, long numbers and large text: the bars go first, then the timer takes its own line.
        FirstThatFits(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            {
                Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    counters(true)
                    Spacer(Modifier.weight(1f))
                    timer()
                }
            },
            {
                Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) {
                    counters(false)
                    Spacer(Modifier.weight(1f))
                    timer()
                }
            },
            {
                Column(row, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = gap) { counters(false) }
                    timer()
                }
            },
        )
    }
}

/** Shows the first of [options] whose natural width fits, else the last one. */
@Composable
private fun FirstThatFits(modifier: Modifier, vararg options: @Composable () -> Unit) {
    SubcomposeLayout(modifier) { constraints ->
        val chosen = options.indices.firstNotNullOf { i ->
            val measurables = subcompose(i, options[i])
            measurables.takeIf { i == options.lastIndex || it.all { m -> m.maxIntrinsicWidth(Constraints.Infinity) <= constraints.maxWidth } }
        }
        val placeables = chosen.map { it.measure(constraints) }
        layout(constraints.maxWidth, placeables.maxOf { it.height }) { placeables.forEach { it.place(0, 0) } }
    }
}

@Composable
private fun DailyChallengeCard(
    date: String,
    isSolved: Boolean,
    isLoading: Boolean,
    statusOf: (String) -> DailyDayStatus,
    canPlay: (String) -> Boolean,
    streakCount: Int,
    streakFreezes: Int,
    streakFreezeCap: Int,
    onOpenCalendar: () -> Unit,
    onPlayToday: () -> Unit,
    onPlayPast: (String) -> Unit,
) {
    // Dates follow the app language (per-app locale), not a fixed Turkish format.
    val locale = LocalConfiguration.current.locales[0]
    val todayLabel = stringResource(R.string.playground_today)
    val todayPuzzleLabel = stringResource(R.string.playground_today_puzzle_a11y)
    val dayPuzzleFormat = stringResource(R.string.playground_day_puzzle_a11y)
    val daySolvedFormat = stringResource(R.string.playground_day_solved_a11y)
    val dayMissedFormat = stringResource(R.string.playground_day_missed_a11y)
    val dayProFormat = stringResource(R.string.playground_day_pro_a11y)
    val today = remember(locale, date) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale).format(Calendar.getInstance().time)
    }
    // This week as a calendar row: the six days before today, then today.
    val week = remember(locale, todayLabel, date) {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val weekdayFormat = SimpleDateFormat("EEE", locale)
        val numberFormat = SimpleDateFormat("d", locale)
        val fullFormat = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
        (6 downTo 0).map { daysAgo ->
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
            WeekDay(
                key = keyFormat.format(calendar.time),
                weekday = if (daysAgo == 0) todayLabel else weekdayFormat.format(calendar.time),
                number = numberFormat.format(calendar.time),
                fullDate = fullFormat.format(calendar.time),
                isToday = daysAgo == 0,
            )
        }
    }

    DashboardCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20,
        borderColor = if (!isSolved) NeonCyan.copy(alpha = 0.35f) else BorderDark,
    ) {
        // The whole card opens the calendar; Play and the days keep their own taps.
        Column(
            modifier = Modifier
                .clickable(onClickLabel = stringResource(R.string.calendar_open), role = Role.Button, onClick = onOpenCalendar)
                .padding(18.dp),
        ) {
            AdaptiveRow(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (!isSolved) NeonCyan.copy(alpha = 0.13f)
                                else SurfaceVariantDark
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = if (!isSolved) NeonCyan else TextMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.semantics(mergeDescendants = true) { heading() },
                    ) {
                        Text(
                            text = stringResource(R.string.playground_daily_title),
                            color = if (!isSolved) NeonCyan else TextMuted,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            fontFamily = AppFont,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = today,
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFont,
                            )
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                if (!isSolved && isLoading) {
                    Spacer(Modifier.height(48.dp))
                } else if (!isSolved) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonCyan)
                            .rippleClickable(onPlayToday)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.common_play),
                            color = OnNeon,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceVariantDark)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(R.string.playground_solved),
                                color = NeonCyan,
                                fontSize = 13.sp,
                                fontFamily = AppFont,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            if (streakCount > 0 || streakFreezes > 0) {
                Spacer(Modifier.height(12.dp))
                StreakRow(streakCount, streakFreezes, streakFreezeCap)
            }

            Spacer(Modifier.height(16.dp))

            // Seven equal columns normally; at the largest font scales the days keep their natural width
            // and the strip scrolls sideways instead of squeezing the text.
            val largeText = isLargeFontScale()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (largeText) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                horizontalArrangement = if (largeText) Arrangement.spacedBy(8.dp) else Arrangement.Start,
            ) {
                week.forEach { day ->
                    val status = statusOf(day.key)
                    val solved = status == DailyDayStatus.SOLVED
                    val missed = status == DailyDayStatus.MISSED
                    Column(
                        modifier = Modifier
                            .then(if (largeText) Modifier else Modifier.weight(1f))
                            .clip(RoundedCornerShape(12.dp))
                            .rippleClickable { if (day.isToday) onPlayToday() else onPlayPast(day.key) }
                            .padding(vertical = 4.dp, horizontal = if (largeText) 4.dp else 0.dp)
                            .clearAndSetSemantics {
                                contentDescription = when {
                                    day.isToday -> if (solved) daySolvedFormat.format(todayPuzzleLabel) else todayPuzzleLabel
                                    solved -> daySolvedFormat.format(day.fullDate)
                                    missed && !canPlay(day.key) -> dayProFormat.format(dayMissedFormat.format(day.fullDate))
                                    missed -> dayMissedFormat.format(day.fullDate)
                                    !canPlay(day.key) -> dayProFormat.format(dayPuzzleFormat.format(day.fullDate))
                                    else -> dayPuzzleFormat.format(day.fullDate)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = day.weekday,
                            color = if (day.isToday) NeonCyan else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = AppFont,
                            maxLines = 1,
                        )
                        // Today: filled cyan. Solved: cyan ring. Missed: dimmed with a red ring.
                        Box(
                            modifier = Modifier
                                .size(if (largeText) 56.dp else 36.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        day.isToday -> NeonCyan
                                        solved -> NeonCyan.copy(alpha = 0.16f)
                                        else -> SurfaceVariantDark
                                    }
                                )
                                .then(
                                    when {
                                        day.isToday -> Modifier
                                        solved -> Modifier.border(1.5.dp, NeonCyan, CircleShape)
                                        else -> Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = day.number,
                                color = when {
                                    day.isToday -> OnNeon
                                    solved -> NeonCyan
                                    missed -> TextMuted
                                    else -> TextPrimary
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = AppFont,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Streak and the freezes that cover a missed day automatically (D§7). */
@Composable
private fun StreakRow(streakCount: Int, streakFreezes: Int, streakFreezeCap: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = GameGold, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(R.string.playground_streak, streakCount),
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = AppFont,
            )
        }
        if (streakFreezeCap > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(R.string.playground_freezes, streakFreezes, streakFreezeCap),
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontFamily = AppFont,
                )
            }
        }
    }
}

private data class WeekDay(
    val key: String,
    val weekday: String,
    val number: String,
    /** "Monday, 17 November" in the app language, for TalkBack. */
    val fullDate: String,
    val isToday: Boolean,
)

@Composable
private fun RandomPuzzleButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark)
            .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
            .rippleClickable(onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PurpleAccent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = PurpleAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = stringResource(R.string.playground_random_title),
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFont,
                )
                Text(
                    text = stringResource(R.string.playground_random_subtitle),
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = AppFont,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SimulationToggles(
    state: PlaygroundUiState,
    onStateChange: (PlaygroundUiState) -> Unit,
) {
    DashboardCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14,
        borderColor = GameGold.copy(alpha = 0.3f),
        backgroundColor = GameGold.copy(alpha = 0.05f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.playground_simulation),
                color = GameGold,
                fontSize = 10.sp,
                letterSpacing = 0.8.sp,
                fontFamily = AppFont,
            )
            ToggleRow(stringResource(R.string.playground_sim_daily_solved), state.isDailySolved) {
                onStateChange(state.copy(isDailySolved = it))
            }
            ToggleRow(stringResource(R.string.playground_sim_has_crystals), state.crystals > 0) {
                onStateChange(state.copy(crystals = if (it) 3 else 0))
            }
            ToggleRow(stringResource(R.string.playground_sim_has_draft), state.hasDraft) {
                onStateChange(state.copy(draft = if (it) GameDraft(gameId = "level-003", size = 10, progressPercent = 60, savedAtMillis = 0) else null))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = value, role = Role.Switch, onValueChange = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextSecondary, fontSize = 12.sp, fontFamily = AppFont)
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (value) NeonCyan.copy(alpha = 0.25f) else SurfaceVariantDark)
                .border(
                    1.dp,
                    if (value) NeonCyan.copy(alpha = 0.6f) else BorderDark,
                    RoundedCornerShape(11.dp),
                ),
            contentAlignment = if (value) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (value) NeonCyan else TextMuted),
            )
        }
    }
}

/** The text link at the bottom of a home card: the chapter map, the calendar. */
@Composable
private fun CardLink(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).rippleClickable(onClick).heightIn(min = 48.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
        Text(text = label, color = NeonCyan, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = AppFont)
    }
}
