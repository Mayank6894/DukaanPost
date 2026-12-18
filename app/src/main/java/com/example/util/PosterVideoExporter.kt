package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** On-device, silent 7-second poster clip. No paid video generation or synthetic product changes. */
@OptIn(UnstableApi::class)
object PosterVideoExporter {
    suspend fun export(context: Context, verticalPoster: Bitmap): File = withContext(Dispatchers.Main.immediate) {
        val dir = File(context.cacheDir, "posters").apply { mkdirs() }
        val input = File.createTempFile("source_", ".png", dir)
        val output = File.createTempFile("dukaanpost_", ".mp4", dir).apply { delete() }
        try {
            withContext(Dispatchers.IO) {
                val scaled = Bitmap.createScaledBitmap(verticalPoster, 720, 1280, true)
                try {
                    input.outputStream().use { check(scaled.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                } finally { if (scaled !== verticalPoster) scaled.recycle() }
            }
            suspendCancellableCoroutine<File> { continuation ->
                val item = EditedMediaItem.Builder(
                    MediaItem.Builder().setUri(Uri.fromFile(input)).setImageDurationMs(7000).build()
                ).setFrameRate(30).build()
                val transformer = Transformer.Builder(context.applicationContext)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, result: ExportResult) {
                            if (continuation.isActive) {
                                if (output.exists() && output.length() > 0L) continuation.resume(output)
                                else continuation.resumeWithException(IllegalStateException("Video file is empty"))
                            }
                        }
                        override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                            if (continuation.isActive) continuation.resumeWithException(exception)
                        }
                    }).build()
                continuation.invokeOnCancellation {
                    android.os.Handler(android.os.Looper.getMainLooper()).post { transformer.cancel() }
                }
                try {
                    transformer.start(item, output.absolutePath)
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            }
        } catch (error: Exception) {
            output.delete()
            throw error
        } finally {
            input.delete()
        }
    }
}
