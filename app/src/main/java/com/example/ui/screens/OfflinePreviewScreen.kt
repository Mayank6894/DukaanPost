package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.R
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.MarketingPlatform
import com.example.model.MarketingPost
import com.example.model.ShopProfile
import org.json.JSONArray
import org.json.JSONObject

/** Offline demo only: never authenticates, calls AI, publishes, bills or writes to the cloud. */
@Composable
fun OfflinePreviewScreen(onTour: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("offline_preview", Context.MODE_PRIVATE) }
    var tab by rememberSaveable { mutableStateOf("Home") }
    var shop by rememberSaveable { mutableStateOf(prefs.getString("shop", "My Shop").orEmpty()) }
    var brief by rememberSaveable { mutableStateOf("") }
    var caption by rememberSaveable { mutableStateOf("") }
    var platform by rememberSaveable { mutableStateOf(MarketingPlatform.WHATSAPP.name) }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var saved by remember { mutableStateOf(loadPreviewPosts(prefs.getString("posts", "[]").orEmpty())) }
    var message by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { photo = it; if(it != null) message = "Photo is kept for this preview session only." }
    fun savePosts(next: List<MarketingPost>) {
        saved = next
        prefs.edit().putString("posts", JSONArray().apply { next.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("platform", it.platform).put("caption", it.caption)) } }.toString()).apply()
    }
    fun generate() {
        val facts = brief.trim()
        caption = when (MarketingPlatform.fromRaw(platform)) {
            MarketingPlatform.WHATSAPP -> "$shop • New update!\n$facts\nMessage us for details."
            MarketingPlatform.INSTAGRAM -> "$facts\nVisit $shop or message us to know more.\n#ShopLocal"
            MarketingPlatform.YOUTUBE -> "Introducing $shop\n$facts\nContact the shop for details."
            else -> "$shop\n$facts\nContact us to learn more."
        }
        message = "Local template created — no AI was called."
    }
    fun share() {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, caption + "\n\nCreated with DukaanPost (preview)") }
        runCatching { context.startActivity(Intent.createChooser(send, "Share sample text")) }.onFailure { message = "No sharing app available." }
    }
    val tabs = listOf("Home", "Create", "Poster", "Saved", "My Shop")
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.TipsAndUpdates, Icons.Outlined.Brush, Icons.Outlined.Bookmarks, Icons.Outlined.Storefront)
    BackHandler(enabled = tab != "Home") { tab = "Home"; message = "" }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing, bottomBar = {
        NavigationBar { tabs.forEachIndexed { i, name ->
            NavigationBarItem(selected = name == tab, onClick = { tab = name; message = "" }, icon = { Icon(icons[i], null) }, label = { Text(name) })
        } }
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_dukaan_mark), "DukaanPost logo", Modifier.size(34.dp))
                Spacer(Modifier.width(10.dp))
                Text("DukaanPost", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onTour) { Icon(Icons.Outlined.HelpOutline, "App tour") }
            }
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
                Text("OFFLINE PREVIEW • No live AI, login, payments or cloud", Modifier.padding(12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            if (tab == "Home") {
                HomeDashboard(ShopProfile(shopName = shop), saved, saved.size.toString(),
                    onCreate = { tab = "Create" }, onPoster = { tab = "Poster" }, onSaved = { tab = "Saved" },
                    onShop = { tab = "My Shop" }, onPlans = { tab = "Plans" })
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when(tab) {
                    "Create" -> {
                        Text("Create a campaign", style = MaterialTheme.typography.headlineSmall)
                        Text("Try a local sample with your product or offer. The full app will generate AI content.")
                        OutlinedTextField(brief, { brief = it.take(1500); caption = ""; message = "" }, label = { Text("Product / offer details") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                        OutlinedButton(onClick = { picker.launch("image/*") }) { Text(if(photo == null) "Choose product photo" else "Change product photo") }
                        photo?.let { AsyncImage(it, "Selected product", modifier = Modifier.fillMaxWidth().height(150.dp), contentScale = ContentScale.Fit) }
                        Text("Choose sample platform")
                        MarketingPlatform.entries.take(3).forEach { p ->
                            Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = platform == p.name, onClick = { platform = p.name; caption = "" }); Text(p.label) }
                        }
                        Button(onClick = { generate() }, enabled = brief.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Create sample draft") }
                        if(caption.isNotEmpty()) {
                            OutlinedTextField(caption, { caption = it.take(2000) }, label = { Text("Edit sample caption") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                            Button(onClick = {
                                val post = MarketingPost(id = java.util.UUID.randomUUID().toString(), title = brief.take(60), platform = platform, caption = caption)
                                savePosts(listOf(post) + saved.take(49)); message = "Saved on this device."
                            }, modifier = Modifier.fillMaxWidth()) { Text("Save draft locally") }
                            OutlinedButton(onClick = { tab = "Poster" }) { Text("Preview poster") }
                            OutlinedButton(onClick = { share() }) { Text("Share sample text") }
                        }
                    }
                    "Poster" -> {
                        Text("Poster preview", style = MaterialTheme.typography.headlineSmall)
                        Text("Local visual sample. Export tools require the full app.")
                        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF12233B), Color(0xFF294A65))), RoundedCornerShape(24.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(shop, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            photo?.let { AsyncImage(it, "Selected product", modifier = Modifier.fillMaxWidth().height(180.dp), contentScale = ContentScale.Fit) }
                            Text(brief.ifBlank { "Your next big offer" }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                            Text("Visit or message us for details", color = Color(0xFFD5B675))
                            Text("Created with DukaanPost • preview", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { tab = "Create" }) { Text("Edit campaign") }
                    }
                    "Saved" -> {
                        Text("Saved locally", style = MaterialTheme.typography.headlineSmall)
                        if(saved.isEmpty()) Text("No drafts yet. Create a sample and save it.")
                        saved.forEach { post ->
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(post.title, style = MaterialTheme.typography.titleMedium)
                                    Text(post.caption)
                                    Row { TextButton(onClick = { brief = post.title; caption = post.caption; platform = post.platform; tab = "Create"; photo = null }) { Text("Open") }; TextButton(onClick = { savePosts(saved.filterNot { it.id == post.id }) }) { Text("Delete") } }
                                }
                            }
                        }
                    }
                    "My Shop" -> {
                        Text("My Shop", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(shop, { shop = it.take(60) }, label = { Text("Shop name") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = { prefs.edit().putString("shop", shop.trim().ifBlank { "My Shop" }).apply(); shop = shop.trim().ifBlank { "My Shop" }; message = "Saved on this device." }, modifier = Modifier.fillMaxWidth()) { Text("Save shop") }
                        OutlinedButton(onClick = onTour) { Text("Replay app tour") }
                        OutlinedButton(onClick = { prefs.edit().clear().apply(); shop = "My Shop"; brief = ""; caption = ""; photo = null; saved = emptyList(); message = "Local preview data cleared." }) { Text("Clear preview data") }
                    }
                    "Plans" -> {
                        Text("Plans & billing", style = MaterialTheme.typography.headlineSmall)
                        Text("Free offline preview. No payment can be made in this build.")
                        Text("Paid plans will only be available after the production billing integration is ready.")
                        OutlinedButton(onClick = { tab = "Home" }) { Text("Back to Home") }
                    }
                }
                if(message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun loadPreviewPosts(json: String): List<MarketingPost> = runCatching {
    val rows = JSONArray(json)
    (0 until rows.length()).map { i -> rows.getJSONObject(i).let { MarketingPost(id = it.getString("id"), title = it.getString("title"), platform = it.getString("platform"), caption = it.getString("caption")) } }
}.getOrDefault(emptyList())
