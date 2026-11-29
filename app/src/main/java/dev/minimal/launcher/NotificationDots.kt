package dev.minimal.launcher

import android.content.ComponentName
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.text.style.ReplacementSpan

/** Quais apps têm notificação agora. Preenchido pelo [NotificationDotService]. */
object NotificationDots {
    private val main = Handler(Looper.getMainLooper())
    private var active: Set<Pair<String, UserHandle>> = emptySet()

    /** Chamado na thread principal sempre que o conjunto muda. */
    var listener: (() -> Unit)? = null

    fun has(packageName: String, user: UserHandle) = (packageName to user) in active

    internal fun update(newSet: Set<Pair<String, UserHandle>>) = main.post {
        if (newSet != active) {
            active = newSet
            listener?.invoke()
        }
    }

    /** O usuário já deu acesso às notificações para o launcher? */
    fun isEnabled(context: Context): Boolean {
        val me = ComponentName(context, NotificationDotService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
        return enabled.split(":").any { it == me }
    }
}

/** Só observa quais apps têm notificação. Não lê nem guarda o conteúdo delas. */
class NotificationDotService : NotificationListenerService() {

    override fun onListenerConnected() = refresh()
    override fun onListenerDisconnected() {
        NotificationDots.update(emptySet())
    }
    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()

    private fun refresh() {
        val list = try { activeNotifications } catch (_: Exception) { null } ?: return
        val ranking = Ranking()
        val rankings = currentRanking
        val set = list.filter { sbn ->
            val n = sbn.notification
            val isSummary = n.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0
            // Música, navegação, downloads em andamento etc. não contam.
            val badge = rankings.getRanking(sbn.key, ranking) && ranking.channel?.canShowBadge() != false
            !sbn.isOngoing && !isSummary && badge
        }.map { it.packageName to it.user }.toSet()
        NotificationDots.update(set)
    }
}

/** Pontinho redondo desenhado no meio da altura do texto. [visible] = false só ocupa o espaço. */
class DotSpan(private val diameter: Float, private val gap: Float, private val visible: Boolean = true) : ReplacementSpan() {
    override fun getSize(paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?) =
        (gap + diameter).toInt()

    override fun draw(
        canvas: Canvas, text: CharSequence, start: Int, end: Int,
        x: Float, top: Int, y: Int, bottom: Int, paint: Paint,
    ) {
        if (!visible) return
        val cy = y - paint.textSize * 0.33f
        canvas.drawCircle(x + gap + diameter / 2, cy, diameter / 2, paint)
    }
}
