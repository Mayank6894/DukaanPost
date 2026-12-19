package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class TourStep(val icon: ImageVector, val title: String, val description: String, val tip: String, val color: Color)

@Composable
fun AppTourScreen(onFinish: () -> Unit, embedded: Boolean = false) {
    var hindi by rememberSaveable { mutableStateOf(false) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val steps = if (!hindi) listOf(
        TourStep(Icons.Rounded.Storefront, "Set up your shop", "Add your shop name, category, city and contact information. Choose English, Hindi or Hinglish for your posts.", "Tip: Your shop details can be reused in campaigns.", Color(0xFF24476B)),
        TourStep(Icons.Rounded.AutoAwesome, "Create once", "Add a product photo or describe your offer. Choose the platforms and tap Generate Campaign.", "Check the AI output, prices and dates before sharing.", Color(0xFF355773)),
        TourStep(Icons.Rounded.Palette, "Make it look professional", "Open Poster Studio to choose a layout, adjust your content, then export your poster or short video.", "Use clear product photos and accurate offers.", Color(0xFF3C6874)),
        TourStep(Icons.Rounded.Share, "Share on your platforms", "Choose WhatsApp, Instagram or another app from the share menu. Confirm the recipient or post inside that app.", "Automatic publishing is not enabled in this version.", Color(0xFF755821)),
        TourStep(Icons.Rounded.Bookmarks, "Save and plan ahead", "Save campaigns for later, add a calendar reminder, and tap the help icon on Home to repeat this tour.", "You are ready to start promoting your business.", Color(0xFF284960))
    ) else listOf(
        TourStep(Icons.Rounded.Storefront, "Apni dukaan set karein", "Dukaan ka naam, category, shehar aur contact bharein. Post ki language English, Hindi ya Hinglish chunein.", "Yahi details campaigns mein dobara use hongi.", Color(0xFF24476B)),
        TourStep(Icons.Rounded.AutoAwesome, "Ek baar content dein", "Product photo ya offer ki details dein. Platforms chun kar Generate Campaign dabayein.", "Share se pehle price, dates aur AI content check karein.", Color(0xFF355773)),
        TourStep(Icons.Rounded.Palette, "Poster banayein", "Poster Studio mein layout chunein, content adjust karein aur poster ya short video export karein.", "Saaf photo aur sahi offer use karein.", Color(0xFF3C6874)),
        TourStep(Icons.Rounded.Share, "Share karein", "Share menu mein WhatsApp, Instagram ya doosri app chunein. Usi app mein post ya recipient confirm karein.", "Is version mein automatic posting nahi hai.", Color(0xFF755821)),
        TourStep(Icons.Rounded.Bookmarks, "Save aur plan karein", "Campaign save karein, calendar reminder lagayein. Home ka help icon dabakar tour phir dekh sakte hain.", "Ab aap marketing shuru kar sakte hain.", Color(0xFF284960))
    )
    val step = steps[index]
    BackHandler(enabled = !embedded) { if (index > 0) index-- else onFinish() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().widthIn(max = 660.dp).padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("DukaanPost", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { hindi = !hindi }) { Text(if (hindi) "English" else "Hinglish") }
            TextButton(onClick = onFinish) { Text(if (hindi) "Skip" else "Skip") }
        }
        LinearProgressIndicator(progress = { (index + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
        Text(if (hindi) "Step ${index + 1} / ${steps.size}" else "Step ${index + 1} of ${steps.size}", style = MaterialTheme.typography.labelMedium)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            val illustrations = listOf(R.drawable.tour_shop, R.drawable.tour_create, R.drawable.tour_design, R.drawable.tour_share, R.drawable.tour_plan)
            Image(
                painter = painterResource(illustrations[index]),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(28.dp)),
                contentScale = ContentScale.Crop
            )
            Text(step.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(step.description, style = MaterialTheme.typography.bodyLarge)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Text(step.tip, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (index > 0) OutlinedButton(onClick = { index-- }, modifier = Modifier.weight(1f)) { Text(if (hindi) "Peechhe" else "Back") }
            Button(onClick = { if (index == steps.lastIndex) onFinish() else index++ }, modifier = Modifier.weight(2f).heightIn(min = 52.dp)) {
                Text(if (index == steps.lastIndex) { if (hindi) "Shuru karein" else "Get started" } else { if (hindi) "Aage" else "Next" })
            }
        }
    }
}
