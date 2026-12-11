package com.miz.alitheiasread.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

@Serializable
data class OpenLibraryResponse(
    val docs: List<OpenLibraryDoc> = emptyList()
)

@Serializable
data class OpenLibraryDoc(
    val key: String = "",
    val title: String = "",
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("cover_i") val coverId: Long? = null,
    @SerialName("has_fulltext") val hasFulltext: Boolean = false,
    val ia: List<String> = emptyList(),
    @SerialName("number_of_pages_median") val pagesMedian: Int? = null,
    val isbn: List<String> = emptyList()
) {
    val author: String get() = authorName.firstOrNull() ?: "Unknown"

    val coverUrl: String?
        get() = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }

    val fullTextUrl: String?
        get() = if (hasFulltext) {
            ia.firstOrNull()?.let { "https://archive.org/download/$it/${it}_djvu.txt" }
        } else null
}

interface OpenLibraryService {
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10,
        @Query("fields") fields: String =
            "key,title,author_name,cover_i,has_fulltext,ia,number_of_pages_median,isbn"
    ): OpenLibraryResponse
}

object OpenLibraryClient {
    private val json = Json { ignoreUnknownKeys = true }

    val service: OpenLibraryService by lazy {
        Retrofit.Builder()
            .baseUrl("https://openlibrary.org/")
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenLibraryService::class.java)
    }
}
