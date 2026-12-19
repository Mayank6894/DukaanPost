package com.example.aiconnect

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

object AiHandoff {
    const val GEMINI_URL = "https://gemini.google.com/"
    private const val GEMINI_PACKAGE = "com.google.android.apps.bard"
    fun copy(context: Context, prompt:String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("DukaanPost prompt", prompt))
    }
    /** The recipient may ignore the text extra. Clipboard is always prepared for explicit paste. */
    fun prepareIntent(context:Context, prompt:String, referenceFiles:List<File>):Intent {
        val directory=File(context.cacheDir,"ai_connect_reference").apply { mkdirs() }
        directory.listFiles()?.filter { System.currentTimeMillis()-it.lastModified()>86400000 }?.forEach { it.delete() }
        val uris=referenceFiles.take(6).map { source ->
            val suffix=if(source.extension.equals("png",true)) "png" else "jpg"
            val copy=File(directory,"${UUID.randomUUID()}.$suffix")
            source.copyTo(copy)
            FileProvider.getUriForFile(context,"${context.packageName}.fileprovider",copy)
        }
        return Intent(if(uris.size>1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND).apply {
            type=if(uris.isEmpty()) "text/plain" else "image/*"
            putExtra(Intent.EXTRA_TEXT,prompt)
            if(uris.size==1) putExtra(Intent.EXTRA_STREAM,uris[0])
            if(uris.size>1) putParcelableArrayListExtra(Intent.EXTRA_STREAM,ArrayList(uris))
            if(uris.isNotEmpty()) {
                clipData=ClipData.newUri(context.contentResolver,"Product reference",uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            setPackage(GEMINI_PACKAGE)
        }
    }
    fun launch(context:Context,prompt:String,referenceFiles:List<File>):String {
        copy(context,prompt)
        val intent=runCatching { prepareIntent(context,prompt,referenceFiles) }.getOrNull()
        if(intent!=null && runCatching { context.startActivity(intent) }.isSuccess) return "Gemini opened. Verify attached photos; paste the copied prompt if needed, then tap Generate."
        if(runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(GEMINI_URL))) }.isSuccess) return "Gemini opened in browser. Paste the copied prompt and attach your original photo."
        return "Prompt copied. Open gemini.google.com manually; attach your photo there."
    }
}
