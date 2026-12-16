package com.example.myapp

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.myapp.storage.ActionStore
import com.example.myapp.storage.ActionType
import com.example.myapp.storage.CustomAction
import com.example.myapp.storage.LoadoutStore
import com.google.android.material.card.MaterialCardView

/** Values, reusable functions and Termux tools used by advanced workflow steps. */
class LogicFragment : Fragment() {

    private lateinit var root: LinearLayout
    private fun values() = requireContext().getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
    private fun fns() = requireContext().getSharedPreferences("myapp_functions", Context.MODE_PRIVATE)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val dp = resources.displayMetrics.density
        root = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * dp).toInt(), (16 * dp).toInt(), (18 * dp).toInt(), (28 * dp).toInt())
            setBackgroundColor(android.graphics.Color.rgb(243, 245, 250))
        }
        return ScrollView(requireContext()).apply {
            fillViewport = true
            addView(root)
        }
    }

    override fun onResume() {
        super.onResume()
        draw()
    }

    private fun section(title: String, description: String): LinearLayout {
        val dp = resources.displayMetrics.density
        val content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
        }
        content.addView(TextView(requireContext()).apply {
            text = title
            textSize = 17f
            setTextColor(android.graphics.Color.rgb(23, 32, 51))
            setTypeface(typeface, Typeface.BOLD)
        })
        if (description.isNotBlank()) content.addView(TextView(requireContext()).apply {
            text = description
            textSize = 12f
            setTextColor(android.graphics.Color.rgb(104, 115, 134))
            setPadding(0, (4 * dp).toInt(), 0, (8 * dp).toInt())
        })
        root.addView(MaterialCardView(requireContext()).apply {
            setRadius(20f * dp)
            cardElevation = 1f * dp
            setCardBackgroundColor(android.graphics.Color.WHITE)
            setStrokeWidth((1 * dp).toInt())
            setStrokeColor(android.graphics.Color.rgb(226, 231, 240))
            addView(content)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.bottomMargin = (12 * dp).toInt()
            layoutParams = lp
        })
        return content
    }

    private fun row(parent: LinearLayout, label: String, subtitle: String? = null, action: () -> Unit) {
        val dp = resources.displayMetrics.density
        val item = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((4 * dp).toInt(), (11 * dp).toInt(), (4 * dp).toInt(), (11 * dp).toInt())
            isClickable = true
            isFocusable = true
            setBackgroundResource(android.R.drawable.list_selector_background)
            setOnClickListener { action() }
        }
        item.addView(TextView(requireContext()).apply {
            text = label
            textSize = 14f
            setTextColor(android.graphics.Color.rgb(34, 45, 66))
            setTypeface(typeface, Typeface.BOLD)
        })
        if (!subtitle.isNullOrBlank()) item.addView(TextView(requireContext()).apply {
            text = subtitle
            textSize = 11f
            setTextColor(android.graphics.Color.rgb(104, 115, 134))
            setPadding(0, (3 * dp).toInt(), 0, 0)
        })
        parent.addView(item, LinearLayout.LayoutParams(-1, -2))
    }

    private fun draw() {
        root.removeAllViews()
        val dp = resources.displayMetrics.density
        root.addView(TextView(requireContext()).apply {
            text = "Advanced workflow logic"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(android.graphics.Color.rgb(23, 32, 51))
        })
        root.addView(TextView(requireContext()).apply {
            text = "Create reusable actions, store values from the screen, and connect supported Termux scripts."
            textSize = 13f
            setTextColor(android.graphics.Color.rgb(104, 115, 134))
            setPadding(0, (4 * dp).toInt(), 0, (14 * dp).toInt())
        })

        val termux = section("Termux integration", "Use the supported broadcast commands to run named functions or send copied text to Termux.")
        val token = TermuxReceiver.token(requireContext())
        val command = "am broadcast -n com.example.myapp/.TermuxReceiver -a x --es token $token --es cmd \"run NAME\""
        row(termux, "Copy command template", "Change NAME to a saved function, or use list, stop, tap X Y, or set NAME VALUE.") {
            copy("cmd", command)
        }
        val setup = "mkdir -p ~/.termux; echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-reload-settings"
        row(termux, "Copy Termux setup command", "Run it once in Termux, restart Termux, then enable the permission below.") {
            copy("setup", setup)
        }
        row(termux, "Allow MyApp to run Termux commands", "Grant the Android permission used by RUNSCRIPT steps.") {
            requestPermissions(arrayOf("com.termux.permission.RUN_COMMAND"), 7)
        }

        val valueSection = section("Values", "Named text or numbers. Read-value and set-value steps can update them; conditions can check them.")
        values().all.entries.sortedBy { it.key }.forEach { (key, value) ->
            row(valueSection, "$key = ${value.toString().ifEmpty { "(empty)" }}", "Tap to edit or delete this value.") {
                editValue(key, value.toString())
            }
        }
        if (values().all.isEmpty()) {
            row(valueSection, "No saved values", "Values appear here after a workflow creates one.") { }
        }
        row(valueSection, "＋  Create a value", "Add a named variable manually.") { editValue("", "") }

        val functionSection = section("Reusable functions", "Save a sequence as a named function, then call it from another workflow.")
        fns().all.keys.sorted().forEach { name ->
            val count = ActionStore.load(requireContext(), "fn_$name").actions.size
            row(functionSection, name, "$count step(s) · Tap to inspect, copy or delete.") { functionMenu(name) }
        }
        if (fns().all.isEmpty()) {
            row(functionSection, "No functions saved yet", "Use the ƒx tool in the floating click window to save the current sequence.") { }
        }
    }

    private fun copy(label: String, text: String) {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
        Toast.makeText(requireContext(), "Copied", Toast.LENGTH_SHORT).show()
    }

    private fun editValue(name: String, value: String) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val dp = resources.displayMetrics.density
            setPadding((20 * dp).toInt(), 0, (20 * dp).toInt(), 0)
        }
        val keyInput = EditText(requireContext()).apply { hint = "Name, e.g. counter"; setText(name) }
        val valueInput = EditText(requireContext()).apply { hint = "Value"; setText(value) }
        layout.addView(keyInput)
        layout.addView(valueInput)
        AlertDialog.Builder(requireContext()).setTitle("Value").setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val key = keyInput.text.toString().trim()
                if (key.isNotEmpty()) values().edit().remove(name).putString(key, valueInput.text.toString().trim()).apply()
                draw()
            }
            .setNeutralButton("Delete") { _, _ -> values().edit().remove(name).apply(); draw() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun describe(index: Int, action: CustomAction) = "${index + 1}. " + when (action.type) {
        ActionType.CLICK, ActionType.HOLD -> "${action.type.name.lowercase()} at (${action.x1}, ${action.y1}) ${action.holdMin} ms"
        ActionType.DRAG -> "swipe (${action.x1}, ${action.y1}) to (${action.x2}, ${action.y2})"
        ActionType.READ -> "read box (${action.x1}, ${action.y1})-(${action.x2}, ${action.y2}) into ${action.target}"
        ActionType.CALL -> "call ${action.target}"
        ActionType.IFVAL -> action.target.split("|").let { parts -> "if ${parts.getOrElse(0) { "" }} = ${parts.getOrElse(1) { "" }}: ${parts.getOrElse(2) { "" }}, else ${parts.getOrElse(3) { "" }.ifEmpty { "nothing" }}" }
        ActionType.IF -> "if found ${action.target}, else skip ${action.skip}"
        ActionType.FIND -> "find ${action.target}, press ${action.holdMin} ms"
        else -> action.type.name.lowercase()
    }

    private fun functionMenu(name: String) {
        val steps = ActionStore.load(requireContext(), "fn_$name").actions
        AlertDialog.Builder(requireContext()).setTitle(name)
            .setMessage(steps.mapIndexed { index, action -> describe(index, action) }.joinToString("\n").ifEmpty { "(empty)" })
            .setPositiveButton("Copy to current list") { _, _ ->
                val current = ActionStore.load(requireContext())
                val function = ActionStore.load(requireContext(), "fn_$name")
                if (current.screenWidth == 0) {
                    current.screenWidth = function.screenWidth
                    current.screenHeight = function.screenHeight
                }
                current.actions.addAll(function.actions)
                ActionStore.save(requireContext(), current)
                Toast.makeText(requireContext(), "Copied to the Builder tab", Toast.LENGTH_LONG).show()
            }
            .setNeutralButton("Delete") { _, _ ->
                fns().edit().remove(name).apply()
                java.io.File(requireContext().filesDir, LoadoutStore.actionsFileName("fn_$name")).delete()
                draw()
            }
            .setNegativeButton("Close", null).show()
    }
}
