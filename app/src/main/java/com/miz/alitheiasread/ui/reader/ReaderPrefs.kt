package com.miz.alitheiasread.ui.reader

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Reader text settings, kept in SharedPreferences so the DB schema stays frozen. */
object ReaderPrefs {
    private const val PREFS = "reader_prefs"
    private const val KEY_FONT = "font_sp"
    private const val KEY_LINE = "line_height"
    private const val KEY_SERIF = "serif"

    const val MIN_FONT_SP = 14f
    const val MAX_FONT_SP = 30f
    const val MIN_LINE = 1.1f
    const val MAX_LINE = 2.0f

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    var fontSp: Float
        get() = prefs?.getFloat(KEY_FONT, 18f) ?: 18f
        set(value) {
            val v = value.coerceIn(MIN_FONT_SP, MAX_FONT_SP)
            prefs?.edit { putFloat(KEY_FONT, v) }
        }

    var lineHeightMultiplier: Float
        get() = prefs?.getFloat(KEY_LINE, 1.35f) ?: 1.35f
        set(value) {
            val v = value.coerceIn(MIN_LINE, MAX_LINE)
            prefs?.edit { putFloat(KEY_LINE, v) }
        }

    var serif: Boolean
        get() = prefs?.getBoolean(KEY_SERIF, false) ?: false
        set(value) {
            prefs?.edit { putBoolean(KEY_SERIF, value) }
        }
}
