package uk.gov.govuk.chat

interface ChatFeature {

    /**
     * Removes the flag set by the removed chat onboarding flow, if it exists on the device.
     *
     * @return true if the flag was set, i.e. the user had completed the old onboarding
     */
    suspend fun removeLegacyChatIntroSeen(): Boolean

    suspend fun clear()
}
