package de.klarsicht.app

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Geräteadministrator: Solange er aktiv ist, lässt Android Klarsicht nicht deinstallieren.
 * Klarsicht nutzt keine einzige Admin-Funktion (kein Löschen, kein Passwort) – nur diesen Schutz.
 */
class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Klarsicht-Schutz: Bitte zuerst in Klarsicht eine Freigabe anfordern und die Wartezeit abwarten."

    companion object {
        fun component(context: Context) = ComponentName(context, AdminReceiver::class.java)

        fun isActive(context: Context): Boolean =
            context.getSystemService(DevicePolicyManager::class.java).isAdminActive(component(context))

        fun remove(context: Context) {
            try {
                context.getSystemService(DevicePolicyManager::class.java).removeActiveAdmin(component(context))
            } catch (_: Throwable) {}
        }

        fun requestIntent(context: Context): Intent =
            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component(context))
                .putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Damit lässt sich Klarsicht nicht mehr spontan deinstallieren. Klarsicht nutzt keine " +
                        "weiteren Admin-Rechte. Abschalten geht jederzeit über „Freigabe anfordern“ in der App.",
                )
    }
}
