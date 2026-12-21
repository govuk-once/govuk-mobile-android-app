package uk.gov.govuk.home

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class HomeScrollSession @Inject constructor() {
    private val sent = mutableSetOf<String>()

    fun markSent(
        key: String
    ): Boolean = sent.add(key)
}
