package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.DataStoreSettingsRepository
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

interface CentralServerApiProvider {
    fun getApi(baseUrl: String): CentralServerApi
}

class RetrofitCentralServerApiProvider(
    private val moshi: Moshi = Moshi.Builder().build()
) : CentralServerApiProvider {

    private val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
        if (BuildConfig.DEBUG) {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logger)
        }
        builder.build()
    }

    @Volatile
    private var cachedUrl: String? = null
    @Volatile
    private var cachedApi: CentralServerApi? = null

    override fun getApi(baseUrl: String): CentralServerApi {
        val normalized = DataStoreSettingsRepository.normalizeServerUrl(baseUrl)
        val existing = cachedApi
        if (existing != null && cachedUrl == normalized) {
            return existing
        }
        synchronized(this) {
            val doubleCheck = cachedApi
            if (doubleCheck != null && cachedUrl == normalized) {
                return doubleCheck
            }
            val api = Retrofit.Builder()
                .baseUrl(normalized)
                .client(okHttpClient)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(CentralServerApi::class.java)
            cachedUrl = normalized
            cachedApi = api
            return api
        }
    }
}
