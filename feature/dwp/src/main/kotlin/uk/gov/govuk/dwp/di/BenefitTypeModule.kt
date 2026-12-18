package uk.gov.govuk.dwp.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.data.remote.AuthorizationInterceptor
import uk.gov.govuk.dwp.BuildConfig
import uk.gov.govuk.dwp.data.remote.BenefitTypeApi

@InstallIn(SingletonComponent::class)
@Module
internal class BenefitTypeModule {
    @Provides
    @Singleton
    fun providesBenefitTypeApi(
        authRepo: AuthRepo
    ): BenefitTypeApi {
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(AuthorizationInterceptor(authRepo))
                .build()

        return Retrofit
            .Builder()
            .baseUrl(BuildConfig.DWP_REFERENCE_DATA_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .client(client)
            .build()
            .create(BenefitTypeApi::class.java)
    }
}
