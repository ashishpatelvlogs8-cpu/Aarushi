package com.example

import com.example.device.ContactEntry
import com.example.device.ContactNameMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactNameMatcherTest {

    private val sampleContacts = listOf(
        ContactEntry("Rahul Kumar", "+919876543210"),
        ContactEntry("Ashish Patel", "+919811112222"),
        ContactEntry("Mummy", "+919822223333"),
        ContactEntry("Papa Ji", "+919833334444"),
        ContactEntry("Priya Verma", "+919844445555"),
    )

    @Test
    fun `matches Hindi Devanagari spoken names to English Latin contacts`() {
        val rahul = ContactNameMatcher.evaluate("राहुल", sampleContacts)
        assertEquals("Rahul Kumar", rahul.bestMatch?.displayName)
        assertEquals("+919876543210", rahul.bestMatch?.phoneNumber)

        val ashish = ContactNameMatcher.evaluate("आशीष पटेल", sampleContacts)
        assertEquals("Ashish Patel", ashish.bestMatch?.displayName)

        val priya = ContactNameMatcher.evaluate("प्रिया", sampleContacts)
        assertEquals("Priya Verma", priya.bestMatch?.displayName)
    }

    @Test
    fun `matches Hindi relationship aliases like Mummy and Papa`() {
        val mom = ContactNameMatcher.evaluate("मम्मी", sampleContacts)
        assertEquals("Mummy", mom.bestMatch?.displayName)

        val momEn = ContactNameMatcher.evaluate("Mom", sampleContacts)
        assertEquals("Mummy", momEn.bestMatch?.displayName)

        val dad = ContactNameMatcher.evaluate("पापा", sampleContacts)
        assertEquals("Papa Ji", dad.bestMatch?.displayName)
    }

    @Test
    fun `returns tied candidates when multiple contacts share first name equally`() {
        val ambiguousPhonebook = listOf(
            ContactEntry("Rahul Sharma", "+919000000001"),
            ContactEntry("Rahul Verma", "+919000000002"),
            ContactEntry("Amit Joshi", "+919000000003"),
        )

        val eval = ContactNameMatcher.evaluate("राहुल", ambiguousPhonebook)
        assertNull(eval.bestMatch)
        assertEquals(2, eval.tiedCandidates.size)
        assertTrue(eval.tiedCandidates.any { it.displayName == "Rahul Sharma" })
        assertTrue(eval.tiedCandidates.any { it.displayName == "Rahul Verma" })
    }

    @Test
    fun `prefers exact full name over partial prefix`() {
        val phonebook = listOf(
            ContactEntry("Rahul", "+919000000001"),
            ContactEntry("Rahul Verma", "+919000000002"),
        )
        val eval = ContactNameMatcher.evaluate("राहुल", phonebook)
        assertEquals("Rahul", eval.bestMatch?.displayName)
    }
}
