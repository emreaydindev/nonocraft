package com.neilb.nonocraft.presentation.screens.campaign

import com.neilb.nonocraft.domain.model.Avatar
import com.neilb.nonocraft.presentation.components.PixelArt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.GridView
import com.neilb.nonocraft.presentation.theme.AppPalette
import com.neilb.nonocraft.domain.model.ChapterTheme
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.CampaignChapter
import com.neilb.nonocraft.domain.model.CampaignProgress
import com.neilb.nonocraft.domain.model.LevelNode
import com.neilb.nonocraft.domain.model.LevelNodeState
import com.neilb.nonocraft.presentation.adaptive.ReadableWidth
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.OnNeon
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import org.koin.androidx.compose.koinViewModel
import kotlin.math.PI
import kotlin.math.sin

private val RowHeight = 104.dp
private val NodeSize = 64.dp

@Composable
fun CampaignMapScreen(
    onNavigateBack: () -> Unit,
    onNavigateToGame: (String) -> Unit,
    viewModel: CampaignMapViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Back from a level: the progress may have moved on.
    LifecycleResumeEffect(viewModel) {
        viewModel.onEvent(CampaignMapUiEvent.Refresh)
        onPauseOrDispose { }
    }
    CampaignMapContent(state, viewModel::onEvent, onNavigateBack, onNavigateToGame)
}

@Composable
fun CampaignMapContent(
    state: CampaignMapUiState,
    onEvent: (CampaignMapUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToGame: (String) -> Unit,
) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
        GridBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = TextPrimary)
                }
                Text(
                    text = stringResource(R.string.campaign_title),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                if (state.progress != null) {
                    StarCount(state.totalStars, state.maxStars, Modifier.padding(end = 12.dp))
                }
            }

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonCyan)
                }
                state.error != null && state.progress == null -> Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(state.error!!.message(), color = TextSecondary, fontFamily = AppFont, textAlign = TextAlign.Center)
                    TextButton(onClick = { onEvent(CampaignMapUiEvent.Refresh) }) {
                        Text(stringResource(R.string.game_retry), color = NeonCyan, fontFamily = AppFont)
                    }
                }
                else -> state.chapter?.let { chapter ->
                    ChapterTabs(state, onEvent)
                    ChapterHeader(state, chapter, onEvent)
                    LevelPath(
                        chapter = chapter,
                        nodes = state.nodes,
                        artOf = state::artOf,
                        isGuest = state.isGuest,
                        onTap = { node ->
                            if (node.state == LevelNodeState.LOCKED) {
                                val level = state.progress?.currentLevel ?: 1
                                Toast.makeText(context, context.getString(R.string.campaign_locked_message, level), Toast.LENGTH_SHORT).show()
                            } else {
                                onNavigateToGame(CampaignProgress.puzzleIdOf(node.level))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StarCount(stars: Int, max: Int, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.campaign_stars_a11y, stars, max)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Star, contentDescription = null, tint = GameGold, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(4.dp))
        Text("$stars/$max", color = TextPrimary, fontFamily = AppFont, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** The chapter's own colour in the current theme. */
private val CampaignChapter.accent: Color get() = Color(theme.accent(AppPalette.current.isDark))

private val CampaignChapter.themeTitleRes: Int
    get() = when (theme) {
        ChapterTheme.FIRST_PIXELS -> R.string.chapter_first_pixels
        ChapterTheme.NEON_GARDEN -> R.string.chapter_neon_garden
        ChapterTheme.DEEP_SEA -> R.string.chapter_deep_sea
        ChapterTheme.DESERT_SUN -> R.string.chapter_desert_sun
        ChapterTheme.FROZEN_PEAKS -> R.string.chapter_frozen_peaks
        ChapterTheme.NIGHT_CITY -> R.string.chapter_night_city
        ChapterTheme.LOST_JUNGLE -> R.string.chapter_lost_jungle
        ChapterTheme.CLOCKWORK -> R.string.chapter_clockwork
        ChapterTheme.OUTER_SPACE -> R.string.chapter_outer_space
        ChapterTheme.GRAND_GALLERY -> R.string.chapter_grand_gallery
    }

private val CampaignChapter.themeIcon: ImageVector
    get() = when (theme) {
        ChapterTheme.FIRST_PIXELS -> Icons.Rounded.GridView
        ChapterTheme.NEON_GARDEN -> Icons.Rounded.LocalFlorist
        ChapterTheme.DEEP_SEA -> Icons.Rounded.Waves
        ChapterTheme.DESERT_SUN -> Icons.Rounded.WbSunny
        ChapterTheme.FROZEN_PEAKS -> Icons.Rounded.AcUnit
        ChapterTheme.NIGHT_CITY -> Icons.Rounded.LocationCity
        ChapterTheme.LOST_JUNGLE -> Icons.Rounded.Park
        ChapterTheme.CLOCKWORK -> Icons.Rounded.Settings
        ChapterTheme.OUTER_SPACE -> Icons.Rounded.RocketLaunch
        ChapterTheme.GRAND_GALLERY -> Icons.Rounded.Palette
    }

/** One chip per chapter; locked chapters can be looked at but not played. */
@Composable
private fun ChapterTabs(state: CampaignMapUiState, onEvent: (CampaignMapUiEvent) -> Unit) {
    val scroll = rememberScrollState()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.chapters.forEach { c ->
            val selected = c.number == state.chapter?.number
            val name = stringResource(R.string.campaign_chapter, c.number) + ", " + stringResource(c.themeTitleRes)
            val locked = stringResource(R.string.common_locked)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) c.accent else SurfaceDark)
                    .border(1.dp, if (selected) c.accent else BorderDark, RoundedCornerShape(12.dp))
                    .rippleClickable(Role.Tab) { onEvent(CampaignMapUiEvent.SelectChapter(c.number)) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp)
                    .semantics {
                        this.selected = selected
                        contentDescription = if (c.isUnlocked) name else "$name, $locked"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (c.isUnlocked) c.themeIcon else Icons.Rounded.Lock, contentDescription = null,
                        tint = if (selected) BackgroundDark else if (c.isUnlocked) c.accent else TextMuted, modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = c.number.toString(),
                        color = if (selected) BackgroundDark else if (c.isUnlocked) TextPrimary else TextMuted,
                        fontFamily = AppFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterHeader(state: CampaignMapUiState, chapter: CampaignChapter, onEvent: (CampaignMapUiEvent) -> Unit) {
    DashboardCard(
        modifier = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = ReadableWidth).padding(horizontal = 18.dp, vertical = 10.dp),
        cornerRadius = 20,
        borderColor = chapter.accent.copy(alpha = 0.45f),
    ) {
        Column(
            Modifier
                .background(Brush.verticalGradient(listOf(chapter.accent.copy(alpha = 0.18f), Color.Transparent)))
                .padding(horizontal = 6.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onEvent(CampaignMapUiEvent.PreviousChapter) }, enabled = state.canGoBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.campaign_previous_chapter),
                        tint = if (state.canGoBack) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    )
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(chapter.themeIcon, contentDescription = null, tint = chapter.accent, modifier = Modifier.size(32.dp))
                    Column(
                        Modifier.semantics(mergeDescendants = true) { heading() },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.campaign_chapter, chapter.number), color = TextSecondary, fontFamily = AppFont, fontSize = 12.sp)
                        Text(
                            stringResource(chapter.themeTitleRes), color = chapter.accent, fontFamily = AppFont, fontWeight = FontWeight.Bold,
                            fontSize = 24.sp, textAlign = TextAlign.Center,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.campaign_chapter_progress, chapter.completedCount, chapter.levelCount),
                            color = TextSecondary,
                            fontFamily = AppFont,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.size(10.dp))
                        StarCount(chapter.stars, chapter.maxStars)
                    }
                }
                IconButton(onClick = { onEvent(CampaignMapUiEvent.NextChapter) }, enabled = state.canGoForward) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.campaign_next_chapter),
                        tint = if (state.canGoForward) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            val bonusText = when {
                !chapter.isUnlocked -> stringResource(R.string.campaign_chapter_locked, chapter.number - 1)
                chapter.isBonusClaimed -> stringResource(R.string.campaign_bonus_claimed)
                else -> pluralStringResource(R.plurals.campaign_bonus, chapter.bonusHints, chapter.bonusHints)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (chapter.isUnlocked) Icons.Rounded.Lightbulb else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (chapter.isUnlocked && !chapter.isBonusClaimed) GameGold else TextMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(bonusText, color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The chapter's 15 levels as a winding neon path, first level at the top. */
@Composable
private fun LevelPath(chapter: CampaignChapter, nodes: List<LevelNode>, artOf: (LevelNode) -> Avatar?, isGuest: Boolean, onTap: (LevelNode) -> Unit) {
    val accent = chapter.accent
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val currentIndex = nodes.indexOfFirst { it.state == LevelNodeState.CURRENT }
    LaunchedEffect(chapter.number, currentIndex) {
        // Keep a solved level or two above the current one in view.
        val target = if (currentIndex > 2) with(density) { (RowHeight * (currentIndex - 2)).roundToPx() } else 0
        scroll.animateScrollTo(target)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 480.dp).height(RowHeight * nodes.size + 24.dp),
        ) {
            val width = maxWidth
            fun centerX(i: Int) = width * (0.5f + 0.27f * sin(i * PI / 3.5).toFloat())
            fun centerY(i: Int) = RowHeight * i + RowHeight / 2 + 12.dp

            Canvas(Modifier.fillMaxSize()) {
                for (i in 0 until nodes.size - 1) {
                    val lit = nodes[i + 1].state != LevelNodeState.LOCKED
                    drawLine(
                        color = if (lit) accent.copy(alpha = 0.55f) else BorderDark,
                        start = Offset(centerX(i).toPx(), centerY(i).toPx()),
                        end = Offset(centerX(i + 1).toPx(), centerY(i + 1).toPx()),
                        strokeWidth = 4.dp.toPx(),
                        pathEffect = if (lit) null else PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                    )
                }
            }
            nodes.forEachIndexed { i, node ->
                LevelNodeView(
                    node = node,
                    art = artOf(node),
                    accent = accent,
                    onTap = { onTap(node) },
                    modifier = Modifier.offset(x = centerX(i) - NodeSize / 2, y = centerY(i) - NodeSize / 2),
                )
            }
        }
        if (isGuest) {
            Text(
                text = stringResource(R.string.campaign_guest_note),
                color = TextMuted,
                fontFamily = AppFont,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            )
        }
    }
}

@Composable
private fun LevelNodeView(node: LevelNode, art: Avatar?, accent: Color, onTap: () -> Unit, modifier: Modifier = Modifier) {
    val label = when (node.state) {
        LevelNodeState.SOLVED -> stringResource(R.string.campaign_level_solved_a11y, node.level, node.bestRating ?: 1)
        LevelNodeState.CURRENT -> stringResource(R.string.campaign_level_current_a11y, node.level)
        LevelNodeState.LOCKED -> stringResource(R.string.campaign_level_locked_a11y, node.level)
    }
    Column(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
            onClick { onTap(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val (fill, border, text) = when (node.state) {
            LevelNodeState.CURRENT -> Triple(accent, accent, BackgroundDark)
            LevelNodeState.SOLVED -> Triple(SurfaceDark, accent.copy(alpha = 0.7f), accent)
            LevelNodeState.LOCKED -> Triple(SurfaceVariantDark, BorderDark, TextMuted)
        }
        if (art != null) SolvedPicture(node.level, art, accent, onTap) else Box(
            modifier = Modifier
                .size(NodeSize)
                .then(if (node.state == LevelNodeState.CURRENT) Modifier.border(6.dp, accent.copy(alpha = 0.25f), CircleShape) else Modifier)
                .padding(if (node.state == LevelNodeState.CURRENT) 4.dp else 0.dp)
                .clip(CircleShape)
                .background(fill)
                .border(2.dp, border, CircleShape)
                .rippleClickable(onTap),
            contentAlignment = Alignment.Center,
        ) {
            if (node.state == LevelNodeState.LOCKED) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(22.dp))
            } else {
                Text(node.level.toString(), color = text, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            if (node.state == LevelNodeState.SOLVED) {
                repeat(3) { i ->
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (i < (node.bestRating ?: 0)) GameGold else TextMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            } else {
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/** A solved level: its picture in a small frame, with the level's number on the corner. */
@Composable
private fun SolvedPicture(level: Int, art: Avatar, accent: Color, onTap: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.size(NodeSize)) {
        PixelArt(
            art,
            Modifier.fillMaxSize().clip(shape).background(SurfaceDark).border(2.dp, accent.copy(alpha = 0.7f), shape)
                .rippleClickable(onTap).padding(8.dp),
        )
        Text(
            level.toString(), color = BackgroundDark, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp,
            modifier = Modifier.offset(x = (-6).dp, y = (-6).dp).background(accent, RoundedCornerShape(7.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}
