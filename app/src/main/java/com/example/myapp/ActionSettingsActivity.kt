package com.example.myapp

import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.example.myapp.storage.ActionStore
import com.example.myapp.storage.ActionType
import com.example.myapp.storage.CustomAction
import com.example.myapp.storage.CustomActions

/**
 * The settings of one step of the custom list, shown as a dialog (like an auto clicker's "Tap Settings"):
 * touch and hold time, delay after the step, repetitions and anti-detection. Opened by tapping a marker
 * in the click window, or from Builder > Steps. Every time is in milliseconds, from and to.
 */
class ActionSettingsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_INDEX = "index"

        /** Set when the screen really opened, so the floating window can tell if Android blocked it. */
        @Volatile
        var opened = false
    }

    private var index = -1
    private lateinit var data: CustomActions
    private lateinit var action: CustomAction

    private var holdMin: EditText? = null
    private var holdMax: EditText? = null
    private lateinit var waitMin: EditText
    private lateinit var waitMax: EditText
    private lateinit var repeatInput: EditText
    private var antiDetection: CheckBox? = null
    private var offsetInput: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        opened = true
        index = intent.getIntExtra(EXTRA_INDEX, -1)
        data = ActionStore.load(this)
        val found = data.actions.getOrNull(index)
        if (found == null) {
            Toast.makeText(this, "That step no longer exists", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        action = found
        val content = buildUi()
        setContentView(content)
    }

    private fun typeName(): String = when (action.type) {
        ActionType.CLICK -> "Tap"
        ActionType.DRAG -> "Swipe"
        ActionType.HOLD -> "Hold"
        ActionType.UNTIL -> "Repeat until"
        ActionType.GROUP -> "Group"
        ActionType.IFBLOCK -> "If block"
        ActionType.ELSE -> "Else"
        ActionType.END -> "End"
        ActionType.RUNSCRIPT -> "Run Termux script"
        ActionType.WAITVALUE -> "Wait for value"
        ActionType.SETVAL -> "Set value"
        ActionType.WAITFOR -> "Wait for"
        ActionType.COPY -> "Copy text"
        ActionType.CALL -> "Call function"
        ActionType.IFVAL -> "If value"
        ActionType.READ -> "Read value"
        ActionType.IF -> "If found"
        ActionType.FIND -> "Find and press"
        ActionType.WAIT -> "Wait"
        ActionType.SORT -> "Sort"
        ActionType.MERGE -> "Merge"
        ActionType.SUMMON -> "Summon"
    }

    private fun number(value: Long): EditText = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(value.toString())
    }

    private fun label(box: LinearLayout, text: String) {
        box.addView(TextView(this).apply {
            this.text = text
            textSize = 12f
            setTextColor(getColor(R.color.text_secondary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
        })
    }

    /** Two boxes side by side: from and to. */
    private fun pair(box: LinearLayout, a: EditText, b: EditText) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val first = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        first.marginEnd = (6 * resources.displayMetrics.density).toInt()
        val second = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        second.marginStart = (6 * resources.displayMetrics.density).toInt()
        row.addView(a, first)
        row.addView(b, second)
        box.addView(row)
    }

    private fun buildUi(): View {
        val dp = resources.displayMetrics.density
        fun px(value: Int) = (value * dp).toInt()

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(16), px(16), px(20))
            setBackgroundColor(getColor(R.color.app_background))
        }

        val header = MaterialCardView(this).apply {
            radius = px(16).toFloat()
            cardElevation = px(1).toFloat()
            setCardBackgroundColor(getColor(R.color.surface))
            strokeWidth = px(1)
            setStrokeColor(getColor(R.color.outline))
        }
        val headerContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(14), px(16), px(14))
        }
        headerContent.addView(TextView(this).apply {
            text = "${typeName()} settings #${index + 1}"
            textSize = 20f
            setTextColor(getColor(R.color.text_primary))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        headerContent.addView(TextView(this).apply {
            text = "Configure timing, repetitions and gesture behavior for this step."
            textSize = 12f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, px(5), 0, 0)
        })
        header.addView(headerContent)
        box.addView(header)

        val formCard = MaterialCardView(this).apply {
            radius = px(16).toFloat()
            cardElevation = px(1).toFloat()
            setCardBackgroundColor(getColor(R.color.surface))
            strokeWidth = px(1)
            setStrokeColor(getColor(R.color.outline))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = px(12)
            layoutParams = lp
        }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(8), px(16), px(16))
        }

        val hasHold = action.type == ActionType.CLICK || action.type == ActionType.DRAG ||
            action.type == ActionType.HOLD || action.type == ActionType.WAIT
        if (hasHold) {
            label(
                form, when (action.type) {
                    ActionType.CLICK -> "Touch & hold duration (milliseconds), from / to"
                    ActionType.DRAG -> "Swipe duration (milliseconds), from / to"
                    ActionType.HOLD -> "Hold duration (milliseconds), from / to"
                    else -> "Wait duration (milliseconds), from / to"
                }
            )
            val a = number(action.holdMin)
            val b = number(action.holdMax)
            holdMin = a
            holdMax = b
            pair(form, a, b)
        }

        label(form, "Delay after this step (milliseconds), from / to")
        waitMin = number(action.waitMin)
        waitMax = number(action.waitMax)
        pair(form, waitMin, waitMax)

        label(form, "Number of repetitions")
        repeatInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(action.repeat.toString())
        }
        form.addView(repeatInput)

        if (action.type == ActionType.CLICK || action.type == ActionType.DRAG || action.type == ActionType.HOLD) {
            val check = CheckBox(this).apply {
                text = "Randomize touch position slightly (anti-detection)"
                isChecked = action.jitter > 0
            }
            antiDetection = check
            form.addView(check)
            label(form, "Random position offset (pixels)")
            val offset = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText((if (action.jitter > 0) action.jitter else 6).toString())
            }
            offsetInput = offset
            form.addView(offset)
        }

        formCard.addView(form)
        box.addView(formCard)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, px(12), 0, 0)
        }
        buttons.addView(Button(this).apply {
            text = "Delete"
            setTextColor(getColor(R.color.error))
            backgroundTintList = ColorStateList.valueOf(getColor(R.color.surface_variant))
            setOnClickListener { delete() }
        })
        buttons.addView(Button(this).apply {
            text = "Cancel"
            setTextColor(getColor(R.color.text_primary))
            backgroundTintList = ColorStateList.valueOf(getColor(R.color.surface_variant))
            setOnClickListener { finish() }
        })
        buttons.addView(Button(this).apply {
            text = "Save changes"
            setOnClickListener { save() }
        })
        box.addView(buttons)

        return ScrollView(this).apply {
            setBackgroundColor(getColor(R.color.app_background))
            addView(box)
        }
    }

    private fun readLong(e: EditText, fallback: Long, lo: Long, hi: Long): Long =
        e.text.toString().toLongOrNull()?.coerceIn(lo, hi) ?: fallback

    private fun save() {
        val hm = holdMin
        val hx = holdMax
        if (hm != null && hx != null) {
            val lo = readLong(hm, action.holdMin, 0L, 86_400_000L)
            action.holdMin = lo
            action.holdMax = readLong(hx, action.holdMax, 0L, 86_400_000L).coerceAtLeast(lo)
        }
        val wlo = readLong(waitMin, action.waitMin, 0L, 3_600_000L)
        action.waitMin = wlo
        action.waitMax = readLong(waitMax, action.waitMax, 0L, 3_600_000L).coerceAtLeast(wlo)
        action.repeat = (repeatInput.text.toString().toIntOrNull() ?: action.repeat).coerceIn(1, 1_000_000)
        val check = antiDetection
        if (check != null) {
            val size = (offsetInput?.text.toString().toIntOrNull() ?: 6).coerceIn(0, 200)
            action.jitter = if (check.isChecked) (if (size == 0) 6 else size) else 0
        }
        ActionStore.save(this, data)
        AutomationService.instance?.refreshMarkers()
        finish()
    }

    private fun delete() {
        data.actions.removeAt(index)
        ActionStore.save(this, data)
        AutomationService.instance?.refreshMarkers()
        finish()
    }
}
