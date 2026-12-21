package uk.gov.govuk.messages

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.messages.data.MessagesRepo
import uk.gov.govuk.messages.data.model.Notification
import uk.gov.govuk.messages.data.model.UpdateNotificationRequestBody

class DefaultMessagesFeatureTest {

    private val messagesRepo = mockk<MessagesRepo>(relaxed = true)
    private lateinit var feature: DefaultMessagesFeature

    @Before
    fun setup() {
        feature = DefaultMessagesFeature(messagesRepo)
    }

    @Test
    fun `getUnreadCount returns count of unread messages`() = runTest {
        val metadata = Notification.Metadata(Notification.Metadata.Sender("test"))
        coEvery { messagesRepo.getMessages() } returns Result.Success(
            listOf(
                Notification("1", "T", "B", "UNREAD", "2024-01-01T00:00:00Z", metadata = metadata),
                Notification("2", "T", "B", "READ", "2024-01-01T00:00:00Z", metadata = metadata),
                Notification("3", "T", "B", "UNREAD", "2024-01-01T00:00:00Z", metadata = metadata)
            )
        )

        assertEquals(2, feature.getUnreadCount())
    }

    @Test
    fun `getUnreadCount returns null when repo returns an error`() = runTest {
        coEvery { messagesRepo.getMessages() } returns Result.Error()

        assertNull(feature.getUnreadCount())
    }

    @Test
    fun `markAsRead calls repo with READ status and the given id`() = runTest {
        feature.markAsRead("msg-123")

        coVerify(exactly = 1) {
            messagesRepo.updateMessage("msg-123", UpdateNotificationRequestBody.Status.READ)
        }
    }

    @Test
    fun `unreadSummary is null when nothing has been fetched`() = runTest {
        every { messagesRepo.messages } returns flowOf(null)

        assertNull(feature.unreadSummary.first())
    }

    @Test
    fun `unreadSummary counts the unread messages from the last fetch, with no ID when more than one is unread`() = runTest {
        val metadata = Notification.Metadata(Notification.Metadata.Sender("test"))
        every { messagesRepo.messages } returns flowOf(
            listOf(
                Notification("1", "T", "B", "UNREAD", "2024-01-01T00:00:00Z", metadata = metadata),
                Notification("2", "T", "B", "READ", "2024-01-01T00:00:00Z", metadata = metadata),
                Notification("3", "T", "B", "DELIVERED", "2024-01-01T00:00:00Z", metadata = metadata)
            )
        )

        assertEquals(UnreadSummary(count = 2, singleUnreadId = null), feature.unreadSummary.first())
    }

    @Test
    fun `unreadSummary carries the ID when exactly one message is unread`() = runTest {
        val metadata = Notification.Metadata(Notification.Metadata.Sender("test"))
        every { messagesRepo.messages } returns flowOf(
            listOf(
                Notification("1", "T", "B", "READ", "2024-01-01T00:00:00Z", metadata = metadata),
                Notification("2", "T", "B", "UNREAD", "2024-01-01T00:00:00Z", metadata = metadata)
            )
        )

        assertEquals(UnreadSummary(count = 1, singleUnreadId = "2"), feature.unreadSummary.first())
    }

    @Test
    fun `unreadSummary counts zero with no ID when every message is read`() = runTest {
        val metadata = Notification.Metadata(Notification.Metadata.Sender("test"))
        every { messagesRepo.messages } returns flowOf(
            listOf(Notification("1", "T", "B", "READ", "2024-01-01T00:00:00Z", metadata = metadata))
        )

        assertEquals(UnreadSummary(count = 0, singleUnreadId = null), feature.unreadSummary.first())
    }

    @Test
    fun `refresh clears the cache before fetching`() = runTest {
        coEvery { messagesRepo.getMessages() } returns Result.Success(emptyList())

        feature.refresh()

        coVerifyOrder {
            messagesRepo.clear()
            messagesRepo.getMessages()
        }
    }

    @Test
    fun `refresh returns the unread count`() = runTest {
        val metadata = Notification.Metadata(Notification.Metadata.Sender("test"))
        coEvery { messagesRepo.getMessages() } returns Result.Success(
            listOf(
                Notification("1", "T", "B", "UNREAD", "2024-01-01T00:00:00Z", metadata = metadata)
            )
        )

        assertEquals(1, feature.refresh())
    }

    @Test
    fun `refresh returns null when the fetch fails`() = runTest {
        coEvery { messagesRepo.getMessages() } returns Result.Error()

        assertNull(feature.refresh())
    }

    @Test
    fun `clear clears the repo`() {
        feature.clear()

        verify(exactly = 1) {
            messagesRepo.clear()
        }
    }
}
