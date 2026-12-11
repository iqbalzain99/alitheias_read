package com.miz.alitheiasread.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Strips spaces/dashes and returns a syntactically valid ISBN-10/13, or null.
 * No checksum validation: Open Library is the authority on whether it exists.
 */
fun normalizeIsbn(input: String): String? {
    val compact = input.filterNot { it == ' ' || it == '-' }
    val valid = when (compact.length) {
        10 -> compact.dropLast(1).all(Char::isDigit) &&
            (compact.last().isDigit() || compact.last().uppercaseChar() == 'X')
        13 -> compact.all(Char::isDigit)
        else -> false
    }
    return if (valid) compact.uppercase() else null
}

/** ISBN input becomes an exact-edition search; anything else stays free text. */
fun searchQuery(input: String): String =
    normalizeIsbn(input)?.let { "isbn:$it" } ?: input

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
    @SerialName("ebook_access") val ebookAccess: String? = null,
    val ia: List<String> = emptyList(),
    @SerialName("number_of_pages_median") val pagesMedian: Int? = null,
    val isbn: List<String> = emptyList()
) {
    val author: String get() = authorName.firstOrNull() ?: "Unknown"

    val coverUrl: String?
        get() = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }

    /**
     * "has_fulltext" only means the text exists in the lending library, where
     * archive.org answers 401/403. Only a public scan can actually be read here.
     */
    val readable: Boolean get() = ebookAccess == "public" && hasFulltext

    val fullTextUrl: String?
        get() = if (readable) {
            ia.firstOrNull()?.let { "https://archive.org/download/$it/${it}_djvu.txt" }
        } else null

    /** "ISBN · 412 pages · Readable" summary for result rows; null when nothing is known. */
    val editionLine: String?
        get() = listOfNotNull(
            isbn.firstOrNull { it.isNotBlank() },
            pagesMedian?.takeIf { it > 0 }?.let { "$it pages" },
            if (readable) "Readable" else null
        ).joinToString(" · ").ifBlank { null }
}

interface OpenLibraryService {
    @GET("search.json")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int = 10,
        @Query("fields") fields: String =
            "key,title,author_name,cover_i,has_fulltext,ebook_access,ia,number_of_pages_median,isbn"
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
