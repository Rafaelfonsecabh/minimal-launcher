package dev.minimal.launcher

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView

/** Lista de apps para escolher o que fica num espaço da tela inicial. */
class PickerActivity : Activity() {

    companion object {
        const val EXTRA_SLOT = "slot"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val slot = intent.getIntExtra(EXTRA_SLOT, -1)
        if (slot !in 0 until Prefs.MAX_SLOTS) { finish(); return }

        enableEdgeToEdge()
        setContentView(R.layout.activity_picker)
        findViewById<View>(R.id.picker_root).applySystemBarPadding()
        findViewById<View>(R.id.cancel).setOnClickListener { finish() }

        val current = Prefs.slot(this, slot)?.let { Apps.decode(this, it) }
        findViewById<TextView>(R.id.title).setText(if (current != null) R.string.picker_change else R.string.picker_choose)

        // Apps que já estão em outros espaços aparecem mais apagados.
        val used = (0 until Prefs.slotCount(this)).mapNotNull { Prefs.slot(this, it) }.toSet()
        val apps = Apps.all(this)

        val list = findViewById<ListView>(R.id.list)
        if (current != null) {
            val rename = layoutInflater.inflate(R.layout.item_app, list, false) as TextView
            rename.text = getString(R.string.picker_rename)
            rename.textSize = 16f
            rename.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL))
            rename.setOnClickListener { askRename(current) }
            list.addHeaderView(rename, null, false)

            val clear = layoutInflater.inflate(R.layout.item_app, list, false) as TextView
            clear.text = getString(R.string.picker_clear, current.label)
            clear.setTextColor(getColor(R.color.danger))
            clear.textSize = 16f
            clear.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL))
            clear.setOnClickListener { Prefs.setSlot(this, slot, null); finish() }
            list.addHeaderView(clear, null, false)
        }
        list.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(position: Int) = apps[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = (convertView ?: layoutInflater.inflate(R.layout.item_app, parent, false)) as TextView
                val app = apps[position]
                view.text = app.label
                val isUsed = Apps.encode(this@PickerActivity, app) in used
                view.setTextColor(getColor(if (isUsed) R.color.muted else R.color.fg))
                return view
            }
        }
        list.setOnItemClickListener { parent, _, position, _ ->
            val app = parent.getItemAtPosition(position) as AppEntry
            Prefs.setSlot(this, slot, Apps.encode(this, app))
            finish()
        }
    }

    /** Nome que aparece na tela inicial. Vazio volta ao nome original do app. */
    private fun askRename(app: AppEntry) {
        val key = Apps.encode(this, app)
        val dp = resources.displayMetrics.density
        val input = EditText(this).apply {
            setText(Prefs.customLabel(this@PickerActivity, key) ?: app.label)
            setSelection(text.length)
            hint = getString(R.string.rename_hint)
            setSingleLine()
        }
        val box = FrameLayout(this).apply {
            val pad = (20 * dp).toInt()
            setPadding(pad, (8 * dp).toInt(), pad, 0)
            addView(input)
        }
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(R.string.rename_title)
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                val value = input.text.toString().trim()
                Prefs.setCustomLabel(this, key, value.takeIf { it.isNotEmpty() && it != app.label })
                finish()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
        input.requestFocus()
    }
}
