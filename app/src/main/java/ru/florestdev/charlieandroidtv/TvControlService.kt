package ru.florestdev.charlieandroidtv

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class TvControlService : AccessibilityService() {

    override fun onServiceConnected() { instance = this; Log.i(TAG, "connected") }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun sendKey(keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
            KeyEvent.KEYCODE_BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            KeyEvent.KEYCODE_MENU -> swipe(0.5f, 0.05f, 0.5f, 0.5f)
            KeyEvent.KEYCODE_DPAD_UP -> swipe(0.5f, 0.6f, 0.5f, 0.3f)
            KeyEvent.KEYCODE_DPAD_DOWN -> swipe(0.5f, 0.4f, 0.5f, 0.7f)
            KeyEvent.KEYCODE_DPAD_LEFT -> swipe(0.6f, 0.5f, 0.3f, 0.5f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> swipe(0.4f, 0.5f, 0.7f, 0.5f)
            KeyEvent.KEYCODE_DPAD_CENTER -> tap(0.5f, 0.5f)
            else -> Log.w(TAG, "unsupported key=$keyCode")
        }
    }

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 50)).build(),
            null, null
        )
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 200)).build(),
            null, null
        )
    }

    companion object {
        private const val TAG = "TvControlService"
        @Volatile var instance: TvControlService? = null
            private set
    }
}