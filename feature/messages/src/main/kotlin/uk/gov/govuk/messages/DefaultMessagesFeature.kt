package uk.gov.govuk.messages

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.messages.data.MessagesRepo
import uk.gov.govuk.messages.data.model.UpdateNotificationRequestBody

internal class DefaultMessagesFeature @Inject constructor(
    private val messagesRepo: MessagesRepo
) : MessagesFeature {

    override val unreadSummary: Flow<UnreadSummary?>
        get() = messagesRepo.messages
            .map { messages ->
                messages?.filter { it.isUnread }?.let { unread ->
                    UnreadSummary(count = unread.size, singleUnreadId = unread.singleOrNull()?.id)
                }
            }
            .distinctUntilChanged()

    override suspend fun getUnreadCount(): Int? = when (val result = messagesRepo.getMessages()) {
        is Result.Success -> result.value.count { it.isUnread }
        else -> null
    }

    override suspend fun refresh(): Int? {
        messagesRepo.clear()
        return getUnreadCount()
    }

    override suspend fun markAsRead(
        messageId: String
    ) {
        messagesRepo.updateMessage(messageId, UpdateNotificationRequestBody.Status.READ)
    }

    override fun clear() {
        messagesRepo.clear()
    }
}
