package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.provider.CalendarContract
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.PosterTheme
import java.io.File

enum class PosterFormat(val label: String, val width: Int, val height: Int) {
    SQUARE("Square 1:1", 1080, 1080),
    PORTRAIT("Feed 4:5", 1080, 1350),
    STORY("Status / Reel 9:16", 1080, 1920)
}

object PosterShareHelper {
    const val ATTRIBUTION = "Made with DukaanPost"

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun formatShareableCopy(
        title: String, caption: String, callToAction: String,
        hashtags: List<String>, shopName: String, contactPhone: String, website: String = "", social: String = ""
    ): String = listOf(
        title.trim(), caption.trim(), callToAction.trim(),
        listOf(shopName, contactPhone, website, social).filter { it.isNotBlank() }.joinToString(" • "),
        hashtags.joinToString(" "), ATTRIBUTION
    ).filter { it.isNotBlank() }.joinToString("\n\n")

    fun shareTextOnly(context: Context, text: String, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share campaign"))
    }

    /** Opens a calendar editor; the merchant decides the time and confirms saving. Never posts automatically. */
    fun openCalendarReminder(context: Context, title: String, platform: String, text: String) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "Post to $platform: $title")
            putExtra(CalendarContract.Events.DESCRIPTION, "Open DukaanPost and review before publishing.\n\n$text")
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, System.currentTimeMillis() + 3600000L)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, System.currentTimeMillis() + 5400000L)
        }
        context.startActivity(intent)
    }

    fun sharePoster(context: Context, bitmap: Bitmap, fullText: String) {
        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        // Remove expired exports, not recently shared files which another app may still be reading.
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86400000L }?.forEach { it.delete() }
        val file = File.createTempFile("dukaanpost_", ".png", dir)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        shareFile(context, file, "image/png", fullText)
    }

    fun shareFile(context: Context, file: File, mimeType: String, text: String) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            clipData = ClipData.newRawUri("DukaanPost export", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share from DukaanPost"))
    }

    /** Shared by the preview and PNG export, so framing and branding cannot diverge. */
    fun renderPosterBitmap(
        shopName: String, city: String, contactPhone: String, offerBadge: String,
        headline: String, callToAction: String, theme: PosterTheme, productBitmap: Bitmap?,
        format: PosterFormat = PosterFormat.PORTRAIT, brandLogo: Bitmap? = null
    ): Bitmap {
        val width = format.width
        val height = format.height
        val w = width.toFloat()
        val h = height.toFloat()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = when (theme) {
            PosterTheme.TERRACOTTA -> intArrayOf(0xFFB84431.toInt(), 0xFF62261E.toInt(), 0xFFFFD6A8.toInt())
            PosterTheme.SAFFRON -> intArrayOf(0xFFB35B0C.toInt(), 0xFF66340B.toInt(), 0xFFFFE4A6.toInt())
            PosterTheme.INDIGO -> intArrayOf(0xFF4F46D5.toInt(), 0xFF121C43.toInt(), 0xFFB7F4EB.toInt())
            PosterTheme.EMERALD -> intArrayOf(0xFF167B69.toInt(), 0xFF074B43.toInt(), 0xFFC8F5AE.toInt())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w, h, palette[0], palette[1], Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        paint.color = 0x18FFFFFF
        canvas.drawCircle(w, 0f, 350f, paint)
        canvas.drawCircle(0f, h, 300f, paint)
        val card = RectF(48f, 48f, w - 48f, h - 48f)
        paint.color = Color.WHITE
        canvas.drawRoundRect(card, 46f, 46f, paint)
        val x = 92f
        val cw = width - 184
        val ink = 0xFF15213C.toInt()
        // Fixed bounded sections prevent headline / CTA / signature overlap.
        fitText(canvas, shopName.ifBlank { "My Local Dukaan" }, x, 84f, cw, 84f, 44f, palette[0], true, 2)
        var top = 196f
        if (offerBadge.isNotBlank()) {
            paint.color = palette[2]
            canvas.drawRoundRect(RectF(x, top, w - x, top + 84f), 26f, 26f, paint)
            fitText(canvas, offerBadge, x + 24f, top + 15f, cw - 48, 54f, 40f, ink, true, 1)
            top += 112f
        }
        val footerTop = h - 226f
        val headHeight = if (productBitmap == null) (footerTop - top - 135f).coerceAtLeast(140f) else if (format == PosterFormat.STORY) 280f else 174f
        if (productBitmap != null) {
            val end = footerTop - headHeight - 146f
            if (end > top + 80f) {
                val rect = RectF(x, top, w - x, end)
                paint.color = 0xFFF3F5FA.toInt()
                canvas.drawRoundRect(rect, 26f, 26f, paint)
                val scale = minOf(rect.width() / productBitmap.width, rect.height() / productBitmap.height)
                val dw = productBitmap.width * scale
                val dh = productBitmap.height * scale
                val dest = RectF(rect.centerX() - dw / 2, rect.centerY() - dh / 2, rect.centerX() + dw / 2, rect.centerY() + dh / 2)
                canvas.drawBitmap(productBitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                top = end + 24f
            }
        }
        fitText(canvas, headline, x, top, cw, headHeight, if (productBitmap == null) 98f else 70f, ink, true, 5)
        fitText(canvas, callToAction, x, footerTop - 112f, cw, 100f, 38f, 0xFF48536B.toInt(), false, 3)
        paint.color = palette[1]
        canvas.drawRoundRect(RectF(x, footerTop, w - x, h - 112f), 24f, 24f, paint)
        val contact = listOf(contactPhone, city).filter { it.isNotBlank() }.joinToString(" • ")
        fitText(canvas, contact.ifBlank { "Visit us today" }, x + 24f, footerTop + 19f, cw - 48, 76f, 36f, Color.WHITE, true, 2)
        brandLogo?.let { logo ->
            val size = 74f
            val scale = minOf(size/logo.width,size/logo.height)
            val dw=logo.width*scale; val dh=logo.height*scale
            val left=w-x-size; val topLogo=h-100f
            paint.color=Color.WHITE
            canvas.drawRoundRect(RectF(left-4,topLogo-4,left+size+4,topLogo+size+4),12f,12f,paint)
            canvas.drawBitmap(logo,null,RectF(left+(size-dw)/2,topLogo+(size-dh)/2,left+(size+dw)/2,topLogo+(size+dh)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        fitText(canvas, ATTRIBUTION, x, h - 100f, cw, 42f, 28f, 0xFF58647A.toInt(), false, 1)
        return bitmap
    }

    private fun fitText(canvas: Canvas, text: String, x: Float, y: Float, width: Int,
                        height: Float, maxSize: Float, color: Int, bold: Boolean, maxLines: Int) {
        if (text.isBlank()) return
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        var size = maxSize
        var layout: StaticLayout
        while (true) {
            paint.textSize = size
            layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(true)
                .build()
            if (layout.height <= height && layout.lineCount <= maxLines) break
            if (size <= 17f) {
                layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
                break
            }
            size -= 2f
        }
        canvas.save()
        canvas.clipRect(x, y, x + width, y + height)
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
