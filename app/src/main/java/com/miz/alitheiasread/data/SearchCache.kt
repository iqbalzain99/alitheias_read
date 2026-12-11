package com.miz.alitheiasread.data

import com.miz.alitheiasread.network.OpenLibraryDoc

/**
 * Session cache of Open Library searches: the API is the slow, rate-limited part
 * and repeat queries are common, so an identical query only costs one request.
 * JVM-pure on purpose so it can be unit tested without Android.
 */
object SearchCache {
    private const val MAX = 32

    // accessOrder = true, so the eldest key is the least recently used one.
    private val entries = LinkedHashMap<String, List<OpenLibraryDoc>>(16, 0.75f, true)
    private var lastQuery: String? = null
    private var lastResults: List<OpenLibraryDoc> = emptyList()

    fun get(query: String): List<OpenLibraryDoc>? = entries[query]

    fun put(query: String, results: List<OpenLibraryDoc>) {
        entries[query] = results
        if (entries.size > MAX) entries.remove(entries.keys.first())
        rememberLast(query, results)
    }

    /** Remembers the raw query the user typed, so the Search tab can restore it. */
    fun rememberLast(query: String, results: List<OpenLibraryDoc>) {
        lastQuery = query
        lastResults = results
    }

    fun last(): Pair<String, List<OpenLibraryDoc>>? = lastQuery?.let { it to lastResults }

    fun clear() {
        entries.clear()
        lastQuery = null
        lastResults = emptyList()
    }
}
