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
    data.actions.addAll(steps)
    ActionStore.save(this, data)
    updateLoadoutLabels()
    toast("Saved in ${LoadoutStore.activeName(this)}")
}

/** Adds an "if found" or "find and press" step, for text or for a picture boxed on screen. */
fun AutomationService.addDetect() {
    val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    fun field(h: String, v: String) = EditText(this).apply { hint = h; setText(v); box.addView(this) }
    val text = field("Text to look for (empty = picture)", "")
    val num = field("IF: steps to skip when missing / PRESS: hold ms", "")
    fun add(type: ActionType) {
        val n = num.text.toString().toLongOrNull()
        fun save(target: String) {
            val data = ActionStore.load(this)
            val ms = if (type == ActionType.FIND) n ?: 50L else 1L
            data.actions.add(CustomAction(type, 0, 0, 0, 0, ms, ms, 500L, 500L).also {
                it.target = target
                it.skip = (n ?: 1L).toInt()
            })
            ActionStore.save(this, data)
            toast("Step ${data.actions.size} added")
        }
        val word = text.text.toString().trim()
        if (word.isNotEmpty()) { save(word); return }
        toast("Drag a box around the picture")
        setClickToolbarVisible(false)
        val wm = getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager
        touchLayer { v, _, a, b, _, _ ->
            wm.removeView(v)
            mainHandler.postDelayed({
                captureScreen { shot, _ ->
                    setClickToolbarVisible(true)
                    val r = Rect(minOf(a.x, b.x).toInt(), minOf(a.y, b.y).toInt(), maxOf(a.x, b.x).toInt(), maxOf(a.y, b.y).toInt())
                    if (shot == null || !r.intersect(0, 0, shot.width, shot.height) || r.width() < 16 || r.height() < 16) {
                        toast("Picture not saved, try a bigger box")
                    } else {
                        val name = "tpl_${System.currentTimeMillis()}.png"
                        File(filesDir, name).outputStream().use {
                            Bitmap.createBitmap(shot, r.left, r.top, r.width(), r.height()).compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                        save("img:$name")
                    }
                }
            }, 400L)
        }
    }
    dialog(builder().setTitle("Detect").setView(box)
        .setPositiveButton("Find + press") { _, _ -> add(ActionType.FIND) }
        .setNeutralButton("If found") { _, _ -> add(ActionType.IF) })
}
