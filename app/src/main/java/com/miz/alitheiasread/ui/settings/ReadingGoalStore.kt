package com.miz.alitheiasread.ui.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Yearly reading goal, kept out of the frozen DB schema. */
object ReadingGoalStore {
    private const val PREFS = "settings"
    private const val KEY_GOAL = "reading_goal"

    private val _goal = MutableStateFlow(0)
    val goal: StateFlow<Int> = _goal

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            _goal.value = prefs!!.getInt(KEY_GOAL, 0).coerceAtLeast(0)
        }
    }

    fun set(goal: Int) {
        val value = goal.coerceIn(0, 999)
        _goal.value = value
        prefs?.edit { putInt(KEY_GOAL, value) }
    }
}
