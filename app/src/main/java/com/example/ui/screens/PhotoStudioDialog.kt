package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.util.CampaignPhotoTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoStudioDialog(source: Bitmap, original: Bitmap, onDismiss: () -> Unit, onApply: (Bitmap?) -> Unit) {
    var current by remember(source) { mutableStateOf(source) }
    var previous by remember(source) { mutableStateOf<Bitmap?>(null) }
    var redo by remember(source) { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var before by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    fun apply(bitmap: Bitmap) { previous=current; current=bitmap; redo=null; before=false }
    Dialog(onDismissRequest={ if (!busy) onDismiss() }) {
        Surface(shape=RoundedCornerShape(24.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("AI Photo Studio",style=MaterialTheme.typography.headlineSmall)
                Text("Make the product stand out. Keep original product details accurate.",style=MaterialTheme.typography.bodySmall)
                Image((if(before) original else current).asImageBitmap(),null, Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant),contentScale=ContentScale.Fit)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ before=!before }, modifier=Modifier.weight(1f),enabled=!busy) { Text(if(before) "After" else "Before") }
                    OutlinedButton({ previous?.let { redo=current;current=it;previous=null } },enabled=previous!=null&&!busy) { Text("Undo") }
                    OutlinedButton({ redo?.let { previous=current;current=it;redo=null } },enabled=redo!=null&&!busy) { Text("Redo") }
                }
                Button(onClick={
                    if(com.example.BuildConfig.OFFLINE_PREVIEW){error="AI background removal is only available in the live version.";return@Button}
                    busy=true; error=""
                    scope.launch {
                        try { apply(CampaignPhotoTools.removeBackground(current)) }
                        catch(e: CancellationException){ throw e }
                        catch(_:Exception){ error="Background AI unavailable. Connect to the internet for the first model download, or try a clearer product photo." }
                        finally { busy=false }
                    }
                }, modifier=Modifier.fillMaxWidth(), enabled=!busy) { if(busy) CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp) else Text("AI remove background") }
                Text("Remove the background first, then choose a studio colour.",style=MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick={apply(CampaignPhotoTools.background(current, android.graphics.Color.WHITE))},label={Text("White")},enabled=!busy)
                    AssistChip(onClick={apply(CampaignPhotoTools.background(current,0xffffefd7.toInt()))},label={Text("Warm studio")},enabled=!busy)
                    AssistChip(onClick={apply(CampaignPhotoTools.background(current,0xff142c46.toInt()))},label={Text("Navy")},enabled=!busy)
                    AssistChip(onClick={apply(CampaignPhotoTools.rotate(current))},label={Text("Rotate")},enabled=!busy)
                    AssistChip(onClick={apply(CampaignPhotoTools.cropSquare(current))},label={Text("Square crop")},enabled=!busy)
                }
                Text("Brightness"); Slider(brightness,{brightness=it},valueRange=-60f..60f,enabled=!busy)
                Text("Contrast"); Slider(contrast,{contrast=it},valueRange=.6f..1.5f,enabled=!busy)
                OutlinedButton(onClick={
                    apply(CampaignPhotoTools.enhance(current,brightness,contrast)); brightness=0f;contrast=1f
                },modifier=Modifier.fillMaxWidth(),enabled=!busy) { Text("Apply lighting adjustment") }
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton({ onApply(null) },enabled=!busy) { Text("Restore original") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onDismiss,enabled=!busy) { Text("Cancel") }
                }
                Button({ onApply(current) },modifier=Modifier.fillMaxWidth(),enabled=!busy) { Text("Save photo") }
            }
        }
    }
}
