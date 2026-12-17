package com.akashavani.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CloudStreamRuntimeTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun archive(name: String, contents: String): File =
        temporaryFolder.newFile().also { file ->
            ZipOutputStream(file.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }

    @Test
    fun readsThePinnedApiManifestWithoutLoadingCode() {
        val file = archive(
            "manifest.json",
            """{"name":"Provider","pluginClassName":"test.ProviderPlugin","version":2,"requiresResources":true}"""
        )

        val manifest = CloudStreamRuntime.inspectPackage(file)

        assertEquals("Provider", manifest.name)
        assertEquals("test.ProviderPlugin", manifest.pluginClassName)
        assertEquals(2, manifest.version)
        assertTrue(manifest.requiresResources)
    }

    @Test
    fun rejectsMissingManifestOrPluginClass() {
        val missing = archive("other.json", "{}")
        val incomplete = archive("manifest.json", """{"name":"Provider"}""")
        assertThrows(IllegalArgumentException::class.java) { CloudStreamRuntime.inspectPackage(missing) }
        assertThrows(org.json.JSONException::class.java) { CloudStreamRuntime.inspectPackage(incomplete) }
    }

    @Test
    fun rejectsOversizedManifest() {
        val file = archive("manifest.json", "x".repeat(64 * 1024 + 1))
        assertThrows(IllegalArgumentException::class.java) { CloudStreamRuntime.inspectPackage(file) }
    }
}
