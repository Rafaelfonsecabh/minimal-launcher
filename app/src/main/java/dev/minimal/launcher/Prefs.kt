package dev.minimal.launcher

import android.content.Context

/** Tudo o que o launcher guarda: quantos espaços, o app de cada um e o papel de parede. */
object Prefs {
    const val MIN_SLOTS = 1
    const val MAX_SLOTS = 20

    /** Quantos apps cabem em cada coluna. Acima disso, abre a segunda coluna. */
    const val PER_COLUMN = 10
    private const val DEFAULT_SLOTS = 6

    private fun sp(c: Context) = c.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    fun slotCount(c: Context) = sp(c).getInt("slot_count", DEFAULT_SLOTS).coerceIn(MIN_SLOTS, MAX_SLOTS)
    fun setSlotCount(c: Context, n: Int) =
        sp(c).edit().putInt("slot_count", n.coerceIn(MIN_SLOTS, MAX_SLOTS)).apply()

    /** O app de um espaço, codificado por [Apps.encode], ou null se o espaço está em "config". */
    fun slot(c: Context, i: Int): String? = sp(c).getString("slot_$i", null)
    fun setSlot(c: Context, i: Int, value: String?) = sp(c).edit().apply {
        if (value == null) remove("slot_$i") else putString("slot_$i", value)
    }.apply()

    fun clearSlots(c: Context) = sp(c).edit().apply {
        for (i in 0 until MAX_SLOTS) remove("slot_$i")
    }.apply()

    /** Id do papel de parede: um dos embutidos ([Wallpaper.id]) ou uma foto ([CustomWallpapers]). */
    fun wallpaperId(c: Context): String = sp(c).getString("wallpaper", null) ?: Wallpaper.PRETO.id
    fun setWallpaperId(c: Context, id: String) = sp(c).edit().putString("wallpaper", id).apply()

    /** Tamanho da hora e dos nomes: 0 = pequeno, 1 = médio, 2 = grande. */
    fun clockSize(c: Context) = sp(c).getInt("clock_size", 1).coerceIn(0, 2)
    fun setClockSize(c: Context, v: Int) = sp(c).edit().putInt("clock_size", v).apply()
    fun nameSize(c: Context) = sp(c).getInt("name_size", 1).coerceIn(0, 2)
    fun setNameSize(c: Context, v: Int) = sp(c).edit().putInt("name_size", v).apply()

    fun centered(c: Context) = sp(c).getBoolean("centered", false)
    fun setCentered(c: Context, v: Boolean) = sp(c).edit().putBoolean("centered", v).apply()

    /** Troca o conteúdo de dois espaços (usado ao arrastar um nome para outro lugar). */
    fun swapSlots(c: Context, a: Int, b: Int) {
        val va = slot(c, a)
        val vb = slot(c, b)
        setSlot(c, a, vb)
        setSlot(c, b, va)
    }

    /** Nome escolhido pelo usuário para um app ([key] = [Apps.encode]). Null = nome original. */
    fun customLabel(c: Context, key: String): String? = sp(c).getString("label_$key", null)
    fun setCustomLabel(c: Context, key: String, label: String?) = sp(c).edit().apply {
        if (label.isNullOrBlank()) remove("label_$key") else putString("label_$key", label.trim())
    }.apply()

    // Linha de informações embaixo da data.
    fun showBattery(c: Context) = sp(c).getBoolean("show_battery", false)
    fun setShowBattery(c: Context, v: Boolean) = sp(c).edit().putBoolean("show_battery", v).apply()
    fun showAlarm(c: Context) = sp(c).getBoolean("show_alarm", false)
    fun setShowAlarm(c: Context, v: Boolean) = sp(c).edit().putBoolean("show_alarm", v).apply()
    fun showEvent(c: Context) = sp(c).getBoolean("show_event", false)
    fun setShowEvent(c: Context, v: Boolean) = sp(c).edit().putBoolean("show_event", v).apply()

    fun hideStatusBar(c: Context) = sp(c).getBoolean("hide_status_bar", false)
    fun setHideStatusBar(c: Context, v: Boolean) = sp(c).edit().putBoolean("hide_status_bar", v).apply()

    fun haptics(c: Context) = sp(c).getBoolean("haptics", true)
    fun setHaptics(c: Context, v: Boolean) = sp(c).edit().putBoolean("haptics", v).apply()
}
