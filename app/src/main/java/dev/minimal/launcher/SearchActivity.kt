package dev.minimal.launcher

import android.app.Activity
import android.content.pm.LauncherApps
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import java.text.Normalizer

/**
 * Busca rápida (deslizar para baixo na tela inicial). Não é uma gaveta:
 * a lista começa vazia e só mostra apps conforme você digita. "Ir" no teclado abre o primeiro.
 */
class SearchActivity : Activity() {

    private class Result(val app: AppEntry, val label: String, val keys: List<String>)

    private lateinit var all: List<Result>
    private var results: List<Result> = emptyList()
    private val adapter = ResultAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_search)
        findViewById<View>(R.id.search_root).applySystemBarPadding(withKeyboard = true)

        // Busca pelo nome original e pelo nome que o usuário escolheu.
        all = Apps.all(this).map { app ->
            val custom = Prefs.customLabel(this, Apps.encode(this, app))
            Result(app, custom ?: app.label, listOfNotNull(custom, app.label).map(::normalize))
        }

        val list = findViewById<ListView>(R.id.results)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ -> launch(results[position]) }

        val query = findViewById<EditText>(R.id.query)
        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) = filter(s?.toString().orEmpty())
        })
        query.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                results.firstOrNull()?.let(::launch)
                true
            } else {
                false
            }
        }
        query.requestFocus()
        @Suppress("DEPRECATION")
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
    }

    private fun filter(text: String) {
        val q = normalize(text.trim())
        results = if (q.isEmpty()) {
            emptyList()
        } else {
            all.mapNotNull { r -> rank(r, q)?.let { it to r } }
                .sortedWith(compareBy({ it.first }, { it.second.label.lowercase() }))
                .map { it.second }
        }
        adapter.notifyDataSetChanged()
        findViewById<View>(R.id.empty).visibility = if (q.isNotEmpty() && results.isEmpty()) View.VISIBLE else View.GONE
    }

    /** 0 = o nome começa com o texto, 1 = alguma palavra começa, 2 = contém. Null = não combina. */
    private fun rank(r: Result, q: String): Int? = r.keys.mapNotNull { key ->
        when {
            key.startsWith(q) -> 0
            key.split(' ', '-', '.').any { it.startsWith(q) } -> 1
            key.contains(q) -> 2
            else -> null
        }
    }.minOrNull()

    private fun normalize(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    private fun launch(r: Result) {
        try {
            getSystemService(LauncherApps::class.java).startMainActivity(r.app.component, r.app.user, null, null)
        } catch (_: Exception) {
        }
        finish()
    }

    private inner class ResultAdapter : BaseAdapter() {
        override fun getCount() = results.size
        override fun getItem(position: Int) = results[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = (convertView ?: layoutInflater.inflate(R.layout.item_app, parent, false)) as TextView
            view.text = results[position].label
            return view
        }
    }
}
