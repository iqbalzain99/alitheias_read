package com.miz.alitheiasread.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Books whose cover lookup already ran and found nothing, so a dead lookup is
 * not retried on every launch. Kept out of the frozen DB schema.
 */
object CoverLookupStore {
    private const val PREFS = "settings"
    private const val KEY_DONE = "cover_lookup_done"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    fun wasLookedUp(bookId: Long): Boolean =
        prefs?.getStringSet(KEY_DONE, emptySet())?.contains(bookId.toString()) == true

    fun markLookedUp(bookId: Long) {
        val current = prefs ?: return
        // getStringSet returns the live set; `+` copies before we mutate.
        current.edit { putStringSet(KEY_DONE, current.getStringSet(KEY_DONE, emptySet()).orEmpty() + bookId.toString()) }
    }
}
