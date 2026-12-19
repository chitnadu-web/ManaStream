package com.vinodham.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TvPaper = Color(0xFFF4F0E8)
private val PillBg = Color(0xCC17211D)
private val PillBorder = Color(0xFF2E3B35)

/** Floating pill navigation for Android TV: home, section tabs, date, search, settings and profile. */
@Composable
internal fun TvPillNavigation(
    selected: String,
    profileName: String,
    onSelect: (String) -> Unit,
    onSearch: () -> Unit
) {
    val tabs = listOf("Live TV", "Movies", "Series", "Sports")
    Row(
        Modifier.fillMaxWidth().background(Night).padding(horizontal = 32.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(40.dp)).background(PillBg).border(BorderStroke(1.dp, PillBorder), RoundedCornerShape(40.dp)).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvRoundButton(selected == "Home", onClick = { onSelect("Home") }) {
                Icon(Icons.Filled.Home, contentDescription = "Home", tint = if (selected == "Home") Night else TvPaper, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Image(painterResource(R.drawable.vinodham_logo), contentDescription = "Vinodham", modifier = Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)))
            Spacer(Modifier.width(8.dp))
            Text("vinodham", color = TvPaper, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.width(16.dp))
            Row(Modifier.clip(RoundedCornerShape(30.dp)).background(Color(0x4D000000)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                tabs.forEach { tab -> TvTab(tab, selected == tab) { onSelect(tab) } }
            }
        }
        Spacer(Modifier.weight(1f))
        Text(SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date()), color = TvPaper, fontSize = 15.sp)
        Spacer(Modifier.width(18.dp))
        TvRoundButton(false, onClick = onSearch) { Icon(Icons.Filled.Search, contentDescription = "Search", tint = TvPaper, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(10.dp))
        TvRoundButton(selected == "Settings", onClick = { onSelect("Settings") }) {
            Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = if (selected == "Settings") Night else TvPaper, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).background(SurfaceRaised).border(BorderStroke(1.dp, PillBorder), CircleShape), contentAlignment = Alignment.Center) {
            Text(profileName.trim().take(1).uppercase().ifBlank { "V" }, color = Aqua, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TvRoundButton(active: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(if (active || focused) Aqua else Color(0x66000000))
            .border(BorderStroke(if (focused) 2.dp else 1.dp, if (focused) Color.White else PillBorder), CircleShape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (focused && !active) CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Night) { content() } else content()
    }
}

@Composable
private fun TvTab(label: String, active: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.clip(RoundedCornerShape(26.dp))
            .background(if (active) Brush.verticalGradient(listOf(Color(0xFFF2D39A), Aqua)) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)))
            .border(BorderStroke(if (focused) 2.dp else 0.dp, if (focused) Color.White else Color.Transparent), RoundedCornerShape(26.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 9.dp)
    ) {
        Text(label, color = if (active) Night else TvPaper, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, fontSize = 16.sp)
    }
}

/** Launcher-style Home: the focused poster drives a full-bleed backdrop, details and a row of artwork. */
@Composable
internal fun TvHome(items: List<BackendMedia>, onPlay: (BackendMedia) -> Unit, navigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val continueWatching = remember { WatchProgress.recent(context).take(12) }
    val rows = remember(items) {
        val artwork = items.filter { it.logo.isNotBlank() }
        listOf(
            "Latest added" to artwork.filter { it.kind == "MOVIE" || it.kind == "SERIES" }.take(30),
            "Live now" to items.filter { it.kind == "LIVE_TV" }.take(30),
            "Series" to artwork.filter { it.kind == "SERIES" }.take(30),
            "Sports" to items.filter { it.kind == "SPORTS" }.take(30)
        ).filter { it.second.isNotEmpty() }
    }
    var focusedItem by remember(items) { mutableStateOf(rows.firstOrNull()?.second?.firstOrNull()) }

    Box(modifier.fillMaxSize().background(Night)) {
        Crossfade(focusedItem?.logo.orEmpty(), label = "backdrop") { art ->
            if (art.isNotBlank()) AsyncImage(art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.55f)
        }
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Night.copy(alpha = .85f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 0.75f to Night.copy(alpha = .92f), 1f to Night)))

        val current = focusedItem
        if (current != null) {
            Column(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.5f).padding(top = 40.dp, end = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(listOf(current.group, current.language).filter { it.isNotBlank() }.distinct().joinToString(" , "), color = Color(0xFFB8C0B8), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(current.title, color = TvPaper, fontSize = 34.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 38.sp)
            }
        }

        LazyColumn(Modifier.align(Alignment.BottomStart).fillMaxWidth().fillMaxHeight(0.74f), verticalArrangement = Arrangement.spacedBy(18.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
            if (items.isEmpty()) item {
                Text("Your content appears here once playlists or providers are connected.", color = Muted, modifier = Modifier.padding(horizontal = 48.dp))
            }
            rows.forEach { (title, list) ->
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(title, color = TvPaper, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 48.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp)) {
                            items(list, key = { it.streamUrl }) { media ->
                                TvPosterCard(media, onFocus = { focusedItem = media }) { onPlay(media) }
                            }
                        }
                    }
                }
            }
            if (continueWatching.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Continue Watching", color = TvPaper, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 48.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp)) {
                        items(continueWatching, key = { it.key }) { entry -> TvProgressCard(entry) { navigate("Movies") } }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvPosterCard(media: BackendMedia, onFocus: () -> Unit, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "posterScale")
    Column(Modifier.width(150.dp).scale(scale), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().height(215.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceRaised)
                .border(BorderStroke(if (focused) 3.dp else 1.dp, if (focused) Color.White else PillBorder), RoundedCornerShape(14.dp))
                .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            if (media.logo.isNotBlank()) AsyncImage(media.logo, contentDescription = media.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(media.title.take(1).uppercase(), color = Aqua, fontSize = 40.sp, fontWeight = FontWeight.Black)
            if (focused) Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFFFB800)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Night, modifier = Modifier.size(30.dp))
            }
        }
        Text(media.title, color = if (focused) Color.White else Color(0xFFD0D6D0), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TvProgressCard(entry: WatchProgress.Entry, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column(
        Modifier.width(260.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceDark)
            .border(BorderStroke(if (focused) 3.dp else 1.dp, if (focused) Color.White else PillBorder), RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(entry.title, color = TvPaper, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFF3A4640))) {
            Box(Modifier.fillMaxWidth((entry.positionMs.toFloat() / entry.durationMs).coerceIn(0f, 1f)).fillMaxHeight().background(Aqua))
        }
    }
}
