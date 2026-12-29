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
    val blocks = Blocks(data.actions)
    fun step(loop: Int, i: Int) {
        if (stopRequested) end(false, "Stopped")
        else if (paused) { mainHandler.postDelayed({ step(loop, i) }, 200L) }
        else if (i >= data.actions.size) {
            if (loop + 1 >= data.repeat) end(true, "") else step(loop + 1, 0)
        } else {
            val a = data.actions[i]
            runOne(a, sx, sy) { ok, message ->
                if (!ok) end(false, "$name step ${i + 1}: $message")
                else mainHandler.postDelayed({ step(loop, blocks.next(i, message)) }, a.waitMin)
            }
        }
    }
    step(0, 0)
}

fun Context.checkValue(target: String): Boolean {
    val p = target.split("|")
    val now = values().getString(p[0], "").orEmpty()
    // a wanted value written as !running means "anything except running"
    return if (p[1].startsWith("!")) !now.equals(p[1].drop(1), true) else now.equals(p[1], true)
}

/** Runs a shell command in Termux and returns status, stdout, stderr and exit code to named MyApp values. */
fun Context.runTermuxScript(command: String, valueName: String) {
    val key = valueName.trim()
    if (!key.matches(Regex("[A-Za-z0-9_.-]{1,80}"))) {
        getSharedPreferences("myapp_values", Context.MODE_PRIVATE).edit()
            .putString("bridge.last_status", "failed")
            .putString("bridge.last_error", "Invalid Termux result value name").apply()
        return
    }
    val requestId = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
    val prefs = getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
    prefs.edit().putString("bridge.last_request", requestId).putString("bridge.last_status", "running")
        .putString(key, "running").putString("$key.request_id", requestId)
        .putString("$key.stdout", "").putString("$key.stderr", "").putString("$key.exit_code", "").apply()
    // Arguments are passed positionally, never interpolated into shell source.
    // Output is capped before Base64 encoding to keep broadcasts comfortably below Binder limits.
    val script = """
        out=${'$'}(mktemp); err=${'$'}(mktemp)
        sh -c "${'$'}1" >"${'$'}out" 2>"${'$'}err"
        rc=${'$'}?
        stdout64=${'$'}(head -c 12000 "${'$'}out" | base64 | tr -d '\n')
        stderr64=${'$'}(head -c 12000 "${'$'}err" | base64 | tr -d '\n')
        [ -n "${'$'}stdout64" ] || stdout64=-
        [ -n "${'$'}stderr64" ] || stderr64=-
        am broadcast -n com.example.myapp/.TermuxReceiver -a com.example.myapp.TERMUX_BRIDGE \
          --es token "${'$'}3" --es cmd "result ${'$'}4 ${'$'}2 ${'$'}rc ${'$'}stdout64 ${'$'}stderr64" >/dev/null 2>&1
        rm -f "${'$'}out" "${'$'}err"
        exit ${'$'}rc
    """.trimIndent()
    try {
        startService(android.content.Intent().setClassName("com.termux", "com.termux.app.RunCommandService")
            .setAction("com.termux.RUN_COMMAND")
            .putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/sh")
            .putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", script, "sh", command, key, TermuxReceiver.token(this), requestId))
            .putExtra("com.termux.RUN_COMMAND_BACKGROUND", true))
    } catch (e: Exception) {
        prefs.edit().putString(key, "failed").putString("$key.stderr", e.message ?: "Termux unavailable")
            .putString("$key.exit_code", "-1").apply()
        return
    }
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        if (prefs.getString("$key.request_id", "") == requestId && prefs.getString(key, "") == "running") {
            prefs.edit().putString(key, "failed").putString("$key.stderr", "Termux did not return a result within 30 minutes")
                .putString("$key.exit_code", "-1").apply()
        }
    }, 30L * 60L * 1000L)
}

/** Starts a named function or the current automation list from an authenticated bridge request. */
internal fun AutomationService.runBridgeJob(name: String, resultKey: String): Boolean {
    val key = resultKey.trim()
    if (key.isNotEmpty() && !key.matches(Regex("[A-Za-z0-9_.-]{1,80}"))) return false
    if (jobActive || clickerBusy || timerRunning) return false
    val prefs = getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
    prefs.edit().putString("bridge.last_status", "running").apply()
    if (key.isNotEmpty()) prefs.edit().putString(key, "running").apply()
    stopRequested = false
    if (name == "@list" || name == "list") {
        runCustomAfterDelay(0L) { ok, message ->
            val status = if (ok) "done" else "failed"
            prefs.edit().putString("bridge.last_status", status).apply()
            if (key.isNotEmpty()) prefs.edit().putString(key, status)
                .putString("$key.stderr", if (ok) "" else message).apply()
        }
        return true
    }
    clickerBusy = true
    runFunction(name) { ok, message ->
        clickerBusy = false
        val status = if (ok) "done" else "failed"
        prefs.edit().putString("bridge.last_status", status).apply()
        if (key.isNotEmpty()) prefs.edit().putString(key, status)
            .putString("$key.stderr", if (ok) "" else message).apply()
        if (!ok) toast(message)
    }
    return true
}

private fun AutomationService.insertBlock(items: List<CustomAction>, inside: Int) {
    val data = ActionStore.load(this)
    val (w, h) = screenSize()
    if (data.screenWidth == 0) { data.screenWidth = w; data.screenHeight = h }
    val start = ActionStore.insert(this, data, items)
    ActionStore.save(this, data)
    ActionStore.setCursor(this, start + inside)
    toast("Block added. New steps now go inside it (Builder > Steps shows where)")
}

private fun block(type: ActionType, target: String = "", repeat: Int = 1) =
    CustomAction(type, 0, 0, 0, 0, 1L, 1L, 0L, 0L, repeat = repeat, target = target)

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

private val queue = ArrayDeque<String>()
internal var clickerBusy = false

/** Runs a function (or "@list", the current steps) now, or queues it if the clicker is busy. Termux commands come here. */
fun AutomationService.runFunctionNow(name: String) {
    if (clickerBusy || timerRunning) { queue.addLast(name); toast("Queued $name (${queue.size} waiting)"); return }
    clickerBusy = true
    stopRequested = false
    hidePanelMarkers()
    if (name == "@list") { runCustomAfterDelay(0L); return }
    runFunction(name) { ok, m -> clickerBusy = false; toast(if (ok) "$name done" else m); drainQueue() }
}

fun AutomationService.listFinished() { clickerBusy = false; drainQueue() }

fun clearQueue() = queue.clear()

private fun AutomationService.drainQueue() {
    if (stopRequested) queue.clear()
    val next = queue.removeFirstOrNull() ?: return
    mainHandler.postDelayed({ runFunctionNow(next) }, 500L)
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

private fun AutomationService.addStep(type: ActionType, target: String, r: Rect = Rect(), ms: Long = 1L) {
    val data = ActionStore.load(this)
    val (w, h) = screenSize()
    if (data.screenWidth == 0) { data.screenWidth = w; data.screenHeight = h }
    val fx = data.screenWidth.toFloat() / w
    val fy = data.screenHeight.toFloat() / h
    ActionStore.insert(this, data, listOf(CustomAction(type, (r.left * fx).toInt(), (r.top * fy).toInt(), (r.right * fx).toInt(), (r.bottom * fy).toInt(),
        ms, ms, 500L, 500L, target = target)))
    ActionStore.save(this, data)
    toast("Step ${data.actions.size} added")
}

fun AutomationService.logicMenu() {
    val names = functionNames().joinToString().ifEmpty { "none yet" }
    val context = themed()
    val blue = Color.rgb(77, 149, 230)
    val green = Color.rgb(47, 166, 122)
    val panelColor = Color.rgb(15, 28, 45)
    val surface = Color.rgb(27, 45, 70)
    val strokeColor = Color.rgb(55, 76, 103)
    val primaryText = Color.rgb(239, 245, 252)
    val secondaryText = Color.rgb(171, 190, 211)
    fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    fun shape(color: Int, radius: Int, border: Int = 0) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border != 0) setStroke(dp(1), border)
    }
    fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(14))
        background = shape(panelColor, 26, strokeColor)
    }
    val dialog = AlertDialog.Builder(context).setView(root).create()
    val header = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    val heading = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    heading.addView(label("Functions & values", 22f, primaryText, true))
    heading.addView(label("Build reusable logic and manage automation data", 12f, secondaryText))
    header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
    val close = TextView(context).apply {
        text = "✕"
        textSize = 18f
        setTextColor(primaryText)
        gravity = Gravity.CENTER
        background = shape(surface, 18, strokeColor)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        contentDescription = "Close functions and values menu"
        setOnClickListener { dialog.dismiss() }
    }
    header.addView(close)
    root.addView(header)
    val scroll = ScrollView(context).apply {
        isFillViewport = false
        clipToPadding = false
        setPadding(0, dp(14), 0, dp(4))
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    }
    val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    scroll.addView(content)
    root.addView(scroll, LinearLayout.LayoutParams(-1, minOf(dp(520), (resources.displayMetrics.heightPixels * 0.62f).toInt())))

    data class MenuAction(val index: Int, val icon: String, val title: String, val detail: String)
    fun section(title: String, accent: Int, actions: List<MenuAction>) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(surface, 18, strokeColor)
            setPadding(dp(13), dp(10), dp(13), dp(8))
        }
        val sectionTitle = label(title.uppercase(), 11f, accent, true).apply {
            letterSpacing = 0.10f
            setPadding(dp(2), dp(2), 0, dp(8))
        }
        card.addView(sectionTitle)
        actions.forEachIndexed { position, action ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(62)
                isClickable = true
                isFocusable = true
                background = android.util.TypedValue().let {
                    val out = android.util.TypedValue()
                    context.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
                    if (out.resourceId != 0) context.getDrawable(out.resourceId) else null
                }
                setPadding(dp(2), dp(5), dp(2), dp(5))
                setOnClickListener {
                    dialog.dismiss()
                    runLogicMenuAction(action.index, names)
                }
            }
            val icon = label(action.icon, 17f, accent, true).apply {
                gravity = Gravity.CENTER
                background = shape(Color.rgb(35, 60, 88), 12)
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(42), dp(42)))
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(4), 0)
                addView(label(action.title, 14f, primaryText, true))
                addView(label(action.detail, 11f, secondaryText))
            }
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label("›", 25f, secondaryText))
            card.addView(row)
            if (position != actions.lastIndex) {
                val divider = View(context).apply { setBackgroundColor(Color.rgb(48, 66, 89)) }
                card.addView(divider, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(10)
        content.addView(card, params)
    }

    section("Functions", blue, listOf(
        MenuAction(0, "ƒ", "Save current steps", "Save this sequence as a reusable function"),
        MenuAction(1, "↗", "Call function", "Insert a call to an existing function")
    ))
    section("Conditions & loops", green, listOf(
        MenuAction(2, "IF", "If value / else", "Choose a function based on a value"),
        MenuAction(7, "↻", "Repeat until text appears", "Repeat a function until a screen match"),
        MenuAction(8, "▤", "Group (repeat)", "Create a block that runs multiple times"),
        MenuAction(9, "◇", "If / else block", "Add a conditional block to the sequence"),
        MenuAction(11, "◷", "Wait for value", "Pause until a value reaches the target")
    ))
    section("Values & tools", blue, listOf(
        MenuAction(3, "⌖", "Read value from box", "Capture text from a selected screen area"),
        MenuAction(4, "≡", "View / set values", "Inspect or update stored values"),
        MenuAction(6, "+", "Set / add to a value", "Assign text or change a numeric value"),
        MenuAction(5, "▣", "Copy box text + Termux", "Copy recognized text and send it to Termux"),
        MenuAction(10, ">_", "Run Termux script", "Execute a shell command through Termux")
    ))

    val footer = label("New steps are added to the end of the list.", 11f, secondaryText).apply {
        gravity = Gravity.CENTER
        setPadding(0, dp(5), 0, 0)
    }
    root.addView(footer)
    dialog.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
    dialog.show()
    dialog.window?.apply {
        setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        setLayout((resources.displayMetrics.widthPixels * 0.90f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
        setDimAmount(0.38f)
        addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    }
}

private fun AutomationService.runLogicMenuAction(which: Int, names: String) {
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
            8 -> form("Group", "Name", "Repeat how many times") { (name, n) ->
                insertBlock(listOf(block(ActionType.GROUP, name, n.toIntOrNull()?.coerceAtLeast(1) ?: 1), block(ActionType.END)), 1)
            }
            9 -> form("If block ($names)", "Value name, e.g. job", "Equals, e.g. running") { (name, v) ->
                if (name.isEmpty()) toast("Needs a value name")
                else insertBlock(listOf(block(ActionType.IFBLOCK, "$name|$v"), block(ActionType.ELSE), block(ActionType.END)), 1)
            }
            10 -> form("Run Termux script", "Value that tracks it, e.g. job", "Command, e.g. ~/farm.sh") { (name, cmd) ->
                if (name.isEmpty() || cmd.isEmpty()) toast("Needs both") else addStep(ActionType.RUNSCRIPT, "$name|$cmd")
            }
            11 -> form("Wait for value", "Value name", "Wanted value, e.g. done", "Wait up to how many seconds?") { f ->
                if (f[0].isEmpty()) toast("Needs a value name")
                else addStep(ActionType.WAITVALUE, "${f[0]}|${f[1]}", ms = (f[2].toLongOrNull() ?: 60L) * 1000L)
            }
            12 -> { ActionStore.setCursor(this, -1); toast("New steps go at the end of the list") }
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
}
