package uk.gov.govuk.dwp.data.remote

import retrofit2.Response
import retrofit2.http.GET
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.GuidResponse
import uk.gov.govuk.dwp.data.remote.model.JsapsNotesResponse
import uk.gov.govuk.dwp.data.remote.model.NationalityResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse
import uk.gov.govuk.dwp.data.remote.model.RelationshipResponse
import uk.gov.govuk.dwp.data.remote.model.ResidencyResponse

interface PersonalApi {
    @GET("core-bio")
    suspend fun getCoreBio(): Response<CoreBioResponse>

    @GET("citizen-preference")
    suspend fun getCitizenPreference(): Response<CitizenPreferenceResponse>

    @GET("relationship")
    suspend fun getRelationship(): Response<RelationshipResponse>

    @GET("nationality")
    suspend fun getNationality(): Response<NationalityResponse>

    @GET("jsaps-notes")
    suspend fun getJsapsNotes(): Response<JsapsNotesResponse>

    @GET("nino")
    suspend fun getNino(): Response<NinoResponse>

    @GET("residency")
    suspend fun getResidency(): Response<ResidencyResponse>

    @GET("guid")
    suspend fun getGuid(): Response<GuidResponse>
}
