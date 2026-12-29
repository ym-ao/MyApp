package com.example.myapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import org.json.JSONObject
import java.security.MessageDigest

/** Authenticated, versioned Termux <-> MyApp command bridge. */
class TermuxReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val supplied = intent.getStringExtra("token").orEmpty()
        if (!constantTimeEquals(supplied, token(context))) {
            respond(JSONObject().put("ok", false).put("error", "unauthorized").put("protocol", PROTOCOL))
            return
        }
        val raw = intent.getStringExtra("cmd").orEmpty().trim()
        if (raw.isEmpty()) {
            respond(error("missing_command")); return
        }
        val p = raw.split(Regex("\\s+"), limit = 6)
        val service = AutomationService.instance
        try {
            when (p[0].lowercase()) {
                "ping" -> respond(JSONObject().put("ok", true).put("protocol", PROTOCOL)
                    .put("service_available", service != null).put("app", "MyApp"))
                "get" -> {
                    val key = p.getOrNull(1).orEmpty()
                    if (!validKey(key)) return respond(error("invalid_key"))
                    val prefs = context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
                    respond(JSONObject().put("ok", true).put("key", key).put("value", prefs.getString(key, "").orEmpty().take(MAX_VALUE_CHARS)))
                }
                "getall" -> {
                    val all = JSONObject()
                    val entries = context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE).all.entries.sortedBy { it.key }
                    entries.take(100).forEach { (k, v) -> all.put(k, (v?.toString() ?: "").take(2_000)) }
                    respond(JSONObject().put("ok", true).put("values", all).put("truncated", entries.size > 100))
                }
                "set" -> {
                    val key = p.getOrNull(1).orEmpty()
                    if (!validKey(key) || p.size < 3) return respond(error("usage: set NAME VALUE"))
                    val value = p[2].take(MAX_VALUE_CHARS)
                    context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE).edit().putString(key, value).apply()
                    respond(JSONObject().put("ok", true).put("key", key).put("value", value))
                }
                "steps" -> {
                    val id = com.example.myapp.storage.LoadoutStore.activeId(context)
                    val data = com.example.myapp.storage.ActionStore.load(context, id)
                    val rows = org.json.JSONArray()
                    data.actions.forEachIndexed { i, a ->
                        if (i < 200) rows.put(JSONObject().put("index", i + 1).put("type", a.type.name)
                            .put("x1", a.x1).put("y1", a.y1).put("x2", a.x2).put("y2", a.y2)
                            .put("repeat", a.repeat).put("target", a.target.take(500)).put("wait_min_ms", a.waitMin))
                    }
                    respond(JSONObject().put("ok", true).put("loadout", id).put("count", data.actions.size)
                        .put("steps", rows).put("truncated", data.actions.size > 200))
                }
                "list" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    if (s.isBusy() || clickerBusy || s.timerRunning) return respond(error("busy"))
                    s.mainHandler.post { s.runBridgeJob("@list", "") }
                    respond(JSONObject().put("ok", true).put("accepted", true).put("name", "@list"))
                }
                "run" -> {
                    val name = p.getOrNull(1).orEmpty()
                    if (name.isBlank()) return respond(error("usage: run FUNCTION|@list"))
                    val resultKey = p.getOrNull(2)?.takeIf { it.isNotBlank() } ?: ""
                    if (resultKey.isNotEmpty() && !validKey(resultKey)) return respond(error("invalid_result_key"))
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    if (s.isBusy() || clickerBusy || s.timerRunning) return respond(error("busy"))
                    s.mainHandler.post {
                        val started = s.runBridgeJob(name, resultKey)
                        if (!started && resultKey.isNotEmpty()) context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
                            .edit().putString(resultKey, "busy").apply()
                    }
                    respond(JSONObject().put("ok", true).put("accepted", true).put("name", name).put("result_key", resultKey))
                }
                "agent" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    s.mainHandler.post { s.startAgent() }
                    respond(JSONObject().put("ok", true).put("accepted", true))
                }
                "tap" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    val x = p.getOrNull(1)?.toFloatOrNull() ?: return respond(error("usage: tap X Y [DURATION_MS]"))
                    val y = p.getOrNull(2)?.toFloatOrNull() ?: return respond(error("usage: tap X Y [DURATION_MS]"))
                    val duration = p.getOrNull(3)?.toLongOrNull()?.coerceIn(1L, 10_000L) ?: 50L
                    s.mainHandler.post { s.tap(x, y, duration) }
                    respond(JSONObject().put("ok", true).put("accepted", true).put("x", x).put("y", y).put("duration_ms", duration))
                }
                "hold" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    val x = p.getOrNull(1)?.toFloatOrNull() ?: return respond(error("usage: hold X Y DURATION_MS"))
                    val y = p.getOrNull(2)?.toFloatOrNull() ?: return respond(error("usage: hold X Y DURATION_MS"))
                    val duration = p.getOrNull(3)?.toLongOrNull()?.coerceIn(1L, 60_000L)
                        ?: return respond(error("usage: hold X Y DURATION_MS"))
                    s.mainHandler.post { s.tap(x, y, duration) }
                    respond(JSONObject().put("ok", true).put("accepted", true).put("duration_ms", duration))
                }
                "swipe", "drag" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    val x1 = p.getOrNull(1)?.toFloatOrNull() ?: return respond(error("usage: swipe X1 Y1 X2 Y2 [DURATION_MS]"))
                    val y1 = p.getOrNull(2)?.toFloatOrNull() ?: return respond(error("usage: swipe X1 Y1 X2 Y2 [DURATION_MS]"))
                    val x2 = p.getOrNull(3)?.toFloatOrNull() ?: return respond(error("usage: swipe X1 Y1 X2 Y2 [DURATION_MS]"))
                    val y2 = p.getOrNull(4)?.toFloatOrNull() ?: return respond(error("usage: swipe X1 Y1 X2 Y2 [DURATION_MS]"))
                    val duration = p.getOrNull(5)?.toLongOrNull()?.coerceIn(1L, 60_000L) ?: 350L
                    s.mainHandler.post { s.drag(x1, y1, x2, y2, duration) }
                    respond(JSONObject().put("ok", true).put("accepted", true).put("duration_ms", duration))
                }
                "pause" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    s.mainHandler.post { if (s.isBusy() || clickerBusy || s.timerRunning) s.paused = true }
                    respond(JSONObject().put("ok", true).put("accepted", true))
                }
                "resume" -> {
                    val s = service ?: return respond(error("accessibility_service_not_running"))
                    s.mainHandler.post { s.paused = false }
                    respond(JSONObject().put("ok", true).put("accepted", true))
                }
                "loadout" -> {
                    val id = p.getOrNull(1).orEmpty()
                    val available = com.example.myapp.storage.LoadoutStore.list(context).any { it.id == id }
                    if (!available) return respond(error("unknown_loadout"))
                    if (service?.isBusy() == true || clickerBusy || service?.timerRunning == true) return respond(error("busy"))
                    com.example.myapp.storage.LoadoutStore.setActive(context, id)
                    respond(JSONObject().put("ok", true).put("active_loadout", id))
                }
                "stop" -> {
                    if (service != null) service.mainHandler.post { service.stopRequested = true; clearQueue() }
                    respond(JSONObject().put("ok", true).put("accepted", service != null).put("service_available", service != null))
                }
                "status" -> {
                    val values = context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
                    respond(JSONObject().put("ok", true).put("service_available", service != null)
                        .put("running", service?.isBusy() == true || clickerBusy || service?.timerRunning == true)
                        .put("paused", service?.paused == true)
                        .put("active_loadout", com.example.myapp.storage.LoadoutStore.activeId(context))
                        .put("last_bridge_status", values.getString("bridge.last_status", "idle")))
                }
                "result" -> {
                    // MyApp -> Termux script callback: result REQUEST VALUE_KEY EXIT_CODE STDOUT_B64 STDERR_B64
                    if (p.size < 6) return respond(error("invalid_result_payload"))
                    val request = p[1].take(80)
                    val key = p[2]
                    if (!validKey(key)) return respond(error("invalid_key"))
                    val exit = p[3].toIntOrNull() ?: return respond(error("invalid_exit_code"))
                    val stdout = decode(p[4]); val stderr = decode(p[5])
                    val status = if (exit == 0) "done" else "failed"
                    val prefs = context.getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
                    if (prefs.getString("$key.request_id", "") != request) return respond(error("stale_request"))
                    prefs.edit().putString(key, status).putString("$key.stdout", stdout)
                        .putString("$key.stderr", stderr).putString("$key.exit_code", exit.toString())
                        .putString("bridge.last_request", request).putString("bridge.last_status", status).apply()
                    respond(JSONObject().put("ok", true).put("request_id", request).put("status", status).put("exit_code", exit))
                }
                else -> respond(error("unknown_command"))
            }
        } catch (e: Exception) {
            respond(JSONObject().put("ok", false).put("error", "${e.javaClass.simpleName}: ${e.message ?: "command_failed"}"))
        }
    }

    private fun respond(json: JSONObject) {
        setResultCode(if (json.optBoolean("ok")) android.app.Activity.RESULT_OK else android.app.Activity.RESULT_CANCELED)
        setResultData(json.toString())
    }

    private fun error(message: String) = JSONObject().put("ok", false).put("error", message).put("protocol", PROTOCOL)
    private fun validKey(key: String) = key.matches(Regex("[A-Za-z0-9_.-]{1,80}"))
    private fun decode(value: String): String = if (value == "-") "" else runCatching {
        String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8).take(MAX_VALUE_CHARS)
    }.getOrDefault("[invalid base64]")
    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    companion object {
        const val PROTOCOL = "2.0"
        private const val MAX_VALUE_CHARS = 16_000
        fun token(c: Context): String {
            val prefs = c.getSharedPreferences("myapp_termux", Context.MODE_PRIVATE)
            return prefs.getString("token", null) ?: java.util.UUID.randomUUID().toString().replace("-", "")
                .also { prefs.edit().putString("token", it).apply() }
        }
    }
}
