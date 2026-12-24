package io.github.odlaver.tepi

import android.content.Intent
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

// Full request; Allow below its last line. Questions and plans answered here
class Request : Page() {
    private val id get() = intent.getIntExtra(Confirm.ID, -1)
    private var open = false
    private var sent = false
    // Question index to picked options and "Other" text; kept across rebuilds
    private val picks = HashMap<Int, MutableSet<Int>>()
    private val others = HashMap<Int, String>()

    private fun ask() = Listener.instance?.pc?.asks?.firstOrNull { it.id == id }

    // The laptop may answer first
    private val poll = object : Runnable {
        override fun run() {
            if (open && ask() == null) rebuild()
            if (open) col.postDelayed(this, 1000)
        }
    }

    override fun onResume() {
        super.onResume()
        if (sent && ask() == null) finish() else poll.run()
    }

    override fun onPause() {
        col.removeCallbacks(poll)
        super.onPause()
    }

    override fun build() {
        val it = ask()
        open = it != null
        if (it == null) {
            header(getString(R.string.laptop))
            note(getString(R.string.request_gone))
            return
        }
        if (it.question) { question(it); return }
        if (it.isPlan) { plan(it); return }
        header(getString(R.string.agent_asks, it.agent, it.tool))
        val about = (listOf(it.project, it.note) + it.flags).filter { s -> s.isNotEmpty() }.joinToString(" · ")
        if (about.isNotEmpty()) note(about)
        val g = group()
        g.addView(text(it.detail.ifEmpty { it.key }, 13f, ink).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
        })
        if (it.cut) note(getString(R.string.request_cut))
        val acts = actions()
        acts.addView(button(getString(R.string.deny), false, Icon.Close) { Listener.instance?.pc?.decide(id, "deny"); finish() })
        if (!it.cut) acts.addView(button(getString(R.string.allow), icon = Icon.Check) {
            sent = true
            startActivity(Intent(this, Confirm::class.java).putExtra(Confirm.ID, id).putExtra(Confirm.WHAT, it.key).putExtra(Confirm.SEEN, true))
        }, beside())
    }

    private fun actions(): LinearLayout {
        val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        col.addView(acts, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dpi(16f) })
        return acts
    }

    private fun beside() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dpi(8f) }

    // Answer for one question, null while unanswered; same rule as the laptop
    private fun value(q: AskQuestion, qi: Int): String? {
        val other = others[qi].orEmpty().replace('\n', ' ').trim()
        val chosen = picks[qi].orEmpty()
        if (!q.multi) return other.ifEmpty { chosen.firstOrNull()?.let { q.options.getOrNull(it)?.label } }
        val parts = q.options.indices.filter { it in chosen }.map { q.options[it].label } + listOfNotNull(other.ifEmpty { null })
        return if (parts.isEmpty()) null else parts.joinToString(", ")
    }

    private fun question(it: AgentAsk) {
        header(getString(R.string.agent_question, it.agent))
        val about = listOf(it.project, it.note).filter { s -> s.isNotEmpty() }.joinToString(" · ")
        if (about.isNotEmpty()) note(about)
        lateinit var send: TextView
        fun ready() = it.questions.indices.all { i -> value(it.questions[i], i) != null }
        fun refresh() { val ok = ready(); send.isEnabled = ok; send.alpha = if (ok) 1f else 0.4f }
        it.questions.forEachIndexed { qi, q ->
            val hint = getString(if (q.multi) R.string.ask_pick_any else R.string.ask_pick_one)
            label(if (q.header.isNotEmpty()) "${q.header} · $hint" else hint)
            val g = group()
            g.addView(heading(text(q.question, 16f, ink)).apply { setPadding(dpi(16f), dpi(14f), dpi(16f), dpi(12f)) })
            val chosen = picks.getOrPut(qi) { mutableSetOf() }
            val rows = ArrayList<LinearLayout>()
            lateinit var other: EditText
            fun mark() = rows.forEachIndexed { oi, r -> show(r, oi in chosen) }
            q.options.forEachIndexed { oi, op ->
                line(g)
                val r = option(op.label, op.description)
                val act = {
                    if (q.multi) { if (!chosen.remove(oi)) chosen.add(oi) }
                    else {
                        chosen.clear()
                        chosen.add(oi)
                        // Picking an option drops the free text
                        if (other.text.isNotEmpty()) other.setText("")
                    }
                    mark()
                    refresh()
                }
                if (q.multi) r.check(18f, ink, act) else r.radio(18f, ink, act)
                g.addView(r)
                rows.add(r)
            }
            other = field(getString(R.string.ask_other), value = others[qi].orEmpty()).apply {
                id = "ask.other.$qi".hashCode() and 0xFFFFFF or 1
                tag = "ask.other.$qi"
            }
            other.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    others[qi] = s?.toString().orEmpty()
                    // Single choice: own words replace the pick
                    if (!q.multi && others[qi].orEmpty().isNotBlank() && chosen.isNotEmpty()) { chosen.clear(); mark() }
                    refresh()
                }
            })
            form(g, other)
            mark()
        }
        val acts = actions()
        acts.addView(button(getString(R.string.deny), false, Icon.Close) { Listener.instance?.pc?.decide(id, "deny"); finish() })
        send = button(getString(R.string.ask_send), icon = Icon.Check) {
            val map = it.questions.mapIndexedNotNull { i, q -> value(q, i)?.let { v -> q.question to v } }.toMap()
            if (map.size == it.questions.size) { Listener.instance?.pc?.answer(id, map); finish() }
        }
        acts.addView(send, beside())
        terminal()
        refresh()
    }

    private fun plan(it: AgentAsk) {
        header(getString(R.string.agent_plan, it.agent))
        val about = listOf(it.project, it.note).filter { s -> s.isNotEmpty() }.joinToString(" · ")
        if (about.isNotEmpty()) note(about)
        val g = group()
        g.addView(text(it.plan.ifEmpty { it.detail }, 13f, ink).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dpi(14f), dpi(12f), dpi(14f), dpi(12f))
        })
        if (it.planCut) note(getString(R.string.plan_cut))
        label(getString(R.string.plan_feedback))
        val fg = group()
        val feedback = field(getString(R.string.plan_feedback_hint)).apply {
            tag = "plan.feedback"
            setSingleLine(false)
            ellipsize = null
            maxLines = 6
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        form(fg, feedback)
        val acts = actions()
        acts.addView(button(getString(R.string.plan_keep), false, Icon.Close) {
            Listener.instance?.pc?.plan(id, false, feedback.text.toString().trim())
            finish()
        })
        // Only a plan shown whole can be approved here
        if (!it.planCut) acts.addView(button(getString(R.string.plan_approve), icon = Icon.Check) {
            sent = true
            startActivity(Intent(this, Confirm::class.java).putExtra(Confirm.ID, id).putExtra(Confirm.WHAT, getString(R.string.plan_approve)).putExtra(Confirm.PLAN, true))
        }, beside())
        terminal()
    }

    // Back to the terminal prompt
    private fun terminal() {
        note(getString(R.string.ask_terminal_note))
        addButton(button(getString(R.string.ask_terminal), false, Icon.Laptop) { Listener.instance?.pc?.terminal(id); finish() }, 8f)
    }

    // Label, description, check at the end when picked
    private fun option(label: String, desc: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dpi(52f)
        setPadding(dpi(16f), dpi(8f), dpi(16f), dpi(8f))
        background = ripple(null)
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(label, 16f, ink))
            if (desc.isNotEmpty()) addView(small(desc).apply { setPadding(0, dpi(2f), 0, 0) })
        }
        addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(View(context).apply { background = IconDrawable(Icon.Check, ink, dpi(20f)) }, LinearLayout.LayoutParams(dpi(20f), dpi(20f)).apply { marginStart = dpi(12f) })
        contentDescription = if (desc.isEmpty()) label else "$label, $desc"
    }

    private fun show(row: LinearLayout, on: Boolean) {
        row.isSelected = on
        row.getChildAt(1).visibility = if (on) View.VISIBLE else View.INVISIBLE
        ((row.getChildAt(0) as LinearLayout).getChildAt(0) as TextView).typeface = if (on) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}
