package com.neilb.nonocraft.presentation.screens.daily

import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.common.LocalDates
import com.neilb.nonocraft.data.mapper.toAvatar
import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.DailyAccess
import com.neilb.nonocraft.domain.model.DailyDay
import com.neilb.nonocraft.presentation.model.OfflineSaveState
import com.neilb.nonocraft.domain.model.DailyDayStatus
import com.neilb.nonocraft.domain.model.PictureNames
import com.neilb.nonocraft.presentation.model.OfficialTitle

/** What a tap on a day does. */
enum class DailyDayAction {
    /** No daily that day, or it is still to come. */
    NONE,
    PLAY,
    /** Solved: show the picture larger. */
    SHOW_PICTURE,
    /** A missed day more than five days back is the Pro archive (D§7). */
    GO_PRO,
}

/** The daily calendar: one month at a time, from the first daily to today. */
data class DailyCalendarUiState(
    /** Today's local date, `yyyy-MM-dd`. */
    val today: String,
    val year: Int,
    /** 1–12. */
    val month: Int,
    /** The first day with a daily; null until known. */
    val firstDate: String? = null,
    /** Every day loaded so far, by date. */
    val days: Map<String, DailyDay> = emptyMap(),
    /** `yyyy-MM` of the months in [days]. */
    val loadedMonths: Set<String> = emptySet(),
    /** The shown month couldn't be loaded. */
    val error: ErrorCode? = null,
    val isPro: Boolean = false,
    /** Days whose daily is kept on this device (D§6, Pro). */
    val savedDates: Set<String> = emptySet(),
    val isSavingOffline: Boolean = false,
    /** The last download failed; shown once. */
    val offlineError: ErrorCode? = null,
) {
    private val monthKey: String get() = LocalDates.of(year, month, 1).take(7)
    private val todayMonth: String get() = today.take(7)
    private val firstMonth: String get() = minOf(firstDate ?: today, today).take(7)

    val isLoading: Boolean get() = error == null && monthKey !in loadedMonths
    val canGoBack: Boolean get() = monthKey > firstMonth
    val canGoForward: Boolean get() = monthKey < todayMonth
    /** The years that have dailies, oldest first. */
    val years: List<Int> get() = (firstMonth.take(4).toInt()..todayMonth.take(4).toInt()).toList()

    private val monthDays: List<DailyDay> get() = days.values.filter { it.date.startsWith(monthKey) }
    /** Dailies of the shown month so far, and how many of them are solved. */
    val dayCount: Int get() = monthDays.size
    val solvedCount: Int get() = monthDays.count { it.isCompleted }

    /**
     * The month as rows of seven dates, null outside the month. [firstDayOfWeek] (1 = Monday … 7 = Sunday)
     * comes from the device's region.
     */
    fun weeks(firstDayOfWeek: Int): List<List<String?>> {
        val lead = (LocalDates.dayOfWeek(LocalDates.of(year, month, 1)) - firstDayOfWeek + 7) % 7
        val dates = List<String?>(lead) { null } + (1..LocalDates.daysInMonth(year, month)).map { LocalDates.of(year, month, it) }
        return dates.chunked(7).map { week -> week + List(7 - week.size) { null } }
    }

    fun isToday(date: String): Boolean = date == today
    fun isFuture(date: String): Boolean = date > today
    fun statusOf(date: String): DailyDayStatus = DailyDayStatus.of(days[date])

    /** The picture of a solved day. */
    fun artOf(date: String): Avatar? = days[date]?.takeIf { it.isCompleted }?.toAvatar()

    /** "Daily · Dec 20 · House": the name only once solved. */
    fun titleOf(date: String): OfficialTitle =
        OfficialTitle(level = null, day = date, name = days[date]?.takeIf { it.isCompleted }?.let { PictureNames.secretName(it.title, it.titleTr) })

    fun actionOf(date: String): DailyDayAction = when {
        statusOf(date) == DailyDayStatus.SOLVED -> DailyDayAction.SHOW_PICTURE
        isToday(date) -> DailyDayAction.PLAY
        date !in days || isFuture(date) -> DailyDayAction.NONE
        canPlay(date) -> DailyDayAction.PLAY
        else -> DailyDayAction.GO_PRO
    }

    /** Today and the last five days for everyone, older days with Pro; also for playing a solved day again. */
    fun canPlay(date: String): Boolean = DailyAccess.canPlay(date, today, isPro)

    fun isSaved(date: String): Boolean = isPro && date in savedDates && !(days[date]?.isCompleted ?: false)

    /** The unsolved dailies of the shown month that aren't on the device yet, newest first. */
    val datesToSave: List<String> get() = monthDays.filter { !it.isCompleted && it.date <= today && it.date !in savedDates }.map { it.date }.sortedDescending()

    /** The month's "save for offline play" button. */
    val offline: OfflineSaveState get() = OfflineSaveState(
        saved = monthDays.count { isSaved(it.date) }, missing = datesToSave.size, isSaving = isSavingOffline, isLocked = !isPro, error = offlineError,
    )

    fun gameIdOf(date: String): String = if (isToday(date)) "daily-today" else "daily-$date"
}

sealed interface DailyCalendarUiEvent {
    data object Refresh : DailyCalendarUiEvent
    data object PreviousMonth : DailyCalendarUiEvent
    data object NextMonth : DailyCalendarUiEvent
    /** Keeps the shown month's unsolved dailies on the device. */
    data object SaveOffline : DailyCalendarUiEvent
    data object OfflineErrorShown : DailyCalendarUiEvent
    data class SelectYear(val year: Int) : DailyCalendarUiEvent
}
