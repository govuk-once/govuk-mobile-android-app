package uk.gov.govuk.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScrollSessionTest {

    @Test
    fun `Given a key has not been sent, when marked as sent, then return true`() {
        val session = HomeScrollSession()

        assertTrue(session.markSent("header:Topics"))
    }

    @Test
    fun `Given a key has already been sent, when marked as sent again, then return false`() {
        val session = HomeScrollSession()

        session.markSent("header:Topics")

        assertFalse(session.markSent("header:Topics"))
    }

    @Test
    fun `Given a key has been sent, when a different key is marked as sent, then return true`() {
        val session = HomeScrollSession()

        session.markSent("header:Topics")

        assertTrue(session.markSent("crown:crown"))
    }
}
