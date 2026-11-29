package dev.minimal.launcher

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.format.DateFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import java.util.Locale
import kotlin.math.abs

/**
 * Tela inicial: hora, data e os espaços de atalho. Não há gaveta de apps.
 * Espaço vazio mostra "config"; tocar nele escolhe o app. Segurar um app troca ou remove.
 * Deslizar para a direita abre o telefone; para a esquerda, a câmera.
 */
class MainActivity : Activity() {

    private lateinit var launcherApps: LauncherApps
    private lateinit var root: View
    private lateinit var slotsBox: LinearLayout
    private var shownWallpaper: String? = null
    private lateinit var clock: TextClock
    private lateinit var date: TextClock
    private val density by lazy { resources.displayMetrics.density }

    // Gesto de deslizar na horizontal.
    private var downX = 0f
    private var downY = 0f
    private var velocity: VelocityTracker? = null

    private val packageCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = renderSlots()
        override fun onPackageAdded(packageName: String, user: UserHandle) = renderSlots()
        override fun onPackageChanged(packageName: String, user: UserHandle) = renderSlots()
        override fun onPackagesAvailable(p: Array<out String>, user: UserHandle, replacing: Boolean) = renderSlots()
        override fun onPackagesUnavailable(p: Array<out String>, user: UserHandle, replacing: Boolean) = renderSlots()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        launcherApps = getSystemService(LauncherApps::class.java)

        root = findViewById(R.id.root)
        slotsBox = findViewById(R.id.slots)
        root.applySystemBarPadding()

        setupClock()
        findViewById<View>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Na tela inicial, "Voltar" não faz nada.
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) {}
        }
        launcherApps.registerCallback(packageCallback, Handler(Looper.getMainLooper()))
    }

    override fun onResume() {
        super.onResume()
        val wallpaper = Prefs.wallpaperId(this)
        if (wallpaper != shownWallpaper) {
            root.background = wallpaperDrawable(this, wallpaper)
            shownWallpaper = wallpaper
        }
        applyAppearance()
        renderSlots()
        NotificationDots.listener = { renderSlots() }
    }

    override fun onPause() {
        NotificationDots.listener = null
        super.onPause()
    }

    override fun onDestroy() {
        launcherApps.unregisterCallback(packageCallback)
        super.onDestroy()
    }

    @Deprecated("Usado só abaixo do Android 13")
    override fun onBackPressed() {}

    private fun setupClock() {
        clock = findViewById(R.id.clock)
        date = findViewById(R.id.date)
        // Data no formato natural do idioma, ex.: "domingo, 29 de novembro".
        val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM")
        date.format12Hour = pattern
        date.format24Hour = pattern
        clock.setOnClickListener { openClock() }
        date.setOnClickListener { openCalendar() }
    }

    /** Tamanho da hora e dos nomes, e alinhamento, conforme os ajustes. */
    private fun applyAppearance() {
        val size = Prefs.clockSize(this)
        clock.textSize = CLOCK_SP[size]
        date.textSize = DATE_SP[size]
        val gravity = if (Prefs.centered(this)) Gravity.CENTER_HORIZONTAL else Gravity.START
        for (v in listOf(clock, date)) {
            (v.layoutParams as LinearLayout.LayoutParams).gravity = gravity
            v.requestLayout()
        }
    }

    /** Monta os espaços: uma coluna até 10 apps; acima disso, duas colunas de até 10. */
    private fun renderSlots() {
        slotsBox.removeAllViews()
        val centered = Prefs.centered(this)
        val nameSp = NAME_SP[Prefs.nameSize(this)]
        val count = Prefs.slotCount(this)
        val twoColumns = count > Prefs.PER_COLUMN
        val outer = resources.getDimensionPixelSize(R.dimen.slot_margin)
        val inner = (4 * density).toInt()

        val columns = List(if (twoColumns) 2 else 1) {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                slotsBox.addView(this)
            }
        }

        for (i in 0 until count) {
            val column = i / Prefs.PER_COLUMN
            val app = Prefs.slot(this, i)?.let { Apps.decode(this, it) }
            val view = layoutInflater.inflate(R.layout.item_slot, columns[column], false) as TextView
            view.textSize = nameSp
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                gravity = if (centered) Gravity.CENTER_HORIZONTAL else Gravity.START
                // Com duas colunas, a folga entre elas fica menor que a da borda da tela.
                if (twoColumns) {
                    marginStart = if (column == 0) outer else inner
                    marginEnd = if (column == 0) inner else outer
                }
            }
            if (app != null) {
                view.text = labelWithDot(app, centered)
                view.setOnClickListener { launch(app, it) }
                view.setOnLongClickListener { pick(i); true }
            } else {
                view.text = getString(R.string.slot_empty)
                view.setTextColor(getColor(R.color.muted))
                view.setTypeface(view.typeface, Typeface.ITALIC)
                view.contentDescription = getString(R.string.slot_empty_description, i + 1)
                view.setOnClickListener { pick(i) }
            }
            columns[column].addView(view)
        }
    }

    /** Nome do app com um pontinho ao lado quando ele tem notificação. */
    private fun labelWithDot(app: AppEntry, centered: Boolean): CharSequence {
        if (!NotificationDots.has(app.component.packageName, app.user)) return app.label
        val diameter = 6 * density
        val gap = 10 * density
        val text = SpannableStringBuilder()
        // No modo centralizado, um espaço igual do outro lado mantém o nome no centro.
        if (centered) {
            text.append(" ", DotSpan(diameter, gap, visible = false), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text.append(app.label)
        text.append(" ", DotSpan(diameter, gap), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return text
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                velocity?.recycle()
                velocity = VelocityTracker.obtain().also { it.addMovement(ev) }
            }
            MotionEvent.ACTION_MOVE -> velocity?.addMovement(ev)
            MotionEvent.ACTION_UP -> {
                val tracker = velocity
                velocity = null
                if (tracker != null) {
                    tracker.addMovement(ev)
                    tracker.computeCurrentVelocity(1000)
                    val vx = tracker.xVelocity
                    tracker.recycle()
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (abs(dx) > 80 * density && abs(dx) > 2 * abs(dy) && abs(vx) > 300 * density) {
                        // Cancela o toque para o nome embaixo do dedo não abrir junto.
                        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        if (dx > 0) openPhone() else openCamera()
                        return true
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                velocity?.recycle()
                velocity = null
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun openPhone() = open(
        Intent(Intent.ACTION_DIAL),
        ActivityOptions.makeCustomAnimation(this, R.anim.slide_in_left, R.anim.slide_out_right),
    )

    private fun openCamera() = open(
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        ActivityOptions.makeCustomAnimation(this, R.anim.slide_in_right, R.anim.slide_out_left),
    )

    /** Alarmes; se o aparelho não atender, abre direto o app de relógio conhecido. */
    private fun openClock() {
        if (open(Intent(AlarmClock.ACTION_SHOW_ALARMS))) return
        for (pkg in CLOCK_PACKAGES) {
            val activity = launcherApps.getActivityList(pkg, Process.myUserHandle()).firstOrNull() ?: continue
            try {
                launcherApps.startMainActivity(activity.componentName, Process.myUserHandle(), null, null)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(this, R.string.no_clock, Toast.LENGTH_SHORT).show()
    }

    private fun openCalendar() {
        if (open(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))) return
        val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            .appendPath(System.currentTimeMillis().toString()).build()
        if (open(Intent(Intent.ACTION_VIEW, today))) return
        Toast.makeText(this, R.string.no_calendar, Toast.LENGTH_SHORT).show()
    }

    private fun pick(slot: Int) =
        startActivity(Intent(this, PickerActivity::class.java).putExtra(PickerActivity.EXTRA_SLOT, slot))

    private fun launch(app: AppEntry, view: View) {
        val pos = IntArray(2).also { view.getLocationOnScreen(it) }
        val bounds = Rect(pos[0], pos[1], pos[0] + view.width, pos[1] + view.height)
        try {
            launcherApps.startMainActivity(app.component, app.user, bounds, null)
        } catch (_: Exception) {
            renderSlots() // o app pode ter sido removido nesse meio-tempo
        }
    }

    /**
     * Abre outro app. Nunca deixa o erro derrubar o launcher: se a tela inicial padrão
     * fecha sozinha várias vezes, o Android a desativa e pergunta qual launcher usar.
     */
    private fun open(intent: Intent, options: ActivityOptions? = null): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), options?.toBundle())
        true
    } catch (_: Exception) {
        false
    }
}

/** Apps de relógio mais comuns (Google, Samsung, Motorola/AOSP, Xiaomi, OnePlus, Oppo, Huawei). */
private val CLOCK_PACKAGES = listOf(
    "com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock",
    "com.oneplus.deskclock", "com.coloros.alarmclock", "com.huawei.deskclock",
)

private val CLOCK_SP = floatArrayOf(56f, 72f, 96f)
private val DATE_SP = floatArrayOf(15f, 18f, 21f)
private val NAME_SP = floatArrayOf(18f, 22f, 28f)

/** Afasta o conteúdo da barra de status e da barra de navegação (tela de ponta a ponta). */
fun View.applySystemBarPadding() {
    val base = Rect(paddingLeft, paddingTop, paddingRight, paddingBottom)
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = if (Build.VERSION.SDK_INT >= 30) {
            insets.getInsets(WindowInsets.Type.systemBars()).let { Rect(it.left, it.top, it.right, it.bottom) }
        } else {
            @Suppress("DEPRECATION")
            Rect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        v.setPadding(base.left + bars.left, base.top + bars.top, base.right + bars.right, base.bottom + bars.bottom)
        insets
    }
}
