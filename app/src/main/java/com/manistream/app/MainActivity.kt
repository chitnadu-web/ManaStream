package com.manistream.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Night = Color(0xFF080D16)
private val SurfaceDark = Color(0xFF141E2C)
private val SurfaceRaised = Color(0xFF1D2B3D)
private val Aqua = Color(0xFF52D6C5)
private val Gold = Color(0xFFFFC66D)
private val Muted = Color(0xFF9EACBD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AkashavaniApp() }
    }
}

@Composable
fun AkashavaniApp() {
    var selected by remember { mutableStateOf("Home") }
    val tabs = listOf("Home", "Live TV", "Movies", "Series", "Sports", "My List", "Sources")
    MaterialTheme(colorScheme = darkColorScheme(primary = Aqua, background = Night, surface = SurfaceDark)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
            val compact = maxWidth < 700.dp
            if (compact) {
                Column(Modifier.fillMaxSize()) {
                    BrandHeader()
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEach { tab -> NavChip(tab, selected == tab) { selected = tab } }
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(204.dp).fillMaxHeight().background(Color(0xFF0D1521)).padding(20.dp)) {
                        BrandHeader()
                        Spacer(Modifier.height(34.dp))
                        tabs.forEach { tab ->
                            Surface(
                                color = if (selected == tab) SurfaceRaised else Color.Transparent,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = tab }
                            ) {
                                Text(tab, color = if (selected == tab) Aqua else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("AKASHAVANI  •  BETA", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(34.dp).background(Aqua, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text("A", color = Night, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
        }
        Column {
            Text("AKASHAVANI", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium)
            Text("ENTERTAINMENT", color = Aqua, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun NavChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(color = if (active) Aqua else SurfaceRaised, shape = RoundedCornerShape(30.dp), modifier = Modifier.clickable { onClick() }) {
        Text(label, color = if (active) Night else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MainPanel(selected: String, modifier: Modifier = Modifier) {
    when (selected) {
        "Home" -> HomeScreen(modifier)
        "Live TV" -> DetailScreen("Live TV", "Browse live channels by language and category.", listOf("Telugu", "Hindi", "Tamil", "Malayalam", "Kannada", "English", "News", "Devotional"))
        "Movies" -> DetailScreen("Movies", "Discover films from your enabled sources.", listOf("Telugu", "Hindi", "Tamil", "Malayalam", "Kannada", "English"))
        "Series" -> DetailScreen("Series", "Explore series and episodic collections.", listOf("Telugu", "Hindi", "Tamil", "English", "Originals"))
        "Sports" -> DetailScreen("Sports", "Find authorised live sports streams and event listings.", listOf("Cricket", "Football", "Tennis", "Motorsport", "Highlights"))
        "My List" -> DetailScreen("My List", "Your saved channels, films and series will appear here.", listOf("Favourites", "Watch history"))
        else -> DetailScreen("Source Manager", "Connect and manage sources you are authorised to use. Sources can be refreshed without rebuilding the app.", listOf("Live TV playlists", "Movie catalogues", "Series catalogues", "Refresh sources", "Source permissions"))
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier) {
    LazyColumn(modifier.padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Good entertainment starts here", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    Text("Discover", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium)
                }
                Text("⌕     ◉", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().height(238.dp).background(Brush.linearGradient(listOf(Color(0xFF244B5A), Color(0xFF22233D), Color(0xFF111827))), RoundedCornerShape(22.dp)).padding(24.dp)) {
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.78f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AKASHAVANI FEATURED", color = Aqua, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                    Text("Your world of entertainment", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium)
                    Text("Live television, movies, series and sports — together in one place.", color = Color(0xFFD7E1EB), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {}, colors = ButtonDefaults.buttonColors(containerColor = Aqua), shape = RoundedCornerShape(10.dp)) {
                            Text("Explore now", color = Night, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = {}, shape = RoundedCornerShape(10.dp)) { Text("My List", color = Color.White) }
                    }
                }
                Text("✦", color = Gold, style = MaterialTheme.typography.displayLarge, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Your entertainment", "Browse all")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryTile("LIVE TV", "Channels & guide", Aqua, Modifier.weight(1f))
                    CategoryTile("MOVIES", "Films & cinema", Color(0xFFFF9B75), Modifier.weight(1f))
                    CategoryTile("SERIES", "Shows & episodes", Color(0xFFB69CFF), Modifier.weight(1f))
                    CategoryTile("SPORTS", "Live events", Gold, Modifier.weight(1f))
                }
            }
        }
        item { ContentRow("Live now", listOf("Telugu Live", "News Live", "Cricket Live", "Sports Live"), Aqua) }
        item { ContentRow("Popular movies", listOf("Telugu Cinema", "Hindi Cinema", "Tamil Cinema", "English Movies"), Color(0xFFFF9B75)) }
        item { ContentRow("Series to explore", listOf("Drama", "Thriller", "Comedy", "Documentary"), Color(0xFFB69CFF)) }
        item { ContentRow("Sports centre", listOf("Cricket", "Football", "Tennis", "Highlights"), Gold) }
        item {
            Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Manage your sources", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Add or refresh compatible sources in one place.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("SOURCES  ›", color = Aqua, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, action: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(action, color = Aqua, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun CategoryTile(title: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier.height(104.dp).background(SurfaceDark, RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Box(Modifier.width(28.dp).height(4.dp).background(accent, RoundedCornerShape(4.dp)))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ContentRow(title: String, items: List<String>, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(title, "See all")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEachIndexed { index, name ->
                Column(Modifier.width(154.dp).height(112.dp).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.38f), SurfaceRaised)), RoundedCornerShape(14.dp)).padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(if (index == 0) "FEATURED" else "EXPLORE", color = accent, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelSmall)
                    Text(name, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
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
                    Text("›", color = Aqua, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
