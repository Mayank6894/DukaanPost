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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.util.CampaignPhotoTools
import com.example.util.EditHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PhotoEdit(
    val bitmap: Bitmap, val brightness: Float = 0f, val contrast: Float = 1f,
    val cutout: Boolean = false, val background: Int? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoStudioDialog(source: Bitmap, original: Bitmap, onDismiss: () -> Unit, onApply: (Bitmap?, (Boolean) -> Unit) -> Unit) {
    // Do not key history to decoding/refetching the same photo during async saving.
    var history by remember { mutableStateOf(EditHistory(PhotoEdit(source))) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var before by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    val current = history.current
    fun sync(next: EditHistory<PhotoEdit>) {
        history = next; brightness = next.current.brightness; contrast = next.current.contrast; before = false; error = ""
    }
    fun commitLighting() {
        sync(history.commit(history.current.copy(brightness = brightness, contrast = contrast)))
    }
    fun apply(edit: (PhotoEdit) -> PhotoEdit) {
        commitLighting()
        sync(history.commit(edit(history.current)))
    }
    fun pickBackground(color: Int) {
        if (!history.current.cutout) { error = "Remove the background first, then select any studio colour."; return }
        apply { it.copy(background = color) }
    }
    val filter = remember(brightness, contrast) {
        val offset = 128f * (1f - contrast) + brightness
        ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            contrast,0f,0f,0f,offset, 0f,contrast,0f,0f,offset,
            0f,0f,contrast,0f,offset, 0f,0f,0f,1f,0f
        )))
    }
    Dialog(onDismissRequest={ if (!busy) onDismiss() }) {
        Surface(shape=RoundedCornerShape(24.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Photo Studio",style=MaterialTheme.typography.headlineSmall)
                Text("Keep original product details accurate.",style=MaterialTheme.typography.bodySmall)
                Image(
                    (if(before) original else current.bitmap).asImageBitmap(),null,
                    Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (!before && current.background != null) Color(current.background!!) else MaterialTheme.colorScheme.surfaceVariant),
                    contentScale=ContentScale.Fit, colorFilter=if(before) null else filter
                )
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ before=!before },modifier=Modifier.weight(1f),enabled=!busy) { Text(if(before) "After" else "Before") }
                    OutlinedButton({ commitLighting(); sync(history.undo()) },enabled=history.canUndo&&!busy) { Text("Undo") }
                    OutlinedButton({ sync(history.redo()) },enabled=history.canRedo&&!busy) { Text("Redo") }
                }
                Button(onClick={
                    if(com.example.BuildConfig.OFFLINE_PREVIEW){error="AI background removal requires the connected app.";return@Button}
                    commitLighting(); busy=true
                    scope.launch {
                        try {
                            val cutout = CampaignPhotoTools.removeBackground(history.current.bitmap)
                            apply { it.copy(bitmap=cutout,cutout=true,background=null) }
                        } catch(e: CancellationException){ throw e }
                        catch(_:Exception){ error="Background AI unavailable. Connect to the internet for the first model download, or retry with a clearer photo." }
                        finally { busy=false }
                    }
                }, modifier=Modifier.fillMaxWidth(), enabled=!busy && !current.cutout) { Text(if(current.cutout) "Background removed" else "AI remove background") }
                Text("Choose or change a studio colour after removing the background.",style=MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick={pickBackground(android.graphics.Color.WHITE)},label={Text("White")},enabled=!busy)
                    AssistChip(onClick={pickBackground(0xffffefd7.toInt())},label={Text("Warm studio")},enabled=!busy)
                    AssistChip(onClick={pickBackground(0xff142c46.toInt())},label={Text("Navy")},enabled=!busy)
                    if(current.cutout) AssistChip(onClick={apply{it.copy(background=null)}},label={Text("Transparent")},enabled=!busy)
                    AssistChip(onClick={apply{it.copy(bitmap=CampaignPhotoTools.rotate(it.bitmap))}},label={Text("Rotate")},enabled=!busy)
                    AssistChip(onClick={apply{it.copy(bitmap=CampaignPhotoTools.cropSquare(it.bitmap))}},label={Text("Square crop")},enabled=!busy)
                }
                Text("Brightness")
                Slider(brightness,{brightness=it;before=false},onValueChangeFinished={commitLighting()},valueRange=-60f..60f,enabled=!busy)
                Text("Contrast")
                Slider(contrast,{contrast=it;before=false},onValueChangeFinished={commitLighting()},valueRange=.6f..1.5f,enabled=!busy)
                TextButton({apply{it.copy(brightness=0f,contrast=1f)}},enabled=!busy){Text("Reset lighting")}
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    TextButton({ apply { PhotoEdit(original) } },enabled=!busy) { Text("Restore original") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onDismiss,enabled=!busy) { Text("Cancel") }
                }
                Button({
                    commitLighting(); val edit=history.current; busy=true
                    scope.launch {
                        try {
                            val output = withContext(Dispatchers.Default) {
                                if (edit == PhotoEdit(original)) null else {
                                    val lit=if(edit.brightness==0f && edit.contrast==1f) edit.bitmap else CampaignPhotoTools.enhance(edit.bitmap,edit.brightness,edit.contrast)
                                    edit.background?.let{CampaignPhotoTools.background(lit,it)} ?: lit
                                }
                            }
                            onApply(output) { success ->
                                busy=false
                                if(!success) error="Photo could not be saved. Retry without losing your edits."
                            }
                        } catch(e: CancellationException){throw e}
                        catch(_:Exception){busy=false;error="Could not prepare photo. Retry."}
                    }
                },modifier=Modifier.fillMaxWidth(),enabled=!busy) { Text(if (busy) "Please wait…" else "Save photo") }
            }
        }
    }
}
