package com.neilb.nonocraft.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.neilb.nonocraft.domain.platform.AnalyticsSender

/** Firebase Analytics behind the shared [AnalyticsSender]. Silent when the build has no `google-services.json`. */
class FirebaseAnalyticsSender(context: Context) : AnalyticsSender {
    private val firebase: FirebaseAnalytics? =
        if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseAnalytics.getInstance(context)

    override fun setEnabled(isEnabled: Boolean) {
        firebase?.setAnalyticsCollectionEnabled(isEnabled)
    }

    override fun reset() {
        firebase?.resetAnalyticsData()
    }

    override fun send(name: String, params: Map<String, Any>) {
        val bundle = Bundle()
        for ((key, value) in params) if (value is Long) bundle.putLong(key, value) else bundle.putString(key, value.toString())
        firebase?.logEvent(name, bundle)
    }
}
