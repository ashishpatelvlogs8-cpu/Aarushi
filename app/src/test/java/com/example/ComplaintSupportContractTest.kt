package com.example

import com.example.support.ComplaintChannel
import com.example.support.ComplaintSupportContract
import com.example.ui.screens.PrivacyPolicyContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplaintSupportContractTest {

    @Test
    fun `constants match required support email, whatsapp complaint link, subject, and credit`() {
        assertEquals("ashishpatelvnd@gmail.com", ComplaintSupportContract.SUPPORT_EMAIL)
        assertEquals(
            "https://chat.whatsapp.com/LJR88enyQ6dBi9suf1J8vT?s=cl&p=a&iam=2",
            ComplaintSupportContract.WHATSAPP_COMPLAINT_URL,
        )
        assertEquals(
            ComplaintSupportContract.WHATSAPP_COMPLAINT_URL,
            PrivacyPolicyContent.WHATSAPP_COMPLAINT_URL,
        )
        assertEquals("AARUSHI App – Complaint", ComplaintSupportContract.COMPLAINT_EMAIL_SUBJECT)
        assertEquals("Created by Ashish Patel.", ComplaintSupportContract.CREATED_BY_CREDIT)
    }

    @Test
    fun `formatEmailComplaintBody uses exact template with user complaint`() {
        val body = ComplaintSupportContract.formatEmailComplaintBody("  Background voice service stops after 2 minutes.  ")
        val expected = """
            Hello Aarushi Support Team,

            I want to report a problem with the Aarushi application.

            My complaint is:

            Background voice service stops after 2 minutes.

            Thank you.
        """.trimIndent()
        assertEquals(expected, body)
    }

    @Test
    fun `formatEmailComplaintBody falls back to Hindi placeholder when blank`() {
        val body = ComplaintSupportContract.formatEmailComplaintBody("   ")
        assertTrue(body.contains("[यहाँ अपनी शिकायत लिखें]"))
        assertTrue(body.startsWith("Hello Aarushi Support Team,"))
        assertTrue(body.endsWith("Thank you."))
    }

    @Test
    fun `buildPreview returns exact destination, subject, and message for email and whatsapp`() {
        val emailPreview = ComplaintSupportContract.buildPreview(
            channel = ComplaintChannel.EMAIL,
            complaintText = "App crashes when opening YouTube.",
        )
        assertEquals("ashishpatelvnd@gmail.com", emailPreview.destinationLabel)
        assertEquals("AARUSHI App – Complaint", emailPreview.subject)
        assertTrue(emailPreview.formattedMessage.contains("App crashes when opening YouTube."))

        val waPreview = ComplaintSupportContract.buildPreview(
            channel = ComplaintChannel.WHATSAPP,
            complaintText = "App crashes when opening YouTube.",
        )
        assertEquals(
            "https://chat.whatsapp.com/LJR88enyQ6dBi9suf1J8vT?s=cl&p=a&iam=2",
            waPreview.destinationLabel,
        )
        assertNull(waPreview.subject)
        assertTrue(waPreview.formattedMessage.contains("App crashes when opening YouTube."))
    }
}
