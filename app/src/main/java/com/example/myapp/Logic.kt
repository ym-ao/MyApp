package com.example.myapp
import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import com.example.myapp.storage.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

private fun Context.values() = getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
private fun Context.functionNames() = getSharedPreferences("myapp_functions", Context.MODE_PRIVATE).all.keys.sorted()
private var depth = 0

/** Runs a saved function's steps. An empty name does nothing. */
fun AutomationService.runFunction(name: String, done: (Boolean, String) -> Unit) {
    if (name.isEmpty()) return done(true, "")
    val data = ActionStore.load(this, "fn_$name")
    if (data.actions.isEmpty()) return done(false, "function $name is missing")
    if (depth >= 8) return done(false, "functions call each other too deeply")
    depth++
    val (w, h) = screenSize()
    val sx = if (data.screenWidth > 0) w.toFloat() / data.screenWidth else 1f
    val sy = if (data.screenHeight > 0) h.toFloat() / data.screenHeight else 1f
    fun end(ok: Boolean, message: String) { depth--; done(ok, message) }
    fun step(loop: Int, i: Int) {
        if (stopRequested) end(false, "Stopped")
        else if (paused) { mainHandler.postDelayed({ step(loop, i) }, 200L) }
        else if (i >= data.actions.size) {
            if (loop + 1 >= data.repeat) end(true, "") else step(loop + 1, 0)
        } else {
            val a = data.actions[i]
            runOne(a, sx, sy) { ok, message ->
                if (!ok) end(false, "$name step ${i + 1}: $message")
                else mainHandler.postDelayed({ step(loop, if (message == "skip") i + 1 + a.skip else i + 1) }, a.waitMin)
            }
        }
    }
    step(0, 0)
}

/** target is "value|wanted|thenFunction|elseFunction". */
fun AutomationService.runIfValue(target: String, done: (Boolean, String) -> Unit) {
    val p = target.split("|")
    val same = values().getString(p[0], "").orEmpty().equals(p[1], true)
    runFunction(if (same) p[2] else p[3], done)
}

/** target is "text|function|maxTries": runs the function again and again until the text shows on screen. Giving up skips the next step. */
fun AutomationService.runUntil(target: String, done: (Boolean, String) -> Unit) {
    val p = target.split("|")
    val max = p[2].toIntOrNull() ?: 20
    fun round(n: Int) {
        if (stopRequested) return done(false, "Stopped")
        find(p[0]) { found ->
            if (found != null) done(true, "")
            else if (n >= max) done(true, "skip")
            else runFunction(p[1]) { ok, m -> if (!ok) done(false, m) else mainHandler.postDelayed({ round(n + 1) }, 300L) }
        }
    }
    round(0)
}

/** Reads the text inside the step's box and stores it (the first number, if there is one). */
fun AutomationService.readValue(a: CustomAction, sx: Float, sy: Float, done: (Boolean, String) -> Unit) = captureScreen { shot, error ->
    val r = Rect((a.x1 * sx).toInt(), (a.y1 * sy).toInt(), (a.x2 * sx).toInt(), (a.y2 * sy).toInt())
    if (shot == null || !r.intersect(0, 0, shot.width, shot.height)) done(false, error ?: "the box is off screen")
    else {
        val crop = Bitmap.createBitmap(shot, r.left, r.top, r.width(), r.height())
        val big = Bitmap.createScaledBitmap(crop, maxOf(64, crop.width * 3), maxOf(64, crop.height * 3), true)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(InputImage.fromBitmap(big, 0))
            .addOnSuccessListener {
                val text = if (a.type == ActionType.COPY) it.text.trim() else Regex("\\d+").find(it.text)?.value ?: it.text.trim()
                if (a.target.isNotEmpty()) values().edit().putString(a.target, text).apply()
                if (a.type == ActionType.COPY) {
                    (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                        .setPrimaryClip(android.content.ClipData.newPlainText("text", text))
                    sendToTermux(text)
                }
                toast("${if (a.type == ActionType.COPY) "Copied" else a.target}: ${text.ifEmpty { "(nothing read)" }}")
                done(true, "")
            }
            .addOnFailureListener { done(false, "text reading failed") }
    }
}

/** Hands text to Termux: it lands in ~/myapp_last.txt and ~/myapp_text.txt, and ~/myapp_on_text.sh (if you made one) runs with it. */
fun Context.sendToTermux(text: String) {
    val script = "printf '%s\\n' \"\$1\" > \"\$HOME/myapp_last.txt\"; printf '%s\\n' \"\$1\" >> \"\$HOME/myapp_text.txt\"; " +
        "[ -x \"\$HOME/myapp_on_text.sh\" ] && \"\$HOME/myapp_on_text.sh\" \"\$1\""
    try {
        startService(android.content.Intent().setClassName("com.termux", "com.termux.app.RunCommandService")
            .setAction("com.termux.RUN_COMMAND")
            .putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/sh")
            .putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script, "sh", text))
            .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true))
    } catch (e: Exception) { /* Termux missing or not allowed: the clipboard copy still worked */ }
}

fun AutomationService.runFunctionNow(name: String) {
    stopRequested = false
    hidePanelMarkers()
    runFunction(name) { ok, m -> toast(if (ok) "$name done" else m) }
}

/** Drag on screen to draw a visible box; it stays up until you confirm it. */
fun AutomationService.pickBox(onBox: (Rect) -> Unit) {
    val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val box = RectF()
    val paint = Paint().apply { color = Color.GREEN; style = Paint.Style.STROKE; strokeWidth = 6f }
    val view = object : View(this) {
        override fun onDraw(c: Canvas) {
            c.drawColor(Color.argb(40, 0, 0, 0))
            val at = IntArray(2); getLocationOnScreen(at)
            c.drawRect(box.left - at[0], box.top - at[1], box.right - at[0], box.bottom - at[1], paint)
        }
    }
    val bar = LinearLayout(this)
    fun close() { wm.removeView(view); wm.removeView(bar); setClickToolbarVisible(true) }
    var x = 0f
    var y = 0f
    view.setOnTouchListener { v, e ->
        if (e.action == MotionEvent.ACTION_DOWN) { x = e.rawX; y = e.rawY }
        box.set(minOf(x, e.rawX), minOf(y, e.rawY), maxOf(x, e.rawX), maxOf(y, e.rawY))
        v.invalidate()
        true
    }
    fun button(label: String, click: () -> Unit) = bar.addView(Button(this).apply { text = label; setOnClickListener { click() } })
    button("✓ Use box") {
        if (box.width() < 16 || box.height() < 16) toast("Drag a bigger box first")
        else {
            val r = Rect(); box.round(r); close()
            mainHandler.postDelayed({ onBox(r) }, 400L)
        }
    }
    button("✕") { close() }
    setClickToolbarVisible(false)
    wm.addView(view, overlayParams().apply {
        width = -1; height = -1
        flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    })
    wm.addView(bar, overlayParams().apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; this.y = 80 })
}

private fun AutomationService.themed() = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
private fun AutomationService.show(b: AlertDialog.Builder) = b.create().run {
    window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
    show()
}
private fun AutomationService.form(title: String, vararg hints: String, ok: (List<String>) -> Unit) {
    val layout = LinearLayout(themed()).apply { orientation = LinearLayout.VERTICAL }
    val fields = hints.map { h -> EditText(themed()).apply { hint = h; layout.addView(this) } }
    show(AlertDialog.Builder(themed()).setTitle(title).setView(ScrollView(themed()).apply { addView(layout) })
        .setPositiveButton("OK") { _, _ -> ok(fields.map { it.text.toString().trim().replace("|", "") }) }
        .setNegativeButton("Cancel", null))
}

private fun AutomationService.addStep(type: ActionType, target: String, r: Rect = Rect()) {
    val data = ActionStore.load(this)
    val (w, h) = screenSize()
    if (data.screenWidth == 0) { data.screenWidth = w; data.screenHeight = h }
    val fx = data.screenWidth.toFloat() / w
    val fy = data.screenHeight.toFloat() / h
    data.actions.add(CustomAction(type, (r.left * fx).toInt(), (r.top * fy).toInt(), (r.right * fx).toInt(), (r.bottom * fy).toInt(),
        1L, 1L, 500L, 500L, target = target))
    ActionStore.save(this, data)
    toast("Step ${data.actions.size} added")
}

fun AutomationService.logicMenu() {
    val items = arrayOf("Save current steps as function", "Add: call function", "Add: if value / else", "Add: read value from box", "Values: view / set", "Add: copy box text to clipboard + Termux", "Add: set / add to a value", "Add: repeat function until text shows")
    val names = functionNames().joinToString().ifEmpty { "none yet" }
    show(AlertDialog.Builder(themed()).setTitle("Functions & values").setItems(items) { _, which ->
        when (which) {
            0 -> form("New function (same name replaces)", "Name") { (name) ->
                val data = ActionStore.load(this)
                if (!name.matches(Regex("[\\w ]+")) || data.actions.isEmpty()) toast("Needs a plain name and at least one step")
                else {
                    ActionStore.save(this, data, "fn_$name")
                    getSharedPreferences("myapp_functions", Context.MODE_PRIVATE).edit().putBoolean(name, true).apply()
                    data.actions.clear()
                    ActionStore.save(this, data)
                    toast("Saved function $name; current list cleared")
                }
            }
            1 -> form("Call function ($names)", "Function name") { (name) ->
                if (name in functionNames()) addStep(ActionType.CALL, name) else toast("No function called $name")
            }
            2 -> form("If value ($names)", "Value name, e.g. dash", "Equals, e.g. 1", "Then function", "Else function (optional)") { f ->
                val known = functionNames() + ""
                if (f[0].isEmpty() || f[2] !in known || f[3] !in known) toast("Check the value and function names")
                else addStep(ActionType.IFVAL, f.joinToString("|"))
            }
            3 -> form("Read into which value?", "Value name, e.g. dash") { (name) ->
                if (name.isNotEmpty()) pickBox { addStep(ActionType.READ, name, it) }
            }
            7 -> form("Repeat until ($names)", "Text to wait for", "Function to repeat", "Give up after how many rounds?") { f ->
                if (f[0].isEmpty() || f[1] !in functionNames()) toast("Needs the text and an existing function")
                else addStep(ActionType.UNTIL, "${f[0]}|${f[1]}|${f[2].toIntOrNull() ?: 20}")
            }
            6 -> form("Set value ($names)", "Value name", "Operation: = or + or -", "Number or text") { f ->
                if (f[0].isEmpty() || f[1] !in listOf("=", "+", "-")) toast("Name needed; operation must be =, + or -")
                else addStep(ActionType.SETVAL, f.joinToString("|"))
            }
            5 -> pickBox { addStep(ActionType.COPY, "", it) }
            4 -> form("Values: " + values().all.entries.joinToString { "${it.key}=${it.value}" }, "Value name", "New value") { (name, v) ->
                if (name.isNotEmpty()) values().edit().putString(name, v).apply()
            }
        }
    })
}
