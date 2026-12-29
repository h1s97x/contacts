package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.link.ExternalContactLink
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExternalContactLinkTest {

    @Test
    fun parsesLookupContentUri() {
        val link = ExternalContactLink.parse("content://com.android.contacts/contacts/lookup/0r1-2A3B4C5D")
        assertTrue(link is ExternalContactLink.ByLookup)
        assertEquals("0r1-2A3B4C5D", link.lookupKey)
    }

    @Test
    fun parsesLookupContentUriWithTrailingId() {
        val link = ExternalContactLink.parse("content://com.android.contacts/contacts/lookup/0r1-2A3B4C5D/42")
        assertTrue(link is ExternalContactLink.ByLookup)
        assertEquals("0r1-2A3B4C5D", link.lookupKey)
        assertEquals(42L, link.fallbackId)
    }

    @Test
    fun parsesContentIdUri() {
        assertEquals(ExternalContactLink.ById(7L), ExternalContactLink.parse("content://com.android.contacts/contacts/7"))
    }

    @Test
    fun parsesCustomSchemeById() {
        assertEquals(ExternalContactLink.ById(12L), ExternalContactLink.parse("zenkitcontact://contact/12"))
        assertEquals(ExternalContactLink.ById(15L), ExternalContactLink.parse("zenkitcontact://contact?id=15"))
    }

    @Test
    fun parsesCustomSchemeByLookup() {
        val link = ExternalContactLink.parse("zenkitcontact://contact/lookup/0r1-ABC")
        assertTrue(link is ExternalContactLink.ByLookup)
        assertEquals("0r1-ABC", link.lookupKey)
    }

    @Test
    fun decodesEncodedQueryLookup() {
        val link = ExternalContactLink.parse("zenkitcontact://contact?lookup=0r1%2Fabc")
        assertTrue(link is ExternalContactLink.ByLookup)
        assertEquals("0r1/abc", link.lookupKey)
    }

    @Test
    fun rejectsMissingOrInvalidParameters() {
        assertNull(ExternalContactLink.parse(null))
        assertNull(ExternalContactLink.parse(""))
        assertNull(ExternalContactLink.parse("zenkitcontact://contact"))
        assertNull(ExternalContactLink.parse("zenkitcontact://contact?id=abc"))
        assertNull(ExternalContactLink.parse("zenkitcontact://other/12"))
        assertNull(ExternalContactLink.parse("content://com.android.contacts/contacts/lookup/"))
        assertNull(ExternalContactLink.parse("https://example.com/contacts/1"))
    }
}
