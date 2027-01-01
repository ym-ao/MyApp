package com.example.myapp
import android.app.AlertDialog
import android.graphics.*
import android.os.SystemClock
import android.view.*
import android.widget.*
import com.example.myapp.storage.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.math.abs

/** Finds a word, or a saved picture ("img:name"), on screen. Gives its centre, or null. */
fun AutomationService.find(target: String, done: (Point?) -> Unit) = captureScreen { shot, _ ->
    if (shot == null) done(null)
    else if (target.startsWith("img:")) Thread {
        val t = BitmapFactory.decodeFile(File(filesDir, target.drop(4)).path)
        val p = t?.let { match(shot, it) }
        mainHandler.post { done(p) }
    }.start()
    else TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        .process(InputImage.fromBitmap(shot, 0))
        .addOnSuccessListener { r ->
            val line = r.textBlocks.flatMap { it.lines }.firstOrNull { it.text.contains(target, true) }
            val word = line?.elements?.firstOrNull { it.text.contains(target, true) }
            done((word?.boundingBox ?: line?.boundingBox)?.let { Point(it.centerX(), it.centerY()) })
        }
        .addOnFailureListener { done(null) }
}

private fun gray(b: Bitmap): Triple<IntArray, Int, Int> {
    val s = Bitmap.createScaledBitmap(b, maxOf(1, b.width / 4), maxOf(1, b.height / 4), true)
    val p = IntArray(s.width * s.height)
    s.getPixels(p, 0, s.width, 0, 0, s.width, s.height)
    for (i in p.indices) p[i] = (Color.red(p[i]) + Color.green(p[i]) + Color.blue(p[i])) / 3
    return Triple(p, s.width, s.height)
}

private fun match(screen: Bitmap, template: Bitmap): Point? {
    val (s, sw, sh) = gray(screen)
    val (t, tw, th) = gray(template)
    var best = 18L * tw * th   // highest average difference still counted as a match
    var found: Point? = null
    for (y in 0..sh - th) for (x in 0..sw - tw) {
        var sum = 0L
        var j = 0
        while (j < th && sum < best) {
            for (i in 0 until tw) sum += abs(s[(y + j) * sw + x + i] - t[j * tw + i])
            j++
        }
        if (sum < best) { best = sum; found = Point((x + tw / 2) * 4, (y + th / 2) * 4) }
    }
    return found
}

/** Full-screen layer that reports each finger gesture as start, end and duration. */
private fun AutomationService.touchLayer(onGesture: (View, WindowManager.LayoutParams, PointF, PointF, Long, Long) -> Unit): Pair<View, WindowManager.LayoutParams> {
    val view = View(this).apply { setBackgroundColor(Color.argb(30, 255, 0, 0)) }
    val lp = overlayParams().apply {
        width = -1; height = -1
        flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    }
    val start = PointF()
    var at = 0L
    view.setOnTouchListener { v, e ->
        if (e.action == MotionEvent.ACTION_DOWN) { start.set(e.rawX, e.rawY); at = SystemClock.uptimeMillis() }
        if (e.action == MotionEvent.ACTION_UP)
            onGesture(v, lp, PointF(start.x, start.y), PointF(e.rawX, e.rawY), at, SystemClock.uptimeMillis() - at)
        true
    }
    (getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager).addView(view, lp)
    return view to lp
}

private fun AutomationService.dialog(b: AlertDialog.Builder) = b.create().also {
    it.window?.setType(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
    it.show()
}
private fun AutomationService.builder() =
    AlertDialog.Builder(ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Dialog_Alert))

fun AutomationService.startRecording() {
    val wm = getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
    hideMarkers(); setClickToolbarVisible(false)
    val steps = mutableListOf<CustomAction>()
    var lastEnd = 0L
    val (layer, _) = touchLayer { v, lp, a, b, at, ms ->
        steps.lastOrNull()?.let { val gap = maxOf(100L, at - lastEnd); it.waitMin = gap; it.waitMax = gap }
        val moved = abs(a.x - b.x) + abs(a.y - b.y) > 40
        val type = if (moved) ActionType.DRAG else if (ms >= 400) ActionType.HOLD else ActionType.CLICK
        val end = if (moved) b else a
        val d = ms.coerceAtLeast(50L)
        steps.add(CustomAction(type, a.x.toInt(), a.y.toInt(), end.x.toInt(), end.y.toInt(), d, d, 500L, 500L))
        // let the same gesture through to the game, then listen again
        lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        wm.updateViewLayout(v, lp)
        val restore: (Boolean) -> Unit = {
            lastEnd = SystemClock.uptimeMillis()
            lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            if (v.isAttachedToWindow) wm.updateViewLayout(v, lp)
        }
        mainHandler.postDelayed({
            when (type) {
                ActionType.DRAG -> drag(a.x, a.y, b.x, b.y, d, restore)
                ActionType.HOLD -> holdFor(a.x, a.y, d, restore)
                else -> tap(a.x, a.y, d, restore)
            }
        }, 80L)
    }
    val stop = Button(this).apply { text = "■ Stop recording" }
    stop.setOnClickListener {
        wm.removeView(layer); wm.removeView(stop); setClickToolbarVisible(true)
        if (steps.isNotEmpty()) dialog(builder().setTitle("Save ${steps.size} steps")
            .setPositiveButton("New loadout") { _, _ -> saveSteps(steps, true) }
            .setNeutralButton("Add to current") { _, _ -> saveSteps(steps, false) }
            .setNegativeButton("Discard", null))
    }
    wm.addView(stop, overlayParams().apply { y = 80 })
}

private fun AutomationService.saveSteps(steps: List<CustomAction>, fresh: Boolean) {
    if (fresh) LoadoutStore.setActive(this, LoadoutStore.create(this, "", LoadoutStore.activeId(this)).id)
    val data = ActionStore.load(this)
    if (fresh) data.actions.clear()
    val (w, h) = screenSize()
    if (data.actions.isNotEmpty() && data.screenWidth > 0 && (data.screenWidth > data.screenHeight) != (w > h)) {
        toast("Not saved: current steps use the other orientation"); return
    }
    // keep everything in the list's existing coordinate size
    if (data.actions.isEmpty() || data.screenWidth == 0) { data.screenWidth = w; data.screenHeight = h }
    for (s in steps) {
        s.x1 = s.x1 * data.screenWidth / w; s.x2 = s.x2 * data.screenWidth / w
        s.y1 = s.y1 * data.screenHeight / h; s.y2 = s.y2 * data.screenHeight / h
    }
    if (fresh) ActionStore.setCursor(this, -1)
    ActionStore.insert(this, data, steps)
    ActionStore.save(this, data)
    updateLoadoutLabels()
    toast("Saved in ${LoadoutStore.activeName(this)}")
}

/** Builds a readable detection step and lets a match trigger useful automation actions. */
fun AutomationService.addDetect() {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, 0)
    }

    fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(Color.rgb(115, 190, 255))
        setPadding(0, pxDetect(10), 0, pxDetect(4))
    }

    fun input(hintText: String, inputType: Int = android.text.InputType.TYPE_CLASS_TEXT) =
        EditText(this).apply {
            hint = hintText
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(174, 190, 208))
            textSize = 15f
            this.inputType = inputType
            setPadding(pxDetect(12), pxDetect(10), pxDetect(12), pxDetect(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(29, 48, 70))
                cornerRadius = pxDetect(9).toFloat()
                setStroke(pxDetect(1), Color.rgb(65, 91, 119))
            }
        }

    val intro = TextView(this).apply {
        text = "Find text on screen or select a picture. Then choose what MyApp should do when it is found."
        textSize = 13f
        setTextColor(Color.rgb(205, 218, 232))
        setPadding(0, 0, 0, pxDetect(5))
    }
    box.addView(intro)
    box.addView(label("TEXT TO FIND"))
    val text = input("Enter visible text (leave empty to select an image)")
    box.addView(text, LinearLayout.LayoutParams(-1, pxDetect(48)))

    box.addView(label("WHEN A MATCH IS FOUND"))
    val choices = listOf(
        "Tap the matching text / picture",
        "Call a saved function",
        "Set a value",
        "Wait until it appears",
        "If found, skip steps when missing"
    )
    val action = Spinner(this).apply {
        adapter = ArrayAdapter(
            this@addDetect,
            android.R.layout.simple_spinner_item,
            choices
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(92, 166, 235))
    }
    box.addView(action, LinearLayout.LayoutParams(-1, pxDetect(48)))

    box.addView(label("ACTION SETTINGS"))
    val parameterLabel = TextView(this).apply {
        textSize = 12f
        setTextColor(Color.rgb(205, 218, 232))
    }
    box.addView(parameterLabel)
    val parameter = input("Hold duration in milliseconds")
    box.addView(parameter, LinearLayout.LayoutParams(-1, pxDetect(48)))
    val help = TextView(this).apply {
        textSize = 11f
        setTextColor(Color.rgb(164, 184, 205))
        setPadding(0, pxDetect(5), 0, 0)
    }
    box.addView(help)

    fun updateParameter() {
        when (action.selectedItemPosition) {
            0 -> {
                parameterLabel.text = "Tap duration"
                parameter.hint = "Hold duration in milliseconds (default 500)"
                parameter.inputType = android.text.InputType.TYPE_CLASS_NUMBER
                help.text = "MyApp will tap the center of the detected text or image."
            }
            1 -> {
                parameterLabel.text = "Function name"
                parameter.hint = "Enter the exact saved function name"
                parameter.inputType = android.text.InputType.TYPE_CLASS_TEXT
                help.text = "The function runs only when the target is detected."
            }
            2 -> {
                parameterLabel.text = "Value to set"
                parameter.hint = "value_name=new value"
                parameter.inputType = android.text.InputType.TYPE_CLASS_TEXT
                help.text = "Example: score=42. The value is updated only when the target is detected."
            }
            3 -> {
                parameterLabel.text = "Maximum wait"
                parameter.hint = "Timeout in seconds (default 10)"
                parameter.inputType = android.text.InputType.TYPE_CLASS_NUMBER
                help.text = "Checks the screen repeatedly until the target appears or the timeout expires."
            }
            else -> {
                parameterLabel.text = "Steps to skip when not found"
                parameter.hint = "Number of following steps to skip (default 1)"
                parameter.inputType = android.text.InputType.TYPE_CLASS_NUMBER
                help.text = "If the target is missing, the chosen number of following steps is skipped."
            }
        }
    }
    action.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
        override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        override fun onItemSelected(
            parent: android.widget.AdapterView<*>?,
            view: View?,
            position: Int,
            id: Long
        ) = updateParameter()
    }
    updateParameter()

    fun saveTarget(target: String) {
        val raw = parameter.text.toString().trim()
        val number = raw.toLongOrNull()
        val items = mutableListOf<CustomAction>()
        when (action.selectedItemPosition) {
            0 -> {
                val hold = (number ?: 500L).coerceIn(50L, 60_000L)
                items += CustomAction(ActionType.FIND, 0, 0, 0, 0, hold, hold, 500L, 500L).also {
                    it.target = target
                }
            }
            1 -> {
                val functionName = raw
                if (functionName.isBlank()) {
                    toast("Enter a saved function name")
                    return
                }
                items += CustomAction(ActionType.IF, 0, 0, 0, 0, 1L, 1L, 500L, 500L).also {
                    it.target = target
                    it.skip = 1
                }
                items += CustomAction(ActionType.CALL, 0, 0, 0, 0, 1L, 1L, 500L, 500L).also {
                    it.target = functionName
                }
            }
            2 -> {
                val split = raw.indexOf('=')
                if (split <= 0) {
                    toast("Use value_name=new value")
                    return
                }
                val key = raw.substring(0, split).trim()
                val value = raw.substring(split + 1).trim()
                if (!key.matches(Regex("[A-Za-z0-9_.-]{1,80}")) || value.contains('|')) {
                    toast("Use a valid value name and a value without |")
                    return
                }
                items += CustomAction(ActionType.IF, 0, 0, 0, 0, 1L, 1L, 500L, 500L).also {
                    it.target = target
                    it.skip = 1
                }
                items += CustomAction(ActionType.SETVAL, 0, 0, 0, 0, 1L, 1L, 500L, 500L).also {
                    it.target = "$key|=|$value"
                }
            }
            3 -> {
                val timeout = (number ?: 10L).coerceIn(1L, 1800L) * 1000L
                items += CustomAction(ActionType.WAITFOR, 0, 0, 0, 0, timeout, timeout, 500L, 500L).also {
                    it.target = target
                }
            }
            else -> {
                val skip = (number ?: 1L).coerceIn(1L, 100L).toInt()
                items += CustomAction(ActionType.IF, 0, 0, 0, 0, 1L, 1L, 500L, 500L).also {
                    it.target = target
                    it.skip = skip
                }
            }
        }
        val data = ActionStore.load(this)
        ActionStore.insert(this, data, items)
        ActionStore.save(this, data)
        updateLoadoutLabels()
        toast("${items.size} detection step${if (items.size == 1) "" else "s"} added")
    }

    fun chooseImage() {
        toast("Drag a box around the picture to detect")
        pickBox { rect ->
            captureScreen { shot, _ ->
                if (shot == null ||
                    !rect.intersect(0, 0, shot.width, shot.height) ||
                    rect.width() < 16 || rect.height() < 16
                ) {
                    toast("Picture not saved. Select a larger visible area.")
                } else {
                    val name = "tpl_${System.currentTimeMillis()}.png"
                    try {
                        File(filesDir, name).outputStream().use { stream ->
                            Bitmap.createBitmap(shot, rect.left, rect.top, rect.width(), rect.height())
                                .compress(Bitmap.CompressFormat.PNG, 100, stream)
                        }
                        saveTarget("img:$name")
                    } catch (e: Exception) {
                        toast("Could not save picture: ${e.message ?: "storage error"}")
                    }
                }
            }
        }
    }

    val alert = builder()
        .setTitle("Screen detection")
        .setView(box)
        .setPositiveButton("Add detection", null)
        .setNegativeButton("Cancel", null)
        .create()
    alert.setOnShowListener {
        alert.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(Color.rgb(92, 166, 235))
        alert.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Color.rgb(174, 190, 208))
        alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val target = text.text.toString().trim()
            if (target.isNotEmpty()) {
                saveTarget(target)
                alert.dismiss()
            } else {
                alert.dismiss()
                chooseImage()
            }
        }
    }
    alert.window?.setType(android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
    alert.show()
}

/** Density helper kept local to the detection dialog so all controls size consistently. */
private fun AutomationService.pxDetect(dp: Int): Int =
    (dp * resources.displayMetrics.density + 0.5f).toInt()
