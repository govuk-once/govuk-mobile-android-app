package uk.gov.govuk.messages

import kotlinx.coroutines.flow.Flow

interface MessagesFeature {

    /**
     * The unread count from the most recent fetch, however old, kept in step with local changes
     * such as mark as read, with the message's ID when exactly one is unread. Null when nothing
     * has been fetched since the last [clear]. Never makes a network call.
     */
    val unreadSummary: Flow<UnreadSummary?>

    /**
     * Returns the number of unread notifications, or null if the count
     * could not be determined (e.g. an error or the device is offline).
     * Uses the cache when it is fresh, otherwise fetches.
     */
    suspend fun getUnreadCount(): Int?

    /**
     * Discards cached messages and fetches them again, e.g. for a new sign-in. A failed fetch
     * leaves nothing cached, so the previous user's messages are never shown.
     * Returns the unread count, or null if the fetch failed.
     */
    suspend fun refresh(): Int?

    /**
     * Marks a notification as read by its ID.
     */
    suspend fun markAsRead(
        messageId: String
    )

    /**
     * Forgets every cached message, e.g. on sign-out.
     */
    fun clear()
}

/**
 * How many messages are unread, and [singleUnreadId] when exactly one is, so Home can open it
 * directly (NOT-682).
 */
data class UnreadSummary(
    val count: Int,
    val singleUnreadId: String?
)
