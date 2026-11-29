package dev.minimal.launcher

import android.Manifest
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.text.format.DateUtils
import java.util.Calendar
import java.util.Date

/** Textos da linha discreta embaixo da data. Cada função devolve null quando não há o que mostrar. */
object HomeInfo {

    fun battery(c: Context): String? {
        val status = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val percent = level * 100 / scale
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return if (plugged) c.getString(R.string.battery_charging, percent) else c.getString(R.string.battery, percent)
    }

    fun alarm(c: Context): String? {
        val next = c.getSystemService(AlarmManager::class.java).nextAlarmClock ?: return null
        return c.getString(R.string.alarm_at, whenText(c, next.triggerTime))
    }

    /** Próximo compromisso de hoje ou amanhã, sem eventos de dia inteiro nem recusados. */
    fun event(c: Context): Event? {
        if (c.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return null
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + 2 * DateUtils.DAY_IN_MILLIS)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
        )
        val selection = "${CalendarContract.Instances.ALL_DAY} = 0" +
            " AND ${CalendarContract.Instances.BEGIN} >= ?" +
            " AND ${CalendarContract.Instances.VISIBLE} = 1" +
            " AND ${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}"
        return try {
            c.contentResolver.query(uri, projection, selection, arrayOf(now.toString()), "${CalendarContract.Instances.BEGIN} ASC")
                ?.use { cur ->
                    if (!cur.moveToFirst()) return null
                    val begin = cur.getLong(2)
                    val title = cur.getString(1)?.takeIf { it.isNotBlank() } ?: c.getString(R.string.event_untitled)
                    Event(cur.getLong(0), begin, cur.getLong(3), "${whenText(c, begin)} · $title")
                }
        } catch (_: Exception) {
            null
        }
    }

    class Event(val id: Long, val begin: Long, val end: Long, val text: String) {
        fun intent(): Intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
    }

    /** "06:30", "amanhã 06:30" ou "sáb. 06:30", no formato 12/24 h do aparelho. */
    private fun whenText(c: Context, millis: Long): String {
        val time = DateFormat.getTimeFormat(c).format(Date(millis))
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val today = Calendar.getInstance()
        val days = dayNumber(target) - dayNumber(today)
        return when (days) {
            0 -> time
            1 -> c.getString(R.string.tomorrow_at, time)
            else -> "${DateFormat.format("EEE", target)} $time"
        }
    }

    private fun dayNumber(cal: Calendar) = cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR)
}
