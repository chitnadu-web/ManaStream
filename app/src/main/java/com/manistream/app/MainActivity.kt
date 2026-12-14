package com.manistream.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
            if (maxWidth < 700.dp) {
                Column(Modifier.fillMaxSize()) {
                    BrandHeader()
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEach { NavChip(it, selected == it) { selected = it } }
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxWidth()) { selected = it }
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(204.dp).fillMaxHeight().background(Color(0xFF0D1521)).padding(20.dp)) {
                        BrandHeader()
                        Spacer(Modifier.height(34.dp))
                        tabs.forEach { tab ->
                            Surface(color = if (selected == tab) SurfaceRaised else Color.Transparent, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = tab }) {
                                Text(tab, color = if (selected == tab) Aqua else Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("AKASHAVANI  •  BETA", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxHeight()) { selected = it }
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(4.dp)) {
        Box(Modifier.size(36.dp).background(Aqua, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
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
private fun MainPanel(selected: String, modifier: Modifier = Modifier, navigate: (String) -> Unit) {
    when (selected) {
        "Home" -> HomeScreen(modifier, navigate)
        "Live TV" -> DetailScreen("Live TV", "Browse live channels by language and category.", listOf("Telugu", "Hindi", "Tamil", "Malayalam", "Kannada", "English", "News", "Devotional"))
        "Movies" -> DetailScreen("Movies", "Discover films from your enabled sources.", listOf("Telugu", "Hindi", "Tamil", "Malayalam", "Kannada", "English"))
        "Series" -> DetailScreen("Series", "Explore series and episodic collections.", listOf("Telugu", "Hindi", "Tamil", "English", "Originals"))
        "Sports" -> DetailScreen("Sports", "Find authorised live sports streams and event listings.", listOf("Cricket", "Football", "Tennis", "Motorsport", "Highlights"))
        "My List" -> DetailScreen("My List", "Your saved channels, films and series will appear here.", listOf("Favourites", "Watch history"))
        else -> DetailScreen("Source Manager", "Connect and manage sources you are authorised to use. Refresh compatible sources without rebuilding the app.", listOf("Live TV playlists", "Movie catalogues", "Series catalogues", "Refresh sources", "Source permissions"))
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, navigate: (String) -> Unit) {
    LazyColumn(modifier.padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("GOOD ENTERTAINMENT STARTS HERE", color = Muted, style = MaterialTheme.typography.labelMedium)
                    Text("Discover", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineLarge)
                }
                Text("⌕     ◉", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().height(250.dp).background(Brush.linearGradient(listOf(Color(0xFF225A64), Color(0xFF292947), Color(0xFF101827))), RoundedCornerShape(22.dp)).padding(24.dp)) {
                Box(Modifier.align(Alignment.CenterEnd).size(210.dp).background(Brush.radialGradient(listOf(Color(0xFF58D6C5).copy(alpha = 0.5f), Color.Transparent)), RoundedCornerShape(110.dp)))
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.72f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AKASHAVANI FEATURED", color = Aqua, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelMedium)
                    Text("Stories worth staying in for.", color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineMedium)
                    Text("Live television, movies, series and sports — together in one place.", color = Color(0xFFD7E1EB), style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { navigate("Movies") }, colors = ButtonDefaults.buttonColors(containerColor = Aqua), shape = RoundedCornerShape(10.dp)) {
                            Text("Explore movies", color = Night, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { navigate("My List") }, shape = RoundedCornerShape(10.dp)) { Text("My List", color = Color.White) }
                    }
                }
                Text("A", color = Color.White.copy(alpha = 0.12f), fontWeight = FontWeight.Black, style = MaterialTheme.typography.displayLarge, modifier = Modifier.align(Alignment.CenterEnd))
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeading("Your entertainment", "Browse all")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryTile("LIVE TV", "Channels & guide", Aqua, Modifier.weight(1f)) { navigate("Live TV") }
                    CategoryTile("MOVIES", "Films & cinema", Color(0xFFFF9B75), Modifier.weight(1f)) { navigate("Movies") }
                    CategoryTile("SERIES", "Shows & episodes", Color(0xFFB69CFF), Modifier.weight(1f)) { navigate("Series") }
                    CategoryTile("SPORTS", "Live events", Gold, Modifier.weight(1f)) { navigate("Sports") }
                }
            }
        }
        item { ContentRow("Live now", listOf("TELUGU", "NEWS 24/7", "CRICKET", "SPORTS"), Aqua, "LIVE", navigate) }
        item { ContentRow("Popular in Indian cinema", listOf("TELUGU CINEMA", "HINDI HITS", "TAMIL FILMS", "MALAYALAM"), Color(0xFFFF9B75), "MOVIES", navigate) }
        item { ContentRow("Series to explore", listOf("DRAMA", "THRILLER", "COMEDY", "DOCUMENTARY"), Color(0xFFB69CFF), "SERIES", navigate) }
        item { ContentRow("Sports centre", listOf("CRICKET", "FOOTBALL", "TENNIS", "HIGHLIGHTS"), Gold, "SPORTS", navigate) }
        item {
            Surface(color = SurfaceDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { navigate("Sources") }) {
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
private fun CategoryTile(title: String, subtitle: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.height(112.dp).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), SurfaceDark)), RoundedCornerShape(14.dp)).clickable { onClick() }.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Box(Modifier.width(32.dp).height(4.dp).background(accent, RoundedCornerShape(4.dp)))
        Column {
            Text(title, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ContentRow(title: String, items: List<String>, accent: Color, tag: String, navigate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading(title, "See all")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items.forEachIndexed { index, name ->
                Box(Modifier.width(164.dp).height(138.dp).background(Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), Color(0xFF182336), Color(0xFF0D1420))), RoundedCornerShape(14.dp)).clickable { navigate(when(tag) { "LIVE" -> "Live TV"; "MOVIES" -> "Movies"; "SERIES" -> "Series"; else -> "Sports" }) }.padding(13.dp)) {
                    Text(tag, color = accent, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.TopStart))
                    Text(if (index == 0) "✦" else "◈", color = Color.White.copy(alpha = 0.16f), fontWeight = FontWeight.Black, style = MaterialTheme.typography.displayMedium, modifier = Modifier.align(Alignment.CenterEnd))
                    Column(Modifier.align(Alignment.BottomStart)) {
                        Text(name, color = Color.White, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleSmall)
                        Text(if (tag == "LIVE") "Browse channels" else "Explore collection", color = Muted, style = MaterialTheme.typography.labelSmall)
                    }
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
