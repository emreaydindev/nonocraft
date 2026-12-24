package com.neilb.nonocraft.presentation.screens.daily

import com.neilb.nonocraft.presentation.components.PullToReload
import com.neilb.nonocraft.presentation.components.ErrorState
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.presentation.components.OfflineSaveButton
import com.neilb.nonocraft.presentation.components.PixelArt
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.text
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import org.koin.androidx.compose.koinViewModel
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar

private val CalendarWidth = 520.dp

/** Daily Journey: a month calendar with the picture of every solved day (D§7). Also the pane of a wide Collection. */
@Composable
fun DailyCalendarScreen(
    /** Null inside the two-pane Collection. */
    onNavigateBack: (() -> Unit)?,
    onNavigateToGame: (String) -> Unit,
    onNavigateToPremium: () -> Unit,
    viewModel: DailyCalendarViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Back from a game: a day may be solved now.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(DailyCalendarUiEvent.Refresh)
        onPauseOrDispose { }
    }
    var openDate by rememberSaveable { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(BackgroundDark)) {
        GridBackground()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onNavigateBack != null) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                    }
                } else Spacer(Modifier.size(12.dp))
                Text(
                    stringResource(R.string.library_dailies), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    fontFamily = AppFont, modifier = Modifier.semantics { heading() },
                )
            }
            PullToReload(viewModel::reloadAll, Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                YearChips(state, viewModel::onEvent)
                DashboardCard(Modifier.widthIn(max = CalendarWidth).fillMaxWidth(), cornerRadius = 20) {
                    Column(Modifier.monthSwipe(viewModel::onEvent).padding(horizontal = 8.dp, vertical = 12.dp)) {
                        MonthHeader(state, viewModel::onEvent)
                        val error = state.error
                        if (error != null) {
                            ErrorState(error, compact = true, onRetry = { viewModel.onEvent(DailyCalendarUiEvent.Refresh) })
                        } else {
                            MonthGrid(state) { date ->
                                when (state.actionOf(date)) {
                                    DailyDayAction.PLAY -> onNavigateToGame(state.gameIdOf(date))
                                    DailyDayAction.SHOW_PICTURE -> openDate = date
                                    DailyDayAction.GO_PRO -> onNavigateToPremium()
                                    DailyDayAction.NONE -> {}
                                }
                            }
                        }
                    }
                }
                OfflineSaveButton(
                    state.offline,
                    text = stringResource(R.string.offline_save_dailies), doneText = stringResource(R.string.offline_saved_dailies, state.offline.saved),
                    onSave = { viewModel.onEvent(DailyCalendarUiEvent.SaveOffline) }, onErrorShown = { viewModel.onEvent(DailyCalendarUiEvent.OfflineErrorShown) },
                    modifier = Modifier.padding(bottom = if (state.isPro) 16.dp else 0.dp),
                )
                if (!state.isPro) {
                    Text(
                        stringResource(R.string.calendar_pro_note), color = TextMuted, fontFamily = AppFont, fontSize = 13.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 16.dp),
                    )
                }
            }
            }
        }
    }

    openDate?.let { date ->
        SolvedDayDialog(state, date, onDismiss = { openDate = null }, onPlay = { openDate = null; onNavigateToGame(state.gameIdOf(date)) })
    }
}

/** A swipe left or right turns the page, like the arrows. */
private fun Modifier.monthSwipe(onEvent: (DailyCalendarUiEvent) -> Unit): Modifier = pointerInput(Unit) {
    var moved = 0f
    detectHorizontalDragGestures(
        onDragStart = { moved = 0f },
        onDragEnd = {
            if (moved > 48.dp.toPx()) onEvent(DailyCalendarUiEvent.PreviousMonth)
            if (moved < -48.dp.toPx()) onEvent(DailyCalendarUiEvent.NextMonth)
        },
    ) { change, amount -> change.consume(); moved += amount }
}

@Composable
private fun YearChips(state: DailyCalendarUiState, onEvent: (DailyCalendarUiEvent) -> Unit) {
    Row(
        Modifier.widthIn(max = CalendarWidth).fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.years.forEach { year ->
            val isSelected = year == state.year
            val shape = RoundedCornerShape(12.dp)
            Box(
                Modifier
                    .clip(shape)
                    .background(if (isSelected) NeonCyan else SurfaceDark)
                    .border(1.dp, if (isSelected) NeonCyan else BorderDark, shape)
                    .rippleClickable(Role.Tab) { onEvent(DailyCalendarUiEvent.SelectYear(year)) }
                    .semantics { selected = isSelected }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(year.toString(), color = if (isSelected) OnNeon else TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun MonthHeader(state: DailyCalendarUiState, onEvent: (DailyCalendarUiEvent) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val title = remember(locale, state.year, state.month) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "yyyyLLLL"), locale).format(dateOf(LocalDates.of(state.year, state.month, 1)))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        MonthArrow(back = true, enabled = state.canGoBack) { onEvent(DailyCalendarUiEvent.PreviousMonth) }
        Column(
            Modifier.weight(1f).semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
            Text(
                if (state.isLoading) "" else stringResource(R.string.calendar_solved, state.solvedCount, state.dayCount),
                color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp,
            )
        }
        MonthArrow(back = false, enabled = state.canGoForward) { onEvent(DailyCalendarUiEvent.NextMonth) }
    }
}

@Composable
private fun MonthArrow(back: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            if (back) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = stringResource(if (back) R.string.calendar_previous_month else R.string.calendar_next_month),
            tint = if (enabled) TextPrimary else TextMuted.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun MonthGrid(state: DailyCalendarUiState, onTap: (String) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    // java.util: 1 = Sunday; shared code: 1 = Monday.
    val firstDay = remember(locale) { (Calendar.getInstance(locale).firstDayOfWeek + 5) % 7 + 1 }
    val weekdays = remember(locale) { DateFormatSymbols(locale).shortWeekdays.let { names -> (0..6).map { names[(firstDay + it) % 7 + 1] } } }
    val fullFormat = remember(locale) { SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics { }) {
        weekdays.forEach {
            Text(
                it, color = TextMuted, fontFamily = AppFont, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
        }
    }
    val weeks = remember(state.year, state.month, firstDay) { state.weeks(firstDay) }
    weeks.forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                    if (date != null) DayCell(state, date, fullFormat.format(dateOf(date)), onTap)
                }
            }
        }
    }
}

/** Solved: the picture with the day's number on the corner. Today: filled. Missed: dimmed. To come: number only. */
@Composable
private fun DayCell(state: DailyCalendarUiState, date: String, fullDate: String, onTap: (String) -> Unit) {
    val number = date.takeLast(2).toInt().toString()
    val status = state.statusOf(date)
    val isToday = state.isToday(date)
    val action = state.actionOf(date)
    val art = remember(state.days[date]) { state.artOf(date) }
    val shape = RoundedCornerShape(10.dp)
    val label = when {
        status == DailyDayStatus.SOLVED -> stringResource(R.string.playground_day_solved_a11y, fullDate)
        isToday -> stringResource(R.string.playground_today_puzzle_a11y)
        action == DailyDayAction.GO_PRO -> stringResource(R.string.playground_day_pro_a11y, stringResource(R.string.playground_day_missed_a11y, fullDate))
        action == DailyDayAction.PLAY -> stringResource(R.string.playground_day_missed_a11y, fullDate)
        else -> stringResource(R.string.calendar_no_daily_a11y, fullDate)
    } + if (state.isSaved(date)) ", " + stringResource(R.string.offline_saved_a11y) else ""
    val tap by rememberUpdatedState(onTap)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .then(
                when {
                    art != null -> Modifier.background(SurfaceVariantDark).border(1.5.dp, NeonCyan.copy(alpha = if (isToday) 1f else 0.6f), shape)
                    isToday -> Modifier.background(NeonCyan)
                    action == DailyDayAction.NONE -> Modifier
                    else -> Modifier.background(SurfaceVariantDark)
                }
            )
            .then(if (action == DailyDayAction.NONE) Modifier else Modifier.rippleClickable { tap(date) })
            .clearAndSetSemantics {
                contentDescription = label
                if (action == DailyDayAction.NONE) disabled() else { role = Role.Button; onClick { tap(date); true } }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            PixelArt(art, Modifier.fillMaxSize().padding(6.dp))
            Text(
                number, color = OnNeon, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 11.sp,
                modifier = Modifier.align(Alignment.TopStart).background(NeonCyan, RoundedCornerShape(bottomEnd = 6.dp)).padding(horizontal = 4.dp),
            )
        } else {
            Text(
                number, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 15.sp,
                color = when {
                    isToday -> OnNeon
                    action == DailyDayAction.NONE -> TextMuted.copy(alpha = 0.5f)
                    else -> TextMuted
                },
            )
        }
        if (state.isSaved(date)) Icon(
            Icons.Rounded.DownloadDone, contentDescription = null, tint = if (isToday) OnNeon else NeonCyan,
            modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).size(11.dp),
        )
    }
}

/** A solved day's picture, larger, with its name. */
@Composable
private fun SolvedDayDialog(state: DailyCalendarUiState, date: String, onDismiss: () -> Unit, onPlay: () -> Unit) {
    val art = state.artOf(date) ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text(
                state.titleOf(date).text(), color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                PixelArt(art, Modifier.size(200.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceVariantDark).padding(14.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = if (!state.canPlay(date)) null else ({
            TextButton(onClick = onPlay) { Text(stringResource(R.string.win_play_again), color = TextSecondary, fontFamily = AppFont) }
        }),
    )
}

private fun dateOf(date: String): Date =
    GregorianCalendar(date.take(4).toInt(), date.substring(5, 7).toInt() - 1, date.takeLast(2).toInt(), 12, 0).time
