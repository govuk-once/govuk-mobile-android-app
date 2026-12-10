package uk.gov.govuk.chat.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.flow.firstOrNull

@Singleton
internal class ChatDataStore @Inject constructor(
    @param:Named("chat_prefs") private val dataStore: DataStore<Preferences>
) {

    companion object {
        // No longer used: kept only so the flag can be removed from devices
        internal const val LEGACY_CHAT_INTRO_SEEN_KEY = "chat_intro_seen"
        internal const val CONVERSATION_ID_KEY = "conversation_id"
    }

    /**
     * Removes the flag set by the removed chat onboarding flow, if it exists on the device.
     *
     * @return true if the flag was set, i.e. the user had completed the old onboarding
     */
    internal suspend fun removeLegacyChatIntroSeen(): Boolean {
        var wasSet = false
        dataStore.edit { preferences ->
            val key = booleanPreferencesKey(LEGACY_CHAT_INTRO_SEEN_KEY)
            wasSet = preferences[key] == true
            preferences.remove(key)
        }
        return wasSet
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
