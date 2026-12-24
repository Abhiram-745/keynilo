package app.safetykeyboard.detect

/**
 * Links the two halves of the app. The listener records that a risky message arrived, and the keyboard
 * reads it when the user is about to reply in the same app. Kept in memory only, for half an hour.
 */
object RiskStore {
    /** Test messages sent with adb come from this "app". It has no text box, so they count for every app. */
    const val TEST_APP = "com.android.shell"

    /** [alertId] is the saved alert that "See why" opens. */
    data class Risk(val verdict: Verdict, val from: String, val alertId: String, val time: Long)

    private const val KEEP_MS = 30 * 60_000L
    private val risks = HashMap<String, Risk>()

    @Synchronized
    fun put(app: String, risk: Risk) {
        risks[app] = risk
    }

    /** The latest unhandled risk in this app, or null. */
    @Synchronized
    fun get(app: String, now: Long = System.currentTimeMillis()): Risk? {
        risks.values.removeAll { now - it.time > KEEP_MS }
        return risks[app] ?: risks[TEST_APP]   // only debug builds can watch the test app
    }

    @Synchronized
    fun clearAll() = risks.clear()

    /** This one alert has been dealt with. A newer one from the same app still counts. */
    @Synchronized
    fun settle(alertId: String) {
        risks.values.removeAll { it.alertId == alertId }
    }

    /** The user has seen the warning, so do not show it again. */
    @Synchronized
    fun clear(app: String) {
        risks.remove(app)
        risks.remove(TEST_APP)
    }
}
