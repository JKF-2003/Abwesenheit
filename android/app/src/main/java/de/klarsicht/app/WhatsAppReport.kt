package de.klarsicht.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Meldung an eine Vertrauensperson per WhatsApp.
 * WhatsApp erlaubt kein unsichtbares Senden: Der Chat wird mit fertigem Text
 * geöffnet, auf Wunsch tippt Klarsicht (Bedienungshilfe) selbst auf „Senden“.
 */
object WhatsAppReport {
    val PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    const val DEFAULT_TEXT = "Ich wurde heute rückfällig."

    /** Telefonnummer → internationales Format ohne "+" (z. B. 0176 123 → 49176123). */
    fun normalizeNumber(raw: String, defaultCountryCode: String = "49"): String? {
        val trimmed = raw.trim()
        var digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        digits = when {
            trimmed.startsWith("+") -> digits
            digits.startsWith("00") -> digits.substring(2)
            digits.startsWith("0") -> defaultCountryCode + digits.substring(1)
            else -> digits
        }
        return digits.takeIf { it.length in 8..15 }
    }

    fun buildMessage(template: String, reason: String): String {
        val base = template.trim().ifEmpty { DEFAULT_TEXT }
        val r = reason.trim()
        return if (r.isEmpty()) base else "$base\nGrund: $r"
    }

    fun installedPackage(context: Context): String? =
        PACKAGES.firstOrNull { context.packageManager.getLaunchIntentForPackage(it) != null }

    /** Öffnet den Chat mit vorausgefülltem Text. @return das WhatsApp-Paket oder null */
    fun open(context: Context, number: String, message: String): String? {
        val pkg = installedPackage(context) ?: return null
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$number&text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            pkg
        } catch (_: Throwable) {
            null
        }
    }
}
