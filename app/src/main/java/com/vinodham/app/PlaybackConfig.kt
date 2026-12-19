package com.vinodham.app

import android.content.Context
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/**
 * Playback tuning for the two very different delivery patterns in Vinodham.
 * Live streams prioritise quick start and a smaller latency buffer; VOD
 * prioritises resilience to short network fluctuations.
 */
internal enum class PlaybackProfile {
    LIVE,
    VOD
}

internal fun buildVinodhamPlayer(
    context: Context,
    streamUrl: String,
    profile: PlaybackProfile
): ExoPlayer {
    val (minBufferMs, maxBufferMs, startBufferMs, rebufferMs) = when (profile) {
        PlaybackProfile.LIVE -> listOf(5_000, 20_000, 1_500, 3_000)
        PlaybackProfile.VOD -> listOf(15_000, 60_000, 2_500, 5_000)
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(minBufferMs, maxBufferMs, startBufferMs, rebufferMs)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val httpDataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent("Vinodham/1.0")
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(20_000)
        .setAllowCrossProtocolRedirects(true)

    return ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpDataSourceFactory))
        .build()
        .apply {
            // Start at 720p; the Quality menu lifts the cap when a higher track is chosen.
            trackSelectionParameters = trackSelectionParameters.buildUpon().setMaxVideoSize(1280, 720).build()
            setMediaItem(androidx.media3.common.MediaItem.fromUri(streamUrl))
            playWhenReady = true
            prepare()
        }
}
