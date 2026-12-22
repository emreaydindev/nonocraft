package com.neilb.nonocraft.presentation.screens.premium

import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.platform.LocalContext
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.Constants
import com.neilb.nonocraft.common.openInCustomTab
import com.neilb.nonocraft.domain.model.Entitlement
import com.neilb.nonocraft.domain.model.ProductKind
import com.neilb.nonocraft.domain.model.StoreProduct
import com.neilb.nonocraft.presentation.text.toMessage
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import org.koin.androidx.compose.koinViewModel
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.neilb.nonocraft.presentation.adaptive.isLargeFontScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neilb.nonocraft.presentation.components.scrollbar
import com.neilb.nonocraft.presentation.screens.auth.components.AuthBackRow
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.PurpleAccent
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.milliseconds

/** A store plan as the card shows it; every price string comes from the store (D§3). */
private data class PlanCard(
    val product: StoreProduct,
    val title: String,
    val period: String,
    val detail: String? = null,
    val badge: String? = null,
    val accentColor: Color,
)

private data class FeatureSlide(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val color: Color,
    val bulletPoints: List<String>
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun PremiumScreen(
    onNavigateBack: () -> Unit,
    viewModel: PremiumViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val resources = context.resources
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showSuccess by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    // Purchase results are shown and announced (TalkBack reads the live region).
    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is PremiumUiEvent.PurchaseSuccess -> {
                    val hints = event.kind?.hints ?: 0
                    if (hints > 0) {
                        message = resources.getQuantityString(R.plurals.hints_purchased, hints, hints)
                    } else {
                        // Replace any earlier failure; only "syncing" may stay under the plans.
                        message = if (event.serverConfirmed) null else resources.getString(R.string.premium_syncing)
                        showSuccess = true
                        delay(2500.milliseconds)
                        onNavigateBack()
                    }
                }
                PremiumUiEvent.PurchasePending -> message = resources.getString(R.string.premium_pending)
                PremiumUiEvent.PurchaseCancelled -> message = resources.getString(R.string.premium_cancelled)
                is PremiumUiEvent.RestoreFinished -> message = resources.getString(
                    if (event.restoredPro) R.string.premium_restored else R.string.premium_nothing_to_restore
                )
                is PremiumUiEvent.Failed -> message = event.code.toMessage(context)
            }
        }
    }

    val savings = state.yearlySavingsPercent
    val plans = state.plans.mapNotNull { product ->
        when (product.kind) {
            ProductKind.PRO_MONTHLY -> PlanCard(
                product, stringResource(R.string.premium_monthly), stringResource(R.string.premium_per_month), accentColor = NeonCyan,
            )
            ProductKind.PRO_YEARLY -> PlanCard(
                product = product,
                title = stringResource(R.string.premium_yearly),
                period = stringResource(R.string.premium_per_year),
                detail = listOfNotNull(
                    if (product.showsTrial) pluralStringResource(R.plurals.premium_trial_days, product.trialDays, product.trialDays) else null,
                    product.pricePerMonthText?.let { stringResource(R.string.premium_yearly_equiv, it) },
                ).joinToString(" · ").ifEmpty { null },
                badge = if (savings != null) stringResource(R.string.premium_best_value_off, savings) else stringResource(R.string.premium_best_value),
                accentColor = GameGold,
            )
            ProductKind.PRO_LIFETIME -> PlanCard(
                product, stringResource(R.string.premium_lifetime), stringResource(R.string.premium_one_time), accentColor = PurpleAccent,
            )
            else -> null
        }
    }

    val slides = run {
        listOf(
            FeatureSlide(
                title = stringResource(R.string.premium_s1_title),
                description = stringResource(R.string.premium_s1_body),
                icon = Icons.Rounded.OfflineBolt,
                color = NeonCyan,
                bulletPoints = listOf(
                    stringResource(R.string.premium_s1_b1),
                    stringResource(R.string.premium_s1_b2),
                    stringResource(R.string.premium_s1_b3),
                    stringResource(R.string.premium_s1_b4),
                    stringResource(R.string.premium_s1_b5)
                )
            ),
            FeatureSlide(
                title = stringResource(R.string.premium_s2_title),
                description = stringResource(R.string.premium_s2_body),
                icon = Icons.Rounded.AutoAwesome,
                color = PurpleAccent,
                bulletPoints = listOf(
                    stringResource(R.string.premium_s2_b1),
                    stringResource(R.string.premium_s2_b2),
                    stringResource(R.string.premium_s2_b3)
                )
            ),
            FeatureSlide(
                title = stringResource(R.string.premium_s3_title),
                description = stringResource(R.string.premium_s3_body),
                icon = Icons.Rounded.WorkspacePremium,
                color = GameGold,
                bulletPoints = listOf(
                    stringResource(R.string.premium_s3_b1),
                    stringResource(R.string.premium_s3_b2),
                    stringResource(R.string.premium_s3_b3)
                )
            )
        )
    }

    val pagerState = rememberPagerState { slides.size }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .navigationBarsPadding()
    ) {
        // At the largest font scales the whole paywall scrolls as one page and the slideshow gets a fixed
        // height, so the plans and the purchase button are never pushed off screen.
        val largeText = isLargeFontScale()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeContentPadding()
                .then(if (largeText) Modifier.verticalScroll(rememberScrollState()) else Modifier)
        ) {
            // Top Bar
            AuthBackRow { onNavigateBack() }

            // Slideshow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (largeText) Modifier.height(440.dp) else Modifier.weight(1f))
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    FeatureSlideContent(
                        slide = slides[page],
                        pagerState = pagerState,
                        page = page
                    )
                }
            }

            // Slide Indicators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clearAndSetSemantics { contentDescription = resources.getString(R.string.common_page_of, pagerState.currentPage + 1, slides.size) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val width by animateDpAsState(targetValue = if (isSelected) 24.dp else 8.dp, label = "indicator_width")
                    val color = if (isSelected) slides[index].color else BorderDark

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            if (state.isPro) {
                ProStatusCard(
                    entitlement = state.entitlement,
                    onManage = { context.openInCustomTab(state.entitlement.managementUrl ?: PLAY_SUBSCRIPTIONS_URL) },
                )
            } else if (state.isLoading) {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GameGold)
                }
            } else if (state.error != null || plans.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.premium_load_failed), color = TextSecondary, fontFamily = AppFont,
                        textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    TextButton(onClick = { viewModel.load() }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.game_retry), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                // Plans
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    plans.forEach { plan ->
                        PlanSelectionCard(
                            plan = plan,
                            isSelected = state.selectedProductId == plan.product.id,
                            onClick = { viewModel.selectPlan(plan.product.id) }
                        )
                    }
                }

                // Purchase CTA
                val selectedPlan = plans.find { it.product.id == state.selectedProductId } ?: plans.first()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    PurchaseButton(
                        plan = selectedPlan,
                        isProcessing = state.isProcessing,
                        onClick = { viewModel.purchase() }
                    )
                }

                val p = selectedPlan.product
                // Lifetime is a one-time purchase: no renewal terms to show.
                // Its place stays, so the plans don't move under the finger when the choice changes.
                Text(
                    minLines = 3,
                    text = if (p.kind == ProductKind.PRO_LIFETIME) "" else if (p.showsTrial) pluralStringResource(R.plurals.premium_trial_then, p.trialDays, p.trialDays, p.priceText)
                        else stringResource(R.string.premium_renewal_note),
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = AppFont,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp)
                )
            }

            message?.let { text ->
                Text(
                    text = text,
                    color = TextPrimary,
                    fontFamily = AppFont,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceDark)
                        .padding(12.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            // Restore, Terms, Privacy (required next to subscriptions)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                if (!state.isPro) {
                    LinkButton(stringResource(R.string.premium_restore), enabled = !state.isProcessing) { viewModel.restore() }
                }
                LinkButton(stringResource(R.string.premium_terms)) { context.openInCustomTab(Constants.TERMS_OF_SERVICE_URL) }
                LinkButton(stringResource(R.string.premium_privacy)) { context.openInCustomTab(Constants.PRIVACY_POLICY_URL) }
            }
        }

        // Overlays
        if (state.isProcessing) {
            ProcessingOverlay()
        }

        if (showSuccess) {
            SuccessOverlay()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeatureSlideContent(
    slide: FeatureSlide,
    pagerState: PagerState,
    page: Int
) {
    val pageOffset = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
    val alpha = 1f - pageOffset * 0.5f
    val scale = 1f - pageOffset * 0.1f

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha)
            .scale(scale)
            .scrollbar(
                scrollState = scrollState,
                thumbColor = slide.color.copy(alpha = 0.3f)
            )
            .verticalScroll(scrollState)
            .padding(horizontal = 32.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(slide.color.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = slide.icon,
                contentDescription = null,
                tint = slide.color,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = slide.title,
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = AppFont,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = slide.description,
            color = TextSecondary,
            fontSize = 14.sp,
            fontFamily = AppFont,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slide.bulletPoints.forEach { point ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = slide.color,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = point,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontFamily = AppFont,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanSelectionCard(
    plan: PlanCard,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(targetValue = if (isSelected) plan.accentColor else BorderDark, label = "border_color")
    val bgColor by animateColorAsState(targetValue = if (isSelected) plan.accentColor.copy(alpha = 0.08f) else SurfaceDark, label = "bg_color")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(width = if (isSelected) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .selectable(
                selected = isSelected,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color(0xFF0D0D10)),
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Badge above the title (like iOS) and the text column only takes what the price leaves, so a
        // long trial line can't squeeze the price into "$ / yr".
        val details: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (plan.badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(plan.accentColor)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = plan.badge,
                            color = BackgroundDark,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = AppFont
                        )
                    }
                }
                Text(
                    text = plan.title,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFont
                )
                if (plan.detail != null) {
                    Text(
                        text = plan.detail,
                        color = TextMuted,
                        fontSize = 12.sp,
                        fontFamily = AppFont
                    )
                }
            }
        }
        val price: @Composable () -> Unit = {
            Column(horizontalAlignment = if (isLargeFontScale()) Alignment.Start else Alignment.End) {
                Text(
                    text = plan.product.priceText,
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont,
                    softWrap = false
                )
                Text(
                    text = plan.period,
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontFamily = AppFont,
                    softWrap = false
                )
            }
        }
        if (isLargeFontScale()) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                details(Modifier)
                price()
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                details(Modifier.weight(1f))
                price()
            }
        }
    }
}

@Composable
private fun PurchaseButton(
    plan: PlanCard,
    isProcessing: Boolean,
    onClick: () -> Unit
) {
    val buttonColor by animateColorAsState(targetValue = plan.accentColor, label = "button_color")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(buttonColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = Color(0xFF0D0D10)),
                enabled = !isProcessing,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(targetState = isProcessing, label = "button_content") { processing ->
            if (processing) {
                CircularProgressIndicator(
                    color = BackgroundDark,
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = when {
                        plan.product.showsTrial -> stringResource(R.string.premium_start_trial)
                        plan.product.kind == ProductKind.PRO_LIFETIME -> stringResource(R.string.premium_buy_lifetime, plan.product.priceText)
                        else -> stringResource(R.string.premium_continue_with_price, plan.product.priceText, plan.period)
                    },
                    textAlign = TextAlign.Center,
                    color = BackgroundDark,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = AppFont
                )
            }
        }
    }
}

@Composable
private fun ProcessingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        ) {
            CircularProgressIndicator(color = GameGold)
            Text(
                text = stringResource(R.string.premium_processing),
                color = TextPrimary,
                fontFamily = AppFont,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SuccessOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark.copy(alpha = 0.95f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive }
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(GameGold.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = GameGold,
                    modifier = Modifier.size(40.dp)
                )
            }
            Text(
                text = stringResource(R.string.premium_welcome),
                color = GameGold,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = AppFont
            )
            Text(
                text = stringResource(R.string.premium_welcome_body),
                color = TextSecondary,
                fontSize = 14.sp,
                fontFamily = AppFont
            )
        }
    }
}
private const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=com.neilb.nonocraft"

@Composable
private fun LinkButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(text, color = TextSecondary, fontFamily = AppFont, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** Already Pro: what's active and a link to the store's subscription page. */
@Composable
private fun ProStatusCard(entitlement: Entitlement, onManage: () -> Unit) {
    val date = entitlement.expiresAtMillis?.let {
        DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault()).format(Date(it))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GameGold.copy(alpha = 0.08f))
            .border(2.dp, GameGold, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.premium_active_title), color = GameGold, fontFamily = AppFont, fontWeight = FontWeight.Bold,
            fontSize = 20.sp, modifier = Modifier.semantics { heading() },
        )
        val line = when {
            entitlement.isLifetime || (entitlement.isPro && date == null) -> stringResource(R.string.premium_active_lifetime)
            entitlement.isTrial && date != null -> stringResource(R.string.premium_active_trial, date)
            entitlement.willRenew && date != null -> stringResource(R.string.premium_active_renews, date)
            date != null -> stringResource(R.string.premium_active_ends, date)
            else -> stringResource(R.string.premium_welcome_body)
        }
        Text(line, color = TextSecondary, fontFamily = AppFont, fontSize = 14.sp)
        if (!entitlement.isLifetime && entitlement.productId != null) {
            TextButton(onClick = onManage, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.premium_manage), color = GameGold, fontFamily = AppFont, fontWeight = FontWeight.Bold)
            }
        }
    }
}
