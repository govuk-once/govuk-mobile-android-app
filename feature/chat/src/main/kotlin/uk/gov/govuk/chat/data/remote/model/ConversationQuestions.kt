package uk.gov.govuk.chat.data.remote.model

import com.google.gson.annotations.SerializedName

/**
 * A page of a conversation's questions, oldest first.
 */
data class ConversationQuestions(
    @SerializedName("questions") val questions: List<AnsweredQuestion>?,
    // Left out of the response when there are no earlier questions
    @SerializedName("earlier_questions_url") val earlierQuestionsUrl: String? = null
)
