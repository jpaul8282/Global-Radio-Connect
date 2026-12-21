package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.RadioBrowserStationDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.CertificatePinner
import okhttp3.ConnectionSpec
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface RadioBrowserApi {
    @GET("json/stations/topvote/40")
    suspend fun getTopVotedStations(
        @Query("hidebroken") hideBroken: Boolean = true
    ): List<RadioBrowserStationDto>

    @GET("json/stations/search")
    suspend fun searchStations(
        @Query("name") name: String? = null,
        @Query("language") language: String? = null,
        @Query("country") country: String? = null,
        @Query("tag") tag: String? = null,
        @Query("limit") limit: Int = 40,
        @Query("order") order: String = "votes",
        @Query("reverse") reverse: Boolean = true,
        @Query("hidebroken") hideBroken: Boolean = true,
        @Query("is_https") isHttps: Boolean = true
    ): List<RadioBrowserStationDto>
}

object RadioApiFactory {
    val mirrorBaseUrls = listOf(
        "https://de1.api.radio-browser.info/",
        "https://nl1.api.radio-browser.info/",
        "https://at1.api.radio-browser.info/"
    )

    /**
     * Optional SPKI SHA-256 certificate pin configuration keyed by hostname.
     *
     * Intentionally empty by default because community Radio Browser mirrors
     * (`de1`/`nl1`/`at1.api.radio-browser.info`) rotate short-lived certificates
     * independently. For a dedicated static API host you control, supply at least
     * two SPKI pins (active leaf/intermediate + offline backup key) so rotation
     * does not lock out deployed clients.
     *
     * Example:
     * ```kotlin
     * mapOf(
     *     "api.your-domain.example" to listOf(
     *         "sha256/<PRIMARY_SPKI_BASE64>",
     *         "sha256/<BACKUP_SPKI_BASE64>"
     *     )
     * )
     * ```
     */
    internal val defaultCertificatePins: Map<String, List<String>> = emptyMap()

    internal fun buildCertificatePinner(
        pinsByHost: Map<String, List<String>>
    ): CertificatePinner? {
        if (pinsByHost.isEmpty()) return null
        val builder = CertificatePinner.Builder()
        var added = 0
        pinsByHost.forEach { (host, pins) ->
            val cleanHost = host.trim()
            if (cleanHost.isEmpty()) return@forEach
            pins.map { it.trim() }
                .filter { it.startsWith("sha256/") && it.length > "sha256/".length }
                .forEach { pin ->
                    builder.add(cleanHost, pin)
                    added++
                }
        }
        return if (added > 0) builder.build() else null
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "WorldRadioTranslatorAndroid/1.0")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }

        buildCertificatePinner(defaultCertificatePins)?.let { pinner ->
            builder.certificatePinner(pinner)
        }

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }

        builder.build()
    }

    fun createApi(baseUrl: String): RadioBrowserApi {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RadioBrowserApi::class.java)
    }
}
