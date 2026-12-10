package uk.gov.govuk.chat

import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.chat.data.ChatRepo

class DefaultChatFeatureTest {

    private val chatRepo = mockk<ChatRepo>(relaxed = true)
    private lateinit var feature: DefaultChatFeature

    @Before
    fun setup() {
        feature = DefaultChatFeature(chatRepo)
    }

    @Test
    fun `Chat banner is displayed if chat has not been opened`() = runTest {
        every { chatRepo.isChatOpened } returns flowOf(false)
        feature = DefaultChatFeature(chatRepo)

        assertTrue(feature.shouldDisplayChatBanner.first())
    }

    @Test
    fun `Chat banner is not displayed once chat has been opened`() = runTest {
        every { chatRepo.isChatOpened } returns flowOf(true)
        feature = DefaultChatFeature(chatRepo)

        assertFalse(feature.shouldDisplayChatBanner.first())
    }

    @Test
    fun `Clear clears the repo`() {
        runTest {
            feature.clear()

            coVerify { chatRepo.clear() }
        }
    }
}
