package de.gymmane.scanner

import de.gymmane.scanner.data.resolveScannerLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ScannerSettingsTest {
    @Test fun `device language is used until a language is selected`() {
        assertEquals("en", resolveScannerLanguage(null, Locale.US.language))
        assertEquals("de", resolveScannerLanguage(null, Locale.forLanguageTag("de-AT").language))
        assertEquals("en", resolveScannerLanguage(null, Locale.FRENCH.language))
    }

    @Test fun `a saved language takes precedence over the device language`() {
        assertEquals("de", resolveScannerLanguage("de", Locale.US.language))
        assertEquals("en", resolveScannerLanguage("en", Locale.GERMAN.language))
        assertEquals("en", resolveScannerLanguage("invalid", Locale.FRENCH.language))
    }
}
