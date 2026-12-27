package com.neilb.nonocraft.presentation.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.neilb.nonocraft.BuildConfig
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.theme.BorderDark
import com.neilb.nonocraft.presentation.theme.GameGold
import com.neilb.nonocraft.presentation.theme.NeonCyan
import com.neilb.nonocraft.presentation.theme.SurfaceDark
import com.neilb.nonocraft.presentation.theme.TextPrimary
import com.neilb.nonocraft.presentation.theme.TextSecondary

/**
 * A native ad between Explore posts (D§11: one every 6 posts, free players only), labelled
 * "Sponsored / Sponsorlu". Takes no space until an ad has loaded; nothing shows on no fill.
 */
@Composable
fun NativeAdCard(slot: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ad by remember(slot) { mutableStateOf<NativeAd?>(null) }
    val sponsored = stringResource(R.string.ad_sponsored)

    DisposableEffect(slot) {
        var disposed = false
        AdLoader.Builder(context, BuildConfig.ADMOB_NATIVE_UNIT)
            .forNativeAd { loaded -> if (disposed) loaded.destroy() else ad = loaded }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) = Unit
            })
            .withNativeAdOptions(NativeAdOptions.Builder().setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT).build())
            .build()
            .loadAd(AdRequest.Builder().build())
        onDispose {
            disposed = true
            ad?.destroy()
            ad = null
        }
    }

    val loaded = ad ?: return
    AndroidView(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        factory = { ctx -> buildAdView(ctx, sponsored) },
        update = { view -> bind(view, loaded, context.getString(R.string.ad_native_a11y, loaded.headline ?: sponsored)) },
    )
}

private class Views(
    val headline: TextView,
    val body: TextView,
    val icon: ImageView,
    val media: MediaView,
    val cta: Button,
)

private fun Context.dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

private fun buildAdView(ctx: Context, sponsored: String): NativeAdView {
    val adView = NativeAdView(ctx)
    val column = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(16), ctx.dp(12), ctx.dp(16), ctx.dp(16))
        background = GradientDrawable().apply {
            setColor(SurfaceDark.toArgb())
            cornerRadius = ctx.dp(16).toFloat()
            setStroke(ctx.dp(1), BorderDark.toArgb())
        }
    }
    val label = TextView(ctx).apply {
        text = sponsored
        setTextColor(GameGold.toArgb())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = Typeface.DEFAULT_BOLD
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    val header = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, ctx.dp(8), 0, ctx.dp(8))
    }
    val icon = ImageView(ctx).apply { layoutParams = LinearLayout.LayoutParams(ctx.dp(40), ctx.dp(40)).apply { marginEnd = ctx.dp(12) } }
    val headline = TextView(ctx).apply {
        setTextColor(TextPrimary.toArgb())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        typeface = Typeface.DEFAULT_BOLD
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }
    header.addView(icon)
    header.addView(headline)
    val body = TextView(ctx).apply {
        setTextColor(TextSecondary.toArgb())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
    }
    val media = MediaView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ctx.dp(180)).apply { topMargin = ctx.dp(8) }
    }
    val cta = Button(ctx).apply {
        isAllCaps = false
        minHeight = ctx.dp(48)
        setTextColor(SurfaceDark.toArgb())
        background = GradientDrawable().apply { setColor(NeonCyan.toArgb()); cornerRadius = ctx.dp(12).toFloat() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = ctx.dp(12) }
    }
    column.addView(label)
    column.addView(header)
    column.addView(body)
    column.addView(media)
    column.addView(cta)
    adView.addView(column)
    adView.headlineView = headline
    adView.bodyView = body
    adView.iconView = icon
    adView.mediaView = media
    adView.callToActionView = cta
    adView.tag = Views(headline, body, icon, media, cta)
    return adView
}

private fun bind(adView: NativeAdView, ad: NativeAd, description: String) {
    val v = adView.tag as Views
    v.headline.text = ad.headline
    v.body.text = ad.body
    v.body.visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
    ad.icon?.drawable?.let { v.icon.setImageDrawable(it); v.icon.visibility = View.VISIBLE } ?: run { v.icon.visibility = View.GONE }
    v.cta.text = ad.callToAction
    v.cta.visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
    v.media.mediaContent = ad.mediaContent
    v.headline.contentDescription = description
    adView.setNativeAd(ad)
}
