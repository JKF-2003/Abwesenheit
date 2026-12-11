package de.wirzwei.app.location

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

data class SharedLocation(
    val uid: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val timestamp: Long
)

/**
 * Austausch der Standorte über Firebase Realtime Database.
 *
 * Struktur:
 *   couples/{code}/owner    = uid des Erstellers
 *   couples/{code}/partner  = uid des Partners
 *   locations/{code}/{uid}  = { lat, lng, acc, ts, name }
 *
 * Nur die beiden gekoppelten Geräte dürfen lesen/schreiben (siehe database.rules.json).
 */
object CoupleSync {

    fun isConfigured(context: Context): Boolean =
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()

    private val db get() = FirebaseDatabase.getInstance().reference

    suspend fun ensureSignedIn(): String {
        val auth = FirebaseAuth.getInstance()
        auth.currentUser?.let { return it.uid }
        return auth.signInAnonymously().await().user!!.uid
    }

    fun currentUid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun newCode(): String {
        val r = SecureRandom()
        return (1..8).map { ALPHABET[r.nextInt(ALPHABET.length)] }.joinToString("")
    }

    /** Erstellt ein neues Paar und gibt den Code zurück, den der Partner eingeben muss. */
    suspend fun createCouple(): String {
        val uid = ensureSignedIn()
        repeat(5) {
            val code = newCode()
            try {
                db.child("couples").child(code).child("owner").setValue(uid).await()
                return code
            } catch (_: Exception) {
                // Code bereits vergeben → neuen probieren
            }
        }
        error("Konnte keinen Code erstellen. Bitte Internetverbindung prüfen.")
    }

    /** Tritt einem Paar bei. Gibt false zurück, wenn der Code ungültig oder schon vergeben ist. */
    suspend fun joinCouple(rawCode: String): Boolean {
        val code = normalize(rawCode)
        val uid = ensureSignedIn()
        return try {
            db.child("couples").child(code).child("partner").setValue(uid).await()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Prüft, ob der Partner dem Paar schon beigetreten ist. */
    fun observeCouple(code: String): Flow<Pair<String?, String?>> = callbackFlow {
        val ref = db.child("couples").child(code)
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                trySend(s.child("owner").getValue(String::class.java) to s.child("partner").getValue(String::class.java))
            }
            override fun onCancelled(error: DatabaseError) { close() }
        }
        ref.addValueEventListener(l)
        awaitClose { ref.removeEventListener(l) }
    }

    fun normalize(code: String) = code.uppercase().filter { it.isLetterOrDigit() }

    suspend fun publish(code: String, name: String, lat: Double, lng: Double, accuracy: Float) {
        val uid = ensureSignedIn()
        db.child("locations").child(code).child(uid).setValue(
            mapOf(
                "lat" to lat,
                "lng" to lng,
                "acc" to accuracy.toDouble(),
                "ts" to ServerValue.TIMESTAMP,
                "name" to name
            )
        ).await()
    }

    suspend fun removeMyLocation(code: String) {
        val uid = ensureSignedIn()
        runCatching { db.child("locations").child(code).child(uid).removeValue().await() }
    }

    /** Liefert laufend den Standort des Partners (null, wenn er gerade nicht teilt). */
    fun observePartner(code: String): Flow<SharedLocation?> = callbackFlow {
        val me = ensureSignedIn()
        val ref = db.child("locations").child(code)
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val partner = s.children.firstOrNull { it.key != me }
                trySend(partner?.let {
                    val lat = it.child("lat").getValue(Double::class.java)
                    val lng = it.child("lng").getValue(Double::class.java)
                    if (lat == null || lng == null) null else SharedLocation(
                        uid = it.key!!,
                        name = it.child("name").getValue(String::class.java) ?: "",
                        lat = lat,
                        lng = lng,
                        accuracy = (it.child("acc").getValue(Double::class.java) ?: 0.0).toFloat(),
                        timestamp = it.child("ts").getValue(Long::class.java) ?: 0L
                    )
                })
            }
            override fun onCancelled(error: DatabaseError) { trySend(null) }
        }
        ref.addValueEventListener(l)
        awaitClose { ref.removeEventListener(l) }
    }
}
