package com.example.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface CentralServerApi {
    @GET("api/health")
    suspend fun getHealth(): Response<HealthResponseDto>

    @POST("api/transactions")
    suspend fun postTransaction(@Body payload: TransactionPayloadDto): Response<BatchUploadResponseDto>

    @POST("api/transactions/batch")
    suspend fun postBatch(@Body request: BatchUploadRequestDto): Response<BatchUploadResponseDto>

    @GET("api/transactions")
    suspend fun getTransactions(
        @Query("station_code") stationCode: String? = null
    ): Response<TransactionListResponseDto>

    @GET("api/summary")
    suspend fun getSummary(): Response<SummaryResponseDto>
}
