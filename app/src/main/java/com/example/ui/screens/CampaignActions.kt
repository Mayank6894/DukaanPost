package com.example.ui.screens

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.local.*
import com.example.model.*
import com.example.util.PosterFormat
import com.example.util.PosterShareHelper
import com.example.util.PosterVideoExporter
import com.example.viewmodel.DukaanViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun ScheduleCampaignDialog(vm: DukaanViewModel, onClose: () -> Unit, onCalendar: () -> Unit) {
    val context = LocalContext.current
    val state by vm.workspaceState.collectAsStateWithLifecycle()
    val campaign = state.current ?: return
    var millis by remember { mutableLongStateOf(System.currentTimeMillis()+3600000) }
    var error by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if(!granted) vm.notifyMessage("Calendar reminder saved. Notifications are disabled; enable them in Settings if wanted.")
        onClose();onCalendar()
    }
    AlertDialog(
        onDismissRequest=onClose, title={Text("Schedule campaign")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text("Choose a posting reminder. DukaanPost will not publish automatically. Android may delay notifications.")
                Text(DateFormat.getDateTimeInstance().format(Date(millis)),style=MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick={
                    val c=Calendar.getInstance().apply { timeInMillis=millis }
                    DatePickerDialog(context,{_,y,m,d->
                        c.set(y,m,d);millis=c.timeInMillis
                    },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate=System.currentTimeMillis()-1000 }.show()
                },modifier=Modifier.fillMaxWidth()){Text("Choose date")}
                OutlinedButton(onClick={
                    val c=Calendar.getInstance().apply { timeInMillis=millis }
                    TimePickerDialog(context,{_,h,m->c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,m);c.set(Calendar.SECOND,0);millis=c.timeInMillis},c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show()
                },modifier=Modifier.fillMaxWidth()){Text("Choose time")}
                if(error.isNotEmpty()) Text(error,color=MaterialTheme.colorScheme.error)
            }
        },
        confirmButton={TextButton(onClick={
            if(millis<=System.currentTimeMillis()){error="Choose a future time.";return@TextButton}
            val uid=if(com.example.BuildConfig.OFFLINE_PREVIEW) vm.currentUserId else FirebaseAuth.getInstance().currentUser?.uid
            if(uid==null){error="Sign in again to schedule.";return@TextButton}
            val plan=LocalPlan(campaignId=campaign.id,time=millis,title=campaign.name,platforms=campaign.results.map{it.platform.name}.ifEmpty{MarketingPlatform.entries.filter{campaign.platforms and (1 shl it.ordinal)!=0}.map{it.name}})
            runCatching{
                vm.workspace.savePlan(plan)
                PostReminder.schedule(context,uid,plan)
            }.onSuccess{
                vm.notifyMessage("Campaign scheduled for a reminder.")
                if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else { onClose();onCalendar() }
            }.onFailure{vm.workspace.removePlan(plan.id);error="Could not schedule. Please try again."}
        }){Text("Save reminder")}},
        dismissButton={TextButton(onClose){Text("Cancel")}}
    )
}

@Composable
fun PublishReviewDialog(vm: DukaanViewModel, shop: ShopProfile?, onClose: () -> Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val state by vm.workspaceState.collectAsStateWithLifecycle()
    val campaign=state.current ?: return
    val photos by vm.photoState.collectAsStateWithLifecycle()
    val cover by vm.attachedBitmap.collectAsStateWithLifecycle()
    val logo=remember(state.brand.logo){vm.workspace.bitmap(state.brand.logo)}
    var busy by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    Dialog(onDismissRequest={if(!busy)onClose()}){
        Surface(shape=RoundedCornerShape(24.dp)){
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                Text("Publish campaign",style=MaterialTheme.typography.headlineSmall)
                Text("Review and share each platform's content. Confirm the post inside the destination app. We cannot verify external publication.",style=MaterialTheme.typography.bodySmall)
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Checkbox(checked,{checked=it},enabled=!busy);Text("I checked the product, prices, offers and media.")}
                campaign.results.forEach{draft->
                    val platform=draft.platform.name
                    ElevatedCard{
                        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                            Text(draft.platform.label,style=MaterialTheme.typography.titleMedium)
                            Text(draft.title,style=MaterialTheme.typography.bodyMedium)
                            Text(when {platform in campaign.confirmed->"You marked as posted"; platform in campaign.shared->"Share opened — awaiting your confirmation"; else->"Ready to share"},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.secondary)
                            Button(onClick={
                                busy=true;error=""
                                scope.launch{
                                    try {
                                        val copy=PosterShareHelper.formatShareableCopy(draft.title,draft.caption,draft.callToAction,draft.hashtags,shop?.shopName.orEmpty(),shop?.contactPhone.orEmpty(),state.brand.website,state.brand.social)
                                        val isVideo=draft.platform==MarketingPlatform.YOUTUBE||draft.platform==MarketingPlatform.INSTAGRAM
                                        val format=if(isVideo||draft.platform==MarketingPlatform.WHATSAPP) PosterFormat.STORY else PosterFormat.PORTRAIT
                                        if(isVideo){
                                            val rendered=withContext(Dispatchers.Default){(photos.ifEmpty { listOfNotNull(cover) }).map { photo ->
                                                PosterShareHelper.renderPosterBitmap(shop?.shopName.orEmpty().ifBlank{"My Shop"},shop?.city.orEmpty(),shop?.contactPhone.orEmpty(),draft.offerBadge,draft.title,draft.callToAction,draft.posterTheme,photo,format,logo)
                                            }.ifEmpty{ listOf(PosterShareHelper.renderPosterBitmap(shop?.shopName.orEmpty().ifBlank{"My Shop"},shop?.city.orEmpty(),shop?.contactPhone.orEmpty(),draft.offerBadge,draft.title,draft.callToAction,draft.posterTheme,cover,format,logo)) } }
                                            val file=try { withTimeout(100_000){PosterVideoExporter.exportSlides(context,rendered)} } finally { rendered.forEach{it.recycle()} }
                                            PosterShareHelper.shareFile(context,file,"video/mp4",copy)
                                        }else{
                                            val rendered=withContext(Dispatchers.Default){PosterShareHelper.renderPosterBitmap(shop?.shopName.orEmpty().ifBlank{"My Shop"},shop?.city.orEmpty(),shop?.contactPhone.orEmpty(),draft.offerBadge,draft.title,draft.callToAction,draft.posterTheme,cover,format,logo)}
                                            try{PosterShareHelper.sharePoster(context,rendered,copy)}finally{rendered.recycle()}
                                        }
                                        vm.workspace.updateActive{it.copy(shared=(it.shared+platform).distinct())}
                                        vm.notifyMessage("Sharing opened. Choose ${draft.platform.label} and confirm there.")
                                    }catch(e:CancellationException){throw e}
                                    catch(_:Exception){error="Unable to prepare or share this media. Try Poster Studio or copy the caption."}
                                    finally{busy=false}
                                }
                            },enabled=checked&&!busy,modifier=Modifier.fillMaxWidth()){Text(if(draft.platform==MarketingPlatform.YOUTUBE||draft.platform==MarketingPlatform.INSTAGRAM)"Prepare video & share" else "Prepare poster & share")}
                            if(platform in campaign.shared) OutlinedButton(onClick={vm.workspace.updateActive{it.copy(confirmed=(it.confirmed+platform).distinct())};vm.notifyMessage("Marked as posted by you.")},enabled=!busy&&platform !in campaign.confirmed){Text("I have published it")}
                        }
                    }
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                TextButton(onClose,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Done")}
            }
        }
    }
}
