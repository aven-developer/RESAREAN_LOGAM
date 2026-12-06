package com.scrapmetal.pro.data.remote.api

import com.scrapmetal.pro.data.remote.dto.PriceUpdateDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit API Service untuk harga referensi besi tua dari server
 */
interface ScrapMetalApiService {

    /**
     * Ambil harga referensi terkini semua jenis logam
     */
    @GET("prices/current")
    suspend fun getCurrentPrices(): List<PriceUpdateDto>

    /**
     * Harga historis untuk chart
     */
    @GET("prices/history/{category}")
    suspend fun getPriceHistory(
        @Path("category") category: String,
        @Query("days") days: Int = 30
    ): List<PriceUpdateDto>

    /**
     * Laporan ringkasan dari server
     */
    @GET("reports/summary")
    suspend fun getReportSummary(
        @Query("warehouseId") warehouseId: String,
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): Map<String, Double>
}
