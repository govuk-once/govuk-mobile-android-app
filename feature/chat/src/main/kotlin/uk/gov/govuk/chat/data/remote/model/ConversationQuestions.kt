package uk.gov.govuk.chat.data.remote.model

import com.google.gson.annotations.SerializedName

data class ConversationQuestions(
    @SerializedName("questions") val questions: List<AnsweredQuestion>,
    @SerializedName("earlier_questions_url") val earlierQuestionsUrl: String? = null,
    @SerializedName("later_questions_url") val laterQuestionsUrl: String? = null
)
