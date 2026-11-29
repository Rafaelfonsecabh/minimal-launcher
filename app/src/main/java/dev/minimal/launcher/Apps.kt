package dev.minimal.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
import java.text.Collator

/** Um app instalado: nome, componente e perfil (pessoal ou trabalho). */
data class AppEntry(val label: String, val component: ComponentName, val user: UserHandle)

object Apps {

    /** Todos os apps que podem ser abertos, em ordem alfabética, sem o próprio launcher. */
    fun all(context: Context): List<AppEntry> {
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val users = context.getSystemService(UserManager::class.java).userProfiles
        val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
        return users.flatMap { user ->
            launcherApps.getActivityList(null, user)
                .filter { it.applicationInfo.packageName != context.packageName }
                .map { AppEntry(it.label.toString().trim(), it.componentName, user) }
        }.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    /** "númeroDoPerfil;pacote/atividade", para guardar nas preferências. */
    fun encode(context: Context, app: AppEntry): String {
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(app.user)
        return "$serial;${app.component.flattenToString()}"
    }

    /** Volta de [encode] para um app. Null se o app não está mais instalado. */
    fun decode(context: Context, value: String): AppEntry? = try {
        val (serial, flat) = value.split(";", limit = 2)
        val user = context.getSystemService(UserManager::class.java)
            .getUserForSerialNumber(serial.toLong()) ?: return null
        val component = ComponentName.unflattenFromString(flat) ?: return null
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component)
        context.getSystemService(LauncherApps::class.java).resolveActivity(intent, user)
            ?.let { AppEntry(it.label.toString().trim(), component, user) }
    } catch (_: Exception) {
        null
    }
}
