package com.miz.alitheiasread.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object GutendexClient {
    private val json = Json { ignoreUnknownKeys = true }

    val service: GutendexService by lazy {
        Retrofit.Builder()
            .baseUrl("https://gutendex.com/")
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GutendexService::class.java)
    }
}
