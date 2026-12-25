package com.example.odumonitor.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun parsesStandardAndPrefixedVersions() {
        val v1 = SemanticVersion.parse("v1.7.6")
        assertNotNull(v1)
        assertEquals(SemanticVersion(1, 7, 6), v1)

        val v2 = SemanticVersion.parse("1.8.0-rc1")
        assertNotNull(v2)
        assertEquals(SemanticVersion(1, 8, 0, "rc1"), v2)

        assertNull(SemanticVersion.parse("not-a-version"))
        assertNull(SemanticVersion.parse("1.2"))
    }

    @Test
    fun comparesNewerVersionsCorrectly() {
        assertTrue(SemanticVersion.isNewerThan("1.7.6", "v1.7.7"))
        assertTrue(SemanticVersion.isNewerThan("1.7.6", "v1.8.0"))
        assertTrue(SemanticVersion.isNewerThan("1.7.6", "v2.0.0"))
        assertTrue(SemanticVersion.isNewerThan("1.8.0-rc1", "v1.8.0"))

        assertFalse(SemanticVersion.isNewerThan("1.7.6", "v1.7.6"))
        assertFalse(SemanticVersion.isNewerThan("1.7.6", "v1.7.5"))
        assertFalse(SemanticVersion.isNewerThan("1.8.0", "v1.8.0-rc1"))
    }
}
