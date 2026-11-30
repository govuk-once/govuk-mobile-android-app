package uk.gov.govuk.config.data.remote.source

import com.google.gson.Gson
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import uk.gov.govuk.config.SignatureValidator
import uk.gov.govuk.config.data.remote.ConfigApi
import uk.gov.govuk.config.data.remote.ContentApi
import uk.gov.govuk.config.data.remote.model.Config
import uk.gov.govuk.config.data.remote.model.ConfigResponse
import uk.gov.govuk.config.data.remote.model.TermsAndConditionsTimestamp
import uk.gov.govuk.data.model.Result
import uk.gov.govuk.data.model.Result.DeviceOffline
import uk.gov.govuk.data.model.Result.Error
import uk.gov.govuk.data.model.Result.InvalidSignature
import uk.gov.govuk.data.model.Result.Success

@Singleton
class GovUkConfigDataSource @Inject constructor(
    private val configApi: ConfigApi,
    private val contentApi: ContentApi,
    private val gson: Gson,
    private val signatureValidator: SignatureValidator
) {
    @Suppress("NestedBlockDepth")
    suspend fun fetchConfig(): Result<Config> {
        return try {
            val response = configApi.getConfig()
            if (response.isSuccessful) {
                response.body()?.let {
                    val signature = response.headers()["x-amz-meta-govuk-sig"] ?: ""
                    val valid = signatureValidator.isValidSignature(signature, it)
                    if (!valid) {
                        return InvalidSignature()
                    }

                    val configResponse = gson.fromJson(it, ConfigResponse::class.java)
                    val config = configResponse.config

                    val contentItemUrl = config.termsAndConditions?.contentItemApiUrl
                    val content = contentApi.getContent(contentItemUrl)

                    if (content.isSuccessful) {
                        val contentItemTimestamp: String = content.body().run {
                            gson.fromJson(
                                this,
                                TermsAndConditionsTimestamp::class.java
                            ).publicUpdatedAt
                        }

                        config.termsAndConditions = config.termsAndConditions?.copy(
                            lastUpdated = contentItemTimestamp
                        )

                        Success(config)
                    } else {
                        Error()
                    }
                } ?: Error()
            } else {
                Error()
            }
        } catch (_: UnknownHostException) {
            DeviceOffline()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Error()
        }
    }
}
