package com.vinodham.app.data

import com.vinodham.app.model.SourceRepository

/** Vinodham-owned repository catalogue. Only add repositories after reviewing their code, terms and licences. */
class RepositoryCatalog(initial: List<SourceRepository> = emptyList()) {
    private val entries = initial.toMutableList()
    fun all(): List<SourceRepository> = entries.toList()
    fun add(repository: SourceRepository) {
        require(repository.manifestUrl.startsWith("https://")) { "Repository manifest must use HTTPS" }
        require(entries.none { it.manifestUrl == repository.manifestUrl }) { "Repository already exists" }
        entries += repository
    }
    fun setEnabled(manifestUrl: String, enabled: Boolean) {
        val index = entries.indexOfFirst { it.manifestUrl == manifestUrl }
        require(index >= 0) { "Repository not found" }
        entries[index] = entries[index].copy(enabled = enabled)
    }
}
