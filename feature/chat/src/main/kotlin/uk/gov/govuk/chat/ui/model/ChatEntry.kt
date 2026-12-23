package uk.gov.govuk.chat.ui.model

import java.util.UUID

data class ChatEntry(
    val id: String = UUID.randomUUID().toString(),
    val question: String,
    val answer: String,
    val sources: List<String>?,
    val shouldAnimate: Boolean = true,
    val conversationId: String,
    val answerId: String,
    val feedbackReaction: String? = null
)
