package dev.local.humanclicker.service

import android.accessibilityservice.AccessibilityService
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import dev.local.humanclicker.domain.ClickProfile
import dev.local.humanclicker.domain.ClickScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AutoClickAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engineJob: Job? = null
    private var scheduler: ClickScheduler? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        ClickSession.queuedProfile?.let { p ->
            ClickSession.queuedProfile = null
            startEngine(p)
        }
    }

    override fun onDestroy() {
        stopEngine()
        instance = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopEngine()
    }

    fun startEngine(profile: ClickProfile) {
        stopEngine()
        ClickSession.activeProfile = profile
        scheduler = ClickScheduler(profile).also { it.resetMultiIndex() }
        isRunning = true
        engineJob = scope.launch {
            val sch = scheduler ?: return@launch
            while (isActive) {
                val wait = sch.nextIntervalMs()
                delay(wait)
                if (!isActive) break
                if (!sch.shouldPerformClick()) continue
                val point = sch.nextTapPoint()
                val dur = sch.nextTapDurationMs()
                repeat(sch.burstCount()) {
                    if (!isActive) return@launch
                    performTap(point.x, point.y, dur)
                }
            }
        }
    }

    fun stopEngine() {
        engineJob?.cancel()
        engineJob = null
        scheduler = null
        isRunning = false
    }

    fun toggleEngine(profile: ClickProfile) {
        if (isRunning) stopEngine() else startEngine(profile)
    }

    private suspend fun performTap(x: Float, y: Float, durationMs: Long) {
        val d = durationMs.coerceIn(1L, 2000L)
        suspendCancellableCoroutine { cont ->
            val path = Path().apply {
                moveTo(x, y)
                lineTo(x, y)
            }
            val stroke = android.accessibilityservice.GestureDescription.StrokeDescription(
                path,
                0,
                d,
            )
            val gesture = android.accessibilityservice.GestureDescription.Builder()
                .addStroke(stroke)
                .build()
            dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }

                    override fun onCancelled(gestureDescription: android.accessibilityservice.GestureDescription?) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                },
                null,
            )
        }
    }

    companion object {
        @Volatile
        private var instance: AutoClickAccessibilityService? = null

        fun instanceOrNull(): AutoClickAccessibilityService? = instance

        fun requestStart(profile: ClickProfile) {
            val svc = instance
            if (svc != null) {
                svc.startEngine(profile)
            } else {
                ClickSession.queuedProfile = profile
            }
        }

        fun requestStop() {
            instance?.stopEngine()
        }

        fun requestToggle(profile: ClickProfile) {
            val svc = instance
            if (svc != null) {
                svc.toggleEngine(profile)
            } else {
                ClickSession.queuedProfile = profile
            }
        }
    }
}
