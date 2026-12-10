package uk.gov.govuk.chat.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ChatDataStoreTest {

    private lateinit var tempDir: File
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var chatDataStore: ChatDataStore

    @Before
    fun setup() {
        tempDir = File(createTempDirectory().toString())
        dataStore = PreferenceDataStoreFactory.create(
            produceFile = { File(tempDir, "test.preferences_pb") }
        )
        chatDataStore = ChatDataStore(dataStore)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `Returns null for conversation id if data store is empty`() = runTest {
        assertNull(chatDataStore.conversationId())
    }

    @Test
    fun `Saves and returns conversation id`() = runTest {
        assertNull(chatDataStore.conversationId())

        chatDataStore.saveConversationId("123")
        assertEquals("123", chatDataStore.conversationId())
    }

    @Test
    fun `Clears the conversation id`() = runTest {
        chatDataStore.saveConversationId("123")
        assertEquals("123", chatDataStore.conversationId())

        chatDataStore.clearConversation()

        assertNull(chatDataStore.conversationId())
    }

    @Test
    fun `Remove legacy chat intro seen returns false if the flag is not on the device`() = runTest {
        assertFalse(chatDataStore.removeLegacyChatIntroSeen())
    }

    @Test
    fun `Remove legacy chat intro seen removes the flag and returns true if it was set`() = runTest {
        setLegacyChatIntroSeen()

        assertTrue(chatDataStore.removeLegacyChatIntroSeen())
        assertNull(dataStore.data.first()[legacyChatIntroSeenKey])
        assertFalse(chatDataStore.removeLegacyChatIntroSeen())
    }

    @Test
    fun `Remove legacy chat intro seen keeps the conversation id`() = runTest {
        chatDataStore.saveConversationId("123")
        setLegacyChatIntroSeen()

        chatDataStore.removeLegacyChatIntroSeen()

        assertEquals("123", chatDataStore.conversationId())
    }

    @Test
    fun `Clears everything`() = runTest {
        chatDataStore.saveConversationId("123")
        setLegacyChatIntroSeen()

        chatDataStore.clear()

        assertNull(chatDataStore.conversationId())
        assertNull(dataStore.data.first()[legacyChatIntroSeenKey])
    }

    private val legacyChatIntroSeenKey =
        booleanPreferencesKey(ChatDataStore.LEGACY_CHAT_INTRO_SEEN_KEY)

    private suspend fun setLegacyChatIntroSeen() {
        dataStore.edit { it[legacyChatIntroSeenKey] = true }
    }
}
