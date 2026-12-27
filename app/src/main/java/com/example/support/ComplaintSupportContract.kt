package com.example.support

enum class ComplaintChannel {
    WHATSAPP,
    EMAIL,
}

data class ComplaintPreviewPayload(
    val channel: ComplaintChannel,
    val destinationLabel: String,
    val subject: String?,
    val formattedMessage: String,
)

object ComplaintSupportContract {
    const val SUPPORT_EMAIL = "ashishpatelvnd@gmail.com"
    const val WHATSAPP_COMPLAINT_URL =
        "https://chat.whatsapp.com/LJR88enyQ6dBi9suf1J8vT?s=cl&p=a&iam=2"
    const val COMPLAINT_EMAIL_SUBJECT = "AARUSHI App – Complaint"
    const val DEFAULT_COMPLAINT_PLACEHOLDER = "[यहाँ अपनी शिकायत लिखें]"
    const val CREATED_BY_CREDIT = "Created by Ashish Patel."

    fun resolveComplaintContent(complaintText: String): String {
        val trimmed = complaintText.trim()
        return trimmed.ifEmpty { DEFAULT_COMPLAINT_PLACEHOLDER }
    }

    fun formatEmailComplaintBody(complaintText: String): String {
        val complaintContent = resolveComplaintContent(complaintText)
        return buildString {
            appendLine("Hello Aarushi Support Team,")
            appendLine()
            appendLine("I want to report a problem with the Aarushi application.")
            appendLine()
            appendLine("My complaint is:")
            appendLine()
            appendLine(complaintContent)
            appendLine()
            append("Thank you.")
        }
    }

    fun formatWhatsAppComplaintMessage(complaintText: String): String {
        val complaintContent = resolveComplaintContent(complaintText)
        return buildString {
            appendLine("AARUSHI App – Complaint")
            appendLine()
            appendLine("My complaint is:")
            appendLine(complaintContent)
        }.trimEnd()
    }

    fun buildPreview(
        channel: ComplaintChannel,
        complaintText: String,
    ): ComplaintPreviewPayload {
        return when (channel) {
            ComplaintChannel.EMAIL -> ComplaintPreviewPayload(
                channel = ComplaintChannel.EMAIL,
                destinationLabel = SUPPORT_EMAIL,
                subject = COMPLAINT_EMAIL_SUBJECT,
                formattedMessage = formatEmailComplaintBody(complaintText),
            )
            ComplaintChannel.WHATSAPP -> ComplaintPreviewPayload(
                channel = ComplaintChannel.WHATSAPP,
                destinationLabel = WHATSAPP_COMPLAINT_URL,
                subject = null,
                formattedMessage = formatWhatsAppComplaintMessage(complaintText),
            )
        }
    }
}
