package com.example.myapp

import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Reads the page on screen, asks agent.py in Termux what to do, then does it. */
fun AutomationService.startAgent() {
    if (jobActive || clickerBusy) { toast("Something is already running"); return }
    jobActive = true
    stopRequested = false
    toast("Open the page. Starting in 5 s (Volume Down stops)")
    mainHandler.postDelayed({ agentStep(1) }, 5000L)
}

private fun AutomationService.endAgent(msg: String) { jobActive = false; toast(msg) }

private fun agentCollect(n: AccessibilityNodeInfo?, screen: Rect, out: MutableList<AccessibilityNodeInfo>) {
    if (n == null || out.size >= 250) return
    val r = Rect().also { n.getBoundsInScreen(it) }
    if (n.isVisibleToUser && !n.isPassword && !r.isEmpty && screen.contains(r.centerX(), r.centerY()) &&
        (agentLabel(n).isNotEmpty() || n.isEditable)) out.add(n)
    for (i in 0 until n.childCount) agentCollect(n.getChild(i), screen, out)
}

private fun agentLabel(n: AccessibilityNodeInfo) =
    (n.text?.toString()?.ifBlank { null } ?: n.contentDescription?.toString() ?: "").replace('\n', ' ').trim()

private fun AutomationService.agentStep(step: Int) {
    if (stopRequested) return endAgent("Stopped")
    if (step > 40) return endAgent("Stopped after 40 steps")
    val m = resources.displayMetrics
    val nodes = mutableListOf<AccessibilityNodeInfo>()
    agentCollect(rootInActiveWindow, Rect(0, 0, m.widthPixels, m.heightPixels), nodes)
    val page = nodes.mapIndexed { i, n ->
        val kind = if (n.isEditable) "field" else if (n.isClickable) "link" else "text"
        "$i\t$kind\t${agentLabel(n).take(200)}"
    }.joinToString("\n")
    val body = TermuxReceiver.token(this) + "\n" + page
    thread {
        val reply = try {
            val c = URL("http://127.0.0.1:8765/").openConnection() as HttpURLConnection
            c.connectTimeout = 3000
            c.readTimeout = 60000
            c.doOutput = true
            c.outputStream.use { it.write(body.toByteArray()) }
            c.inputStream.bufferedReader().use { it.readText() }.trim()
        } catch (e: Exception) { "done Can't reach agent.py: ${e.message}" }
        mainHandler.post { agentAct(reply, nodes, step) }
    }
}

private fun AutomationService.agentAct(reply: String, nodes: List<AccessibilityNodeInfo>, step: Int) {
    if (stopRequested) return endAgent("Stopped")
    val p = reply.split(" ", limit = 3)
    val node = p.getOrNull(1)?.toIntOrNull()?.let { nodes.getOrNull(it) }
    val m = resources.displayMetrics
    val x = m.widthPixels / 2f
    val h = m.heightPixels.toFloat()
    when (p[0]) {
        "click" -> node?.let { val r = Rect(); it.getBoundsInScreen(r); tap(r.exactCenterX(), r.exactCenterY()) }
        "set" -> node?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, p.getOrElse(2) { "" })
        })
        "down" -> drag(x, h * 0.75f, x, h * 0.30f, 500L)
        "up" -> drag(x, h * 0.30f, x, h * 0.75f, 500L)
        "run" -> { jobActive = false; runFunctionNow(reply.substringAfter(" ")); return }
        else -> return endAgent(reply.removePrefix("done").trim().ifEmpty { "Done" })
    }
    mainHandler.postDelayed({ agentStep(step + 1) }, 2000L)
}
