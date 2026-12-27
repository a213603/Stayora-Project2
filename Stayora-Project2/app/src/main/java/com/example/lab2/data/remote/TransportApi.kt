
package com.example.lab2.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface TransportApi {

    // GTFS Static: download ZIP containing stops, routes and schedules
    @Streaming
    @GET("gtfs-static/{agency}")
    suspend fun downloadStaticFeed(
        @Path("agency") agency: String,
        @Query("category") category: String? = null
    ): Response<ResponseBody>

    // GTFS Realtime: download binary vehicle position data
    @Streaming
    @GET("gtfs-realtime/vehicle-position/{agency}")
    suspend fun downloadVehiclePositions(
        @Path("agency") agency: String,
        @Query("category") category: String? = null
    ): Response<ResponseBody>
}
