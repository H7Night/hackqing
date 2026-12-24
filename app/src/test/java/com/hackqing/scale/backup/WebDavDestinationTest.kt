package com.hackqing.scale.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WebDavDestinationTest {
    @Test
    fun resolvesBackupUnderConfiguredDirectory() {
        val destination = WebDavDestination(" https://192.168.50.29:8443/my%20backups ", "sync", "test")
        assertEquals("https://192.168.50.29:8443/my%20backups/test.json", destination.fileUrl("test.json").toString())
        assertEquals("Basic c3luYzp0ZXN0", destination.authorization)
    }

    @Test
    fun rejectsInsecureOrAmbiguousDestinations() {
        for (url in listOf("http://example.com", "https://a@b", "https://example.com/?q=x", "https://example.com/#x")) {
            assertThrows(IllegalArgumentException::class.java) { WebDavDestination(url, "sync", "test") }
        }
    }
}
