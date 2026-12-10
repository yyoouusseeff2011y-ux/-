package com.example

import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.stories.BobiStoryFilters
import com.example.util.QrCodeUtils
import com.example.util.SupportedBobiLanguages
import com.example.util.layoutDirectionForLanguage
import com.example.util.stringsForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun languages_support30PlusAndRtl() {
        assertTrue(SupportedBobiLanguages.size >= 30)
        assertEquals(LayoutDirection.Rtl, layoutDirectionForLanguage("ar"))
        assertEquals(LayoutDirection.Rtl, layoutDirectionForLanguage("ur"))
        assertEquals(LayoutDirection.Ltr, layoutDirectionForLanguage("en"))
        assertEquals("بوبي", stringsForLanguage("ar").appName)
        assertEquals("Bobi", stringsForLanguage("fr").appName)
    }

    @Test
    fun qrPayload_roundTripsUserId() {
        val payload = QrCodeUtils.encodeUserPayload("user_123_abc")
        assertEquals("bobi://user/user_123_abc", payload)
        assertEquals("user_123_abc", QrCodeUtils.parseUserId(payload))
        assertEquals("user_123_abc", QrCodeUtils.parseUserId("user_123_abc"))
        assertNull(QrCodeUtils.parseUserId("   "))
    }

    @Test
    fun storyFilters_containsAtLeast16Presets() {
        assertTrue(BobiStoryFilters.size >= 16)
    }
}
