package com.example.aiconnect

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

data class IncomingShare(val images:List<Uri> = emptyList(), val text:String="") {
    companion object {
        fun from(intent:Intent?):IncomingShare? = runCatching { extract(intent) }.getOrNull()
        private fun extract(intent:Intent?):IncomingShare? {
            if(intent==null || intent.action !in listOf(Intent.ACTION_SEND,Intent.ACTION_SEND_MULTIPLE)) return null
            val type=intent.type.orEmpty()
            if(type.startsWith("image/")) {
                val values=if(intent.action==Intent.ACTION_SEND_MULTIPLE) IntentCompat.getParcelableArrayListExtra(intent,Intent.EXTRA_STREAM,Uri::class.java).orEmpty() else listOfNotNull(IntentCompat.getParcelableExtra(intent,Intent.EXTRA_STREAM,Uri::class.java))
                val uris=values.filter { it.scheme=="content" }.distinct().take(MAX_AI_GALLERY)
                return if(uris.isEmpty()) null else IncomingShare(images=uris)
            }
            if(type=="text/plain") {
                val value=intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
                return if(value.isNotBlank() && value.length<=MAX_AI_IMPORT) IncomingShare(text=value) else null
            }
            return null
        }
    }
}
