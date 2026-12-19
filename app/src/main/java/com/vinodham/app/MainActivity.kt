package com.vinodham.app

import android.os.Bundle
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

// Cinema Atlas design system: warm editorial neutrals over a deep ink canvas.
val Night = Color(0xFF0B100F)
val SurfaceDark = Color(0xFF141C19)
val SurfaceRaised = Color(0xFF202B26)
val Aqua = Color(0xFFE5B96B)
val Gold = Color(0xFFF2D39A)
val Muted = Color(0xFFA7B0A9)
private val Paper = Color(0xFFF4F0E8)
private val Line = Color(0xFF29332E)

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
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Aqua,
                    onPrimary = Night,
                    background = Night,
                    surface = SurfaceDark,
                    onSurface = Paper,
                    secondary = Gold
                )
            ) {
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
    var playing by remember { mutableStateOf<BackendMedia?>(null) }
    val isTelevision = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Aqua, onPrimary = Night, background = Night,
            surface = SurfaceDark, onSurface = Paper, secondary = Gold
        )
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
            if (isTelevision) {
                val media = playing
                if (media != null) {
                    ChannelPlayer(
                        streamUrl = media.streamUrl,
                        title = media.title,
                        modifier = Modifier.fillMaxSize(),
                        fullScreen = true,
                        onToggleFullScreen = { playing = null },
                        profile = if (media.kind == "LIVE_TV" || media.kind == "SPORTS") PlaybackProfile.LIVE else PlaybackProfile.VOD
                    )
                } else Column(Modifier.fillMaxSize()) {
                    TvPillNavigation(selected = selected, profileName = AppPrefs.profileName(LocalContext.current).orEmpty(), onSelect = { selected = it }, onSearch = { selected = "Movies" })
                    MainPanel(selected, Modifier.weight(1f).fillMaxWidth(), true, onPlay = { playing = it }) { selected = it }
                }
            } else if (maxWidth < 700.dp) {
                Column(Modifier.fillMaxSize()) {
                    BrandHeader(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        profileName = AppPrefs.profileName(LocalContext.current).orEmpty(),
                        onSearch = { selected = "Movies" }
                    )
                    MainPanel(selected, Modifier.weight(1f).fillMaxWidth()) { selected = it }
                    BottomNavigation(selected) { selected = it }
                }
            } else {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.width(224.dp).fillMaxHeight()
                            .background(Color(0xFF101714))
                            .padding(horizontal = 16.dp, vertical = 22.dp)
                    ) {
                        BrandHeader(Modifier.padding(start = 8.dp, bottom = 30.dp), profileName = AppPrefs.profileName(LocalContext.current).orEmpty(), onSearch = { selected = "Movies" })
                        Text("YOUR SPACE", color = Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp, bottom = 12.dp))
                        navItems.forEach { item ->
                            SideNavItem(item, selected == item.label) { selected = item.label }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("A little more cinema in every day.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                    MainPanel(selected, Modifier.weight(1f).fillMaxHeight()) { selected = it }
                }
            }
        }
    }
}

@Composable
private fun BrandHeader(modifier: Modifier = Modifier, profileName: String = "", onSearch: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(
            painterResource(R.drawable.vinodham_logo),
            contentDescription = "Vinodham",
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
        )
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("VINODHAM", color = Paper, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleMedium, letterSpacing = 2.2.sp)
            Text(if (profileName.isBlank()) "CINEMA, YOUR WAY" else "PROFILE: $profileName", color = Muted, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "Search movies and channels", tint = Paper)
        }
    }
}

@Composable
private fun TvTopNavigation(selected: String, profileName: String = "", onSelect: (String) -> Unit, onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF101714)).padding(horizontal = 28.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandHeader(Modifier.width(230.dp), profileName = profileName, onSearch = onSearch)
        Spacer(Modifier.width(20.dp))
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { item ->
                val active = selected == item.label
                if (active) {
                    Button(
                        onClick = { onSelect(item.label) },
                        modifier = Modifier.heightIn(min = 54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(item.label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSelect(item.label) },
                        modifier = Modifier.heightIn(min = 54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = Muted)
                        Spacer(Modifier.width(8.dp))
                        Text(item.label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SideNavItem(item: NavItem, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) SurfaceRaised else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(item.icon, contentDescription = null, tint = if (active) Aqua else Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(13.dp))
        Text(item.label, color = if (active) Paper else Muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
        if (active) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(6.dp).background(Aqua, CircleShape))
        }
    }
}

@Composable
private fun BottomNavigation(selected: String, onSelect: (String) -> Unit) {
    NavigationBar(containerColor = Color(0xFF101714), contentColor = Paper, tonalElevation = 0.dp) {
        listOf("Home", "Live TV", "Movies", "Series", "Settings").forEach { label ->
            val icon = navItems.first { it.label == label }.icon
            NavigationBarItem(
                selected = selected == label,
                onClick = { onSelect(label) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Aqua,
                    selectedTextColor = Aqua,
                    indicatorColor = SurfaceRaised,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted
                )
            )
        }
    }
}

@Composable
private fun MainPanel(selected: String, modifier: Modifier = Modifier, tvMode: Boolean = false, onPlay: (BackendMedia) -> Unit = {}, navigate: (String) -> Unit) {
    when (selected) {
        "Home" -> HomeScreen(modifier, navigate, tvMode, onPlay)
        "Live TV" -> InstalledProviderTabs("Live TV") { ChannelBrowserScreen() }
        "Movies" -> InstalledProviderTabs("Movies") { BackendMediaScreen("MOVIE") }
        "Series" -> InstalledProviderTabs("Series") { BackendMediaScreen("SERIES") }
        "Sports" -> InstalledProviderTabs("Sports") { ChannelBrowserScreen(initialCategory = "Sports", lockCategory = true) }
        "Providers" -> ApprovedProvidersScreen()
        "Repositories" -> CloudStreamRepositoryScreen()
        "Extensions" -> ExtensionsScreen(onInstalled = navigate)
        "Settings" -> SettingsScreen(modifier)
        else -> DetailScreen(selected, "Your content will appear here when supported sources are connected.", emptyList())
    }
}

@Composable
private fun HomeScreen(modifier: Modifier = Modifier, navigate: (String) -> Unit, tvMode: Boolean = false, onPlay: (BackendMedia) -> Unit = {}) {
    var backendItems by remember { mutableStateOf<List<BackendMedia>>(emptyList()) }
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        try { backendItems = loadBackendMedia(context) }
        catch (_: Exception) { backendItems = emptyList() }
    }

    if (tvMode) { TvHome(backendItems, onPlay, navigate, modifier); return }

    val featured = backendItems.firstOrNull { it.kind == "MOVIE" && it.logo.isNotBlank() }
        ?: backendItems.firstOrNull { it.kind == "MOVIE" }
    val movies = backendItems.filter { it.kind == "MOVIE" }
    val channels = backendItems.filter { it.kind == "LIVE_TV" }
    val series = backendItems.filter { it.kind == "SERIES" }
    val sports = backendItems.filter { it.kind == "SPORTS" }

    LazyColumn(
        modifier,
        verticalArrangement = Arrangement.spacedBy(28.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 34.dp)
    ) {
        if (!tvMode) item { EditorialIntro() }
        item { FeaturePanel(featured, navigate, tvMode) }
        item { DiscoveryStrip(navigate) }
        if (channels.isNotEmpty()) item { ChannelSpotlight(channels.take(12), navigate) }
        if (movies.isNotEmpty()) item { PosterRow("Movies worth your time", "CURATED FOR YOU", movies.take(24), "Movies") { navigate("Movies") } }
        if (series.isNotEmpty()) item { PosterRow("Continue the story", "SERIES & SHOWS", series.take(24), "Series") { navigate("Series") } }
        if (sports.isNotEmpty()) item { PosterRow("The game is on", "SPORTS", sports.take(24), "Sports") { navigate("Sports") } }
        if (backendItems.isEmpty()) item {
            EmptyCatalogue(navigate)
        }
    }
}

@Composable
private fun EditorialIntro() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text("A VINODHAM ORIGINAL EXPERIENCE", color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 2.1.sp)
        Text("Find your\nnext favourite.", color = Paper, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold, lineHeight = 37.sp)
        Text("Movies, stories and live moments — all in one place.", color = Muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun FeaturePanel(featured: BackendMedia?, navigate: (String) -> Unit, tvMode: Boolean = false) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = if (tvMode) 32.dp else 18.dp).height(if (tvMode) 440.dp else 380.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF38443B), Color(0xFF202A25), Color(0xFF111815))))
    ) {
        if (featured?.logo?.isNotBlank() == true) {
            AsyncImage(featured.logo, contentDescription = featured.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Night.copy(alpha = .96f), Night.copy(alpha = .65f), Color.Transparent))))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Night.copy(alpha = .88f)))))
        } else {
            Box(Modifier.align(Alignment.TopEnd).padding(28.dp).size(170.dp).clip(CircleShape).background(Brush.radialGradient(listOf(Aqua.copy(alpha = .35f), Color.Transparent))))
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 28.dp)) {
                Text("V", color = Paper.copy(alpha = .08f), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black)
            }
        }
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.width(22.dp).height(2.dp).background(Aqua))
                Text(if (featured != null) "EDITOR'S PICK" else "WELCOME TO VINODHAM", color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            }
            Text(
                featured?.title ?: "A better way to\nwatch what you love.",
                color = Paper, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(
                featured?.group?.takeIf { it.isNotBlank() } ?: "Discover Telugu favourites, world cinema and live television.",
                color = Paper.copy(alpha = .78f), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { navigate(if (featured != null) "Movies" else "Live TV") },
                    colors = ButtonDefaults.buttonColors(containerColor = Aqua, contentColor = Night),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (featured != null) "Explore film" else "Explore live TV", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { navigate("Movies") }) {
                    Text("Browse catalogue", color = Paper, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DiscoveryStrip(navigate: (String) -> Unit) {
    Column(Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionEyebrow("PICK A MOOD")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            MoodTile("Films", "A world of stories", Icons.Filled.Movie, Modifier.weight(1f)) { navigate("Movies") }
            MoodTile("Live", "Right now", Icons.Filled.LiveTv, Modifier.weight(1f)) { navigate("Live TV") }
            MoodTile("Series", "One more episode", Icons.Filled.Tv, Modifier.weight(1f)) { navigate("Series") }
        }
    }
}

@Composable
private fun MoodTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(SurfaceDark).clickable { onClick() }.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Aqua, modifier = Modifier.size(21.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Paper, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ChannelSpotlight(channels: List<BackendMedia>, navigate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        SectionHeading("Live, as it happens", "ON AIR", "See all") { navigate("Live TV") }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            channels.forEach { channel ->
                Column(
                    Modifier.width(94.dp).clip(RoundedCornerShape(16.dp)).background(SurfaceDark)
                        .clickable { navigate("Live TV") }.padding(11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.size(58.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceRaised), contentAlignment = Alignment.Center) {
                        if (channel.logo.isNotBlank()) AsyncImage(channel.logo, channel.title, Modifier.fillMaxSize().padding(5.dp), contentScale = ContentScale.Fit)
                        else Text(channel.title.take(2).uppercase(), color = Aqua, fontWeight = FontWeight.Black)
                    }
                    Text(channel.title, color = Paper, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PosterRow(title: String, eyebrow: String, items: List<BackendMedia>, destination: String, onSeeAll: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        SectionHeading(title, eyebrow, "View all", onSeeAll)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            items.forEach { PosterCard(it) { onSeeAll() } }
        }
    }
}

@Composable
private fun SectionHeading(title: String, eyebrow: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(eyebrow, color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text(title, color = Paper, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
        Text(action, color = Muted, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clickable { onAction() }.padding(bottom = 4.dp))
    }
}

@Composable
private fun SectionEyebrow(text: String) {
    Text(text, color = Aqua, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
}

@Composable
private fun PosterCard(item: BackendMedia, onClick: () -> Unit) {
    Column(Modifier.width(148.dp).clickable { onClick() }, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(
            Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(SurfaceRaised, SurfaceDark))),
            contentAlignment = Alignment.Center
        ) {
            if (item.logo.isNotBlank()) {
                AsyncImage(item.logo, contentDescription = item.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Filled.Movie, contentDescription = null, tint = Aqua.copy(alpha = .65f), modifier = Modifier.size(34.dp))
            }
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(58.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .72f)))))
        }
        Text(item.title, color = Paper, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (item.group.isNotBlank()) Text(item.group, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EmptyCatalogue(navigate: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp).clip(RoundedCornerShape(20.dp))
            .background(SurfaceDark).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Your screen is waiting.", color = Paper, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("Connect a playlist or an approved provider to bring movie artwork and live channels into your catalogue.", color = Muted, style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { navigate("Live TV") }, shape = RoundedCornerShape(12.dp)) {
            Text("Explore live TV", color = Aqua)
        }
    }
}

@Composable
private fun DetailScreen(title: String, description: String, categories: List<String>) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text(title, color = Paper, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineLarge)
        Text(description, color = Muted)
        categories.forEach { item ->
            Surface(color = SurfaceDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { }) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item, color = Paper, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("›", color = Aqua, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
