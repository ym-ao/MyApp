package com.example.myapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Lets Termux drive the clicker. From Termux:
 *   am broadcast -n com.example.myapp/.TermuxReceiver -a com.example.myapp.CMD --es token TOKEN --es cmd "run dash"
 * Commands: run NAME (a function) | list (the current steps) | tap X Y [MS] | set NAME VALUE | stop
 * The token is shown in Builder > Values & Functions; without it nothing happens.
 */
class TermuxReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getStringExtra("token") != token(context)) return
        val s = AutomationService.instance ?: return
        val p = (intent.getStringExtra("cmd") ?: return).trim().split(" ", limit = 3)
        when (p[0]) {
            "run" -> s.mainHandler.post { s.runFunctionNow(p.getOrElse(1) { "" }) }
            "agent" -> s.mainHandler.post { s.startAgent() }
            "list" -> s.mainHandler.post { s.runFunctionNow("@list") }
            "tap" -> s.tap(p[1].toFloat(), p[2].substringBefore(" ").toFloat(), p[2].substringAfter(" ", "50").toLong())
            "set" -> context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE).edit()
                .putString(p[1], p.getOrElse(2) { "" }).apply()
            "stop" -> { s.stopRequested = true; clearQueue() }
        }
    }

    companion object {
        fun token(c: Context): String {
            val prefs = c.getSharedPreferences("myapp_termux", Context.MODE_PRIVATE)
            return prefs.getString("token", null) ?: java.util.UUID.randomUUID().toString().take(8)
                .also { prefs.edit().putString("token", it).apply() }
        }
    }
}
