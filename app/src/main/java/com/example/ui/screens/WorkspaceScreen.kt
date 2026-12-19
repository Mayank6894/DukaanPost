package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.local.*
import com.example.model.*
import com.example.util.CampaignPhotoTools
import com.example.viewmodel.DukaanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(vm: DukaanViewModel, initialTab: String, onEditor:()->Unit, onShop:()->Unit, onBack:()->Unit) {
    val context=LocalContext.current
    val state by vm.workspaceState.collectAsStateWithLifecycle()
    val gen by vm.generationState.collectAsStateWithLifecycle()
    val photoBusy by vm.photoBusy.collectAsStateWithLifecycle()
    val assistantBusy by vm.assistantBusy.collectAsStateWithLifecycle()
    val busy=photoBusy||assistantBusy||gen is AiGenState.Loading||gen is AiGenState.Streaming
    var tab by remember(initialTab){mutableStateOf(initialTab)}
    var productEdit by remember{mutableStateOf<LocalProduct?>(null)}
    var confirmDelete by remember{mutableStateOf<Pair<String,String>?>(null)}
    val scope=rememberCoroutineScope()
    var brand by remember(state.brand){mutableStateOf(state.brand)}
    var brandBusy by remember{mutableStateOf(false)}
    val logoPicker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->
        if(uri!=null){
            brandBusy=true
            scope.launch{
                try{
                    val id=withContext(Dispatchers.IO){
                        val image=requireNotNull(CampaignPhotoTools.read(context,uri))
                        try{vm.workspace.saveBitmap(image,true)}finally{image.recycle()}
                    }
                    brand=brand.copy(logo=id)
                }catch(_:Exception){vm.notifyMessage("Could not load logo.")}
                finally{brandBusy=false}
            }
        }
    }
    productEdit?.let{p->ProductEditor(vm,p,onClose={productEdit=null},onSave={product->
        runCatching{vm.workspace.saveProduct(product)}.onSuccess{productEdit=null;vm.notifyMessage("Product saved.")}.onFailure{vm.notifyMessage(it.message?:"Could not save product.")}
    })}
    confirmDelete?.let{(kind,id)->
        AlertDialog(onDismissRequest={confirmDelete=null},title={Text("Delete $kind?")},text={Text("This removes the local item from this device. Existing cloud saved campaigns are unchanged.")},confirmButton={
            TextButton({
                when(kind){
                    "draft"->{state.plans.filter{it.campaignId==id}.forEach{PostReminder.cancel(context,it.id)};vm.workspace.remove(id);vm.restoreWorkspace()}
                    "product"->vm.workspace.deleteProduct(id)
                    "reminder"->{PostReminder.cancel(context,id);vm.workspace.removePlan(id)}
                }
                confirmDelete=null;vm.notifyMessage("Deleted successfully.")
            }){Text("Delete")}
        },dismissButton={TextButton({confirmDelete=null}){Text("Cancel")}})
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){Text("My workspace",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f));TextButton(onBack){Text("Back")}}
        Text("Drafts, products and brand assets are stored on this device for your account.",style=MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Drafts","Products","Calendar","Brand Kit","Social").forEach{item->FilterChip(tab==item,{tab=item},{Text(item)})}}
        when(tab){
            "Drafts"->{
                Button({if(vm.newLocalCampaign())onEditor()},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("New campaign")}
                val campaigns=state.campaigns.filter{it.hasContent}.sortedByDescending{it.updated}
                if(campaigns.isEmpty()) Text("No drafts yet. Start a campaign and your work will auto-save here.")
                campaigns.forEach{c->
                    val status=when{
                        c.results.isNotEmpty()&&c.results.all{it.platform.name in c.confirmed}->"Marked posted by you"
                        c.shared.isNotEmpty()->"Share started"
                        state.plans.any{it.campaignId==c.id}->"Scheduled reminder"
                        c.results.isNotEmpty()->"Ready to share"
                        else->"Draft"
                    }
                    OutlinedCard(Modifier.fillMaxWidth()){
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(c.name,style=MaterialTheme.typography.titleMedium)
                            Text("$status • ${c.photos.size} photos",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
                            Text(DateFormat.getDateTimeInstance().format(Date(c.updated)),style=MaterialTheme.typography.labelSmall)
                            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Button({if(vm.openLocalCampaign(c.id))onEditor()},enabled=!busy){Text("Resume")}
                                OutlinedButton({runCatching{vm.workspace.duplicate(c.id);vm.restoreWorkspace();onEditor()}.onFailure{vm.notifyMessage("Could not duplicate draft.")}},enabled=!busy){Text("Duplicate")}
                                TextButton({confirmDelete="draft" to c.id},enabled=!busy){Text("Delete")}
                            }
                        }
                    }
                }
            }
            "Products"->{
                Button({productEdit=LocalProduct(name="")},modifier=Modifier.fillMaxWidth(),enabled=!busy){Text("Add product")}
                if(state.current?.hasContent==true) OutlinedButton({
                    val c=vm.workspace.active
                    productEdit=LocalProduct(name=c.name.take(80),description=c.brief,retail=c.offer,photos=c.photos)
                },modifier=Modifier.fillMaxWidth(),enabled=!busy){Text("Save current campaign as product")}
                if(state.products.isEmpty())Text("Save your products once and reuse their details and photos.")
                state.products.sortedBy{it.name.lowercase()}.forEach{p->
                    OutlinedCard(Modifier.fillMaxWidth()){
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                val image=remember(p.photos){p.photos.firstOrNull()?.let{vm.workspace.bitmap(it.current)}}
                                image?.let{Image(it.asImageBitmap(),null,Modifier.size(70.dp),contentScale=ContentScale.Crop)}
                                Column(Modifier.weight(1f)){Text(p.name,style=MaterialTheme.typography.titleMedium);Text(listOf(p.article,p.retail,p.wholesale).filter{it.isNotBlank()}.joinToString(" • "),style=MaterialTheme.typography.bodySmall)}
                            }
                            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                Button({if(vm.useLocalProduct(p))onEditor()},enabled=!busy){Text("Create campaign")}
                                OutlinedButton({productEdit=p},enabled=!busy){Text("Edit")}
                                TextButton({confirmDelete="product" to p.id},enabled=!busy){Text("Delete")}
                            }
                        }
                    }
                }
            }
            "Calendar"->{
                Text("Posting reminders",style=MaterialTheme.typography.titleLarge)
                Text("Notifications are approximate and require Android permission. You still confirm each post in its social app.",style=MaterialTheme.typography.bodySmall)
                if(state.plans.isEmpty())Text("No reminders yet. Generate a campaign, then tap Schedule.")
                state.plans.sortedBy{it.time}.forEach{plan->
                    OutlinedCard(Modifier.fillMaxWidth()){
                        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(plan.title,style=MaterialTheme.typography.titleMedium)
                            Text(DateFormat.getDateTimeInstance().format(Date(plan.time)),color=MaterialTheme.colorScheme.primary)
                            Text(if(plan.time<=System.currentTimeMillis())"Due — open and review" else "Upcoming reminder")
                            Text(plan.platforms.joinToString(" • "){MarketingPlatform.fromRaw(it).label},style=MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Button({if(vm.openLocalCampaign(plan.campaignId))onEditor()},enabled=!busy){Text("Open campaign")}
                                TextButton({confirmDelete="reminder" to plan.id},enabled=!busy){Text("Remove")}
                            }
                        }
                    }
                }
                Text("Seasonal campaign ideas",style=MaterialTheme.typography.titleLarge)
                Text("Choose an occasion and add your actual product or offer. Festival dates vary by year.")
                listOf("New Year","Republic Day","Holi","Eid","Raksha Bandhan","Independence Day","Diwali","Christmas","Weekend sale","New stock alert").forEach{occasion->
                    OutlinedCard(onClick={
                        if(!busy)runCatching{vm.workspace.newCampaign(LocalCampaign(brief="$occasion campaign — add product details and confirmed offer.",type=CampaignType.FESTIVAL)); vm.restoreWorkspace(); onEditor()}.onFailure{vm.notifyMessage("Could not start campaign.")}
                    },modifier=Modifier.fillMaxWidth()){Text(occasion,Modifier.padding(14.dp))}
                }
            }
            "Social"->{ SocialProfilesPanel() }
            "Brand Kit"->{
                Text("Business identity",style=MaterialTheme.typography.titleLarge)
                OutlinedButton(onShop,modifier=Modifier.fillMaxWidth()){Text("Edit shop name, tagline & contact")}
                val logo=remember(brand.logo){vm.workspace.bitmap(brand.logo)}
                logo?.let{Image(it.asImageBitmap(),"Shop logo",Modifier.fillMaxWidth().height(110.dp),contentScale=ContentScale.Fit)}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton({logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!brandBusy){Text("Choose logo")}
                    TextButton({brand=brand.copy(logo="")},enabled=!brandBusy&&brand.logo.isNotBlank()){Text("Remove")}
                }
                OutlinedTextField(brand.website,{brand=brand.copy(website=it.take(150))},label={Text("Website")},modifier=Modifier.fillMaxWidth())
                OutlinedTextField(brand.social,{brand=brand.copy(social=it.take(100))},label={Text("Social handle")},modifier=Modifier.fillMaxWidth())
                Text("Default poster colours")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){PosterTheme.entries.forEach{theme->FilterChip(brand.accent==theme.label,{brand=brand.copy(accent=theme.label)},{Text(theme.label)})}}
                Button({vm.workspace.saveBrand(brand);vm.notifyMessage("Brand kit saved successfully.")},modifier=Modifier.fillMaxWidth(),enabled=!brandBusy){Text("Save Brand Kit")}
                Text("Logo and brand details are applied to posters and captions on this device. They are not sent to the AI service.",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ProductEditor(vm:DukaanViewModel,initial:LocalProduct,onClose:()->Unit,onSave:(LocalProduct)->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var p by remember(initial){mutableStateOf(initial)}
    var busy by remember{mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_CAMPAIGN_PHOTOS)){uris->
        if(uris.isNotEmpty()){
            busy=true
            scope.launch{
                try{
                    val added=withContext(Dispatchers.IO){uris.take(MAX_CAMPAIGN_PHOTOS-p.photos.size).mapNotNull{uri->
                        CampaignPhotoTools.read(context,uri)?.let{b->try{vm.prepareProductPhoto(b)}finally{b.recycle()}}
                    }}
                    p=p.copy(photos=p.photos+added)
                }catch(_:Exception){vm.notifyMessage("Could not import product photos.")}
                finally{busy=false}
            }
        }
    }
    AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("Product details")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(p.name,{p=p.copy(name=it.take(80))},label={Text("Product name *")})
            OutlinedTextField(p.article,{p=p.copy(article=it.take(60))},label={Text("Article / SKU")})
            OutlinedTextField(p.retail,{p=p.copy(retail=it.take(40))},label={Text("Retail price")})
            OutlinedTextField(p.wholesale,{p=p.copy(wholesale=it.take(40))},label={Text("Wholesale price")})
            OutlinedTextField(p.description,{p=p.copy(description=it.take(1000))},label={Text("Description")})
            OutlinedTextField(p.variants,{p=p.copy(variants=it.take(200))},label={Text("Colours / sizes")})
            OutlinedButton({picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!busy&&p.photos.size<MAX_CAMPAIGN_PHOTOS){Text("Add photos (${p.photos.size}/$MAX_CAMPAIGN_PHOTOS)")}
            if(p.photos.isNotEmpty())FlowRow{p.photos.forEachIndexed{i,photo->
                val bitmap=remember(photo){vm.workspace.bitmap(photo.current)}
                Column(Modifier.width(75.dp)){bitmap?.let{Image(it.asImageBitmap(),null,Modifier.size(65.dp),contentScale=ContentScale.Crop)};TextButton({p=p.copy(photos=p.photos.filterIndexed{j,_->j!=i})},enabled=!busy){Text("Remove")}}
            }}
        }
    },confirmButton={TextButton({onSave(p)},enabled=p.name.isNotBlank()&&!busy){Text("Save product")}},dismissButton={TextButton(onClose,enabled=!busy){Text("Cancel")}})
}
