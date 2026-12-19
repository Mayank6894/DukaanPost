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
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Silent on-device slideshow. No paid video generation or synthetic product changes. */
@OptIn(UnstableApi::class)
object PosterVideoExporter {
    suspend fun export(context: Context, verticalPoster: Bitmap): File = exportSlides(context,listOf(verticalPoster))
    suspend fun exportSlides(context: Context, posters: List<Bitmap>): File = withContext(Dispatchers.Main.immediate) {
        require(posters.size in 1..5)
        val dir=File(context.cacheDir,"posters").apply{mkdirs()}
        val inputs=mutableListOf<File>()
        val output=File.createTempFile("dukaanpost_",".mp4",dir).apply{delete()}
        try{
            withContext(Dispatchers.IO){
                posters.forEach{poster->
                    val file=File.createTempFile("source_",".png",dir);inputs.add(file)
                    val scaled=Bitmap.createScaledBitmap(poster,720,1280,true)
                    try{file.outputStream().use{check(scaled.compress(Bitmap.CompressFormat.PNG,100,it))}}finally{if(scaled!==poster)scaled.recycle()}
                }
            }
            suspendCancellableCoroutine<File>{continuation->
                val duration=if(inputs.size==1)7000L else 3000L
                val items=inputs.map{file->EditedMediaItem.Builder(MediaItem.Builder().setUri(Uri.fromFile(file)).setImageDurationMs(duration).build()).setFrameRate(30).build()}
                val transformer=Transformer.Builder(context.applicationContext).setVideoMimeType(MimeTypes.VIDEO_H264).addListener(object:Transformer.Listener{
                    override fun onCompleted(composition:Composition,result:ExportResult){
                        if(continuation.isActive){
                            if(output.exists()&&output.length()>0)continuation.resume(output)
                            else continuation.resumeWithException(IllegalStateException("Video file is empty"))
                        }
                    }
                    override fun onError(composition:Composition,result:ExportResult,exception:ExportException){
                        if(continuation.isActive)continuation.resumeWithException(exception)
                    }
                }).build()
                continuation.invokeOnCancellation{android.os.Handler(android.os.Looper.getMainLooper()).post{transformer.cancel()}}
                try{
                    if(items.size==1)transformer.start(items.first(),output.absolutePath)
                    else transformer.start(Composition.Builder(EditedMediaItemSequence.Builder(items).build()).build(),output.absolutePath)
                }catch(e:Exception){if(continuation.isActive)continuation.resumeWithException(e)}
            }
        }catch(error:Exception){output.delete();throw error}
        finally{inputs.forEach{it.delete()}}
    }
}
