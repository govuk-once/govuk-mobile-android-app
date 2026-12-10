package uk.gov.govuk.chat

import javax.inject.Inject
import uk.gov.govuk.chat.data.ChatRepo

internal class DefaultChatFeature @Inject constructor(
    private val chatRepo: ChatRepo
) : ChatFeature {

    override suspend fun removeLegacyChatIntroSeen(): Boolean = chatRepo.removeLegacyChatIntroSeen()

    override suspend fun clear() {
        chatRepo.clear()
    }
}
