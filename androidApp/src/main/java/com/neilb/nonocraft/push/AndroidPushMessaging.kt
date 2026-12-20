package com.neilb.nonocraft.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.neilb.nonocraft.R
import com.neilb.nonocraft.domain.platform.PushMessaging
import kotlinx.coroutines.tasks.await

/** FCM behind the shared [PushMessaging]. Off when the build has no `google-services.json`. */
class AndroidPushMessaging(private val context: Context) : PushMessaging {
    override val platform: String = "android"

    private val available: Boolean
        get() = FirebaseApp.getApps(context).isNotEmpty()

    override suspend fun token(): String? {
        if (!available) return null
        return try {
            FirebaseMessaging.getInstance().token.await()
        } catch (e: Exception) {
            // No Play services, offline on first launch, or the Firebase config doesn't match.
            Log.w(TAG, "FCM token: ${e.message}")
            null
        }
    }

    override fun notificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    companion object {
        private const val TAG = "Push"

        /** The channel the server names for the daily reminder (`fcm.ts`: `channel_id: daily_reminder`). */
        const val DAILY_CHANNEL = "daily_reminder"

        fun createChannels(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val channel = NotificationChannel(
                DAILY_CHANNEL,
                context.getString(R.string.push_channel_daily),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.push_channel_daily_description) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
