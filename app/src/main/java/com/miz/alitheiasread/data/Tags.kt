package com.miz.alitheiasread.data

// ponytail: comma-separated string instead of a join table; fine for a personal
// library, revisit if tags need counts or renames across thousands of books.
fun parseTags(raw: String): List<String> =
    raw.split(',')
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .distinct()

fun normalizeTags(raw: String): String = parseTags(raw).joinToString(",")
