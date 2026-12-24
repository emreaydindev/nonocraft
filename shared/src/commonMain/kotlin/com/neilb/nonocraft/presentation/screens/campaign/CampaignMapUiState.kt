package com.neilb.nonocraft.presentation.screens.campaign

import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.domain.model.LevelNodeState
import com.neilb.nonocraft.common.ErrorCode
import com.neilb.nonocraft.presentation.model.OfflineSaveState
import com.neilb.nonocraft.domain.model.CampaignChapter
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.LevelNode

/** The chapter map (D§8): 10 chapters of 15 levels, each node with its best rating. */
data class CampaignMapUiState(
    val isLoading: Boolean = true,
    /** Set when the progress couldn't load and there is nothing to show. */
    val error: ErrorCode? = null,
    val progress: CampaignProgress? = null,
    /** The chapter on screen; the current chapter until the player picks another. */
    val selectedChapter: Int? = null,
    /** Guests have no server progress yet: chapter 1 from level 1. */
    val isGuest: Boolean = false,
    /** What the solved levels look like, by level number; a level without one still shows its number. */
    val solvedArt: Map<Int, Avatar> = emptyMap(),
    /** The levels ahead kept on this device (D§6, Pro), and the button that fetches them. */
    val offline: OfflineSaveState = OfflineSaveState(),
) {
    val chapters: List<CampaignChapter> get() = progress?.chapters.orEmpty()
    val chapter: CampaignChapter? get() = selectedChapter?.let { progress?.chapter(it) } ?: chapters.firstOrNull()
    val nodes: List<LevelNode> get() = chapter?.let { c -> progress?.nodes(c) }.orEmpty()
    fun artOf(node: LevelNode): Avatar? = if (node.state == LevelNodeState.SOLVED) solvedArt[node.level] else null
    val currentLevel: Int? get() = progress?.currentLevel
    val currentChapter: Int? get() = progress?.currentChapter
    val totalStars: Int get() = chapters.sumOf { it.stars }
    val maxStars: Int get() = chapters.sumOf { it.maxStars }
    val canGoBack: Boolean get() = (chapter?.number ?: 1) > 1
    val canGoForward: Boolean get() = chapter.let { it != null && it.number < (chapters.lastOrNull()?.number ?: 1) }
}

sealed interface CampaignMapUiEvent {
    data object Refresh : CampaignMapUiEvent
    data class SelectChapter(val number: Int) : CampaignMapUiEvent
    data object PreviousChapter : CampaignMapUiEvent
    data object NextChapter : CampaignMapUiEvent
    /** Keeps the next 50 levels on the device, on any connection. */
    data object SaveOffline : CampaignMapUiEvent
    data object OfflineErrorShown : CampaignMapUiEvent
}
