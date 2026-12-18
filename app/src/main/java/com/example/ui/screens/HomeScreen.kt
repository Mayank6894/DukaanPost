package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.UiState
import com.example.model.ShopProfile
import com.example.model.MarketingPost
import com.example.viewmodel.DukaanViewModel

@Composable
fun HomeScreen(viewModel: DukaanViewModel, onCreate: () -> Unit, onPoster: () -> Unit,
               onSaved: () -> Unit, onShop: () -> Unit, onPlans: () -> Unit) {
    val profileState by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val shop = (profileState as? UiState.Success)?.data
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val savedCount = if (postsState is UiState.Success) posts.size.toString() else "—"
    HomeDashboard(shop, posts, savedCount, onCreate, onPoster, onSaved, onShop, onPlans)
}

@Composable
fun HomeDashboard(shop: ShopProfile?, posts: List<MarketingPost>, savedCount: String,
                  onCreate: () -> Unit, onPoster: () -> Unit, onSaved: () -> Unit, onShop: () -> Unit, onPlans: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 660.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Namaste!", style = MaterialTheme.typography.labelLarge,
                         color = MaterialTheme.colorScheme.secondary)
                    Text(shop?.shopName?.ifBlank { null } ?: "Your business", style = MaterialTheme.typography.headlineSmall,
                         maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onShop) {
                    Icon(Icons.Rounded.Storefront, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(if (shop == null) "Set up shop" else "My shop")
                }
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
                Image(painterResource(R.drawable.img_dukaan_hero), null,
                    Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xFF171C54), Color(0xFF3520AB).copy(alpha = .86f), Color(0xFF253D7F).copy(alpha = .46f)))))
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(10.dp)) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp), tint = Color(0xFF79F2E4))
                            Spacer(Modifier.width(6.dp)); Text("AI marketing studio", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Text("One input.\nAll platforms.", color = Color.White, style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold)
                    Text("Turn a product photo or an offer into ready-to-share content.", color = Color(0xFFE5E8FF), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onCreate, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF71F0DD), contentColor = Color(0xFF103B3A)),
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(21.dp)); Spacer(Modifier.width(10.dp))
                        Text("Create a campaign", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f)); Icon(Icons.Rounded.ArrowForward, null)
                    }
                }
            }
            Text("Your marketing tools", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard("Create post", "AI captions & offers", Icons.Rounded.AutoAwesome, Color(0xFF6154E1), Modifier.weight(1f), onCreate)
                ToolCard("Poster studio", "Design & export", Icons.Rounded.Palette, Color(0xFF008A83), Modifier.weight(1f), onPoster)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolCard("Saved campaigns", "$savedCount saved", Icons.Rounded.BookmarkBorder, Color(0xFF3D71D9), Modifier.weight(1f), onSaved)
                ToolCard("Plans & billing", "Free beta · upgrades", Icons.Rounded.WorkspacePremium, Color(0xFF9C4AC0), Modifier.weight(1f), onPlans)
            }
            if (posts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Recent campaigns", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onSaved) { Text("View all") }
                }
                posts.take(3).forEach { post ->
                    OutlinedCard(onClick = onSaved, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                Icon(Icons.Rounded.Campaign, null, Modifier.padding(12.dp).size(23.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(post.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(post.platform.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ToolCard(title: String, subtitle: String, icon: ImageVector, color: Color, modifier: Modifier, action: () -> Unit) {
    OutlinedCard(onClick = action, modifier = modifier, shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(color = color, shape = RoundedCornerShape(14.dp)) {
                Icon(icon, null, Modifier.padding(12.dp).size(25.dp), tint = Color.White)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
