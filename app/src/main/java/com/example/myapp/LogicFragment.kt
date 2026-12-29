package com.example.myapp

import android.content.Context
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.example.myapp.storage.*

/** The Builder > Values & Functions destination: see, set, copy and delete everything the if / else steps use. */
class LogicFragment : Fragment() {

    private lateinit var box: LinearLayout
    private fun values() = requireContext().getSharedPreferences("myapp_values", Context.MODE_PRIVATE)
    private fun fns() = requireContext().getSharedPreferences("myapp_functions", Context.MODE_PRIVATE)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val dp = resources.displayMetrics.density
        box = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (20 * dp).toInt())
            setBackgroundColor(requireContext().getColor(R.color.app_background))
        }
        return ScrollView(requireContext()).apply {
            setBackgroundColor(requireContext().getColor(R.color.app_background))
            addView(box)
        }
    }

    override fun onResume() { super.onResume(); draw() }

    private fun text(t: String, size: Float = 16f, click: (() -> Unit)? = null) = TextView(requireContext()).apply {
        val dp = resources.displayMetrics.density
        text = t
        textSize = size
        setTextColor(requireContext().getColor(if (size <= 12f) R.color.text_secondary else R.color.text_primary))
        setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
        if (size >= 20f) {
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding((4 * dp).toInt(), (20 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt())
        }
        if (click != null) {
            minHeight = (52 * dp).toInt()
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_surface_card)
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.bottomMargin = (6 * dp).toInt()
            layoutParams = params
            isClickable = true
            isFocusable = true
            setOnClickListener { click() }
        }
    }

    private fun draw() {
        box.removeAllViews()
        val t = TermuxReceiver.token(requireContext())
        val helper = """mkdir -p "${'$'}PREFIX/bin"
cat > "${'$'}PREFIX/bin/myapp" <<'MYAPP_BRIDGE_EOF'
#!/data/data/com.termux/files/usr/bin/sh
TOKEN='$t'
am broadcast -n com.example.myapp/.TermuxReceiver -a com.example.myapp.TERMUX_BRIDGE --es token "${'$'}TOKEN" --es cmd "${'$'}*"
MYAPP_BRIDGE_EOF
chmod 700 "${'$'}PREFIX/bin/myapp"
myapp ping"""
        box.addView(text("Termux Bridge v2", 20f))
        box.addView(text("Two-way communication is available. Termux can read/write MyApp values, start saved functions or the active sequence, inspect steps/status, send taps and stop jobs. MyApp can run Termux scripts and receive their stdout, stderr and exit code.", 12f))
        box.addView(text("Copy Termux helper (token included)", 15f) {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("MyApp Termux Bridge", helper))
            Toast.makeText(requireContext(), "Bridge helper copied. Paste it into Termux.", Toast.LENGTH_LONG).show()
        })
        box.addView(text("Run the copied helper in Termux. Then use: myapp ping | status | steps | get NAME | getall | set NAME VALUE | run FUNCTION result_name | run @list result_name | tap X Y [MS] | hold X Y MS | swipe X1 Y1 X2 Y2 [MS] | pause | resume | loadout ID | stop", 12f))
        val setup = "mkdir -p ~/.termux; touch ~/.termux/termux.properties; grep -qxF 'allow-external-apps=true' ~/.termux/termux.properties || echo 'allow-external-apps=true' >> ~/.termux/termux.properties; termux-reload-settings"
        box.addView(text("Enable external app commands in Termux (one-time setup)", 15f) {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Termux setup", setup))
            Toast.makeText(requireContext(), "Setup command copied. Run it in Termux, then restart Termux.", Toast.LENGTH_LONG).show()
        })
        box.addView(text("Allow MyApp to run Termux commands (Android permission)") {
            requestPermissions(arrayOf("com.termux.permission.RUN_COMMAND"), 7)
        })
        box.addView(text("MyApp → Termux result values", 16f))
        box.addView(text("For a Run Termux Script step with status name 'job', MyApp stores job = done/failed, job.stdout, job.stderr and job.exit_code. Script output is capped at 12 KB per stream. A script can also call 'myapp set NAME VALUE' to update a separate MyApp value.", 12f))
        box.addView(text("Values", 20f))
        box.addView(text("Named numbers or words. A Read-value step fills one from the screen; an If value step checks it. Tap one to change or delete it.", 12f))
        values().all.entries.sortedBy { it.key }.forEach { (k, v) ->
            box.addView(text("$k = ${v.toString().ifEmpty { "(empty)" }}") { editValue(k, v.toString()) })
        }
        if (values().all.isEmpty()) box.addView(text("No values yet. A Read value step, a Set value step or Termux creates them, or add one here.", 14f))
        box.addView(text("＋ New value") { editValue("", "") })
        box.addView(text("Functions", 20f))
        box.addView(text("Named groups of steps. Make one in the click window (ƒx) from the current steps. Tap one to see its steps.", 12f))
        fns().all.keys.sorted().forEach { n ->
            box.addView(text("$n  (${ActionStore.load(requireContext(), "fn_$n").actions.size} steps)") { functionMenu(n) })
        }
        if (fns().all.isEmpty()) box.addView(text("(none yet)", 14f))
    }

    private fun editValue(name: String, value: String) {
        val l = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        val n = EditText(requireContext()).apply { hint = "Name, e.g. dash"; setText(name) }
        val v = EditText(requireContext()).apply { hint = "Value"; setText(value) }
        l.addView(n); l.addView(v)
        AlertDialog.Builder(requireContext()).setTitle("Value").setView(l)
            .setPositiveButton("Save") { _, _ ->
                if (n.text.isNotBlank()) values().edit().remove(name).putString(n.text.toString().trim(), v.text.toString().trim()).apply()
                draw()
            }
            .setNeutralButton("Delete") { _, _ -> values().edit().remove(name).apply(); draw() }
            .setNegativeButton("Cancel", null).show()
    }

    private fun describe(i: Int, a: CustomAction) = "${i + 1}. " + when (a.type) {
        ActionType.CLICK, ActionType.HOLD -> "${a.type.name.lowercase()} at (${a.x1}, ${a.y1}) ${a.holdMin} ms"
        ActionType.DRAG -> "swipe (${a.x1}, ${a.y1}) to (${a.x2}, ${a.y2})"
        ActionType.READ -> "read box (${a.x1}, ${a.y1})-(${a.x2}, ${a.y2}) into ${a.target}"
        ActionType.CALL -> "call ${a.target}"
        ActionType.IFVAL -> a.target.split("|").let { "if ${it[0]} = ${it[1]}: ${it[2]}, else ${it[3].ifEmpty { "nothing" }}" }
        ActionType.IF -> "if found ${a.target}, else skip ${a.skip}"
        ActionType.FIND -> "find ${a.target}, press ${a.holdMin} ms"
        else -> a.type.name.lowercase()
    }

    private fun functionMenu(name: String) {
        val steps = ActionStore.load(requireContext(), "fn_$name").actions
        AlertDialog.Builder(requireContext()).setTitle(name)
            .setMessage(steps.mapIndexed { i, a -> describe(i, a) }.joinToString("\n").ifEmpty { "(empty)" })
            .setPositiveButton("Copy to current list") { _, _ ->
                val cur = ActionStore.load(requireContext())
                val fn = ActionStore.load(requireContext(), "fn_$name")
                if (cur.screenWidth == 0) { cur.screenWidth = fn.screenWidth; cur.screenHeight = fn.screenHeight }
                cur.actions.addAll(fn.actions)
                ActionStore.save(requireContext(), cur)
                Toast.makeText(requireContext(), "Copied to Builder > Steps: edit there, then save under the same name to replace it", Toast.LENGTH_LONG).show()
            }
            .setNeutralButton("Delete") { _, _ ->
                fns().edit().remove(name).apply()
                java.io.File(requireContext().filesDir, LoadoutStore.actionsFileName("fn_$name")).delete()
                draw()
            }
            .setNegativeButton("Close", null).show()
    }
}
