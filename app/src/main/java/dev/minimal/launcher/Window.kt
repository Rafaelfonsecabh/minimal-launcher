package dev.minimal.launcher

import android.app.Activity
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

/** Desenha por trás das barras do sistema em todas as versões (no Android 15 isso já é obrigatório). */
@Suppress("DEPRECATION")
fun Activity.enableEdgeToEdge() {
    if (Build.VERSION.SDK_INT >= 30) {
        window.setDecorFitsSystemWindows(false)
    } else {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}

/** Esconde ou mostra a barra de status. Escondida, ela aparece por um instante ao deslizar do topo. */
@Suppress("DEPRECATION")
fun Activity.setStatusBarHidden(hidden: Boolean) {
    if (Build.VERSION.SDK_INT >= 30) {
        val controller = window.insetsController ?: return
        if (hidden) {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsets.Type.statusBars())
        } else {
            controller.show(WindowInsets.Type.statusBars())
        }
    } else {
        val base = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        window.decorView.systemUiVisibility = if (hidden) {
            base or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            base
        }
    }
}

/**
 * Afasta o conteúdo das barras do sistema e do recorte da câmera.
 * [withKeyboard] = true também deixa espaço para o teclado (tela de busca).
 */
fun View.applySystemBarPadding(withKeyboard: Boolean = false) {
    val base = Rect(paddingLeft, paddingTop, paddingRight, paddingBottom)
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = if (Build.VERSION.SDK_INT >= 30) {
            var types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            if (withKeyboard) types = types or WindowInsets.Type.ime()
            insets.getInsets(types).let { Rect(it.left, it.top, it.right, it.bottom) }
        } else {
            @Suppress("DEPRECATION")
            Rect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        v.setPadding(base.left + bars.left, base.top + bars.top, base.right + bars.right, base.bottom + bars.bottom)
        insets
    }
}
