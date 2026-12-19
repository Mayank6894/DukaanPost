package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aiconnect.*
import com.example.local.LocalCampaign
import com.example.local.MAX_CAMPAIGN_PHOTOS
import com.example.model.*
import com.example.viewmodel.DukaanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable private fun ConnectPanel(title:String, onClose:()->Unit, content:@Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest=onClose) {
        Surface(shape=MaterialTheme.shapes.large, color=MaterialTheme.colorScheme.surface, modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text(title,style=MaterialTheme.typography.titleLarge,modifier=Modifier.weight(1f)); TextButton(onClose,modifier=Modifier.testTag("ai_close")){ Text("Close") } }
                Column(Modifier.heightIn(max=570.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
            }
        }
    }
}
private fun clipboardText(context:Context):String = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().take(MAX_AI_IMPORT+1)

@Composable private fun PromptSafety(confirmed:Boolean,onChange:(Boolean)->Unit) {
    Text("Gemini is an external service on your own Google account. Check its usage limits and data terms; do not include private customer data, faces or confidential information. You must submit the prompt and save the results yourself. DukaanPost never accesses your Gemini chats.",style=MaterialTheme.typography.bodySmall)
    Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(confirmed,onChange,modifier=Modifier.testTag("ai_external_consent")); Text("I approve this product information for use in Gemini.",style=MaterialTheme.typography.bodyMedium) }
}
@Composable private fun PromptPreview(prompt:String) {
    var open by remember { mutableStateOf(false) }
    TextButton({open=!open},modifier=Modifier.testTag("ai_prompt_preview")){Text(if(open) "Hide prompt" else "View prepared prompt")}
    if(open) Text(prompt,style=MaterialTheme.typography.bodySmall,modifier=Modifier.fillMaxWidth())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiPhotoshootDialog(vm:DukaanViewModel, onClose:()->Unit) {
    val context=LocalContext.current
    val state by vm.workspaceState.collectAsStateWithLifecycle(); val c=state.current ?: return
    val config by vm.aiConfig.collectAsStateWithLifecycle(); val busy by vm.photoBusy.collectAsStateWithLifecycle()
    var style by rememberSaveable(c.id) { mutableStateOf(-1) }; var model by rememberSaveable(c.id) { mutableStateOf(false) }; var consent by remember(c.id,style,model,c.brief,c.offer,c.photos) { mutableStateOf(false) }
    var refChoice by rememberSaveable(c.id) { mutableStateOf(-1) }
    val references=(c.photos+c.archivedOriginals).distinctBy { it.original }.filter { vm.workspace.hasMedia(it.original) }.take(6)
    val chosen=if(refChoice==-1) references else listOfNotNull(references.getOrNull(refChoice))
    val prompt=AiConnect.photo(c,style.takeIf { it>=0 },model,config.photoPrompt)
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_AI_GALLERY)) { uris -> if(uris.isNotEmpty()) vm.importAiPhotos(uris,c.id) }
    val scope=rememberCoroutineScope()
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        if(uri!=null) scope.launch {
            val source=chosen.firstOrNull()?.original?.let(vm.workspace::mediaFile)
            val ok=withContext(Dispatchers.IO) { runCatching { requireNotNull(source); context.contentResolver.openOutputStream(uri)?.use { out -> source.inputStream().use { it.copyTo(out) } } ?: error("Cannot open destination") }.isSuccess }
            vm.notifyMessage(if(ok) "Reference saved. Attach it in Gemini if needed." else "Could not save reference.")
        }
    }
    ConnectPanel("AI Photoshoot",onClose) {
        Text("1. Choose photo & style",style=MaterialTheme.typography.titleMedium)
        Text("Six professional styles are prepared using your product details. Original pictures stay on this device.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(refChoice==-1,{refChoice=-1},{Text("All references")})
            references.forEachIndexed { index,_ -> FilterChip(refChoice==index,{refChoice=index},{Text("Photo ${index+1}")}) }
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(style==-1,{style=-1},{Text("All 6 styles")},modifier=Modifier.testTag("ai_style_all"))
            AiConnect.styles.forEachIndexed { index,name -> FilterChip(style==index,{style=index},{Text(name)}) }
        }
        Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(model,{model=it}); Text("Model photo when suitable (e.g. garments)") }
        if(chosen.isEmpty()) Text("Add a product photo first to send a reference. You can still import existing AI images below.")
        PromptPreview(prompt)
        PromptSafety(consent,{consent=it})
        Button(onClick={ if(vm.rememberAiHandoff("photo",prompt)) vm.notifyMessage(AiHandoff.launch(context,prompt,chosen.mapNotNull { vm.workspace.mediaFile(it.original) })) },enabled=consent&&chosen.isNotEmpty()&&!busy&&config.enabled,modifier=Modifier.fillMaxWidth().testTag("ai_photo_open")){Text("Send photos & prompt to Gemini")}
        OutlinedButton({ if(vm.rememberAiHandoff("photo",prompt)) { AiHandoff.copy(context,prompt); vm.notifyMessage("Prompt copied. Paste it in Gemini.") } },enabled=consent&&config.enabled,modifier=Modifier.fillMaxWidth().testTag("ai_photo_copy")){Text("Copy prompt only")}
        if(chosen.isNotEmpty()) OutlinedButton({export.launch("DukaanPost-reference.jpg")},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Save first reference for browser upload")}
        HorizontalDivider()
        Text("2. Import the generated photos",style=MaterialTheme.typography.titleMedium)
        Text("In Gemini, save each photograph to your phone. Return here and import the images; do not use a public share link. If Gemini makes only one image, select the remaining styles one at a time.")
        Button({picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!busy&&config.enabled&&c.aiGallery.size<MAX_AI_GALLERY,modifier=Modifier.fillMaxWidth().testTag("ai_import_picker")){Text(if(busy) "Importing…" else "Import AI photos")}
        Text("${c.aiGallery.size} imported • select your final images in AI Gallery.",style=MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun GalleryThumbnail(vm:DukaanViewModel,path:String) {
    // Decode one bounded thumbnail at a time; avoid keeping all 36 full images in memory.
    var thumb by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) { 
        thumb=withContext(Dispatchers.IO) {
            vm.workspace.mediaFile(path)?.let { file -> android.graphics.BitmapFactory.decodeFile(file.absolutePath,android.graphics.BitmapFactory.Options().apply { inSampleSize=4 }) }
        }
    }
    thumb?.let { Image(it.asImageBitmap(),"Photo preview",Modifier.size(76.dp),contentScale=ContentScale.Fit) } ?: Text("Photo",modifier=Modifier.width(76.dp))
}
@Composable fun AiGalleryDialog(vm:DukaanViewModel,onClose:()->Unit) {
    val state by vm.workspaceState.collectAsStateWithLifecycle(); val c=state.current ?: return
    val busy by vm.photoBusy.collectAsStateWithLifecycle()
    val imported=c.aiGallery.map { it.path }
    val sources=(c.archivedOriginals+c.photos).map { it.current }.filterNot { it in imported }.distinct()
    val available=(imported+sources).filter { vm.workspace.hasMedia(it) }
    var selected by remember(c.id) { mutableStateOf(c.photos.map { it.current }.filter { it in available }.distinct()) }
    var removal by remember { mutableStateOf<String?>(null) }
    removal?.let { path -> AlertDialog(onDismissRequest={removal=null},title={Text("Remove imported photo?")},text={Text("Only this unselected image is removed from the gallery. Your original photos are unchanged.")},confirmButton={TextButton({vm.removeAiGalleryPhoto(c.id,path); selected=selected-path; removal=null}){Text("Remove")}},dismissButton={TextButton({removal=null}){Text("Cancel")}}) }
    ConnectPanel("AI Gallery",onClose) {
        Text("${selected.count { it in available }}/6 selected • Original and unused images stay saved.")
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            OutlinedButton({selected=imported.filter { it in available }.ifEmpty { available }.take(6); if(imported.size>6) vm.notifyMessage("First six imported photos selected. Choose a different set if needed.")},enabled=available.isNotEmpty()&&!busy,modifier=Modifier.weight(1f).testTag("ai_select_all")){Text("Select All (6 max)")}
            OutlinedButton({selected=emptyList()},modifier=Modifier.weight(1f).testTag("ai_clear_selection"),enabled=!busy){Text("Clear")}
        }
        if(available.isEmpty()) Text("No photos yet. Import from Gemini, ChatGPT or your Gallery.")
        available.forEachIndexed { index,path ->
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                GalleryThumbnail(vm,path)
                Column(Modifier.weight(1f)) { Text(if(path in imported) "Imported photo ${imported.indexOf(path)+1}" else "Original / saved photo"); if(path in imported && c.photos.none { it.current==path }) TextButton({removal=path},enabled=!busy){Text("Remove")} }
                Checkbox(path in selected,{ checked -> if(checked && selected.size>=MAX_CAMPAIGN_PHOTOS) vm.notifyMessage("Select up to six photos.") else selected=if(checked) selected+path else selected-path }, enabled=!busy,modifier=Modifier.testTag("ai_gallery_select_$index"))
            }
        }
        Button({if(vm.applyAiPhotos(c.id,selected)) onClose()},enabled=!busy&&selected.isNotEmpty()&&selected.size<=6&&selected.all { it in available },modifier=Modifier.fillMaxWidth().testTag("ai_apply_photos")){Text("Use selected photos")}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiBriefDialog(vm:DukaanViewModel,onClose:()->Unit) {
    val context=LocalContext.current; val state by vm.workspaceState.collectAsStateWithLifecycle(); val c=state.current ?: return
    val config by vm.aiConfig.collectAsStateWithLifecycle(); val prompt=AiConnect.brief(c,config.briefPrompt)
    var consent by remember(c.id,c.brief) {mutableStateOf(false)}; var raw by rememberSaveable(c.id) {mutableStateOf(c.aiHistory.firstOrNull { it.kind=="brief" }?.raw.orEmpty())}; var reviewed by remember {mutableStateOf(false)}
    ConnectPanel("Gemini brief assistant",onClose) {
        Text("Use your spoken or typed details. The confirmed offer remains unchanged.")
        PromptPreview(prompt); PromptSafety(consent,{consent=it})
        Button({if(vm.rememberAiHandoff("brief",prompt)) vm.notifyMessage(AiHandoff.launch(context,prompt,emptyList()))},enabled=consent&&c.brief.isNotBlank(),modifier=Modifier.fillMaxWidth().testTag("ai_brief_open")){Text("Copy prompt & open Gemini")}
        OutlinedButton({raw=clipboardText(context).take(1500); reviewed=false},modifier=Modifier.fillMaxWidth().testTag("ai_brief_paste")){Text("Paste Gemini response")}
        OutlinedTextField(raw,{raw=it.take(1500);reviewed=false},label={Text("Review improved brief")},minLines=3,modifier=Modifier.fillMaxWidth().testTag("ai_brief_raw"))
        Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(reviewed,{reviewed=it},modifier=Modifier.testTag("ai_brief_review"));Text("I verified all product facts and prices.") }
        Button({if(vm.rememberAiImport(c.id,raw,"brief")&&vm.applyExternalBrief(c.id,c.brief,raw))onClose()},enabled=reviewed&&raw.isNotBlank(),modifier=Modifier.fillMaxWidth().testTag("ai_brief_apply")){Text("Apply improved brief")}
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun AiContentDialog(vm:DukaanViewModel,onClose:()->Unit) {
    val context=LocalContext.current; val state by vm.workspaceState.collectAsStateWithLifecycle(); val c=state.current ?: return
    val config by vm.aiConfig.collectAsStateWithLifecycle(); val platforms=AiConnect.platforms(c)
    var selectedField by rememberSaveable(c.id) { mutableStateOf(c.aiHandoff?.takeIf { it.kind=="content" }?.field.orEmpty()) }
    var targetName by rememberSaveable(c.id) { mutableStateOf(c.aiHandoff?.takeIf { it.kind=="content" }?.target?.ifBlank { platforms.firstOrNull()?.name.orEmpty() } ?: platforms.firstOrNull()?.name.orEmpty()) }
    val field=ContentField.entries.firstOrNull { it.name==selectedField }; val target=platforms.firstOrNull { it.name==targetName }
    val prompt=AiConnect.content(c,field,if(field!=null) target else null,config.contentPrompt)
    var consent by remember(c.id,prompt) {mutableStateOf(false)}
    var raw by rememberSaveable(c.id) {mutableStateOf(c.aiHistory.firstOrNull { it.kind=="content" || it.kind=="incoming" }?.raw.orEmpty())}
    var parsed by remember(c.id) {mutableStateOf<List<GeneratedCampaignDraft>>(emptyList())}; var snapshot by remember(c.id) {mutableStateOf<LocalCampaign?>(null)}
    var error by remember(c.id) {mutableStateOf("")}; var verified by remember {mutableStateOf(false)}; var reviewPlatform by remember {mutableStateOf("")}; var reviewVersion by remember {mutableStateOf(0)}
    fun resetPreview() { parsed=emptyList(); snapshot=null; verified=false; error="";reviewVersion++ }
    fun parse() {
        resetPreview()
        if(!vm.rememberAiImport(c.id,raw)) {error="Paste a response of up to 20,000 characters.";return}
        if(c.aiHandoff?.let { it.kind=="content" && !it.matches(c) }==true) {error="The product details, selection or style changed since the prompt was prepared. Copy a fresh prompt or use manual review.";return}
        runCatching { AiConnect.parse(raw,c,field,if(field!=null)target else null) }.onSuccess { result -> parsed=result.drafts; snapshot=c; reviewPlatform=parsed.firstOrNull()?.platform?.name.orEmpty(); if(result.missing.isNotEmpty()) error="Missing: ${result.missing.joinToString { it.label }}. Existing campaigns are preserved; import remaining platforms separately." }.onFailure {error="Could not map the response. Paste the structured result (JSON) or use manual field review below."}
    }
    ConnectPanel("AI Content Writer",onClose) {
        Text("Generate marketing content for ${platforms.joinToString { it.label }}. No DukaanPost paid AI request is made.")
        Text("All content or one field",style=MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            FilterChip(field==null,{selectedField="";resetPreview()},{Text("All fields")},modifier=Modifier.testTag("ai_all_fields"))
            ContentField.entries.forEach { f -> FilterChip(field==f,{selectedField=f.name;resetPreview()},{Text(f.label)},modifier=Modifier.testTag("ai_field_${f.name}")) }
        }
        Text(if(field==null) "Platform for manual review (automatic prompt still includes all selected platforms)" else "Platform for individual field",style=MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) { platforms.forEach { p -> FilterChip(target==p,{targetName=p.name;resetPreview()},{Text(p.label)}) } }
        PromptPreview(prompt); PromptSafety(consent,{consent=it})
        Button({if(vm.rememberAiHandoff("content",prompt,field,if(field!=null)target else null)) vm.notifyMessage(AiHandoff.launch(context,prompt,emptyList()))},enabled=consent&&platforms.isNotEmpty()&&(field==null||target!=null)&&c.hasContent,modifier=Modifier.fillMaxWidth().testTag("ai_content_open")){Text("Copy prompt & open Gemini")}
        OutlinedButton({if(vm.rememberAiHandoff("content",prompt,field,if(field!=null)target else null)) { AiHandoff.copy(context,prompt); vm.notifyMessage("Prompt copied") }},enabled=consent&&platforms.isNotEmpty(),modifier=Modifier.fillMaxWidth().testTag("ai_content_copy")){Text("Copy prompt only")}
        HorizontalDivider(); Text("Import response",style=MaterialTheme.typography.titleMedium)
        OutlinedButton({raw=clipboardText(context);resetPreview()},modifier=Modifier.fillMaxWidth().testTag("ai_content_paste")){Text("Paste Gemini response")}
        OutlinedTextField(raw,{raw=it.take(MAX_AI_IMPORT+1);resetPreview()},label={Text("Paste the full response")},minLines=3,maxLines=6,modifier=Modifier.fillMaxWidth().testTag("ai_content_raw"))
        Button(::parse,enabled=raw.isNotBlank()&&raw.length<=MAX_AI_IMPORT,modifier=Modifier.fillMaxWidth().testTag("ai_parse")){Text("Review imported fields")}
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("ai_import_error"))
        if(c.aiHistory.isNotEmpty()) { Text("Recent imports (on this device)",style=MaterialTheme.typography.titleSmall); c.aiHistory.filter { it.kind!="brief" }.take(5).forEachIndexed { index,record -> TextButton({raw=record.raw;resetPreview()}){Text("Import ${index+1} • ${record.raw.take(38).replace('\n',' ')}…")} } }
        if(platforms.isNotEmpty()) OutlinedButton({val p=target?:platforms.first(); if(raw.isNotBlank())vm.rememberAiImport(c.id,raw); parsed=listOf(c.results.firstOrNull { it.platform==p } ?: AiConnect.blank(c,p)); snapshot=c; reviewPlatform=p.name; verified=false; reviewVersion++; error="Manual review: paste or edit each field. Only selected platform will change."},modifier=Modifier.fillMaxWidth().testTag("ai_manual_review")){Text("Manual field review")}
        if(parsed.isNotEmpty()) {
            Text("Review and edit before applying",style=MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(4.dp)) { parsed.forEach { d -> FilterChip(reviewPlatform==d.platform.name,{reviewPlatform=d.platform.name},{Text(d.platform.label)}) } }
            val d=parsed.firstOrNull { it.platform.name==reviewPlatform } ?: parsed.first()
            fun edit(updated:GeneratedCampaignDraft) { parsed=parsed.map { if(it.platform==updated.platform)updated else it };verified=false }
            AiField("Headline",d.title,100,"ai_edit_headline"){edit(d.copy(title=it))}
            AiField("Caption",d.caption,2000,"ai_edit_caption"){edit(d.copy(caption=it))}
            AiField("Description",d.description,2000,"ai_edit_description"){edit(d.copy(description=it))}
            AiField("Call to action",d.callToAction,140,"ai_edit_cta"){edit(d.copy(callToAction=it))}
            var tagInput by remember(d.platform,reviewVersion) { mutableStateOf(d.hashtags.joinToString(" ")) }
            var seoInput by remember(d.platform,reviewVersion) { mutableStateOf(d.seoKeywords.joinToString(", ")) }
            AiField("Hashtags",tagInput,500,"ai_edit_tags"){tagInput=it;edit(d.copy(hashtags=AiConnect.normalizedTags(it)))}
            AiField("SEO keywords",seoInput,1200,"ai_edit_seo"){seoInput=it;edit(d.copy(seoKeywords=it.split(',').map(String::trim).filter(String::isNotBlank).map { w->w.take(80) }.take(15)))}
            AiField("Poster copy",d.posterCopy,300,"ai_edit_poster"){edit(d.copy(posterCopy=it))}
            AiField("Reel / Shorts script",d.videoScript,3000,"ai_edit_script"){edit(d.copy(videoScript=it))}
            Text("Confirmed offer (unchanged): ${c.offer.ifBlank { "No offer badge" }}")
            Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(verified,{verified=it},modifier=Modifier.testTag("ai_verify_content")); Text("I checked all selected drafts, prices, offers and claims.") }
            Button({snapshot?.let { if(vm.applyExternalContent(it,parsed))onClose() }},enabled=verified&&parsed.all(AiConnect::valid),modifier=Modifier.fillMaxWidth().testTag("ai_apply_content")){Text("Apply reviewed content")}
        }
    }
}
@Composable private fun AiField(label:String,value:String,max:Int,tag:String,onChange:(String)->Unit) {
    OutlinedTextField(value,{onChange(it.take(max))},label={Text(label)},modifier=Modifier.fillMaxWidth().testTag(tag),maxLines=4)
}

/** Only explicit confirmation saves shared files or text into an identified draft. */
@Composable fun AiIncomingShareDialog(vm:DukaanViewModel,share:IncomingShare,onClose:()->Unit,onOpen:()->Unit) {
    val state by vm.workspaceState.collectAsStateWithLifecycle(); val c=state.current ?: return
    var target by remember(share) {mutableStateOf(c.id)}
    val busy by vm.photoBusy.collectAsStateWithLifecycle()
    ConnectPanel("Import to DukaanPost",onClose) {
        Text(if(share.images.isNotEmpty()) "${share.images.size} shared image(s). Select the draft that should receive them." else "Shared text (not a remote fetch). Select a draft to review the content.")
        state.campaigns.takeLast(100).forEach { draft -> Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(target==draft.id,{target=draft.id});Text(draft.name) } }
        if(share.text.isNotBlank()) Text(share.text.take(500),style=MaterialTheme.typography.bodySmall)
        Button({
            if(target==c.id || vm.openLocalCampaign(target)) {
                if(share.images.isNotEmpty()) { vm.setWizardStep(2);vm.importAiPhotos(share.images,target);onOpen() }
                else if(vm.rememberAiImport(target,share.text,"incoming")) { vm.setWizardStep(4);vm.notifyMessage("Shared text saved. Open AI Content Writer to review and apply.");onOpen() }
            }
        },enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("ai_incoming_confirm")){Text("Import into selected draft")}
    }
}
