package de.wirzwei.app.location

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Ende-zu-Ende-Verschlüsselung der Standorte.
 *
 * Aus dem Paar-Code werden zwei Dinge abgeleitet:
 *  - ein Kanal-Name (Hash), unter dem sich die beiden Handys auf dem Server treffen,
 *  - ein AES-256-Schlüssel, mit dem jede Nachricht verschlüsselt wird.
 * Der Code selbst verlässt das Handy nie – der Server sieht nur unlesbare Daten.
 */
object PairCrypto {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 12
    private val random = SecureRandom()

    fun newCode(): String = (1..CODE_LENGTH).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    fun normalize(code: String): String =
        code.uppercase().filter { it in ALPHABET }

    fun isValid(code: String) = normalize(code).length == CODE_LENGTH

    fun pretty(code: String) = code.chunked(4).joinToString("-")

    fun topicBase(code: String): String =
        "wirzwei/v1/" + sha256Hex("topic:" + normalize(code)).take(40)

    fun key(code: String): SecretKeySpec {
        val spec = PBEKeySpec(normalize(code).toCharArray(), "wirzwei-v1-key".toByteArray(), 20_000, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(key: SecretKeySpec, plain: ByteArray): ByteArray {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return iv + cipher.doFinal(plain)
    }

    /** Gibt null zurück, wenn die Nachricht nicht mit diesem Schlüssel verschlüsselt wurde. */
    fun decrypt(key: SecretKeySpec, data: ByteArray): ByteArray? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 0, 12))
        cipher.doFinal(data, 12, data.size - 12)
    }.getOrNull()

    private fun sha256Hex(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
