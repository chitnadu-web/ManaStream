package com.vinodham.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import coil.compose.AsyncImage

val Night = Color(0xFF0E0414)
val SurfaceDark = Color(0xFF1A0B26)
val SurfaceRaised = Color(0xFF2A1440)
val Aqua = Color(0xFFFFB800)
val Gold = Color(0xFFFFC94D)
val Muted = Color(0xFFB9A9C9)

private data class NavItem(val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("Home", Icons.Filled.Home),
    NavItem("Live TV", Icons.Filled.LiveTv),
    NavItem("Movies", Icons.Filled.Movie),
    NavItem("Series", Icons.Filled.Tv),
    NavItem("Sports", Icons.Filled.SportsSoccer),
    NavItem("Settings", Icons.Filled.Settings)
)

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Aqua, onPrimary = Night, background = Night, surface = SurfaceDark)) {
                val crashFile = remember { java.io.File(filesDir, VinodhamAppClass.CRASH_FILE) }
                var crash by remember { mutableStateOf(crashFile.takeIf { it.exists() }?.readText()) }
                AccessGate { VinodhamApp() }
                crash?.let { text ->
                    AlertDialog(
                        onDismissRequest = { crashFile.delete(); crash = null },
                        confirmButton = { TextButton(onClick = { crashFile.delete(); crash = null }) { Text("Close") } },
                        title = { Text("App crashed last time") },
                        text = { Text(text.take(1500), style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) }
                    )
                }
            }
        }
    }
}

@Composable
fun VinodhamApp() {
    var selected by remember { mutableStateOf("Home") }
    MaterialTheme(colorScheme = darkColorScheme(primary = Aqua, onPrimary = Night, background = Night, surface = SurfaceDark)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
            if (maxWidth < 700.dp) {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { BrandHeader() }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        navItems.forEach { NavChip(it.label, selected == it.label) { selected = it.label } }
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxWidth()) { selected = it }
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(92.dp).fillMaxHeight().background(Color(0xFF0A020F)).padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(painterResource(R.drawable.vinodham_logo), "Vinodham", Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                        Spacer(Modifier.height(18.dp))
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            navItems.forEach { RailItem(it, selected == it.label) { selected = it.label } }
                        }
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxHeight()) { selected = it }
                }
            }
        }
    }
}

@Composable
private fun RailItem(item: NavItem, active: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).background(if (active) SurfaceRaised else Color.Transparent).clickable { onClick() }.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(item.icon, item.label, tint = if (active) Aqua else Muted, modifier = Modifier.size(24.dp))
        Text(item.label, color = if (active) Aqua else Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Image(painterResource(R.drawable.vinodham_logo), "Vinodham", Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
        Text("VINODHAM", color = Aqua, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun NavChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(color = if (active) Aqua else SurfaceRaised, shape = RoundedCornerShape(30.dp), modifier = Modifier.clickable { onClick() }) {
        Text(label, color = if (active) Night else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MainPanel(selected: String, modifier: Modifier = Modifier, navigate: (String) -> Unit) {
    when (selected) {
        "Home" -> HomeScreen(modifier, navigate)
        "Live TV" -> InstalledProviderTabs("Live TV") { ChannelBrowserScreen() }
        "Movies" -> InstalledProviderTabs("Movies") { BackendMediaScreen("MOVIE") }
        "Series" -> InstalledProviderTabs("Series") { BackendMediaScreen("SERIES") }
        "Sports" -> InstalledProviderTabs("Sports") { BackendMediaScreen("SPORTS") }
        "Providers" -> ApprovedProvidersScreen()
        "Repositories" -> CloudStreamRepositoryScreen()
        "Extensions" -> ExtensionsScreen(onInstalled = navigate)
        "Settings" -> SettingsScreen(modifier)
        else -> DetailScreen(selected, "Your content will appear here when supported sources are connected.", emptyList())
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, navigate: (String) -> Unit) {
    var backendItems by remember { mutableStateOf<List<BackendMedia>>(emptyList()) }
    val context = LocalContext.current
    LaunchedEffect(Unit) { try { backendItems = loadBackendMedia(context) } catch (_: Exception) { backendItems = emptyList() } }
    val featured = backendItems.firstOrNull { it.kind == "MOVIE" && it.logo.isNotBlank() } ?: backendItems.firstOrNull { it.kind == "MOVIE" }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(22.dp), contentPadding = PaddingValues(bottom = 32.dp)) {
        item { Hero(featured, navigate) }
        listOf(
            Triple("LIVE_TV", "Live TV", "Live TV"),
            Triple("MOVIE", "Movies", "Movies"),
            Triple("SERIES", "Series", "Series"),
            Triple("SPORTS", "Sports", "Sports")
        ).forEach { (kind, title, tab) ->
            val rows = backendItems.filter { it.kind == kind }.take(20)
            if (rows.isNotEmpty()) item { PosterRow(title, rows) { navigate(tab) } }
        }
        if (backendItems.isEmpty()) item {
            Text(
                "Nothing here yet. Open Movies, Series or Sports to load your installed plugins.",
                color = Muted, modifier = Modifier.padding(horizontal = 28.dp)
            )
        }
    }
}

@Composable
private fun Hero(featured: BackendMedia?, navigate: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().height(320.dp)) {
        if (featured != null && featured.logo.isNotBlank()) {
            AsyncImage(featured.logo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF5A1C7E), Color(0xFF2A0A3E), Night))))
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Night, Night.copy(alpha = 0.7f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Night))))
        Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.62f).padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (featured != null) "FEATURED" else "WELCOME TO VINODHAM", color = Aqua, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
            Text(
                featured?.title ?: "Movies, series, sports and live TV in one place.",
                color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (featured != null && featured.group.isNotBlank()) Text(featured.group, color = Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { navigate("Movies") }, colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night), shape = RoundedCornerShape(30.dp)) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text("Play", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { navigate("Live TV") }, shape = RoundedCornerShape(30.dp)) { Text("Live TV", color = Color.White) }
            }
        }
    }
}

@Composable
private fun PosterRow(title: String, items: List<BackendMedia>, onSeeAll: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Text("See all", color = Aqua, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable { onSeeAll() })
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEach { PosterCard(it, onSeeAll) }
        }
    }
}

@Composable
private fun PosterCard(item: BackendMedia, onClick: () -> Unit) {
    Column(Modifier.width(132.dp).clickable { onClick() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF4A1A6B), SurfaceDark)))) {
            if (item.logo.isNotBlank()) AsyncImage(item.logo, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Filled.Movie, null, tint = Aqua.copy(alpha = 0.5f), modifier = Modifier.align(Alignment.Center).size(40.dp))
        }
        Text(item.title, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailScreen(title: String, description: String, categories: List<String>) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineLarge)
        Text(description, color = Muted)
        categories.forEach { item ->
            Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { }) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("Ã¢â‚¬Âº", color = Aqua, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
