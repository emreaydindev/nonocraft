package com.neilb.nonocraft.push

import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.neilb.nonocraft.MainActivity
import com.neilb.nonocraft.R
import com.neilb.nonocraft.common.AppScope
import com.neilb.nonocraft.data.session.SessionManager
import com.neilb.nonocraft.domain.use_case.notification.SyncPushToken
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * New tokens go to the server for the signed-in account. In the background FCM shows notification
 * messages itself; in the foreground they arrive here and are shown the same way.
 */
class NonocraftMessagingService : FirebaseMessagingService() {
    private val syncPushToken: SyncPushToken by inject()
    private val sessionManager: SessionManager by inject()
    private val appScope: AppScope by inject()

    override fun onNewToken(token: String) {
        appScope.scope.launch { syncPushToken(sessionManager.userProfile.value?.id) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        val open = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            message.data["link"]?.let { data = android.net.Uri.parse(it) }
        }
        val pending = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val built = NotificationCompat.Builder(this, notification.channelId ?: AndroidPushMessaging.DAILY_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setContentTitle(notification.title)
            .setContentText(notification.body)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(message.messageId?.hashCode() ?: 0, built)
        } catch (_: SecurityException) {
            // Permission revoked between the check and now.
        }
    }
}
