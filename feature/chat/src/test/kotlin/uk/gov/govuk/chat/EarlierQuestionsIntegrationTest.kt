package uk.gov.govuk.chat

import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import uk.gov.govuk.analytics.AnalyticsClient
import uk.gov.govuk.chat.data.ChatRepo
import uk.gov.govuk.chat.data.local.ChatDataStore
import uk.gov.govuk.chat.data.remote.ChatApi
import uk.gov.govuk.config.data.ConfigRepo
import uk.gov.govuk.data.auth.AuthRepo

/**
 * Loads earlier questions through the real Retrofit api, [ChatRepo] and [ChatViewModel], against a server
 * whose base url has a stage in its path like the real one.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EarlierQuestionsIntegrationTest {
    private val server = MockWebServer()
    private val dataStore = mockk<ChatDataStore>(relaxed = true)
    private val configRepo = mockk<ConfigRepo>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private val analyticsClient = mockk<AnalyticsClient>(relaxed = true)

    private lateinit var viewModel: ChatViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server.start()
        coEvery { dataStore.conversationId() } returns CONVERSATION_ID
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    @Test
    fun `Earlier pages are requested under the stage path until earlier questions url is left out`() = runTest {
        server.enqueue(json(conversationJson(ids = 101..102, earlierBefore = 101)))
        server.enqueue(json(questionsJson(ids = 51..52, earlierBefore = 51)))
        server.enqueue(json(questionsJson(ids = 1..2, earlierBefore = null)))

        createViewModel()
        assertEquals("/staging/conversation/$CONVERSATION_ID", takeRequest().path)
        awaitEarlierQuestions { it is EarlierQuestions.Available }

        viewModel.loadEarlierQuestions()
        assertEquals("/staging/conversation/$CONVERSATION_ID/questions?before=question101", takeRequest().path)
        awaitEarlierQuestions { it is EarlierQuestions.Available && it.pagesLoaded == 1 }

        viewModel.loadEarlierQuestions()
        assertEquals("/staging/conversation/$CONVERSATION_ID/questions?before=question51", takeRequest().path)
        awaitEarlierQuestions { it is EarlierQuestions.End }

        assertEquals(
            listOf("question1", "question2", "question51", "question52", "question101", "question102"),
            state().chatEntries.keys.toList()
        )
        verify(exactly = 2) { analyticsClient.chatEarlierQuestionsLoadedEvent() }
    }

    @Test
    fun `A first page with no earlier questions url has no earlier questions`() = runTest {
        server.enqueue(json(conversationJson(ids = 1..2, earlierBefore = null)))

        createViewModel()
        takeRequest()

        val uiState = viewModel.uiState.first { (it as? ChatUiState.Default)?.chatEntries?.isNotEmpty() == true }
        assertEquals(EarlierQuestions.None, (uiState as ChatUiState.Default).earlierQuestions)
    }

    @Test
    fun `An earlier questions url sent as null is the end of the conversation`() = runTest {
        server.enqueue(json(conversationJson(ids = 101..102, earlierBefore = 101)))
        server.enqueue(
            json(
                """{"questions": ${questionsArrayJson(51..52)}, "earlier_questions_url": null, "later_questions_url": null}"""
            )
        )

        createViewModel()
        awaitEarlierQuestions { it is EarlierQuestions.Available }
        viewModel.loadEarlierQuestions()

        awaitEarlierQuestions { it == EarlierQuestions.End(pagesLoaded = 1) }
    }

    @Test
    fun `An earlier page that is not found is the end of the conversation, without an error`() = runTest {
        server.enqueue(json(conversationJson(ids = 101..102, earlierBefore = 101)))
        server.enqueue(MockResponse().setResponseCode(404))

        createViewModel()
        awaitEarlierQuestions { it is EarlierQuestions.Available }
        viewModel.loadEarlierQuestions()

        awaitEarlierQuestions { it == EarlierQuestions.None }
        assertEquals(listOf("question101", "question102"), state().chatEntries.keys.toList())
    }

    @Test
    fun `An earlier page that fails keeps the chat and its cursor`() = runTest {
        server.enqueue(json(conversationJson(ids = 101..102, earlierBefore = 101)))
        server.enqueue(MockResponse().setResponseCode(500))

        createViewModel()
        awaitEarlierQuestions { it is EarlierQuestions.Available }
        viewModel.loadEarlierQuestions()

        awaitEarlierQuestions { it is EarlierQuestions.Available && it.lastLoadFailed }
        assertEquals(listOf("question101", "question102"), state().chatEntries.keys.toList())
    }

    private fun createViewModel() {
        val chatApi = Retrofit.Builder()
            .baseUrl(server.url("/staging/"))
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ChatApi::class.java)
        val chatRepo = ChatRepo(chatApi, dataStore, configRepo, authRepo)
        viewModel = ChatViewModel(chatRepo, authRepo, analyticsClient, configRepo)
    }

    private fun takeRequest(): RecordedRequest = assertNotNull(server.takeRequest(5, TimeUnit.SECONDS), "Expected a request")

    private suspend fun awaitEarlierQuestions(
        predicate: (EarlierQuestions) -> Boolean
    ) {
        viewModel.uiState.first { state -> state is ChatUiState.Default && predicate(state.earlierQuestions) }
    }

    private fun state() = viewModel.uiState.value as ChatUiState.Default

    private fun json(
        body: String
    ) = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private fun earlierUrlJson(
        before: Int?
    ) = before?.let {
        """, "earlier_questions_url": "/api/v1/conversation/$CONVERSATION_ID/questions?before=question$it""""
    } ?: ""

    private fun conversationJson(
        ids: IntRange,
        earlierBefore: Int?
    ) = """{"id": "$CONVERSATION_ID", "created_at": "2026-12-01T10:00:00Z",
        |"answered_questions": ${questionsArrayJson(ids)}${earlierUrlJson(earlierBefore)}}
    """.trimMargin()

    private fun questionsJson(
        ids: IntRange,
        earlierBefore: Int?
    ) = """{"questions": ${questionsArrayJson(ids)}${earlierUrlJson(earlierBefore)}}"""

    private fun questionsArrayJson(
        ids: IntRange
    ) = ids.joinToString(prefix = "[", postfix = "]") { number ->
        """{"id": "question$number", "conversation_id": "$CONVERSATION_ID", "created_at": "2026-12-01T10:00:00Z",
            |"message": "Question $number", "answer": {"id": "answer$number", "created_at": "2026-12-01T10:00:00Z",
            |"message": "Answer $number", "status": "answered"}}
        """.trimMargin()
    }

    private companion object {
        const val CONVERSATION_ID = "conversation"
    }
}
