package com.neilb.nonocraft.monetization

import android.app.Activity
import android.app.Application
import android.os.Bundle
import java.lang.ref.WeakReference

/** The resumed activity, for SDKs that need one (store sheet, consent form, full-screen ads). */
class CurrentActivity(app: Application) : Application.ActivityLifecycleCallbacks {
    private var ref: WeakReference<Activity>? = null
    private val waiting = mutableListOf<(Activity) -> Unit>()

    val activity: Activity? get() = ref?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    init {
        app.registerActivityLifecycleCallbacks(this)
    }

    /** Runs [block] now, or as soon as an activity is resumed. */
    fun withActivity(block: (Activity) -> Unit) {
        activity?.let(block) ?: waiting.add(block)
    }

    override fun onActivityResumed(activity: Activity) {
        ref = WeakReference(activity)
        if (waiting.isNotEmpty()) {
            val pending = waiting.toList()
            waiting.clear()
            pending.forEach { it(activity) }
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (ref?.get() == null) ref = WeakReference(activity)
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (ref?.get() === activity) ref = null
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
