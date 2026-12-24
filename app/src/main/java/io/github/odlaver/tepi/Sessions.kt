package io.github.odlaver.tepi

import android.content.Intent
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout

// Agent sessions on the laptop; Claude Code ones take a command from here (laptop protocol 4).
// Sent as the session's next Stop reason on the laptop, never typed into a terminal.
class SessionsPage : Page() {
    private var open = false
    // What the page shows; a new list from the laptop rebuilds it
    private var shown: List<AgentRun>? = null
    private var shownOn = false
    private var shownOnline = false
    // Typed text by session handle, survives rebuilds
    private val typed = HashMap<Int, String>()

    private val poll = object : Runnable {
        override fun run() {
            val pc = Listener.instance?.pc
            // Never under the fingers: a box being typed in waits
            val typing = (currentFocus as? EditText)?.text?.isNotEmpty() == true
            if (open && pc != null && !typing && (pc.runs !== shown || pc.queueOn != shownOn || pc.online != shownOnline)) rebuild()
            if (open) col.postDelayed(this, 1000)
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the device check: a sent command leaves its box
        Listener.instance?.pc?.let { pc ->
            pc.sentCommand?.let { (h, t) ->
                if (typed[h]?.trim() == t) typed.remove(h)
                pc.sentCommand = null
                rebuild()
            }
        }
        open = true
        col.removeCallbacks(poll)
        poll.run()
    }

    override fun onPause() {
        open = false
        col.removeCallbacks(poll)
        super.onPause()
    }

    override fun build() {
        header(getString(R.string.sessions_title))
        val pc = Listener.instance?.pc
        shown = pc?.runs
        shownOn = pc?.queueOn == true
        shownOnline = pc?.online == true
        if (pc == null || !pc.paired) { note(getString(R.string.sessions_unpaired)); return }
        val runs = pc.runs
        if (!pc.online) note(getString(R.string.sessions_offline))
        if (runs.isEmpty()) { note(getString(R.string.agents_idle)); return }
        when {
            // Laptop before protocol 4: no handles, nothing to send to
            runs.none { it.handle > 0 } -> note(getString(R.string.cmd_old_laptop))
            !pc.queueOn && runs.any { it.commands } -> note(getString(R.string.cmd_off))
        }
        for (r in runs) session(pc, r)
    }

    private fun stateWord(s: String) = getString(when (s) {
        "working" -> R.string.st_working
        "waiting" -> R.string.st_waiting
        "done" -> R.string.st_done
        // Restored after a laptop restart
        "idle" -> R.string.st_idle
        else -> R.string.st_ready
    })

    // One line for the queued list
    private fun oneLine(s: String): String {
        val one = s.replace('\n', ' ').trim()
        return if (one.length > 140) one.take(139) + "\u2026" else one
    }

    private fun session(pc: Pc, r: AgentRun) {
        label(r.project.ifEmpty { getString(R.string.laptop) })
        val g = group()
        val title = listOf(r.agent, stateWord(r.state)).filter { it.isNotEmpty() }.joinToString(" \u00b7 ")
        row(g, title, r.activity.ifEmpty { null }, icon = Icon.Code, key = "run.${r.handle}.${r.project}")
        // Waiting for the next Stop; cancel needs no check, it only stops something
        for (q in r.queue) {
            val cancel = button(getString(R.string.cancel), false, Icon.Close) {
                pc.cancelCommand(q.id)
                rebuild()
            }
            row(g, oneLine(q.text), getString(R.string.cmd_queued_at, Words.time(q.at, this)), cancel, Icon.Note, key = "cmd.${q.id}")
        }
        if (!r.commands || r.handle <= 0 || !pc.queueOn) return
        if (r.queue.size >= MAX) { note(getString(R.string.cmd_full, MAX)); return }
        val h = r.handle
        val start = typed[h].orEmpty()
        val box = field(getString(R.string.cmd_hint), value = start).apply {
            tag = "cmd.box.$h"
            // Several boxes on one page: the text lives in the map, not in saved state
            isSaveEnabled = false
            setSingleLine(false)
            ellipsize = null
            maxLines = 6
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            contentDescription = getString(R.string.cmd_send_to, r.project)
            setSelection(start.length)
        }
        box.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { typed[h] = s?.toString().orEmpty() }
        })
        val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        acts.addView(button(getString(R.string.cmd_send), icon = Icon.Send) {
            val text = typed[h].orEmpty().trim()
            if (text.isEmpty()) { toast(getString(R.string.cmd_empty)); return@button }
            // Makes the agent act: fingerprint or screen lock first
            startActivity(Intent(this, Confirm::class.java).putExtra(Confirm.ID, h).putExtra(Confirm.COMMAND, text).putExtra(Confirm.WHAT, text))
        }.apply { tag = "cmd.send.$h" })
        form(g, box, acts)
        note(getString(R.string.cmd_note))
    }

    private companion object {
        // Same as the laptop: five waiting per session
        const val MAX = 5
    }
}
