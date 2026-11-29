package dev.minimal.launcher

import android.app.Activity
import android.app.AlertDialog
import android.Manifest
import android.content.pm.PackageManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/** Ajustes do launcher, em duas abas: papel de parede e tela inicial. */
class SettingsActivity : Activity() {

    private companion object {
        const val REQUEST_IMAGE = 1
        const val REQUEST_CALENDAR = 2
    }

    private val dp by lazy { resources.displayMetrics.density }
    private lateinit var tabWall: TextView
    private lateinit var tabHome: TextView
    private lateinit var paneWall: View
    private lateinit var paneHome: View
    private val tiles = mutableListOf<Pair<String, FrameLayout>>()

    /** Um quadradinho da grade. id null = botão de adicionar foto. */
    private class Tile(val id: String?, val label: String)

    private lateinit var notifStatus: TextView
    private var eventSwitch: Switch? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
        grid.removeAllViews()
        tiles.clear()
        val thumbWidth = resources.displayMetrics.widthPixels / 3

        val items = Wallpaper.entries.map { Tile(it.id, it.label) } +
            CustomWallpapers.list(this).mapIndexed { i, id -> Tile(id, getString(R.string.photo_n, i + 1)) } +
            Tile(null, getString(R.string.add_photo))

        items.chunked(3).forEach { rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 0, 0, (16 * dp).toInt())
            }
            for (col in 0 until 3) {
                val item = rowItems.getOrNull(col)
                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    val m = (5 * dp).toInt()
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { setMargins(m, 0, m, 0) }
                }
                if (item != null) {
                    cell.addView(tileFrame(item, thumbWidth))
                    cell.addView(TextView(this).apply {
                        text = item.label
                        setTextColor(getColor(if (item.id == null) R.color.muted else R.color.fg))
                        textSize = 13f
                        gravity = Gravity.CENTER
                        setPadding(0, (6 * dp).toInt(), 0, 0)
                    })
                    cell.contentDescription = item.label
                    val id = item.id
                    if (id == null) {
                        cell.setOnClickListener { pickImage() }
                    } else {
                        cell.setOnClickListener {
                            Prefs.setWallpaperId(this, id)
                            markSelected(id)
                        }
                        if (CustomWallpapers.isCustom(id)) {
                            cell.setOnLongClickListener { confirmRemove(id); true }
                        }
                    }
                }
                row.addView(cell)
            }
            grid.addView(row)
        }
        markSelected(Prefs.wallpaperId(this))
    }

    private fun tileFrame(item: Tile, thumbWidth: Int): FrameLayout {
        val frame = FrameLayout(this).apply {
            val pad = (3 * dp).toInt()
            setPadding(pad, pad, pad, pad)
        }
        val preview = AspectView(this).apply {
            background = if (item.id != null) {
                wallpaperDrawable(this@SettingsActivity, item.id, thumbWidth)
            } else {
                GradientDrawable().apply {
                    cornerRadius = 12 * dp
                    setColor(getColor(R.color.panel))
                    setStroke((1.5f * dp).toInt(), getColor(R.color.muted), 6 * dp, 5 * dp)
                }
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, 12 * dp)
            }
        }
        frame.addView(preview)
        if (item.id == null) {
            frame.addView(TextView(this).apply {
                text = getString(R.string.plus_sign)
                textSize = 34f
                setTextColor(getColor(R.color.muted))
                gravity = Gravity.CENTER
                typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
            }, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        } else {
            tiles += item.id to frame
        }
        return frame
    }

    private fun markSelected(selected: String) {
        for ((id, frame) in tiles) {
            frame.background = GradientDrawable().apply {
                cornerRadius = 15 * dp
                setStroke((2 * dp).toInt(), if (id == selected) getColor(R.color.fg) else Color.TRANSPARENT)
            }
            (frame.parent as View).isSelected = id == selected
        }
    }

    /** Abre o seletor de fotos do Android. Não precisa de permissão de armazenamento. */
    private fun pickImage() {
        val intents = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Intent(MediaStore.ACTION_PICK_IMAGES))
            add(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"))
            add(Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"))
        }
        for (intent in intents) {
            try {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQUEST_IMAGE)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(this, R.string.photo_error, Toast.LENGTH_SHORT).show()
    }

    // ---------- Interruptores ----------

    private fun setupToggles() {
        val box = findViewById<LinearLayout>(R.id.toggles)
        sectionLabel(box, R.string.section_info)
        switchRow(box, R.string.toggle_battery, R.string.toggle_battery_hint, Prefs.showBattery(this)) { on, _ ->
            Prefs.setShowBattery(this, on)
        }
        switchRow(box, R.string.toggle_alarm, R.string.toggle_alarm_hint, Prefs.showAlarm(this)) { on, _ ->
            Prefs.setShowAlarm(this, on)
        }
        val calendarGranted = checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        eventSwitch = switchRow(
            box, R.string.toggle_event, R.string.toggle_event_hint, Prefs.showEvent(this) && calendarGranted,
        ) { on, sw ->
            if (on && checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                sw.isChecked = false
                requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQUEST_CALENDAR)
            } else {
                Prefs.setShowEvent(this, on)
            }
        }
        sectionLabel(box, R.string.section_screen)
        switchRow(box, R.string.toggle_statusbar, R.string.toggle_statusbar_hint, Prefs.hideStatusBar(this)) { on, _ ->
            Prefs.setHideStatusBar(this, on)
        }
        switchRow(box, R.string.toggle_haptics, R.string.toggle_haptics_hint, Prefs.haptics(this)) { on, sw ->
            Prefs.setHaptics(this, on)
            if (on) sw.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_CALENDAR) return
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        Prefs.setShowEvent(this, granted)
        eventSwitch?.isChecked = granted
        if (!granted) Toast.makeText(this, R.string.calendar_denied, Toast.LENGTH_LONG).show()
    }

    private fun sectionLabel(box: LinearLayout, text: Int) {
        box.addView(TextView(this).apply {
            setText(text)
            setTextColor(getColor(R.color.muted))
            textSize = 12f
            letterSpacing = 0.08f
            isAllCaps = true
            setPadding(0, (20 * dp).toInt(), 0, (4 * dp).toInt())
        })
    }

    /** Linha com título, explicação e interruptor. Tocar em qualquer parte da linha liga/desliga. */
    private fun switchRow(
        box: LinearLayout, title: Int, hint: Int, checked: Boolean, onChange: (Boolean, Switch) -> Unit,
    ): Switch {
        val sw = Switch(this).apply {
            isChecked = checked
            contentDescription = getString(title)
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@SettingsActivity).apply {
                setText(title)
                setTextColor(getColor(R.color.fg))
                textSize = 16f
            })
            addView(TextView(this@SettingsActivity).apply {
                setText(hint)
                setTextColor(getColor(R.color.muted))
                textSize = 13f
                setPadding(0, (3 * dp).toInt(), (12 * dp).toInt(), 0)
            })
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (12 * dp).toInt(), 0, (12 * dp).toInt())
            isClickable = true
            isFocusable = true
            val ripple = android.util.TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
            setBackgroundResource(ripple.resourceId)
            addView(texts)
            addView(sw)
            setOnClickListener { sw.toggle() }
        }
        sw.setOnCheckedChangeListener { _, on -> onChange(on, sw) }
        box.addView(row)
        return sw
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != REQUEST_IMAGE || resultCode != RESULT_OK || uri == null) return
        Toast.makeText(this, R.string.photo_adding, Toast.LENGTH_SHORT).show()
        val app = applicationContext
        Thread {
            val id = CustomWallpapers.add(app, uri)
            runOnUiThread {
                if (id == null) {
                    Toast.makeText(app, R.string.photo_error, Toast.LENGTH_LONG).show()
                } else {
                    Prefs.setWallpaperId(app, id)
                    if (!isDestroyed) buildWallpaperGrid()
                }
            }
        }.start()
    }

    private fun confirmRemove(id: String) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setMessage(R.string.photo_remove_question)
            .setPositiveButton(R.string.photo_remove) { _, _ ->
                CustomWallpapers.delete(this, id)
                buildWallpaperGrid()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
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

        setupToggles()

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
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Exception) {
                }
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
