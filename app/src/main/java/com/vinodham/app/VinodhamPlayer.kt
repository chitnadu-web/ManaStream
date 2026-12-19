package com.vinodham.app

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.util.Locale

private val Overlay = Color(0xB3000000)
private val Accent = Color(0xFFE5B96B)
private val PlayerPanel = Color(0xC9101714)
private val PlayerMuted = Color(0xFFB8C0B8)

private fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / 1000)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

private fun trackLabel(type: Int, format: Format, index: Int): String = when (type) {
    C.TRACK_TYPE_VIDEO -> if (format.height > 0) "${format.height}p" + (if (format.bitrate > 0) " · ${format.bitrate / 1000} kbps" else "") else "Video ${index + 1}"
    else -> {
        val language = format.language?.takeIf { it != "und" }?.let { Locale(it).displayLanguage }
        listOfNotNull(format.label, language).distinct().joinToString(" · ").ifBlank { "Track ${index + 1}" } +
            (if (type == C.TRACK_TYPE_AUDIO && format.channelCount > 2) " (${format.channelCount}ch)" else "")
    }
}

private data class TrackChoice(val label: String, val selected: Boolean, val select: () -> Unit)

private fun choicesFor(player: Player, tracks: Tracks, type: Int): List<TrackChoice> {
    val result = mutableListOf<TrackChoice>()
    val overridden = player.trackSelectionParameters.overrides.values.any { it.type == type }
    val disabled = type in player.trackSelectionParameters.disabledTrackTypes
    if (type == C.TRACK_TYPE_TEXT) {
        result += TrackChoice("Off", disabled) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(type, true).build()
        }
    } else {
        result += TrackChoice("Auto", !overridden) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
                .apply { if (type == C.TRACK_TYPE_VIDEO) clearVideoSizeConstraints() }.build()
        }
    }
    tracks.groups.filter { it.type == type }.forEach { group ->
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            result += TrackChoice(trackLabel(type, group.getTrackFormat(i), i), !disabled && group.isTrackSelected(i) && (overridden || type == C.TRACK_TYPE_TEXT)) {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(type, false)
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                    .apply { if (type == C.TRACK_TYPE_VIDEO) clearVideoSizeConstraints() }
                    .build()
            }
        }
    }
    return result
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VinodhamPlayer(
    player: Player,
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    sourceLabels: List<String> = emptyList(),
    currentSource: Int = 0,
    onPickSource: ((Int) -> Unit)? = null,
    embedded: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onPrevChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    resumeKey: String? = null,
    live: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var resizeIndex by remember { mutableIntStateOf(2) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isLive by remember { mutableStateOf(live || player.isCurrentMediaItemLive) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var showTracks by remember { mutableStateOf(false) }
    var showSources by remember { mutableStateOf(false) }
    var touch by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val resizeModes = listOf(
        "Fit" to AspectRatioFrameLayout.RESIZE_MODE_FIT,
        "Fill" to AspectRatioFrameLayout.RESIZE_MODE_FILL,
        "Zoom" to AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    )

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_ENDED) {
                    resumeKey?.let { WatchProgress.clear(context, it) }
                    onNext?.invoke()
                }
            }
            override fun onTracksChanged(newTracks: Tracks) { tracks = newTracks }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) { isLive = live || player.isCurrentMediaItemLive }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    DisposableEffect(embedded) {
        val activity = context as? Activity
        if (embedded) return@DisposableEffect onDispose { }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val insets = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        if (window != null) WindowCompat.setDecorFitsSystemWindows(window, false)
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            insets?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    // Resume where the viewer left off and keep the saved position fresh.
    LaunchedEffect(player, resumeKey) {
        if (resumeKey == null) return@LaunchedEffect
        val saved = WatchProgress.position(context, resumeKey)
        if (saved > 10_000) {
            while (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_BUFFERING) delay(300)
            if (player.duration == C.TIME_UNSET || saved < player.duration - 30_000) player.seekTo(saved)
        }
        while (true) {
            delay(5000)
            val total = player.duration
            if (player.isPlaying && total > 0 && !player.isCurrentMediaItemLive) WatchProgress.save(context, resumeKey, title, player.currentPosition, total)
        }
    }
    DisposableEffect(player, resumeKey) {
        onDispose {
            val total = player.duration
            if (resumeKey != null && total > 0 && !player.isCurrentMediaItemLive) WatchProgress.save(context, resumeKey, title, player.currentPosition, total)
        }
    }
    LaunchedEffect(controlsVisible) {
        if (!controlsVisible) runCatching { focusRequester.requestFocus() }
    }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition
            duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
            isLive = live || player.isCurrentMediaItemLive
            delay(500)
        }
    }
    LaunchedEffect(controlsVisible, isPlaying, touch, showTracks, showSources) {
        if (controlsVisible && isPlaying && !showTracks && !showSources) {
            delay(4000)
            controlsVisible = false
        }
    }
    BackHandler(enabled = !embedded || showTracks || showSources) { if (showTracks) showTracks = false else if (showSources) showSources = false else onBack() }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val seekable = !isLive && player.isCurrentMediaItemSeekable && duration > 0
                when (event.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        if (player.isPlaying) player.pause() else player.play()
                        controlsVisible = true; touch++; true
                    }
                    Key.MediaFastForward -> { if (seekable) player.seekTo(player.currentPosition + 30_000); controlsVisible = true; touch++; true }
                    Key.MediaRewind -> { if (seekable) player.seekTo((player.currentPosition - 30_000).coerceAtLeast(0)); controlsVisible = true; touch++; true }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        touch++
                        if (controlsVisible) false else {
                            if (seekable) player.seekTo((player.currentPosition + if (event.key == Key.DirectionRight) 10_000 else -10_000).coerceAtLeast(0))
                            controlsVisible = true; true
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown -> {
                        touch++
                        when {
                            controlsVisible -> false
                            isLive && event.key == Key.DirectionUp && onNextChannel != null -> { onNextChannel(); true }
                            isLive && event.key == Key.DirectionDown && onPrevChannel != null -> { onPrevChannel(); true }
                            else -> { controlsVisible = true; true }
                        }
                    }
                    Key.DirectionCenter, Key.Enter -> if (controlsVisible) { touch++; false } else {
                        controlsVisible = true; true
                    }
                    Key.ChannelUp -> if (onNextChannel != null) { onNextChannel(); true } else false
                    Key.ChannelDown -> if (onPrevChannel != null) { onPrevChannel(); true } else false
                    else -> false
                }
            }
            .pointerInput(locked) {
                detectTapGestures(onTap = { controlsVisible = !controlsVisible; touch++ })
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = AppPrefs.keepScreenOn(ctx)
                    subtitleView?.setFractionalTextSize(AppPrefs.subtitleScale(ctx))
                }
            },
            update = {
                it.player = player
                it.resizeMode = resizeModes[resizeIndex].second
            }
        )
        if (buffering) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Accent)

        if (locked && !embedded) {
            if (controlsVisible) {
                Surface(
                    color = Overlay, shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.align(Alignment.CenterStart).padding(20.dp).clickable { locked = false; touch++ }
                ) { Text("🔒  Tap to unlock", color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
            }
        } else if (controlsVisible) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)))
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!embedded) Text("←", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable { onBack() }.padding(8.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    subtitle?.let { Text(it, color = Color.White, fontSize = 13.sp, maxLines = 1, textAlign = TextAlign.Center) }
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
                }
                if (!embedded) Spacer(Modifier.width(44.dp))
            }
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(if (embedded) 28.dp else 56.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isLive && player.isCurrentMediaItemSeekable && duration > 0) SkipButton("⟲ 10") { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)); touch++ }
                Surface(
                    color = Accent, shape = CircleShape,
                    modifier = Modifier.size(72.dp).clickable { if (player.isPlaying) player.pause() else player.play(); touch++ }
                ) { Box(contentAlignment = Alignment.Center) { Text(if (isPlaying) "Ⅱ" else "▶", color = Color(0xFF101714), fontSize = 27.sp, fontWeight = FontWeight.Bold) } }
                if (!isLive && player.isCurrentMediaItemSeekable && duration > 0) SkipButton("10 ⟳") { player.seekTo(player.currentPosition + 10_000); touch++ }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 20.dp)
                    .background(PlayerPanel, RoundedCornerShape(22.dp))
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLive) {
                        Spacer(Modifier.weight(1f))
                        Text("● LIVE", color = Color(0xFFE36D62), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                    } else {
                        Text(formatTime(position), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (duration > 0 && player.isCurrentMediaItemSeekable) Slider(
                            value = scrubbing ?: (position.toFloat() / duration).coerceIn(0f, 1f),
                            onValueChange = { scrubbing = it; touch++ },
                            onValueChangeFinished = {
                                scrubbing?.let { player.seekTo((it * duration).toLong()) }
                                scrubbing = null
                            },
                            enabled = duration > 0,
                            colors = SliderDefaults.colors(
                                thumbColor = Accent,
                                activeTrackColor = Accent,
                                inactiveTrackColor = Color(0xFF59645D),
                                activeTickColor = Accent,
                                inactiveTickColor = Color(0xFF59645D)
                            ),
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                        ) else Spacer(Modifier.weight(1f))
                        Text(if (duration > 0) formatTime(duration) else "--:--", color = PlayerMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    if (!embedded) BarAction("🔓", "Lock") { locked = true; controlsVisible = true; touch++ }
                    if (isLive) BarAction("●", "Go live") {
                        player.seekToDefaultPosition()
                        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED || player.playerError != null) player.prepare()
                        player.play(); touch++
                    }
                    if (isLive && onPrevChannel != null) BarAction("▼", "Channel") { onPrevChannel() }
                    if (isLive && onNextChannel != null) BarAction("▲", "Channel") { onNextChannel() }
                    if (onNext != null) BarAction("⏭", "Next episode") { onNext() }
                    BarAction("▭", "Resize · ${resizeModes[resizeIndex].first}") { resizeIndex = (resizeIndex + 1) % resizeModes.size; touch++ }
                    if (sourceLabels.size > 1 && onPickSource != null) BarAction("☰", "Source") { showSources = true }
                    BarAction("▮▮▮", "Tracks") { showTracks = true }
                    onToggleFullScreen?.let { toggle -> BarAction("⛶", if (embedded) "Full screen" else "Exit full screen") { toggle() } }
                }
            }
        }
    }

    if (showTracks) {
        Dialog(onDismissRequest = { showTracks = false }) {
            Surface(color = Color(0xFF16121F), shape = RoundedCornerShape(16.dp)) {
                LazyColumn(Modifier.padding(16.dp).heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Quality" to C.TRACK_TYPE_VIDEO, "Audio" to C.TRACK_TYPE_AUDIO, "Subtitles" to C.TRACK_TYPE_TEXT).forEach { (heading, type) ->
                        val choices = choicesFor(player, tracks, type)
                        if (choices.size > 1 || type == C.TRACK_TYPE_VIDEO) {
                            item { Text(heading, color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) }
                            items(choices) { choice ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { choice.select(); showTracks = false }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(if (choice.selected) "●" else "○", color = if (choice.selected) Accent else Color.Gray)
                                    Spacer(Modifier.width(10.dp))
                                    Text(choice.label, color = Color.White)
                                }
                            }
                        }
                    }
                    if (tracks.groups.none { it.type == C.TRACK_TYPE_AUDIO || it.type == C.TRACK_TYPE_TEXT }) {
                        item { Text("No extra audio or subtitle tracks in this stream.", color = Color.Gray, modifier = Modifier.padding(top = 8.dp)) }
                    }
                }
            }
        }
    }

    if (showSources && onPickSource != null) {
        Dialog(onDismissRequest = { showSources = false }) {
            Surface(color = Color(0xFF16121F), shape = RoundedCornerShape(16.dp)) {
                LazyColumn(Modifier.padding(16.dp).heightIn(max = 380.dp)) {
                    item { Text("Source", color = Accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp)) }
                    items(sourceLabels.withIndex().toList()) { (index, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { showSources = false; if (index != currentSource) onPickSource(index) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (index == currentSource) "●" else "○", color = if (index == currentSource) Accent else Color.Gray)
                            Spacer(Modifier.width(10.dp))
                            Text(label, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkipButton(label: String, onClick: () -> Unit) {
    Text(label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClick).padding(12.dp))
}

@Composable
private fun BarAction(icon: String, label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .background(if (focused) Accent else Color(0x332F3B34), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, color = if (focused) Color(0xFF101714) else Accent, fontSize = 19.sp)
        Spacer(Modifier.width(9.dp))
        Text(label, color = if (focused) Color(0xFF101714) else Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
