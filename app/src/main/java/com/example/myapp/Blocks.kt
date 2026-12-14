package com.example.myapp
import com.example.myapp.storage.ActionType
import com.example.myapp.storage.CustomAction

/** Works out which step comes next, so Group, If and Else blocks inside one flat list behave like nested blocks. */
class Blocks(private val list: List<CustomAction>) {
    private val rounds = HashMap<Int, Int>()
    private fun begins(i: Int) = list[i].type == ActionType.GROUP || list[i].type == ActionType.IFBLOCK

    /** The Else (when wanted) or End that belongs to the block started at [from]. */
    private fun scan(from: Int, wantElse: Boolean): Int {
        var depth = 0
        for (j in from + 1 until list.size) {
            if (begins(j)) depth++
            else if (list[j].type == ActionType.END) { if (depth == 0) return j; depth-- }
            else if (wantElse && depth == 0 && list[j].type == ActionType.ELSE) return j
        }
        return list.size
    }

    private fun beginOf(end: Int): Int {
        var depth = 0
        for (j in end - 1 downTo 0) {
            if (list[j].type == ActionType.END) depth++
            else if (begins(j)) { if (depth == 0) return j; depth-- }
        }
        return -1
    }

    fun next(i: Int, message: String): Int = when (list[i].type) {
        ActionType.GROUP -> { rounds[i] = 1; i + 1 }
        ActionType.IFBLOCK -> if (message == "yes") i + 1 else scan(i, true).let { e -> if (e < list.size && list[e].type == ActionType.ELSE) e + 1 else e }
        ActionType.ELSE -> scan(i, false)
        ActionType.END -> {
            val b = beginOf(i)
            val done = rounds[b] ?: 1
            if (b >= 0 && list[b].type == ActionType.GROUP && done < list[b].repeat) { rounds[b] = done + 1; b + 1 } else i + 1
        }
        else -> if (message == "skip") i + 1 + list[i].skip else i + 1
    }
}
