package uk.gov.govuk.chat

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import uk.gov.govuk.chat.data.remote.model.Answer
import uk.gov.govuk.chat.data.remote.model.AnsweredQuestion
import uk.gov.govuk.chat.data.remote.model.Conversation
import uk.gov.govuk.chat.data.remote.model.ConversationQuestions

class EarlierQuestionsTest {

    @Test
    fun `A refreshed page that overlaps keeps the earlier entries and their state`() {
        val loaded = answeredQuestions(1..10).toChatEntries(CONVERSATION_ID)
        val earlierQuestions = EarlierQuestions.End(pagesLoaded = 1)

        val result = mergeRefreshedPage(
            chatEntries = loaded,
            earlierQuestions = earlierQuestions,
            conversation = conversation(ids = 6..12, earlierQuestionsUrl = "/questions?before=question6")
        )

        assertTrue(result.isContinuation)
        assertEquals(ids(1..12), result.chatEntries.keys.toList())
        assertEquals(earlierQuestions, result.earlierQuestions)
    }

    @Test
    fun `A refreshed page replaces the old versions of its entries`() {
        val loaded = answeredQuestions(1..10).toChatEntries(CONVERSATION_ID)

        val result = mergeRefreshedPage(
            chatEntries = loaded,
            earlierQuestions = EarlierQuestions.None,
            conversation = conversation(ids = 6..10, answerPrefix = "Updated")
        )

        assertEquals("Answer 5", result.chatEntries["question5"]?.answer)
        assertEquals("Updated 6", result.chatEntries["question6"]?.answer)
    }

    @Test
    fun `A refreshed page that doesn't overlap replaces everything and uses its own cursor`() {
        val loaded = answeredQuestions(1..10).toChatEntries(CONVERSATION_ID)

        val result = mergeRefreshedPage(
            chatEntries = loaded,
            earlierQuestions = EarlierQuestions.End(pagesLoaded = 1),
            conversation = conversation(ids = 20..30, earlierQuestionsUrl = "/questions?before=question20")
        )

        assertFalse(result.isContinuation)
        assertEquals(ids(20..30), result.chatEntries.keys.toList())
        assertEquals(
            EarlierQuestions.Available(conversationId = CONVERSATION_ID, url = "/questions?before=question20"),
            result.earlierQuestions
        )
    }

    @Test
    fun `A refreshed page from a different conversation replaces everything`() {
        val loaded = answeredQuestions(1..10).toChatEntries(CONVERSATION_ID)

        val result = mergeRefreshedPage(
            chatEntries = loaded,
            earlierQuestions = EarlierQuestions.End(pagesLoaded = 1),
            conversation = conversation(ids = 5..10, conversationId = "other")
        )

        assertFalse(result.isContinuation)
        assertEquals(ids(5..10), result.chatEntries.keys.toList())
        assertEquals("other", result.chatEntries.values.first().conversationId)
        assertEquals(EarlierQuestions.None, result.earlierQuestions)
    }

    @Test
    fun `An empty refreshed page replaces everything`() {
        val loaded = answeredQuestions(1..10).toChatEntries(CONVERSATION_ID)

        val result = mergeRefreshedPage(
            chatEntries = loaded,
            earlierQuestions = EarlierQuestions.End(pagesLoaded = 1),
            conversation = conversation(ids = IntRange.EMPTY)
        )

        assertFalse(result.isContinuation)
        assertTrue(result.chatEntries.isEmpty())
        assertEquals(EarlierQuestions.None, result.earlierQuestions)
    }

    @Test
    fun `An earlier page is added before the loaded entries without duplicates`() {
        val loaded = answeredQuestions(51..100).toChatEntries(CONVERSATION_ID)

        val (chatEntries, earlierQuestions) = prependEarlierPage(
            chatEntries = loaded,
            page = ConversationQuestions(
                questions = answeredQuestions(1..52),
                earlierQuestionsUrl = null
            ),
            loading = EarlierQuestions.Loading(CONVERSATION_ID, "/questions?before=question51", pagesLoaded = 0)
        )

        assertEquals(ids(1..100), chatEntries.keys.toList())
        // The loaded version of a duplicate is kept
        assertEquals(loaded["question51"], chatEntries["question51"])
        assertEquals(EarlierQuestions.End(pagesLoaded = 1), earlierQuestions)
    }

    @Test
    fun `An earlier page with an earlier questions url leaves more available`() {
        val (_, earlierQuestions) = prependEarlierPage(
            chatEntries = answeredQuestions(51..100).toChatEntries(CONVERSATION_ID),
            page = ConversationQuestions(
                questions = answeredQuestions(1..50),
                earlierQuestionsUrl = "/questions?before=question1"
            ),
            loading = EarlierQuestions.Loading(CONVERSATION_ID, "/questions?before=question51", pagesLoaded = 2)
        )

        assertEquals(
            EarlierQuestions.Available(CONVERSATION_ID, "/questions?before=question1", pagesLoaded = 3),
            earlierQuestions
        )
    }

    @Test
    fun `An earlier page with no questions is the end`() {
        val (chatEntries, earlierQuestions) = prependEarlierPage(
            chatEntries = answeredQuestions(51..100).toChatEntries(CONVERSATION_ID),
            page = ConversationQuestions(questions = null, earlierQuestionsUrl = null),
            loading = EarlierQuestions.Loading(CONVERSATION_ID, "/questions?before=question51", pagesLoaded = 0)
        )

        assertEquals(ids(51..100), chatEntries.keys.toList())
        assertEquals(EarlierQuestions.End(pagesLoaded = 1), earlierQuestions)
    }

    @Test
    fun `Entries are only made for answered questions and are never animated`() {
        val questions = answeredQuestions(1..2) + AnsweredQuestion(
            id = "unanswered",
            answer = null,
            conversationId = CONVERSATION_ID,
            createdAt = "",
            message = "Unanswered"
        )

        val entries = questions.toChatEntries(CONVERSATION_ID)

        assertEquals(ids(1..2), entries.keys.toList())
        assertFalse(entries.values.any { it.shouldAnimate })
    }

    private fun ids(
        range: IntRange
    ) = range.map { "question$it" }

    private fun answeredQuestions(
        ids: IntRange,
        conversationId: String = CONVERSATION_ID,
        answerPrefix: String = "Answer"
    ) = ids.map { number ->
        AnsweredQuestion(
            id = "question$number",
            answer = Answer(
                id = "answer$number",
                createdAt = "",
                feedbackUrl = null,
                feedback = null,
                message = "$answerPrefix $number",
                status = "answered",
                sources = null
            ),
            conversationId = conversationId,
            createdAt = "",
            message = "Question $number"
        )
    }

    private fun conversation(
        ids: IntRange,
        conversationId: String = CONVERSATION_ID,
        earlierQuestionsUrl: String? = null,
        answerPrefix: String = "Answer"
    ) = Conversation(
        id = conversationId,
        answeredQuestions = answeredQuestions(ids, conversationId, answerPrefix),
        createdAt = "",
        pendingQuestion = null,
        earlierQuestionsUrl = earlierQuestionsUrl
    )

    private companion object {
        const val CONVERSATION_ID = "conversation"
    }
}
