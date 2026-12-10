package uk.gov.govuk.chat.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

@Singleton
internal class ChatDataStore @Inject constructor(
    @param:Named("chat_prefs") private val dataStore: DataStore<Preferences>
) {

    companion object {
        // Keeps the key name from the removed onboarding flow, so users who completed
        // onboarding are treated as having opened chat (the home chat banner stays hidden)
        internal const val CHAT_OPENED_KEY = "chat_intro_seen"
        internal const val CONVERSATION_ID_KEY = "conversation_id"
    }

    internal val isChatOpened: Flow<Boolean> = dataStore.data
        .map { it[booleanPreferencesKey(CHAT_OPENED_KEY)] == true }
        .distinctUntilChanged()

    internal suspend fun saveChatOpened() {
        dataStore.edit { preferences ->
            preferences[booleanPreferencesKey(CHAT_OPENED_KEY)] = true
        }
    }

    internal suspend fun conversationId(): String? = dataStore.data.firstOrNull()?.get(stringPreferencesKey(CONVERSATION_ID_KEY))

    internal suspend fun saveConversationId(
        id: String
    ) {
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey(CONVERSATION_ID_KEY)] = id
        }
    }

    internal suspend fun clearConversation() {
        dataStore.edit { preferences ->
            preferences.remove(stringPreferencesKey(CONVERSATION_ID_KEY))
        }
    }

    internal suspend fun clear() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
