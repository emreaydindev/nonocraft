package com.neilb.nonocraft.presentation.screens.intro

import com.neilb.nonocraft.presentation.theme.AppLogo
import com.neilb.nonocraft.presentation.accessibility.rememberReduceMotion
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import android.os.SystemClock
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.koin.androidx.compose.koinViewModel
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.theme.GridBackground
import com.neilb.nonocraft.presentation.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** The entrance plays at once; the app opens as soon as it is done and the session is ready. */
private const val NAME_START_MS = 180L
private const val TAG_START_MS = 320L
private const val MIN_SHOWN_MS = 1_250L
private const val ENTRANCE_MS = 520

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToAuthGateway: () -> Unit,
    onNavigateToDashboard: () -> Unit,
    onNavigateToTutorial: () -> Unit,
    viewModel: SplashViewModel = koinViewModel(),
) {
    val destination by viewModel.destination.collectAsState()

    var logoVisible  by remember { mutableStateOf(false) }
    var nameVisible  by remember { mutableStateOf(false) }
    var tagVisible   by remember { mutableStateOf(false) }
    val openedAt = remember { SystemClock.uptimeMillis() }

    LaunchedEffect(Unit) {
        logoVisible = true
        delay(NAME_START_MS.milliseconds)
        nameVisible = true
        delay((TAG_START_MS - NAME_START_MS).milliseconds)
        tagVisible = true
    }

    LaunchedEffect(destination) {
        if (destination == SplashDestination.Loading) return@LaunchedEffect
        delay((openedAt + MIN_SHOWN_MS - SystemClock.uptimeMillis()).coerceAtLeast(0).milliseconds)

        when (destination) {
            SplashDestination.Onboarding -> onNavigateToOnboarding()
            SplashDestination.AuthGateway -> onNavigateToAuthGateway()
            SplashDestination.Dashboard -> onNavigateToDashboard()
            SplashDestination.Tutorial -> onNavigateToTutorial()
            SplashDestination.Loading -> Unit
        }
    }

    val logoScale by animateFloatAsState(
        targetValue  = if (logoVisible) 1f else 0.88f,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "logoScale"
    )

    val logoAlpha by animateFloatAsState(
        targetValue  = if (logoVisible) 1f else 0f,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )

    val glowRadius by animateFloatAsState(
        targetValue  = if (logoVisible) 280f else 0f,
        animationSpec = tween(durationMillis = ENTRANCE_MS + 200, easing = FastOutSlowInEasing),
        label = "glowRadius"
    )

    val nameAlpha by animateFloatAsState(
        targetValue  = if (nameVisible) 1f else 0f,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "nameAlpha"
    )

    val nameOffset by animateDpAsState(
        targetValue  = if (nameVisible) 0.dp else 14.dp,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "nameOffset"
    )

    val tagAlpha by animateFloatAsState(
        targetValue  = if (tagVisible) 1f else 0f,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "tagAlpha"
    )

    val tagOffset by animateDpAsState(
        targetValue  = if (tagVisible) 0.dp else 8.dp,
        animationSpec = tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing),
        label = "tagOffset"
    )

    val backgroundColor = MaterialTheme.colorScheme.background
    val primaryColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {

        GridBackground()

        if (glowRadius > 1f) {
            Canvas(
                modifier = Modifier
                    .size(320.dp)
                    .align(Alignment.Center)
                    .offset(y = (-60).dp)
                    .alpha(logoAlpha * 0.7f)
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.18f),
                            primaryColor.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        radius = glowRadius
                    ),
                    radius = size.minDimension / 2f
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {

            AppLogo(
                Modifier
                    .size(140.dp)
                    .scale(logoScale)
                    .alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = TextPrimary)) { append("Nono") }
                    withStyle(SpanStyle(color = primaryColor)) { append("craft") }
                },
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier
                    .alpha(nameAlpha)
                    .offset {
                        IntOffset(x = 0, y = nameOffset.roundToPx())
                    }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.splash_tagline),
                color = primaryColor.copy(alpha = 0.55f),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .alpha(tagAlpha)
                    .offset {
                        IntOffset(x = 0, y = tagOffset.roundToPx())
                    }
            )
        }

        SplashLoader(
            color = primaryColor,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp)
                .alpha(tagAlpha),
        )
    }
}

/** Tiny nonogram pictures that fill in square by square; the first one, still, under Reduce Motion. */
@Composable
private fun SplashLoader(color: Color, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val millis by produceState(0L, reduceMotion) {
        if (reduceMotion) return@produceState
        val start = withFrameMillis { it }
        while (true) withFrameMillis { value = it - start }
    }
    Canvas(modifier.size(56.dp)) {
        val pitch = size.width / SplashPictures.SIZE
        val side = pitch * 0.8f
        val corner = CornerRadius(side * 0.22f)
        for (row in 0 until SplashPictures.SIZE) for (col in 0 until SplashPictures.SIZE) {
            val centre = Offset((col + 0.5f) * pitch, (row + 0.5f) * pitch)
            drawRoundRect(color.copy(alpha = 0.13f), centre - Offset(side / 2, side / 2), Size(side, side), corner)
            val fill = if (reduceMotion) SplashPictures.still(row, col) else SplashPictures.fill(row, col, millis)
            if (fill > 0f) {
                val drawn = side * (0.45f + 0.55f * fill)
                drawRoundRect(color.copy(alpha = fill), centre - Offset(drawn / 2, drawn / 2), Size(drawn, drawn), corner)
            }
        }
    }
}
