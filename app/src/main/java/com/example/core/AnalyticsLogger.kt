package com.example.core

import android.util.Log

object AnalyticsEvents {
    const val ONBOARDING_COMPLETED = "onboarding_completed"
    const val DEMO_LOADED = "demo_loaded"
    const val TRADE_ADDED = "trade_added"
    const val TRADE_CLOSED = "trade_closed"
    const val IMPORT_STARTED = "import_started"
    const val IMPORT_SUCCEEDED = "import_succeeded"
    const val IMPORT_FAILED = "import_failed"
    const val PAYWALL_VIEWED = "paywall_viewed"
    const val TRIAL_STARTED = "trial_started"
    const val SUBSCRIPTION_STARTED = "subscription_started"
    const val SUBSCRIPTION_CANCELLED = "subscription_cancelled"
    const val REPORT_EXPORTED = "report_exported"
    const val STATS_CARD_SHARED = "stats_card_shared"
    const val LESSON_OPENED = "lesson_opened"
    const val LESSON_COMPLETED = "lesson_completed"
    const val QUIZ_COMPLETED = "quiz_completed"
}

class AnalyticsLogger {
    private val _recentEvents = mutableListOf<String>()
    val recentEvents: List<String> get() = _recentEvents

    fun logEvent(enabled: Boolean, eventName: String, trigger: String? = null) {
        if (!enabled) return
        val line = if (trigger != null) "$eventName ($trigger)" else eventName
        _recentEvents.add(0, line)
        if (_recentEvents.size > 100) _recentEvents.removeAt(_recentEvents.lastIndex)
        Log.d("TracerAnalytics", line)
    }
}
