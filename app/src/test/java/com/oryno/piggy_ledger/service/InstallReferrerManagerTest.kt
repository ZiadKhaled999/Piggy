package com.oryno.piggy_ledger.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InstallReferrerManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(InstallReferrerManager.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun parseReferralCode_handlesRawAndEncodedInviteLinks() {
        assertEquals(
            "ZY7K9P",
            InstallReferrerManager.parseReferralCode("utm_source=invite&ref=zy7k9p")
        )
        assertEquals(
            "ZY7K9P",
            InstallReferrerManager.parseReferralCode("utm_source%3Dinvite%26ref%3DZY7K9P")
        )
        assertEquals(
            "A2B3C4",
            InstallReferrerManager.parseReferralCode("ref=A2B3C4&utm_medium=share")
        )
    }

    @Test
    fun parseReferralCode_rejectsOrganicEmptyAndInvalidCodes() {
        assertNull(InstallReferrerManager.parseReferralCode(null))
        assertNull(InstallReferrerManager.parseReferralCode(""))
        assertNull(InstallReferrerManager.parseReferralCode("utm_source=google-play&utm_medium=organic"))
        // Confusing Crockford excluded characters (0, O, 1, I)
        assertNull(InstallReferrerManager.parseReferralCode("utm_source=invite&ref=0O1I23"))
        // Too short
        assertNull(InstallReferrerManager.parseReferralCode("utm_source=invite&ref=AB2"))
        // Malformed percent encoding
        assertNull(InstallReferrerManager.parseReferralCode("%E0%A4%A"))
    }

    @Test
    fun generateReferralCode_usesCrockfordAlphabetWithoutAmbiguousChars() {
        val forbidden = setOf('0', 'O', '1', 'I')
        repeat(50) {
            val code = InstallReferrerManager.generateReferralCode(6)
            assertEquals(6, code.length)
            assertTrue("Unexpected character in $code", code.all { it in InstallReferrerManager.CODE_ALPHABET })
            assertTrue("Ambiguous character in $code", code.none { it in forbidden })
        }
    }

    @Test
    fun buildShareLink_encodesReferrerParameterMatchingSpec() {
        val link = InstallReferrerManager.buildShareLink("zy7k9p")
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.oryno.piggy_ledger&referrer=utm_source%3Dinvite%26ref%3DZY7K9P",
            link
        )
    }

    @Test
    fun prefs_persistCheckedPendingAndClaimedStatesWithoutReopeningClaim() {
        assertFalse(InstallReferrerManager.isReferrerChecked(context))
        assertNull(InstallReferrerManager.getPendingReferralCode(context))

        InstallReferrerManager.markReferrerChecked(context, true)
        assertTrue(InstallReferrerManager.isReferrerChecked(context))

        assertTrue(InstallReferrerManager.savePendingReferralCode(context, "zy7k9p"))
        assertEquals("ZY7K9P", InstallReferrerManager.getPendingReferralCode(context))

        InstallReferrerManager.markReferralClaimed(context, "ZY7K9P", "user_123")
        assertNull(InstallReferrerManager.getPendingReferralCode(context))
        // Once claimed, a duplicate pending code is ignored.
        assertFalse(InstallReferrerManager.savePendingReferralCode(context, "ABCD23"))
        assertNull(InstallReferrerManager.getPendingReferralCode(context))

        val prefs = context.getSharedPreferences(InstallReferrerManager.PREFS_NAME, Context.MODE_PRIVATE)
        assertNotNull(prefs.getString(InstallReferrerManager.KEY_CLAIMED_REFERRAL_CODE, null))
        assertEquals("user_123", prefs.getString(InstallReferrerManager.KEY_CLAIMED_FOR_USER_ID, null))
    }

    @Test
    fun resolveShareUrl_usesEncodedReferralCodeOrFallsBackToStoreUrl() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.oryno.piggy_ledger&referrer=utm_source%3Dinvite%26ref%3DZY7K9P",
            InstallReferrerManager.resolveShareUrl("zy7k9p")
        )
        assertEquals(
            InstallReferrerManager.DEFAULT_PLAY_STORE_URL,
            InstallReferrerManager.resolveShareUrl(null)
        )
        assertEquals(
            InstallReferrerManager.DEFAULT_PLAY_STORE_URL,
            InstallReferrerManager.resolveShareUrl("0O1I")
        )
    }

    @Test
    fun ownReferralCode_isScopedPerUserId() {
        assertNull(InstallReferrerManager.getOwnReferralCode(context, "user_a"))
        assertTrue(InstallReferrerManager.saveOwnReferralCode(context, "user_a", "zy7k9p"))
        assertEquals("ZY7K9P", InstallReferrerManager.getOwnReferralCode(context, "user_a"))
        assertNull(InstallReferrerManager.getOwnReferralCode(context, "user_b"))
        assertNull(InstallReferrerManager.getOwnReferralCode(context, ""))
    }
}
