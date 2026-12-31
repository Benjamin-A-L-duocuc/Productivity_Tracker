package com.benchmon.productivity.gate

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.benchmon.productivity.ProductivityApp
import com.benchmon.productivity.data.GateRepository
import com.benchmon.productivity.domain.GateEvaluation
import com.benchmon.productivity.domain.GateRequirementView
import com.benchmon.productivity.domain.GateSession
import com.benchmon.productivity.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class GateAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var relockRunnable: Runnable? = null

    private var overlayView: View? = null
    private var overlayPackage: String? = null
    private var overlayRuleId: Long? = null
    private var overlayBypassRemaining = 0
    private var bypassAttemptInFlight = false
    private var lastForegroundPackage: String? = null
    private var currentPackage: String? = null
    private var primaryFailed = false
    private val bypassSession = BypassSession()
    private var imePackages: Set<String> = emptySet()
    private lateinit var repository: GateRepository

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        imePackages = loadImePackages()
        repository = (application as ProductivityApp).gateRepository
    }

    override fun onDestroy() {
        scope.cancel()
        cancelRelock()
        hideOverlay()
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == SYSTEM_UI_PACKAGE || isImePackage(pkg)) return

        if (pkg == packageName) {
            if (event.className?.toString() == MainActivity::class.java.name) {
                currentPackage = pkg
                lastForegroundPackage = pkg
                hideOverlay()
            }
            return
        }
        currentPackage = pkg
        if (pkg == lastForegroundPackage) return
        lastForegroundPackage = pkg
        if (!::repository.isInitialized) return

        scope.launch { handlePackage(pkg) }
    }

    private suspend fun handlePackage(pkg: String) {
        if (currentPackage != pkg) return
        val rule = repository.ruleForPackage(pkg)
        if (currentPackage != pkg) return
        if (rule == null || !rule.enabled) {
            hideOverlay()
            return
        }
        val now = System.currentTimeMillis()
        bypassSession.expiryAt(pkg, now)?.let { expiry ->
            hideOverlay()
            scheduleRelock(pkg, expiry)
            return
        }
        val session = repository.ensureSession(rule.id) ?: return
        if (currentPackage != pkg) return

        if (session.unlocked) {
            hideOverlay()
            val expiry = session.expiryAt
            if (expiry != null) {
                scheduleRelock(pkg, expiry)
            } else {
                cancelRelock()
            }
        } else {
            cancelRelock()
            showOverlay(session, rule.id)
        }
    }

    private fun scheduleRelock(pkg: String, expiryAt: Long) {
        cancelRelock()
        val delay = expiryAt - System.currentTimeMillis()
        if (delay <= 0L) return
        val runnable = Runnable {
            relockRunnable = null
            if (currentPackage == pkg) {
                scope.launch { handlePackage(pkg) }
            }
        }
        relockRunnable = runnable
        handler.postDelayed(runnable, delay)
    }

    private fun cancelRelock() {
        relockRunnable?.let { handler.removeCallbacks(it) }
        relockRunnable = null
    }

    private fun showOverlay(session: GateSession, ruleId: Long) {
        hideOverlay()
        bypassTaps.reset()
        overlayBypassRemaining = session.bypassAttemptsRemaining
        if (tryAddOverlay(session, ruleId, OverlayStrategy.choose(primaryFailed = false))) return
        primaryFailed = true
        tryAddOverlay(session, ruleId, OverlayStrategy.choose(primaryFailed = true))
    }

    private fun tryAddOverlay(session: GateSession, ruleId: Long, kind: OverlayKind): Boolean {
        if (kind == OverlayKind.SYSTEM_ALERT && !Settings.canDrawOverlays(this)) return false

        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = buildOverlayView(session, ruleId)
        val params = overlayParams(kind)
        return try {
            windowManager.addView(view, params)
            overlayView = view
            overlayPackage = session.evaluation.appPackage
            overlayRuleId = ruleId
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
        overlayRuleId = null
        overlayBypassRemaining = 0
        bypassTaps.reset()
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

    private fun buildOverlayView(session: GateSession, ruleId: Long): View {
        val evaluation = session.evaluation
        val root = FrameLayout(this)

        root.addView(
            TextView(this).apply {
                text = "●"
                setTextColor(Color.RED)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                gravity = Gravity.CENTER
                setOnClickListener { registerBypassTap(ruleId) }
            },
            FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP or Gravity.START).apply {
                leftMargin = dp(8)
                topMargin = dp(8)
            },
        )

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(20), dp(24), dp(20))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.rgb(28, 28, 30))
            }
        }

        card.addView(
            textView(
                text = evaluation.appLabel,
                sizeSp = 13f,
                color = Color.LTGRAY,
            ),
        )
        card.addView(
            textView(
                text = "Complete these to unlock:",
                sizeSp = 22f,
                color = Color.WHITE,
                bold = true,
                topPaddingDp = 6,
            ),
        )

        if (evaluation.requirements.isEmpty()) {
            card.addView(
                textView(
                    text = "No requirements are configured for this app.",
                    sizeSp = 15f,
                    color = Color.LTGRAY,
                    topPaddingDp = 8,
                ),
            )
        } else {
            evaluation.requirements.forEach { requirement ->
                card.addView(requirementRow(requirement))
            }
        }

        if (session.lockedForDay && evaluation.allSatisfied) {
            card.addView(
                textView(
                    text = "Requirements are met, but this app re-locked until tomorrow.",
                    sizeSp = 14f,
                    color = Color.LTGRAY,
                    topPaddingDp = 8,
                    italic = true,
                ),
            )
        }

        val remaining = session.bypassAttemptsRemaining
        card.addView(
            textView(
                text = if (remaining <= 0) {
                    "Emergency bypass: no attempts left today"
                } else {
                    "Emergency bypass: $remaining of ${session.bypassAttemptsLimit} attempts left today"
                },
                sizeSp = 13f,
                color = if (remaining <= 0) Color.rgb(230, 110, 110) else Color.rgb(230, 180, 100),
                topPaddingDp = 12,
            ),
        )

        val message = session.message
        if (!message.isNullOrBlank()) {
            card.addView(
                textView(
                    text = message,
                    sizeSp = 15f,
                    color = Color.LTGRAY,
                    topPaddingDp = 12,
                    italic = true,
                ),
            )
        }

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(
            actionButton(
                text = "Go home",
                color = Color.rgb(58, 58, 64),
                onClick = { goHome() },
            ),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { rightMargin = dp(10) },
        )
        actions.addView(
            actionButton(
                text = "Check again",
                color = Color.rgb(94, 72, 158),
                onClick = {
                    val pkg = overlayPackage ?: currentPackage ?: return@actionButton
                    hideOverlay()
                    scope.launch { handlePackage(pkg) }
                },
            ),
        )
        card.addView(
            actions,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) },
        )

        root.addView(
            card,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ).apply {
                leftMargin = dp(18)
                rightMargin = dp(18)
            },
        )

        return root
    }

    private fun requirementRow(requirement: GateRequirementView): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(4))
            setOnClickListener { openTab(tabFor(requirement.sourceType)) }
        }
        row.addView(
            textView(
                text = (if (requirement.satisfied) "✓ " else "○ ") + requirement.label,
                sizeSp = 17f,
                color = if (requirement.satisfied) Color.rgb(120, 200, 140) else Color.WHITE,
                bold = true,
            ),
        )
        row.addView(
            textView(
                text = requirement.detail,
                sizeSp = 12f,
                color = Color.GRAY,
            ),
        )
        return row
    }

    private fun tabFor(sourceType: String): Int = when (sourceType) {
        "habit", "routine", "section" -> 3
        else -> 2
    }

    private fun openTab(tab: Int) {
        hideOverlay()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(MainActivity.EXTRA_TAB, tab)
        }
        startActivity(intent)
    }

    private fun goHome() {
        hideOverlay()
        cancelRelock()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun actionButton(text: String, color: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(color)
            }
            setOnClickListener { onClick() }
        }

    private var bypassTaps = BypassTapTracker()

    private fun registerBypassTap(ruleId: Long) {
        if (bypassAttemptInFlight) return
        if (overlayBypassRemaining <= 0) return
        if (!bypassTaps.tap(SystemClock.elapsedRealtime())) return

        val pkg = overlayPackage ?: currentPackage ?: return
        bypassAttemptInFlight = true
        scope.launch {
            val expiry = runCatching { repository.logBypass(ruleId) }.getOrNull()
            bypassAttemptInFlight = false
            if (expiry != null && expiry > System.currentTimeMillis()) {
                bypassSession.mark(pkg, expiry)
                if (currentPackage == pkg) {
                    hideOverlay()
                    cancelRelock()
                    scheduleRelock(pkg, expiry)
                }
            } else if (currentPackage == pkg) {
                hideOverlay()
                handlePackage(pkg)
            }
        }
    }

    private fun loadImePackages(): Set<String> {
        val manager = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        return manager?.enabledInputMethodList
            ?.mapNotNull { it.packageName }
            ?.toSet()
            .orEmpty()
    }

    private fun isImePackage(pkg: String): Boolean {
        if (pkg in imePackages) return true
        val refreshed = loadImePackages()
        if (refreshed != imePackages) imePackages = refreshed
        return pkg in imePackages
    }

    private fun textView(
        text: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false,
        italic: Boolean = false,
        topPaddingDp: Int = 0,
    ): TextView = TextView(this).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (italic) setTypeface(typeface, Typeface.ITALIC)
        setPadding(0, dp(topPaddingDp), 0, 0)
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

        var instance: GateAccessibilityService? = null
            private set
    }
}
