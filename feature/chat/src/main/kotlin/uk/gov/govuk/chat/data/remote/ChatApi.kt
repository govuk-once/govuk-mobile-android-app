package uk.gov.govuk.chat.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnswerFeedbackRequest
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.ConversationQuestionRequest
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions

interface ChatApi {
    // Headers are added via interceptor in ChatModule.kt

    @POST("conversation")
    suspend fun startConversation(
        @Body requestBody: ConversationQuestionRequest
    ): Response<AnsweredQuestion>

    @GET("conversation/{conversationId}")
    suspend fun getConversation(
        @Path("conversationId") conversationId: String
    ): Response<Conversation>

    @GET("conversation/{conversationId}/questions")
    suspend fun getConversationQuestions(
        @Path("conversationId") conversationId: String,
        @Query("before") before: String
    ): Response<ConversationQuestions>

    @PUT("conversation/{conversationId}")
    suspend fun updateConversation(
        @Path("conversationId") conversationId: String,
        @Body requestBody: ConversationQuestionRequest
    ): Response<AnsweredQuestion>

    @GET("conversation/{conversationId}/questions/{questionId}/answer")
    suspend fun getAnswer(
        @Path("conversationId") conversationId: String,
        @Path("questionId") questionId: String
    ): Response<Answer>

    @POST("conversation/{conversationId}/answers/{answerId}/feedback")
    suspend fun giveFeedback(
        @Path("conversationId") conversationId: String,
        @Path("answerId") answerId: String,
        @Body requestBody: AnswerFeedbackRequest
    ): Response<Unit> // Status == 201 if successful, 409 if feedback already given
}
