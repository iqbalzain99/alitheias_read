package com.miz.alitheiasread.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GutenbergResponse(
    val count: Int = 0,
    val results: List<GutenbergBook> = emptyList()
)

@Serializable
data class GutenbergBook(
    val id: Long = 0,
    val title: String = "",
    val authors: List<GutenbergAuthor> = emptyList(),
    val formats: Map<String, String> = emptyMap()
) {
    val authorName: String
        get() = authors.firstOrNull()?.name ?: "Unknown"

    val plainTextUrl: String?
        get() {
            val text = formats.entries.filter { it.key.startsWith("text/plain") }
            return text.firstOrNull { it.value.startsWith("https://") }?.value
                ?: text.firstOrNull()?.value
        }

    val coverImageUrl: String?
        get() = formats.entries
            .firstOrNull { it.key.startsWith("image/jpeg") }
            ?.value
}

@Serializable
data class GutenbergAuthor(
    val name: String = "",
    @SerialName("birth_year") val birthYear: Int? = null,
    @SerialName("death_year") val deathYear: Int? = null
)
