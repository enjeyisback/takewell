package com.medreminder.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun newerVersions() {
        assertTrue(Updater.isNewer("0.1.1", "0.1.0"))
        assertTrue(Updater.isNewer("0.10.0", "0.9.9"))
        assertTrue(Updater.isNewer("1.0", "0.9.9"))
        assertTrue(Updater.isNewer("0.2.0-beta", "0.1.0"))
    }

    @Test fun sameOrOlder() {
        assertFalse(Updater.isNewer("0.1.0", "0.1.0"))
        assertFalse(Updater.isNewer("0.1", "0.1.0"))
        assertFalse(Updater.isNewer("0.0.9", "0.1.0"))
        assertFalse(Updater.isNewer("", "0.1.0"))
    }

    @Test fun notesHideInstallAndVerify() {
        val body = "Intro line.\r\n\r\n### What's new\r\n- **Progress**: new cards\r\n- Uses `takewell.apk`\r\n\r\n### Install\r\nDownload it.\r\n\r\n### Verify\r\n- APK SHA-256: `abc`"
        assertEquals("Intro line.\n\n• Progress: new cards\n• Uses takewell.apk", Updater.readableNotes(body))
    }
}
