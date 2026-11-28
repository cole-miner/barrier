package com.cole.barrier.blocker

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import com.cole.barrier.BarrierApp
import com.cole.barrier.trigger.TriggerActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * The enforcement half of Barrier.
 *
 * Once the user enables "Barrier" under Settings > Accessibility, Android binds
 * this service and keeps it alive. We only subscribe to TYPE_WINDOW_STATE_CHANGED
 * (see res/xml/accessibility_service_config.xml), which fires whenever a new
 * app/screen comes to the foreground. We never read screen content.
 */
class BlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Local copies of the repository state. Accessibility events arrive on the
    // main thread and must be handled fast, so we keep the latest values in
    // memory instead of reading DataStore per event.
    private var blocking = false
    private var blockedPackages: Set<String> = emptySet()

    /**
     * The app the user is actually in, so that raising the barrier can block an
     * app that's ALREADY open (otherwise it'd stay usable until you left it).
     */
    private var foregroundPackage: String? = null

    /** Cache for isActivity(): PackageManager lookups aren't free. */
    private val activityCache = HashMap<ComponentName, Boolean>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        val repo = (application as BarrierApp).repository
        repo.isBlocking.onEach { nowBlocking ->
            val wasBlocking = blocking
            blocking = nowBlocking
            if (nowBlocking && !wasBlocking) blockIfNeeded(foregroundPackage)
        }.launchIn(scope)
        repo.blockedPackages.onEach { blockedPackages = it }.launchIn(scope)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString()

        // Window events also come from keyboards, the notification shade, popups,
        // etc. Only a real Activity tells us which app the user is "in".
        // TriggerActivity (invisible) flashes by during a scan; ignore it so a scan
        // made while inside Instagram still leaves Instagram as the foreground app.
        if (cls != null && cls != TriggerActivity::class.java.name && isActivity(pkg, cls)) {
            foregroundPackage = pkg
        }

        blockIfNeeded(pkg)
    }

    private fun blockIfNeeded(pkg: String?) {
        if (pkg == null || pkg == packageName) return // never block ourselves
        if (blocking && pkg in blockedPackages) showBlockedScreen(pkg)
    }

    private fun isActivity(pkg: String, cls: String): Boolean {
        val component = ComponentName(pkg, cls)
        return activityCache.getOrPut(component) {
            try {
                packageManager.getActivityInfo(component, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false // a View/dialog class, or an app we can't see
            }
        }
    }

    private fun showBlockedScreen(blockedPackage: String) {
        // Accessibility services are allowed to start activities from the
        // background, which ordinary apps can't do on modern Android.
        val intent = Intent(this, BlockedActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockedActivity.EXTRA_PACKAGE, blockedPackage)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {
        // Required override; called if the system wants us to stop feedback. Nothing to do.
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
