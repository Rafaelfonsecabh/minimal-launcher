package dev.minimal.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Ajustes do launcher, em duas abas: papel de parede e tela inicial. */
class SettingsActivity : Activity() {

    private val dp by lazy { resources.displayMetrics.density }
    private lateinit var tabWall: TextView
    private lateinit var tabHome: TextView
    private lateinit var paneWall: View
    private lateinit var paneHome: View
    private val tiles = mutableListOf<Pair<Wallpaper, FrameLayout>>()

    private lateinit var notifStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.settings_root).applySystemBarPadding()
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        tabWall = findViewById(R.id.tab_wall)
        tabHome = findViewById(R.id.tab_home)
        paneWall = findViewById(R.id.pane_wall)
        paneHome = findViewById(R.id.pane_home)
        tabWall.setOnClickListener { selectTab(wall = true) }
        tabHome.setOnClickListener { selectTab(wall = false) }
        selectTab(wall = true)

        buildWallpaperGrid()
        setupHomePane()
    }

    override fun onResume() {
        super.onResume()
        // Atualiza quando o usuário volta da tela de permissão do Android.
        notifStatus.setText(if (NotificationDots.isEnabled(this)) R.string.dots_on else R.string.dots_off)
    }

    private fun selectTab(wall: Boolean) {
        styleTab(tabWall, wall)
        styleTab(tabHome, !wall)
        paneWall.visibility = if (wall) View.VISIBLE else View.GONE
        paneHome.visibility = if (wall) View.GONE else View.VISIBLE
    }

    private fun styleTab(tab: TextView, selected: Boolean) {
        tab.background = pill(if (selected) getColor(R.color.fg) else getColor(R.color.panel_2))
        tab.setTextColor(if (selected) Color.BLACK else getColor(R.color.muted))
        tab.isSelected = selected
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = 100 * dp
        setColor(color)
    }

    // ---------- Papel de parede ----------

    private fun buildWallpaperGrid() {
        val grid = findViewById<LinearLayout>(R.id.wall_grid)
        val screenWidth = resources.displayMetrics.widthPixels
        val current = Prefs.wallpaper(this)

        Wallpaper.entries.chunked(3).forEach { rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, (16 * dp).toInt())
            }
            for (col in 0 until 3) {
                val wallpaper = rowItems.getOrNull(col)
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    val m = (5 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { setMargins(m, 0, m, 0) }
                }
                if (wallpaper != null) {
                    val frame = FrameLayout(this).apply {
                        val pad = (3 * dp).toInt()
                        setPadding(pad, pad, pad, pad)
                    }
                    val preview = AspectView(this).apply {
                        background = WallpaperDrawable(wallpaper, dp, screenWidth)
                        clipToOutline = true
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: Outline) =
                                outline.setRoundRect(0, 0, view.width, view.height, 12 * dp)
                        }
                    }
                    frame.addView(preview)
                    val label = TextView(this).apply {
                        text = wallpaper.label
                        setTextColor(getColor(R.color.fg))
                        textSize = 13f
                        gravity = Gravity.CENTER
                        setPadding(0, (6 * dp).toInt(), 0, 0)
                    }
                    cell.addView(frame)
                    cell.addView(label)
                    cell.contentDescription = wallpaper.label
                    cell.setOnClickListener {
                        Prefs.setWallpaper(this, wallpaper)
                        markSelected(wallpaper)
                    }
                    tiles += wallpaper to frame
                }
                row.addView(cell)
            }
            grid.addView(row)
        }
        markSelected(current)
    }

    private fun markSelected(selected: Wallpaper) {
        for ((wallpaper, frame) in tiles) {
            frame.background = GradientDrawable().apply {
                cornerRadius = 15 * dp
                setStroke((2 * dp).toInt(), if (wallpaper == selected) getColor(R.color.fg) else Color.TRANSPARENT)
            }
            (frame.parent as View).isSelected = wallpaper == selected
        }
    }

    // ---------- Tela inicial ----------

    private fun setupHomePane() {
        val count = findViewById<TextView>(R.id.count)
        val minus = findViewById<View>(R.id.minus)
        val plus = findViewById<View>(R.id.plus)
        minus.background = pill(getColor(R.color.panel_2))
        plus.background = pill(getColor(R.color.panel_2))

        fun refresh() {
            val n = Prefs.slotCount(this)
            count.text = n.toString()
            minus.isEnabled = n > Prefs.MIN_SLOTS
            plus.isEnabled = n < Prefs.MAX_SLOTS
            minus.alpha = if (minus.isEnabled) 1f else 0.3f
            plus.alpha = if (plus.isEnabled) 1f else 0.3f
        }
        minus.setOnClickListener { Prefs.setSlotCount(this, Prefs.slotCount(this) - 1); refresh() }
        plus.setOnClickListener { Prefs.setSlotCount(this, Prefs.slotCount(this) + 1); refresh() }
        refresh()

        val sizes = listOf(R.string.size_small, R.string.size_medium, R.string.size_large)
        segmented(findViewById(R.id.seg_clock), sizes, Prefs.clockSize(this)) { Prefs.setClockSize(this, it) }
        segmented(findViewById(R.id.seg_names), sizes, Prefs.nameSize(this)) { Prefs.setNameSize(this, it) }
        segmented(
            findViewById(R.id.seg_align), listOf(R.string.align_left, R.string.align_center),
            if (Prefs.centered(this)) 1 else 0,
        ) { Prefs.setCentered(this, it == 1) }

        notifStatus = findViewById(R.id.notif_status)
        findViewById<View>(R.id.notif_row).setOnClickListener { openNotificationAccess() }

        findViewById<View>(R.id.clear_all).setOnClickListener {
            Prefs.clearSlots(this)
            Toast.makeText(this, R.string.cleared, Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.default_home).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            } catch (_: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }
}

/** Botões lado a lado em que só um fica marcado. */
private fun Activity.segmented(box: LinearLayout, labels: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val dp = resources.displayMetrics.density
    val views = labels.mapIndexed { index, label ->
        TextView(this).apply {
            setText(label)
            gravity = Gravity.CENTER
            textSize = 13f
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) marginStart = (6 * dp).toInt()
            }
        }
    }
    fun mark(current: Int) = views.forEachIndexed { i, v ->
        val on = i == current
        v.background = GradientDrawable().apply {
            cornerRadius = 100 * dp
            setColor(getColor(if (on) R.color.fg else R.color.panel_2))
        }
        v.setTextColor(if (on) Color.BLACK else getColor(R.color.muted))
        v.isSelected = on
    }
    views.forEachIndexed { i, v ->
        v.setOnClickListener { mark(i); onSelect(i) }
        box.addView(v)
    }
    mark(selected)
}

/** Abre a tela do Android para dar acesso às notificações. */
private fun Activity.openNotificationAccess() {
    val component = ComponentName(this, NotificationDotService::class.java)
    val intents = buildList {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            add(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
            )
        }
        add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
    for (intent in intents) {
        try {
            startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
}

/** View com altura igual ao dobro da largura (formato de tela de celular). */
class AspectView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w * 2)
    }
}
