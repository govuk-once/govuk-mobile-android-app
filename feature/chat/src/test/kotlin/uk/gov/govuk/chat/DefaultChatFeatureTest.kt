package uk.gov.govuk.chat

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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
    fun `Remove legacy chat intro seen returns true if the flag was set`() = runTest {
        coEvery { chatRepo.removeLegacyChatIntroSeen() } returns true

        assertTrue(feature.removeLegacyChatIntroSeen())
    }

    @Test
    fun `Remove legacy chat intro seen returns false if the flag was not set`() = runTest {
        coEvery { chatRepo.removeLegacyChatIntroSeen() } returns false

        assertFalse(feature.removeLegacyChatIntroSeen())
    }

    @Test
    fun `Clear clears the repo`() {
        runTest {
            feature.clear()

            coVerify { chatRepo.clear() }
        }
    }
}
