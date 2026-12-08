package org.smartiscan.calculator

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process

/**
 * The calculator over the lock screen (A11 SecureCalculator): started by the lock screen shortcut with
 * CALLER=KEYGUARD or PANEL_LOCK. It closes, and ends the process so nothing stays in memory, when the
 * screen turns off. A11 listened to a Smartisan broadcast for going to sleep; the public
 * ACTION_SCREEN_OFF is used here.
 */
class SecureCalculator : Calculator() {
    private var overLock = false
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
            Handler(Looper.getMainLooper()).post { Process.killProcess(Process.myPid()) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val caller = intent.getStringExtra("CALLER")
        overLock = caller == "KEYGUARD" || caller == "PANEL_LOCK"
        if (overLock) {
            setShowWhenLocked(true)
            registerReceiver(receiver, IntentFilter(Intent.ACTION_SCREEN_OFF), RECEIVER_NOT_EXPORTED)
            registered = true
        }
    }

    override fun onStart() {
        super.onStart()
        val km = getSystemService(KeyguardManager::class.java)
        // unlocked meanwhile: behave as the normal calculator
        if (overLock && km != null && !km.isKeyguardLocked) {
            overLock = false
            setShowWhenLocked(false)
            unregister()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregister()
    }

    override fun finish() {
        super.finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }

    private fun unregister() {
        if (registered) {
            unregisterReceiver(receiver)
            registered = false
        }
    }
}
