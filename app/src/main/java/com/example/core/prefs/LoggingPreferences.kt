package com.example.core.prefs

import android.content.Context

/**
 * Lightweight device-local preferences for the active workout logging experience.
 * Lets athletes opt in or out of session clocks and automatic rest countdown timers.
 */
object LoggingPreferences {
    private const val PREFS_NAME = "training_logging_prefs"
    private const val KEY_TIMER_PREF_ANSWERED = "timer_pref_answered"
    private const val KEY_TIMER_ENABLED = "timer_enabled"

    fun hasAnsweredTimerPreference(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TIMER_PREF_ANSWERED, false)
    }

    fun isLoggingTimerEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TIMER_ENABLED, true)
    }

    fun setLoggingTimerPreference(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TIMER_PREF_ANSWERED, true)
            .putBoolean(KEY_TIMER_ENABLED, enabled)
            .apply()
    }

    fun resetForTest(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
