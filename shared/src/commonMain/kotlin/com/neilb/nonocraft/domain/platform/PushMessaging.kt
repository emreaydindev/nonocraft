package com.neilb.nonocraft.domain.platform

/**
 * The platform's push service (FCM on Android; on iOS once APNs is set up). Shared code asks it for the
 * device token and whether the system lets the app show notifications; the native side asks for the
 * permission itself.
 */
interface PushMessaging {
    /** `android` or `ios`, as `POST /notifications/register` expects. */
    val platform: String

    /** The current device token, or null when push isn't available (no Firebase config, no Play services). */
    suspend fun token(): String?

    /** True when notifications can be shown (Android 13+ permission granted, channel not blocked). */
    fun notificationsAllowed(): Boolean
}

/** Tests, previews and platforms without push. */
object NoPushMessaging : PushMessaging {
    override val platform: String = "android"
    override suspend fun token(): String? = null
    override fun notificationsAllowed(): Boolean = false
}
