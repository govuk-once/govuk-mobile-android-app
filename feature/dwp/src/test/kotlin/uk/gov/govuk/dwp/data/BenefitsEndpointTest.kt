package uk.gov.govuk.dwp.data

import io.mockk.mockk
import kotlin.test.assertIs
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.data.remote.PaymentsApi
import uk.gov.govuk.dwp.data.remote.PersonalApi

class BenefitsEndpointTest {
    private val server = MockWebServer()
    private lateinit var repo: BenefitsRepo

    @Before
    fun setUp() {
        server.start()
        repo = BenefitsRepo(
            paymentsApi = retrofit("payment-data-aggregator").create(PaymentsApi::class.java),
            personalApi = retrofit("personal-data-aggregator").create(PersonalApi::class.java),
            authRepo = mockk()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `award details maps payment groups and per-benefit success and failure`() = runTest {
        enqueueFixture("award-details")

        val data = successValue(repo.getAwardDetails()).data
        assertEquals(1, data.lastIssued.data.single().statusCode)
        assertEquals(125.5, data.lastIssued.data.single().amountsPerBenefitCode.single().amount, 0.0)
        assertEquals(emptyList<Any>(), data.upcoming.data)
        val awards = data.awardDetail.data.single()
        val award = requireNotNull(awards.getValue("AA").data)
        assertEquals(4, award.paymentFrequency)
        assertEquals(125.5, award.awardBreakdown.single().amount, 0.0)
        assertNull(award.awardBreakdown.single().endDate)
        assertNull(award.deductionBreakdown)
        assertEquals(404, awards.getValue("ESA").statusCode)
        assertEquals("No award found", awards.getValue("ESA").message)
        assertNull(awards.getValue("ESA").data)
        assertRoute("/payment-data-aggregator/award-details")
    }

    @Test
    fun `payments query maps camel case amounts and optional translated date`() = runTest {
        enqueueFixture("payments-query")

        val payment = successValue(repo.getPaymentsQuery()).data.single()
        assertEquals("12550", payment.awardAmount)
        assertEquals("100", payment.deductionAmount)
        assertEquals("12450", payment.amount)
        assertNull(payment.translatedDueDate)
        assertRoute("/payment-data-aggregator/payments-query")
    }

    @Test
    fun `payments query accepts an empty history`() = runTest {
        enqueueJson("""{"data": []}""")

        assertEquals(emptyList<Any>(), successValue(repo.getPaymentsQuery()).data)
        assertRoute("/payment-data-aggregator/payments-query")
    }

    @Test
    fun `award aggregator maps claim groups including a group with no claims field`() = runTest {
        enqueueFixture("award-aggregator")

        val groups = successValue(repo.getAwardAggregator()).data
        val claim = requireNotNull(groups.first().claims).single()
        assertEquals("Active", claim.claimStatus)
        assertEquals("2025-01-01", claim.startDate)
        assertEquals("2025-12-31", claim.endDate)
        assertEquals("Housing", groups.last().claimType)
        assertNull(groups.last().claims)
        assertRoute("/payment-data-aggregator/award-aggregator")
    }

    @Test
    fun `CAPI claims maps nested awards and joint claimant`() = runTest {
        enqueueFixture("capi-claims")

        val claim = successValue(repo.getCapiClaims()).data.single()
        assertEquals("Active", claim.status)
        assertEquals("2025-01-01", claim.startDate)
        val award = claim.awards.single()
        assertEquals("Standard", award.type)
        assertEquals(true, award.isJointClaim)
        assertEquals(125.5, award.totalEntitlementAmount, 0.0)
        val component = award.components.single()
        assertEquals(125.5, component.awardAmount, 0.0)
        assertEquals("TEST-CLAIMANT", component.jointClaimant.id)
        assertRoute("/payment-data-aggregator/capi-claims")
    }

    @Test
    fun `bank validation maps an empty 200 response to success`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200))

        assertEquals(Unit, successValue(repo.bankValidation("test-correlation", "test-system")))
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/payment-data-aggregator/bank-validation", request.path)
        assertEquals("test-correlation", request.getHeader("correlation-id"))
        assertEquals("test-system", request.getHeader("instigating-system"))
    }

    @Test
    fun `bank validation maps an HTTP error to error`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400))

        assertIs<BenefitsResult.Error<Unit>>(repo.bankValidation("test-correlation", "test-system"))
    }

    @Test
    fun `core bio maps the nested name and date of birth`() = runTest {
        enqueueFixture("core-bio")

        val bio = successValue(repo.getCoreBio()).data
        assertEquals("Sample", bio.firstName)
        assertEquals("", bio.middleName)
        assertEquals("Person", bio.lastName)
        assertEquals("2000-01-01", bio.dob)
        assertRoute("/personal-data-aggregator/core-bio")
    }

    @Test
    fun `citizen preference maps contact details with an omitted language preference`() = runTest {
        enqueueFixture("citizen-preference")

        val preferences = successValue(repo.getCitizenPreference()).data
        assertEquals(listOf("sample@example.invalid"), preferences.emailAddresses)
        assertEquals(listOf("TEST-LANDLINE"), preferences.landlineNumbers)
        assertEquals(false, preferences.correspondenceIsResidential)
        assertNull(preferences.languagePreferences)
        assertRoute("/personal-data-aggregator/citizen-preference")
    }

    @Test
    fun `relationship maps named lists including empty groups`() = runTest {
        enqueueFixture("relationship")

        val relationships = successValue(repo.getRelationship()).data
        assertEquals("TEST-RELATION", relationships.partner.single().guid)
        assertEquals("Partner", relationships.partner.single().relationshipTypeName)
        assertEquals(emptyList<Any>(), relationships.pab)
        assertEquals(emptyList<Any>(), relationships.care)
        assertRoute("/personal-data-aggregator/relationship")
    }

    @Test
    fun `nationality maps the string inside the data wrapper`() = runTest {
        enqueueJson("""{"data": "British"}""")

        assertEquals("British", successValue(repo.getNationality()).data)
        assertRoute("/personal-data-aggregator/nationality")
    }

    @Test
    fun `JSAPS notes maps a collection of dated notes`() = runTest {
        enqueueJson("""{"data": [{"createdDate": "2025-01-01", "note": "Synthetic test note"}]}""")

        val note = successValue(repo.getJsapsNotes()).data.single()
        assertEquals("2025-01-01", note.createdDate)
        assertEquals("Synthetic test note", note.note)
        assertRoute("/personal-data-aggregator/jsaps-notes")
    }

    @Test
    fun `NINO maps a typed identifier`() = runTest {
        enqueueJson("""{"data": {"type": "NINO", "identifier": "TEST-NINO"}}""")

        val nino = successValue(repo.getNino()).data
        assertEquals("NINO", nino.type)
        assertEquals("TEST-NINO", nino.identifier)
        assertRoute("/personal-data-aggregator/nino")
    }

    @Test
    fun `residency maps snake case address keys`() = runTest {
        enqueueFixture("residency")

        val address = successValue(repo.getResidency()).data
        assertEquals("Example House", address.addressLine1)
        assertEquals("", address.addressLine2)
        assertEquals("Example Town", address.postTown)
        assertEquals("ZZ1 1ZZ", address.postcode)
        assertRoute("/personal-data-aggregator/residency")
    }

    @Test
    fun `GUID maps a typed identifier`() = runTest {
        enqueueJson("""{"data": {"type": "GUID", "identifier": "00000000-0000-0000-0000-000000000000"}}""")

        val guid = successValue(repo.getGuid()).data
        assertEquals("GUID", guid.type)
        assertEquals("00000000-0000-0000-0000-000000000000", guid.identifier)
        assertRoute("/personal-data-aggregator/guid")
    }

    private fun retrofit(
        aggregator: String
    ): Retrofit = Retrofit.Builder()
        .baseUrl(server.url("/$aggregator/"))
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private fun enqueueFixture(
        name: String
    ) {
        val json = requireNotNull(javaClass.getResource("/dwp/$name.json")).readText()
        enqueueJson(json)
    }

    private fun enqueueJson(
        json: String
    ) {
        server.enqueue(MockResponse().addHeader("Content-Type", "application/json").setBody(json))
    }

    private fun assertRoute(
        path: String
    ) {
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals(path, request.path)
    }

    private fun <T> successValue(
        result: BenefitsResult<T>
    ): T = assertIs<BenefitsResult.Success<T>>(result).value
}
