package com.example.util

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.os.Build
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object CampaignPhotoTools {
    fun read(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = minOf(1f, 1200f / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        }
    }.getOrNull()

    fun collage(images: List<Bitmap>): Bitmap? {
        if (images.isEmpty()) return null
        if (images.size == 1) return images.first()
        val columns = if (images.size <= 4) 2 else 3
        val rows = (images.size + columns - 1) / columns
        val result = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result); canvas.drawColor(0xfff5f0e7.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val cellW = 1200f / columns; val cellH = 900f / rows
        images.forEachIndexed { i, image ->
            val available = RectF((i % columns)*cellW + 8, (i / columns)*cellH + 8, (i % columns+1)*cellW - 8, (i / columns+1)*cellH - 8)
            val scale = minOf(available.width()/image.width, available.height()/image.height)
            val hw=image.width*scale/2; val hh=image.height*scale/2
            canvas.drawBitmap(image,null,RectF(available.centerX()-hw,available.centerY()-hh,available.centerX()+hw,available.centerY()+hh),paint)
        }
        return result
    }
    fun enhance(source: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val offset=128f*(1f-contrast)+brightness
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter=ColorMatrixColorFilter(floatArrayOf(contrast,0f,0f,0f,offset,0f,contrast,0f,0f,offset,0f,0f,contrast,0f,offset,0f,0f,0f,1f,0f))
        }
        Canvas(result).drawBitmap(source,0f,0f,paint)
        return result
    }
    fun rotate(source: Bitmap): Bitmap = Bitmap.createBitmap(source,0,0,source.width,source.height,Matrix().apply { postRotate(90f) },true)
    fun cropSquare(source: Bitmap): Bitmap {
        val n=minOf(source.width,source.height)
        return Bitmap.createBitmap(source,(source.width-n)/2,(source.height-n)/2,n,n)
    }
    suspend fun removeBackground(source: Bitmap): Bitmap = withContext(Dispatchers.IO) {
        val segmenter = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
        try {
            val result=segmenter.process(InputImage.fromBitmap(source,0)).await()
            requireNotNull(result.foregroundBitmap) { "No foreground detected. Try a clear product photo." }
        } finally { segmenter.close() }
    }
    /** Bounded product studio compositions; never invent or alter product features. */
    fun framed(source: Bitmap, color: Int, width: Int, height: Int): Bitmap {
        val out=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(out);canvas.drawColor(color)
        val scale=minOf((width-64f)/source.width,(height-64f)/source.height)
        val w=source.width*scale;val h=source.height*scale
        canvas.drawBitmap(source,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }
    fun background(source: Bitmap, color: Int): Bitmap {
        val result=Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply { drawColor(color); drawBitmap(source,0f,0f,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)) }
        return result
    }
}
