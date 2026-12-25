package com.ab.fakecall

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

// catches volume up while the screen is on, including the lock screen
class KeyService : AccessibilityService() {
    private var taken = false

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (CallActivity.ringing || event.keyCode != KeyEvent.KEYCODE_VOLUME_UP) return false
        if (event.action == KeyEvent.ACTION_DOWN) {
            val trigger = TriggerService.instance
            if (event.repeatCount == 0) taken = trigger != null
            if (taken) trigger?.key(1)
        } else if (taken) {
            TriggerService.instance?.key(0)
        }
        return taken
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
