package com.benchmon.productivity.gate

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class GateAccessibilityService : AccessibilityService() {
    private var overlayView: View? = null
    private var overlayPackage: String? = null
    private var lastForegroundPackage: String? = null
    private var primaryFailed = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        hideOverlay()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg == lastForegroundPackage) return

        lastForegroundPackage = pkg
        if (pkg in gatedPackages()) {
            showOverlay(pkg)
        } else {
            hideOverlay()
        }
    }

    private fun gatedPackages(): Set<String> = DEMO_GATED_PACKAGES

    private fun showOverlay(pkg: String) {
        hideOverlay()
        if (tryAddOverlay(pkg, OverlayStrategy.choose(primaryFailed = false))) return
        primaryFailed = true
        tryAddOverlay(pkg, OverlayStrategy.choose(primaryFailed = true))
    }

    private fun tryAddOverlay(pkg: String, kind: OverlayKind): Boolean {
        if (kind == OverlayKind.SYSTEM_ALERT && !Settings.canDrawOverlays(this)) return false

        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = buildOverlayView(pkg) { hideOverlay() }
        val params = overlayParams(kind)
        return try {
            windowManager.addView(view, params)
            overlayView = view
            overlayPackage = pkg
            true
        } catch (throwable: Throwable) {
            false
        }
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(view) }
        overlayView = null
        overlayPackage = null
    }

    private fun overlayParams(kind: OverlayKind): WindowManager.LayoutParams {
        val type = when (kind) {
            OverlayKind.ACCESSIBILITY -> WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            OverlayKind.SYSTEM_ALERT -> WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            dimAmount = 0.6f
        }
    }

    private fun buildOverlayView(pkg: String, onDone: () -> Unit): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(240, 24, 24, 24))
            setPadding(48, 96, 48, 48)
        }

        root.addView(
            TextView(this).apply {
                text = "●"
                setTextColor(Color.RED)
                textSize = 18f
                setPadding(4, 4, 4, 4)
            },
        )
        root.addView(
            TextView(this).apply {
                text = "Complete these to unlock:"
                setTextColor(Color.WHITE)
                textSize = 22f
                setPadding(0, 24, 0, 16)
            },
        )
        root.addView(
            TextView(this).apply {
                text = "Gate spike for $pkg\nRequirements arrive in slice 6."
                setTextColor(Color.LTGRAY)
                textSize = 15f
            },
        )
        root.addView(
            Button(this).apply {
                text = "Done"
                setOnClickListener { onDone() }
            },
        )

        return root
    }

    companion object {
        var instance: GateAccessibilityService? = null
            private set

        val DEMO_GATED_PACKAGES: Set<String> = setOf("com.android.settings")

        @Suppress("unused")
        val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
    }
}
