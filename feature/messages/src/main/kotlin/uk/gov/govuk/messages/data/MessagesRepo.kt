package uk.gov.govuk.messages.data

import java.time.Instant
import kotlinx.coroutines.flow.Flow
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.messages.data.model.Message
import uk.gov.govuk.messages.data.model.UpdateNotificationRequestBody

interface DateProvider {
    val date: Instant
}

internal interface MessagesRepo {
    /**
     * The messages from the most recent fetch, however old, kept in step with local changes such
     * as mark as read. Null when nothing has been fetched since the last [clear]. Never makes a
     * network call.
     */
    val messages: Flow<List<Message>?>

    suspend fun getMessages(): Result<List<Message>>
    suspend fun getSingleMessage(
        messageId: String
    ): Result<Message?>
    suspend fun updateMessage(
        messageId: String,
        status: UpdateNotificationRequestBody.Status
    ): Result<Unit>
    suspend fun deleteMessage(
        messageId: String
    ): Result<Unit>

    /**
     * Forgets every cached message. This repo is a singleton, so without this the next user to
     * sign in could be shown the previous user's messages.
     */
    fun clear()
}
