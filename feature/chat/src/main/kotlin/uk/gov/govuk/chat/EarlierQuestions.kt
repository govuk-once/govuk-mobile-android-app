package uk.gov.govuk.chat

import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions
import uk.gov.govuk.chat.ui.model.ChatEntry

/**
 * Whether the conversation has questions older than those loaded, and where loading them has got to.
 *
 * Only the api's earlier questions url says whether there are more, the size of a page doesn't.
 */
internal sealed interface EarlierQuestions {

    /**
     * There are no earlier questions, and no earlier page was loaded.
     */
    data object None : EarlierQuestions

    /**
     * There are earlier questions, from [url], that haven't been requested.
     *
     * [lastLoadFailed] is set when the last request failed, so a chat that fits on screen (which can't be
     * scrolled to request them again) waits for the next resume rather than repeatedly requesting them.
     */
    data class Available(
        val conversationId: String,
        val url: String,
        val pagesLoaded: Int = 0,
        val lastLoadFailed: Boolean = false
    ) : EarlierQuestions

    /**
     * The earlier questions from [url] are being requested.
     */
    data class Loading(
        val conversationId: String,
        val url: String,
        val pagesLoaded: Int
    ) : EarlierQuestions

    /**
     * At least one earlier page was loaded and there are no more.
     */
    data class End(
        val pagesLoaded: Int
    ) : EarlierQuestions
}

/**
 * The earlier questions state for a conversation's first page.
 */
internal fun Conversation.earlierQuestions(): EarlierQuestions = earlierQuestionsUrl
    ?.let { url -> EarlierQuestions.Available(conversationId = id, url = url) }
    ?: EarlierQuestions.None

/**
 * The entries for the questions that have an answer, oldest first. History is never animated.
 */
internal fun List<AnsweredQuestion>.toChatEntries(
    conversationId: String
): LinkedHashMap<String, ChatEntry> = mapNotNull { question ->
    question.answer?.let { answer ->
        question.id to ChatEntry(
            id = question.id,
            question = question.message,
            answer = answer.message,
            sources = answer.sources?.map { source ->
                "[${source.title}](${source.url})"
            },
            shouldAnimate = false,
            conversationId = conversationId,
            answerId = answer.id,
            feedbackReaction = answer.feedback?.reaction
        )
    }
}.toMap(LinkedHashMap())

/**
 * The result of merging a conversation's refreshed first page into what's loaded.
 *
 * [isContinuation] is false if the refreshed page replaced everything, so any earlier page still being
 * loaded belongs to what was replaced.
 */
internal data class RefreshedEntries(
    val chatEntries: LinkedHashMap<String, ChatEntry>,
    val earlierQuestions: EarlierQuestions,
    val isContinuation: Boolean
)

/**
 * Merges the conversation's refreshed first page (e.g. on resume) into the loaded [chatEntries].
 *
 * The first page is only the most recent questions, so on its own it would drop any earlier pages the
 * user has loaded. If it's the same conversation and overlaps what's loaded, the loaded entries before it
 * are kept, along with the [earlierQuestions] state for them. The refreshed entries replace their old
 * versions. Otherwise there's no way to tell the loaded entries follow on, so the refreshed page replaces
 * them.
 */
internal fun mergeRefreshedPage(
    chatEntries: Map<String, ChatEntry>,
    earlierQuestions: EarlierQuestions,
    conversation: Conversation
): RefreshedEntries {
    val refreshedEntries = conversation.answeredQuestions.toChatEntries(conversation.id)
    val firstRefreshedId = refreshedEntries.keys.firstOrNull()
    val isContinuation = firstRefreshedId != null &&
        chatEntries[firstRefreshedId]?.conversationId == conversation.id

    return if (isContinuation) {
        RefreshedEntries(
            chatEntries = LinkedHashMap<String, ChatEntry>().apply {
                chatEntries.entries
                    .takeWhile { it.key != firstRefreshedId }
                    .forEach { put(it.key, it.value) }
                putAll(refreshedEntries)
            },
            earlierQuestions = earlierQuestions,
            isContinuation = true
        )
    } else {
        RefreshedEntries(
            chatEntries = refreshedEntries,
            earlierQuestions = conversation.earlierQuestions(),
            isContinuation = false
        )
    }
}

/**
 * Adds an earlier [page] before the loaded [chatEntries], skipping any already loaded.
 */
internal fun prependEarlierPage(
    chatEntries: Map<String, ChatEntry>,
    page: ConversationQuestions,
    loading: EarlierQuestions.Loading
): Pair<LinkedHashMap<String, ChatEntry>, EarlierQuestions> {
    val earlierEntries = page.questions.orEmpty()
        .toChatEntries(loading.conversationId)
        .filterKeys { it !in chatEntries }

    val merged = LinkedHashMap<String, ChatEntry>(earlierEntries.size + chatEntries.size).apply {
        putAll(earlierEntries)
        putAll(chatEntries)
    }

    val pagesLoaded = loading.pagesLoaded + 1
    val earlierQuestions = page.earlierQuestionsUrl
        ?.let { url ->
            EarlierQuestions.Available(
                conversationId = loading.conversationId,
                url = url,
                pagesLoaded = pagesLoaded
            )
        }
        ?: EarlierQuestions.End(pagesLoaded)

    return merged to earlierQuestions
}
