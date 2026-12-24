package com.neilb.nonocraft.presentation.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.neilb.nonocraft.R
import com.neilb.nonocraft.presentation.model.ShareContent
import com.neilb.nonocraft.presentation.text.text
import java.io.File

/**
 * Share sheet for a puzzle (D§13): the link alone, or a branded card of the solved art (logo,
 * "@creator on Nonocraft", short link) with the link as text.
 */
object PuzzleShare {

    fun shareLink(context: Context, content: ShareContent) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, linkTitle(context, content))
            putExtra(Intent.EXTRA_TEXT, message(context, content))
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_title)))
    }

    fun shareImage(context: Context, content: ShareContent) {
        val uri = runCatching {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            // One card at a time: older ones are no longer needed once a new share starts.
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "nonocraft-${content.puzzleId.take(36)}.png")
            val bitmap = renderCard(context, content)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        }.getOrNull()
        if (uri == null) {
            Toast.makeText(context, R.string.share_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message(context, content))
            clipData = ClipData.newRawUri(cardTitle(context, content), uri) // preview in the chooser
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_title)))
    }

    private fun message(context: Context, content: ShareContent) =
        context.getString(R.string.share_message, linkTitle(context, content), content.url)

    /** For someone who hasn't solved it: a level or daily goes without the picture's name. */
    private fun linkTitle(context: Context, content: ShareContent) =
        content.officialTitle?.copy(name = null)?.text(context) ?: content.title

    /** On the card with the solved art. */
    private fun cardTitle(context: Context, content: ShareContent) = content.officialTitle?.text(context) ?: content.title

    private const val W = 1080
    private const val H = 1350

    /** 1080×1350 card: logo and wordmark, the solved art on paper, title, creator and short link. */
    fun renderCard(context: Context, content: ShareContent): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF121212.toInt())
        val bold = ResourcesCompat.getFont(context, R.font.chakra_petch_bold)
        val medium = ResourcesCompat.getFont(context, R.font.chakra_petch_medium)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header: logo + wordmark.
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_neon_cube_logo)?.let { logo ->
            canvas.drawBitmap(logo, null, RectF(80f, 70f, 176f, 166f), Paint(Paint.FILTER_BITMAP_FLAG))
            logo.recycle()
        }
        val wordmark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bold; textSize = 56f; color = 0xFF00FFDC.toInt(); letterSpacing = 0.08f
        }
        canvas.drawText("NONOCRAFT", 200f, 138f, wordmark)

        // The solved art on a light "paper" panel, so black cells read on the dark card.
        val panel = RectF(80f, 210f, W - 80f, 210f + (W - 160f))
        fill.color = (content.background ?: 0xFFF4F1EA).toInt()
        canvas.drawRoundRect(panel, 36f, 36f, fill)
        val cols = content.width.coerceAtLeast(1)
        val rows = content.height.coerceAtLeast(1)
        val inner = panel.width() - 96f
        val cell = inner / maxOf(cols, rows)
        val left = panel.left + (panel.width() - cell * cols) / 2f
        val top = panel.top + (panel.height() - cell * rows) / 2f
        val gap = if (cell >= 12f) 1.5f else 0f
        content.cells.forEachIndexed { y, line ->
            line.forEachIndexed { x, v ->
                if (v != 0) {
                    fill.color = content.colorAt(v).toInt()
                    canvas.drawRect(left + x * cell + gap / 2, top + y * cell + gap / 2, left + (x + 1) * cell - gap / 2, top + (y + 1) * cell - gap / 2, fill)
                }
            }
        }

        // Title, creator, link.
        val textWidth = W - 160f
        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 64f; color = 0xFFFFFFFF.toInt() }
        canvas.drawText(TextUtils.ellipsize(cardTitle(context, content), title, textWidth, TextUtils.TruncateAt.END).toString(), 80f, 1212f, title)
        content.author?.let { author ->
            val by = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = medium; textSize = 40f; color = 0xFF00FFDC.toInt() }
            canvas.drawText(TextUtils.ellipsize(context.getString(R.string.share_by_creator, author), by, textWidth, TextUtils.TruncateAt.END).toString(), 80f, 1266f, by)
        }
        val link = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = medium; textSize = 30f; color = 0xFF9A9A9A.toInt() }
        canvas.drawText(TextUtils.ellipsize(content.shortUrl, link, textWidth, TextUtils.TruncateAt.MIDDLE).toString(), 80f, 1310f, link)
        return bitmap
    }
}
