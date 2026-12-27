package com.neilb.nonocraft.presentation.screens.crafting

import androidx.compose.foundation.text.TextAutoSize
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.model.AiFeature
import com.neilb.nonocraft.domain.use_case.ai.PhotoToPuzzle
import com.neilb.nonocraft.presentation.screens.dashboard.components.DashboardCard
import com.neilb.nonocraft.presentation.screens.dashboard.components.rippleClickable
import com.neilb.nonocraft.presentation.text.message
import com.neilb.nonocraft.presentation.theme.AppFont
import com.neilb.nonocraft.presentation.theme.BackgroundDark
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.BrightGreen
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.SurfaceVariantDark
import com.neilb.nonocraft.presentation.theme.TextMuted
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Marks cells the AI hint changed. */
internal val AiChangedMark = Color(0xFF22D3EE)

/** The editor's AI tools card (D§5): prompt, photo, colorize, and the fix for an unsolvable drawing. */
@Composable
internal fun AiToolsCard(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    val ai = state.ai
    if (!ai.isAvailable) return
    DashboardCard {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.crafting_ai_title), color = TextPrimary, fontFamily = AppFont,
                    fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() },
                )
            }
            if (state.canAskAiHint) {
                AiRow(Icons.Rounded.AutoFixHigh, stringResource(R.string.crafting_ai_hint), state, AiFeature.Hint, highlight = true) {
                    onEvent(CraftingUiEvent.AskAiHint)
                }
                Text(stringResource(R.string.crafting_ai_hint_info), color = TextMuted, fontFamily = AppFont, fontSize = 12.sp)
            }
            AiRow(Icons.Rounded.AutoAwesome, stringResource(R.string.crafting_ai_prompt), state, AiFeature.Generate) {
                onEvent(CraftingUiEvent.OpenAiPrompt)
            }
            AiRow(Icons.Rounded.PhotoCamera, stringResource(R.string.crafting_ai_photo), state, AiFeature.Photo) {
                onEvent(CraftingUiEvent.StartPhoto)
            }
            AiRow(Icons.Rounded.Palette, stringResource(R.string.crafting_ai_colorize), state, AiFeature.Colorize, enabled = state.canColorize) {
                onEvent(CraftingUiEvent.Colorize)
            }
            if (state.canColorize && !state.hasTitle && !state.isProOnly(AiFeature.Colorize)) {
                Text(stringResource(R.string.crafting_ai_colorize_hint), color = TextMuted, fontFamily = AppFont, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AiRow(
    icon: ImageVector,
    label: String,
    state: CraftingUiState,
    feature: AiFeature,
    enabled: Boolean = true,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val ai = state.ai
    val proOnly = state.isProOnly(feature)
    val trailing = if (proOnly) stringResource(R.string.crafting_ai_pro) else if (state.isQuotaPending) "" else if (feature == AiFeature.Generate && ai.canWatchAdToDraw) stringResource(R.string.crafting_ai_ad_more) else stringResource(R.string.crafting_ai_left, ai.remaining(feature))
    val active = enabled && !ai.isRunning
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlight) NeonCyan.copy(alpha = 0.14f) else SurfaceVariantDark)
            .border(1.dp, if (highlight) NeonCyan else BorderDark, RoundedCornerShape(10.dp))
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = trailing }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = if (active) NeonCyan else TextMuted, modifier = Modifier.size(20.dp))
        Text(label, color = if (active) TextPrimary else TextMuted, fontFamily = AppFont, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (proOnly) Icon(Icons.Rounded.Lock, null, tint = GameGold, modifier = Modifier.size(14.dp))
        Text(trailing, color = if (proOnly) GameGold else TextSecondary, fontFamily = AppFont, fontSize = 12.sp)
    }
}

/** Progress while a request runs; the last notice or error for a few seconds after. */
@Composable
internal fun AiStatus(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    val ai = state.ai
    LaunchedEffect(ai.notice) { if (ai.notice != null) { delay(5_000); onEvent(CraftingUiEvent.AiNoticeShown) } }
    LaunchedEffect(ai.error) { if (ai.error != null) { delay(6_000); onEvent(CraftingUiEvent.AiErrorShown) } }
    val text: String? = when {
        ai.isRunning -> stepText(ai.step)
        ai.error != null -> ai.error!!.message()
        ai.notice == AiNotice.Applied -> stringResource(R.string.crafting_ai_notice_applied)
        ai.notice == AiNotice.TemplateUsed -> stringResource(R.string.crafting_ai_notice_template)
        ai.notice == AiNotice.AlreadySolvable -> stringResource(R.string.crafting_ai_notice_solvable)
        else -> null
    }
    if (text == null) return
    Row(
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (ai.isRunning) CircularProgressIndicator(Modifier.size(16.dp), color = NeonCyan, strokeWidth = 2.dp)
        Text(
            text, modifier = Modifier.weight(1f), fontFamily = AppFont, lineHeight = 18.sp,
            maxLines = 2, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
            color = when {
                ai.error != null -> GameGold
                ai.notice != null -> BrightGreen
                else -> TextSecondary
            },
        )
        if (ai.isRunning) {
            TextButton(onClick = { onEvent(CraftingUiEvent.CancelAi) }) {
                Text(stringResource(R.string.crafting_ai_cancel), color = NeonCyan, fontFamily = AppFont)
            }
        }
    }
}

@Composable
private fun stepText(step: AiStep?): String = stringResource(
    when (step) {
        AiStep.Generating -> R.string.crafting_ai_step_drawing
        AiStep.Retrying -> R.string.crafting_ai_step_retrying
        AiStep.Checking -> R.string.crafting_ai_step_checking
        else -> R.string.crafting_ai_step_sending
    },
)

/**
 * Covers the board while AI works on it: what it is doing, and Cancel. Only the board waits; scrolling,
 * drafts and leaving the page keep working.
 */
@Composable
internal fun AiBoardProgress(ai: CraftingAiState, onEvent: (CraftingUiEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            // Swallows taps, not drags: the page still scrolls from here.
            .clickable(interactionSource = null, indication = null, enabled = true, onClick = {})
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(Modifier.size(44.dp), color = NeonCyan)
        Text(
            stepText(ai.step), color = Color.White, fontFamily = AppFont, fontWeight = FontWeight.Bold, fontSize = 16.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        TextButton(onClick = { onEvent(CraftingUiEvent.CancelAi) }) {
            Text(stringResource(R.string.crafting_ai_cancel), color = NeonCyan, fontFamily = AppFont, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * A full-height sheet that can't be swiped away while [isBusy]. The check must stay the same object:
 * Material makes a new sheet (which slides in again) whenever it changes, as it did on every typed letter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberBusySheetState(isBusy: Boolean): SheetState {
    val busy by rememberUpdatedState(isBusy)
    val canChange = remember { { to: SheetValue -> !busy || to != SheetValue.Hidden } }
    return rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = canChange)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiPromptSheet(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    if (!state.ai.isPromptOpen) return
    val ai = state.ai
    ModalBottomSheet(
        onDismissRequest = { onEvent(CraftingUiEvent.DismissAiPrompt) },
        sheetState = rememberBusySheetState(isBusy = false),
        containerColor = SurfaceDark,
    ) {
        Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.crafting_ai_prompt_title), color = TextPrimary, fontFamily = AppFont,
                fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.semantics { heading() },
            )
            OutlinedTextField(
                value = ai.prompt,
                onValueChange = { onEvent(CraftingUiEvent.SetAiPrompt(it)) },
                placeholder = { Text(stringResource(R.string.crafting_ai_prompt_hint)) },
                singleLine = true,
                enabled = !ai.isRunning && !ai.isWatchingAd,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, disabledTextColor = TextSecondary,
                    focusedBorderColor = NeonCyan, unfocusedBorderColor = BorderDark, cursorColor = NeonCyan,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(R.string.crafting_ai_prompt_note, state.size, state.size), color = TextMuted, fontFamily = AppFont, fontSize = 12.sp)
            // An ad that couldn't be shown or wasn't finished; the page behind the sheet can't say it.
            ai.error?.let { Text(it.message(), color = GameGold, fontFamily = AppFont, fontSize = 13.sp, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.crafting_ai_left, ai.remaining(AiFeature.Generate)),
                    color = TextSecondary, fontFamily = AppFont, fontSize = 12.sp, modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = { onEvent(CraftingUiEvent.GenerateFromPrompt) },
                    enabled = ai.canGenerate,
                    colors = neonButtonColors(),
                ) {
                    if (ai.isWatchingAd) CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), color = NeonCyan, strokeWidth = 2.dp)
                    val needsAd = ai.canWatchAdToDraw || ai.isWatchingAd
                    Text(stringResource(if (needsAd) R.string.crafting_ai_ad_generate else R.string.crafting_ai_generate), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Photo source chooser, camera / photo picker, then a square crop. The cropped photo is
 * downsampled on the device and only its RGB pixels go to the server.
 */
@Composable
internal fun AiPhotoFlow(state: CraftingUiState, onEvent: (CraftingUiEvent) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chooseSource by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(state.ai.pickPhoto) {
        if (state.ai.pickPhoto) {
            onEvent(CraftingUiEvent.PhotoPickerShown)
            chooseSource = true
        }
    }
    val library = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) scope.launch { picked = withContext(Dispatchers.IO) { decodeBitmap(context, uri) } }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp: Bitmap? ->
        if (bmp != null) picked = bmp
    }

    if (chooseSource) {
        AlertDialog(
            onDismissRequest = { chooseSource = false },
            containerColor = SurfaceDark,
            title = { Text(stringResource(R.string.crafting_ai_photo_source), color = TextPrimary, fontFamily = AppFont) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceRow(Icons.Rounded.PhotoCamera, stringResource(R.string.crafting_ai_photo_camera)) {
                        chooseSource = false
                        camera.launch(null)
                    }
                    SourceRow(Icons.Rounded.PhotoLibrary, stringResource(R.string.crafting_ai_photo_library)) {
                        chooseSource = false
                        library.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { chooseSource = false }) { Text(stringResource(R.string.crafting_ai_cancel), color = NeonCyan) }
            },
        )
    }

    picked?.let { bmp ->
        PhotoCropDialog(
            bitmap = bmp,
            onDismiss = { picked = null },
            onUse = { crop ->
                picked = null
                val side = PhotoToPuzzle.sampleSide(state.size)
                scope.launch {
                    val pixels = withContext(Dispatchers.Default) { croppedRgbBase64(bmp, crop, side) }
                    onEvent(CraftingUiEvent.PhotoReady(pixels, side))
                }
            },
        )
    }
}

@Composable
private fun SourceRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceVariantDark)
            .rippleClickable(Role.Button, onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = NeonCyan)
        Text(label, color = TextPrimary, fontFamily = AppFont, fontWeight = FontWeight.SemiBold)
    }
}

/** Square crop in bitmap pixels. */
internal data class CropSquare(val left: Int, val top: Int, val side: Int)

/** Pinch to zoom and drag to frame the photo in a square; the photo always covers the square. */
@Composable
private fun PhotoCropDialog(bitmap: Bitmap, onDismiss: () -> Unit, onUse: (CropSquare) -> Unit) {
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var currentCrop by remember(bitmap) { mutableStateOf<CropSquare?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(BackgroundDark).statusBarsPadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.crafting_ai_crop_title), color = TextPrimary, fontFamily = AppFont,
                fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.semantics { heading() },
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val boxPx = with(LocalDensity.current) { minOf(maxWidth, maxHeight).toPx() }
                val minScale = boxPx / minOf(bitmap.width, bitmap.height)
                var scale by remember(bitmap, boxPx) { mutableFloatStateOf(minScale) }
                // Top-left of the photo relative to the square, in px (≤ 0).
                var offset by remember(bitmap, boxPx) {
                    mutableStateOf(Offset((boxPx - bitmap.width * minScale) / 2f, (boxPx - bitmap.height * minScale) / 2f))
                }
                fun clamp(o: Offset, s: Float) = Offset(
                    o.x.coerceIn(boxPx - bitmap.width * s, 0f),
                    o.y.coerceIn(boxPx - bitmap.height * s, 0f),
                )
                val sideDp = with(LocalDensity.current) { boxPx.toDp() }
                val cropLabel = stringResource(R.string.crafting_ai_crop_title)
                Box(
                    Modifier.size(sideDp).clip(RoundedCornerShape(4.dp)).border(2.dp, NeonCyan)
                        .semantics { contentDescription = cropLabel }
                        .pointerInput(bitmap, boxPx) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(minScale, minScale * 6f)
                                val k = newScale / scale
                                // Zoom around the fingers, then pan.
                                val zoomed = Offset(centroid.x - (centroid.x - offset.x) * k, centroid.y - (centroid.y - offset.y) * k)
                                scale = newScale
                                offset = clamp(zoomed + pan, newScale)
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawImage(
                            image,
                            dstOffset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()),
                            dstSize = IntSize((bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt()),
                        )
                        // Thirds, to help framing.
                        for (i in 1..2) {
                            val p = size.width * i / 3f
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(p, 0f), Offset(p, size.height))
                            drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, p), Offset(size.width, p))
                        }
                        drawRect(NeonCyan, style = Stroke(width = 2f))
                    }
                }
                val crop = CropSquare(
                    left = (-offset.x / scale).roundToInt().coerceIn(0, bitmap.width - 1),
                    top = (-offset.y / scale).roundToInt().coerceIn(0, bitmap.height - 1),
                    side = (boxPx / scale).roundToInt().coerceAtLeast(1),
                )
                SideEffect { currentCrop = crop }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.crafting_ai_cancel), color = NeonCyan, fontFamily = AppFont) }
                Button(
                    onClick = { currentCrop?.let(onUse) },
                    colors = neonButtonColors(),
                ) {
                    Text(stringResource(R.string.crafting_ai_crop_use), fontFamily = AppFont, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun decodeBitmap(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_DECODE) {
                val k = MAX_DECODE.toFloat() / longest
                decoder.setTargetSize((info.size.width * k).roundToInt(), (info.size.height * k).roundToInt())
            }
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_DECODE) sample *= 2
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }
}.getOrNull()

private const val MAX_DECODE = 1600

/** Crops, scales to [side]×[side] and packs RGB (3 bytes per pixel) as base64. */
internal fun croppedRgbBase64(bitmap: Bitmap, crop: CropSquare, side: Int): String {
    val s = minOf(crop.side, bitmap.width - crop.left, bitmap.height - crop.top).coerceAtLeast(1)
    val square = Bitmap.createBitmap(bitmap, crop.left, crop.top, s, s)
    val scaled = Bitmap.createScaledBitmap(square, side, side, true)
    val argb = IntArray(side * side)
    scaled.getPixels(argb, 0, side, 0, 0, side, side)
    val rgb = ByteArray(side * side * 3)
    argb.forEachIndexed { i, p ->
        rgb[i * 3] = (p shr 16 and 0xFF).toByte()
        rgb[i * 3 + 1] = (p shr 8 and 0xFF).toByte()
        rgb[i * 3 + 2] = (p and 0xFF).toByte()
    }
    return Base64.encodeToString(rgb, Base64.NO_WRAP)
}
