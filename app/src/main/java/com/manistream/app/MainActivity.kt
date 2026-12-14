package com.manistream.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Ink = Color(0xFF101820)
private val Panel = Color(0xFF1B2933)
private val Mint = Color(0xFF67D5C2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ManaStreamApp() }
    }
}

@Composable
fun ManaStreamApp() {
    var selected by remember { mutableStateOf("Home") }
    val tabs = listOf("Home", "Live TV", "Movies", "Sports", "Sources")
    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, background = Ink, surface = Panel)) {
        Row(Modifier.fillMaxSize().background(Ink)) {
            Column(Modifier.width(190.dp).fillMaxHeight().padding(18.dp)) {
                Text("MANA", color = Mint, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("STREAM", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(30.dp))
                tabs.forEach { tab ->
                    Surface(color = if (selected == tab) Panel else Color.Transparent, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = tab }) {
                        Text(tab, color = if (selected == tab) Mint else Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(Modifier.fillMaxSize().padding(28.dp)) {
                Text(selected, color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Your entertainment, in one place.", color = Color.LightGray)
                Spacer(Modifier.height(24.dp))
                when (selected) {
                    "Home" -> HomeContent()
                    "Live TV" -> PlaceholderContent("Telugu and Indian live channels", "Add approved channel sources in Sources to populate this section.")
                    "Movies" -> PlaceholderContent("Indian and English movies", "Movie discovery and playback adapters will appear here.")
                    "Sports" -> PlaceholderContent("Sports channels and events", "Only authorised live streams and event sources will be enabled.")
                    else -> PlaceholderContent("Source manager", "Add and manage supported repository manifests. Every source is reviewed before activation.")
                }
            }
        }
    }
}

@Composable
private fun HomeContent() {
    val categories = listOf("Telugu TV", "Indian Movies", "English Movies", "Sports")
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(categories) { category ->
            Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(category, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("Explore", color = Mint)
                }
            }
        }
    }
}

@Composable
private fun PlaceholderContent(title: String, description: String) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(22.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(description, color = Color.LightGray)
        }
    }
}
