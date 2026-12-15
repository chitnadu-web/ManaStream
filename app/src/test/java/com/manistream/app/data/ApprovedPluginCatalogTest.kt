package com.manistream.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class ApprovedPluginCatalogTest {
    private val digest = MessageDigest.getInstance("SHA-256").digest("approved provider".toByteArray())
    private val checksum = digest.joinToString("") { "%02x".format(it) }

    @Test
    fun acceptsRawHexAndCloudStreamPrefixedHashes() {
        assertTrue(matchesSha256Digest(digest, checksum))
        assertTrue(matchesSha256Digest(digest, "sha256-${checksum.uppercase()}"))
    }

    @Test
    fun rejectsMalformedAndMismatchedHashes() {
        assertFalse(matchesSha256Digest(digest, "not-a-checksum"))
        assertFalse(matchesSha256Digest(digest, "0".repeat(64)))
        assertFalse(isValidSha256("sha256-1234"))
    }
}
