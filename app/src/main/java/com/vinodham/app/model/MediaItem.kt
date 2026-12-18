package com.vinodham.app.model

enum class MediaKind { LIVE_TV, MOVIE, SERIES, SPORTS }

data class MediaItem(
    val id: String,
    val title: String,
    val streamUrl: String,
    val kind: MediaKind,
    val language: String? = null,
    val category: String? = null,
    val logo: String? = null,
    val isAuthorisedSource: Boolean = false
)

data class SourceRepository(
    val name: String,
    val manifestUrl: String,
    val enabled: Boolean = true,
    val lastChecked: String? = null
)
