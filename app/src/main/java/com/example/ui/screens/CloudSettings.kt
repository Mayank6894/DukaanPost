package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val PLAN_FEATURES = listOf("AI campaigns","AI photo designs","Posters","Video export","Product library","Brand kit","Campaign calendar","Advanced drafts","Marketing ideas")
private const val OWNER_EMAIL = "mayank.agarwal6894@gmail.com"

@Composable
internal fun PlanCatalogPanel() {
    val context=LocalContext.current
    val db=remember { if(BuildConfig.OFFLINE_PREVIEW) null else FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)) }
    val owner=remember { if(BuildConfig.OFFLINE_PREVIEW) false else FirebaseAuth.getInstance().currentUser?.let { it.isEmailVerified && it.email==OWNER_EMAIL } == true }
    var price by remember { mutableStateOf("199") }
    var annual by remember { mutableStateOf("1999") }
    var free by remember { mutableStateOf(PLAN_FEATURES.toSet()) }
    var pro by remember { mutableStateOf(PLAN_FEATURES.toSet()) }
    var status by remember { mutableStateOf(if(db==null) "Preview of the plan catalog." else "Loading proposed plan catalog…") }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(db==null) }
    val scope=rememberCoroutineScope()
    LaunchedEffect(db) {
        if(db!=null) try {
            val doc=db.collection("app_config").document("plans").get().await()
            if(doc.exists()){
                price=(doc.getLong("monthly")?:199).toString()
                annual=(doc.getLong("annual")?:1999).toString()
                free=(doc.get("free") as? List<*>)?.filterIsInstance<String>()?.filter { it in PLAN_FEATURES }?.toSet() ?: PLAN_FEATURES.toSet()
                pro=(doc.get("pro") as? List<*>)?.filterIsInstance<String>()?.filter { it in PLAN_FEATURES }?.toSet() ?: PLAN_FEATURES.toSet()
            }
            loaded=true;status="Beta catalog — no billing or paid entitlement enabled."
        } catch(_:Exception){ status="Plan catalog unavailable. Showing default proposal; no charge." }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Plan benefits",style=MaterialTheme.typography.titleLarge)
            Text("Free beta: "+free.joinToString(" • "))
            Text("Pro proposal: ₹$price/month · ₹$annual/year")
            Text(pro.joinToString(" • "))
            Text("Actual prices and access must match Google Play and verified backend entitlements. Current beta access remains free.",style=MaterialTheme.typography.bodySmall)
            Text(status,style=MaterialTheme.typography.bodySmall)
            if(owner) {
                HorizontalDivider()
                Text("Owner control",style=MaterialTheme.typography.titleMedium)
                OutlinedTextField(price,{price=it.filter(Char::isDigit).take(6)},label={Text("Pro monthly price (₹)")},singleLine=true,enabled=!busy&&loaded)
                OutlinedTextField(annual,{annual=it.filter(Char::isDigit).take(6)},label={Text("Pro annual price (₹)")},singleLine=true,enabled=!busy&&loaded)
                PLAN_FEATURES.forEach{ f ->
                    Text(f,style=MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                        Checkbox(f in free,{on->free=if(on)free+f else free-f},enabled=!busy&&loaded);Text("Free")
                        Checkbox(f in pro,{on->pro=if(on)pro+f else pro-f},enabled=!busy&&loaded);Text("Pro")
                    }
                }
                Button(enabled=loaded&&!busy&&(price.toLongOrNull() ?: -1L) in 0L..100000L&&(annual.toLongOrNull() ?: -1L) in 0L..100000L,onClick={
                    busy=true
                    scope.launch {
                        try {
                            requireNotNull(db).collection("app_config").document("plans").set(mapOf("monthly" to price.toLong(),"annual" to annual.toLong(),"free" to free.toList(),"pro" to pro.toList())).await()
                            status="Plan catalog saved. Billing remains disabled."
                        }catch(_:Exception){status="Could not save. Check Firestore rules and verified owner account."}
                        finally{busy=false}
                    }
                },modifier=Modifier.fillMaxWidth()){Text(if(busy)"Saving…" else "Save plan catalog")}
            }
        }
    }
}

@Composable
internal fun SocialProfilesPanel() {
    val context=LocalContext.current
    val keys=listOf("whatsapp","instagram","youtube","facebook")
    val labels=listOf("WhatsApp business number","Instagram handle","YouTube channel","Facebook page")
    val prefs=remember { context.getSharedPreferences("preview_social",android.content.Context.MODE_PRIVATE) }
    val uid=remember { if(BuildConfig.OFFLINE_PREVIEW) null else FirebaseAuth.getInstance().currentUser?.uid }
    val ref=remember(uid) { uid?.let { FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)).collection("users").document(it).collection("social").document("profile") } }
    var values by remember { mutableStateOf(keys.associateWith { if(BuildConfig.OFFLINE_PREVIEW) prefs.getString(it,"").orEmpty() else "" }) }
    var ready by remember { mutableStateOf(BuildConfig.OFFLINE_PREVIEW) }
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    val scope=rememberCoroutineScope()
    LaunchedEffect(ref){
        if(ref!=null)try{
            val d=ref.get().await()
            values=keys.associateWith { d.getString(it).orEmpty() };ready=true
        }catch(_:Exception){status="Could not load social profiles. Check your connection."}
    }
    Text("Social profiles",style=MaterialTheme.typography.titleLarge)
    Text("Save your business handles once. Do not enter passwords, access tokens or login codes. These details do not connect accounts for automatic publishing.")
    keys.forEachIndexed{i,key->OutlinedTextField(values[key].orEmpty(),{v->values=values+(key to v.take(150))},label={Text(labels[i])},singleLine=true,enabled=ready&&!busy,modifier=Modifier.fillMaxWidth())}
    Button(enabled=ready&&!busy,onClick={
        busy=true
        scope.launch{
            try{
                if(BuildConfig.OFFLINE_PREVIEW)prefs.edit().apply{values.forEach{(k,v)->putString(k,v.trim())}}.apply()
                else requireNotNull(ref).set(values.mapValues{it.value.trim()}).await()
                status="Social profiles saved successfully."
            }catch(_:Exception){status="Could not save. Check your connection and try again."}
            finally{busy=false}
        }
    },modifier=Modifier.fillMaxWidth()){Text(if(busy)"Saving…" else "Save social profiles")}
    if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodyMedium)
}
