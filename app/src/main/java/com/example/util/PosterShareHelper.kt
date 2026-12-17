package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.model.PosterTheme
import java.io.File
import java.io.FileOutputStream

object PosterShareHelper {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun formatShareableCopy(
        title: String,
        caption: String,
        callToAction: String,
        hashtags: List<String>,
        shopName: String,
        contactPhone: String
    ): String = buildString {
        if (title.isNotBlank()) {
            appendLine(title)
            appendLine()
        }
        appendLine(caption.trim())
        if (callToAction.isNotBlank()) {
            appendLine()
            appendLine(callToAction.trim())
        }
        if (shopName.isNotBlank() || contactPhone.isNotBlank()) {
            appendLine()
            val footer = listOf(shopName, contactPhone).filter { it.isNotBlank() }.joinToString(" • ")
            appendLine(footer)
        }
        if (hashtags.isNotEmpty()) {
            appendLine()
            append(hashtags.joinToString(" "))
        }
    }

    fun shareTextOnly(context: Context, text: String, subject: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Campaign Copy"))
    }

    fun renderAndSharePoster(
        context: Context,
        shopName: String,
        city: String,
        contactPhone: String,
        offerBadge: String,
        headline: String,
        callToAction: String,
        caption: String,
        hashtags: List<String>,
        theme: PosterTheme,
        productBitmap: Bitmap?
    ) {
        val posterBitmap = renderPosterBitmap(
            shopName = shopName,
            city = city,
            contactPhone = contactPhone,
            offerBadge = offerBadge,
            headline = headline,
            callToAction = callToAction,
            theme = theme,
            productBitmap = productBitmap
        )

        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val file = File(dir, "dukaanpost_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            posterBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val fullText = formatShareableCopy(
            title = headline,
            caption = caption,
            callToAction = callToAction,
            hashtags = hashtags,
            shopName = shopName,
            contactPhone = contactPhone
        )

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, fullText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share DukaanPost Poster"))
    }

    private fun renderPosterBitmap(
        shopName: String,
        city: String,
        contactPhone: String,
        offerBadge: String,
        headline: String,
        callToAction: String,
        theme: PosterTheme,
        productBitmap: Bitmap?
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val (startColor, endColor, badgeBg, badgeFg) = when (theme) {
            PosterTheme.TERRACOTTA -> Quad(0xFFC84B31.toInt(), 0xFF7D2314.toInt(), 0xFFFFEBC8.toInt(), 0xFF3A2300.toInt())
            PosterTheme.SAFFRON -> Quad(0xFFE89B2D.toInt(), 0xFFB86209.toInt(), 0xFF1E2640.toInt(), 0xFFFFFFFF.toInt())
            PosterTheme.INDIGO -> Quad(0xFF1E2640.toInt(), 0xFF0E1324.toInt(), 0xFFF6BD60.toInt(), 0xFF2B1B00.toInt())
            PosterTheme.EMERALD -> Quad(0xFF1B7A57.toInt(), 0xFF0D4D36.toInt(), 0xFFFFF3D6.toInt(), 0xFF28200A.toInt())
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle decorative circles
        val decorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x18FFFFFF
        }
        canvas.drawCircle(960f, 160f, 260f, decorPaint)
        canvas.drawCircle(110f, 1190f, 220f, decorPaint)

        // Inner cream frame card
        val cardMargin = 72f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFBF5.toInt()
        }
        val cardRect = RectF(cardMargin, cardMargin, width - cardMargin, height - cardMargin)
        canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)

        // Shop header
        val shopPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = startColor
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        val displayShop = shopName.ifBlank { "My Local Dukaan" }.uppercase()
        canvas.drawText(displayShop.take(28), cardMargin + 60f, cardMargin + 100f, shopPaint)

        var cursorY = cardMargin + 145f

        // Offer Badge Pill
        if (offerBadge.isNotBlank()) {
            val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = badgeFg
                textSize = 34f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textBounds = Rect()
            val badgeUpper = offerBadge.uppercase()
            badgeTextPaint.getTextBounds(badgeUpper, 0, badgeUpper.length, textBounds)
            val pillRect = RectF(
                cardMargin + 60f,
                cursorY,
                cardMargin + 60f + textBounds.width() + 72f,
                cursorY + 76f
            )
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg }
            canvas.drawRoundRect(pillRect, 38f, 38f, pillPaint)
            canvas.drawText(badgeUpper, pillRect.left + 36f, pillRect.top + 50f, badgeTextPaint)
            cursorY += 120f
        }

        // Optional product image inside poster
        if (productBitmap != null) {
            val imgTop = cursorY
            val imgHeight = 420f
            val imgRect = RectF(cardMargin + 60f, imgTop, width - cardMargin - 60f, imgTop + imgHeight)
            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(imgRect, 32f, 32f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val scale = maxOf(imgRect.width() / productBitmap.width, imgRect.height() / productBitmap.height)
            val drawW = productBitmap.width * scale
            val drawH = productBitmap.height * scale
            val left = imgRect.centerX() - drawW / 2f
            val top = imgRect.centerY() - drawH / 2f
            canvas.drawBitmap(productBitmap, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)
            cursorY = imgTop + imgHeight + 48f
        } else {
            cursorY += 24f
        }

        // Headline
        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1C1917.toInt()
            textSize = if (productBitmap != null) 62f else 76f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val contentWidth = (width - (cardMargin + 60f) * 2).toInt()
        val headlineLayout = StaticLayout.Builder
            .obtain(headline, 0, headline.length, headlinePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(4)
            .build()
        canvas.save()
        canvas.translate(cardMargin + 60f, cursorY)
        headlineLayout.draw(canvas)
        canvas.restore()
        cursorY += headlineLayout.height + 36f

        // Call to Action
        if (callToAction.isNotBlank()) {
            val ctaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF57534E.toInt()
                textSize = 38f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val ctaLayout = StaticLayout.Builder
                .obtain(callToAction, 0, callToAction.length, ctaPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(3)
                .build()
            canvas.save()
            canvas.translate(cardMargin + 60f, cursorY)
            ctaLayout.draw(canvas)
            canvas.restore()
        }

        // Bottom contact footer strip
        val footerRect = RectF(
            cardMargin + 40f,
            height - cardMargin - 140f,
            width - cardMargin - 40f,
            height - cardMargin - 40f
        )
        val footerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = startColor }
        canvas.drawRoundRect(footerRect, 24f, 24f, footerBgPaint)

        val footerText = listOf(contactPhone, city).filter { it.isNotBlank() }.joinToString("  •  ")
            .ifBlank { "Crafted with DukaanPost" }
        val footerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(footerText.take(40), footerRect.left + 36f, footerRect.top + 62f, footerTextPaint)

        return bitmap
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)
}
