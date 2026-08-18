package com.miz.alitheiasread.network

import retrofit2.http.GET
import retrofit2.http.Query

interface GutendexService {
    @GET("books")
    suspend fun search(@Query("search") query: String): GutenbergResponse
}
