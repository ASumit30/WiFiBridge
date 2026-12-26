package org.wifibridge.model

import org.junit.Assert.*
import org.junit.Test

class HotspotIdentityTest {
    @Test fun acceptsTypicalUserNetwork() {
        assertTrue(HotspotIdentity("My WiFiBridge", "CorrectHorse7").isValid())
    }

    @Test fun rejectsBlankLongSsid() {
        assertFalse(HotspotIdentity("", "CorrectHorse7").isValid())
        assertFalse(HotspotIdentity("a".repeat(33), "CorrectHorse7").isValid())
    }

    @Test fun rejectsShortAndNonAsciiPassphrases() {
        assertFalse(HotspotIdentity("Bridge", "1234567").isValid())
        assertFalse(HotspotIdentity("Bridge", "a".repeat(64)).isValid())
        assertFalse(HotspotIdentity("Bridge", "12345\nabc").isValid())
        assertFalse(HotspotIdentity("Bridge", "correcté33").isValid())
    }

    @Test fun utf8ByteLengthMatters() {
        assertFalse(HotspotIdentity("अ".repeat(12), "CorrectHorse7").isValid())
    }
}
