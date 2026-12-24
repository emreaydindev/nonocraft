package com.neilb.nonocraft.domain.platform

/**
 * Firebase Analytics and Crashlytics, implemented natively and handed to Koin at startup. It only passes on what the
 * shared layer gives it: whether anything may be sent is decided in `AnalyticsRepository`.
 */
interface AnalyticsSender {
    /**
     * Off: nothing is collected or sent, not even the automatic events, and crash reports kept on the phone
     * are deleted. Off is also the state before the first call.
     */
    fun setEnabled(isEnabled: Boolean)

    /** Forgets this install's random analytics id and what is still waiting to be sent. */
    fun reset()

    /** [params] holds only `String` and `Long` values. */
    fun send(name: String, params: Map<String, Any>)
}

/** Tests, previews and builds without a Firebase file. */
object NoAnalyticsSender : AnalyticsSender {
    override fun setEnabled(isEnabled: Boolean) = Unit
    override fun reset() = Unit
    override fun send(name: String, params: Map<String, Any>) = Unit
}
