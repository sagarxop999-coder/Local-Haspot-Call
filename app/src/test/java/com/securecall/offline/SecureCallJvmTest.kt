package com.securecall.offline

import com.securecall.offline.localization.StringsProvider
import com.securecall.offline.model.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureCallJvmTest {

    @Test
    fun `bilingual strings cover english and nepali cleanly`() {
        val en = StringsProvider.get(AppLanguage.EN)
        val ne = StringsProvider.get(AppLanguage.NE)
        assertEquals("SecureCall", en.appTitle)
        assertEquals("SecureCall", ne.appTitle)
        assertTrue(ne.hostModeTitle.isNotBlank())
        assertTrue(ne.joinModeTitle.isNotBlank())
        assertTrue(ne.offlineGuideSteps.isNotBlank())
        assertTrue(ne.createAccountTitle.isNotBlank())
        assertTrue(ne.dialerTitle.isNotBlank())
        assertNotEquals(en.acceptCall, ne.acceptCall)
    }
}
