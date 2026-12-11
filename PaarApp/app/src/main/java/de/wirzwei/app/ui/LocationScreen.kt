package de.wirzwei.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.Repository
import de.wirzwei.app.location.LinkMessage
import de.wirzwei.app.location.PairCrypto
import de.wirzwei.app.location.PartnerLink
import de.wirzwei.app.location.LocationShareService
import de.wirzwei.app.location.SharedLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@Composable
fun LocationScreen(state: AppState, onUpdate: ((AppState) -> AppState) -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Wo seid ihr?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        val code = state.coupleCode
        if (code == null) PairingSection(onPaired = { c -> onUpdate { it.copy(coupleCode = c) } })
        else PairedSection(state, code, onUpdate)
    }
}

@Composable
private fun ColumnScope.PairingSection(onPaired: (String) -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("So funktioniert's", fontWeight = FontWeight.SemiBold)
            Text(
                "1. Ihr installiert beide die App.\n" +
                    "2. Einer erstellt einen Paar-Code, der andere gibt ihn ein.\n" +
                    "3. Jeder entscheidet selbst, ob und wann er seinen Standort teilt – " +
                    "und kann es jederzeit wieder ausschalten."
            )
            Text(
                "Kein Konto nötig. Die Standorte werden mit eurem Code verschlüsselt, " +
                    "nur eure beiden Handys können sie lesen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Button(
        onClick = { onPaired(PairCrypto.newCode()) },
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) { Text("Neuen Paar-Code erstellen") }

    Text("…oder den Code deines Partners eingeben:", style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        input, { input = it.uppercase().take(PairCrypto.CODE_LENGTH + 4); error = null },
        label = { Text("Paar-Code (z. B. ABCD-EFGH-JKLM)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedButton(
        enabled = input.isNotBlank(),
        onClick = {
            if (PairCrypto.isValid(input)) {
                onPaired(PairCrypto.normalize(input))
                Toast.makeText(context, "Code gespeichert 💕", Toast.LENGTH_SHORT).show()
            } else error = "Der Code muss ${PairCrypto.CODE_LENGTH} Zeichen haben."
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Verbinden") }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun ColumnScope.PairedSection(state: AppState, code: String, onUpdate: ((AppState) -> AppState) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val repo = remember { Repository.get(context) }
    var confirmDisconnect by remember { mutableStateOf(false) }

    val partner by PartnerLink.partner.collectAsState()
    val connected by PartnerLink.connected.collectAsState()
    val myLoc by LocationShareService.myLocation.collectAsState()
    val partnerLoc = partner?.location
    val partnerJoined = partner != null
    var connectError by remember { mutableStateOf(false) }

    // Mit dem Server verbinden und "Ich bin da" melden (ohne Standort, solange nicht geteilt wird)
    LaunchedEffect(code) {
        withContext(Dispatchers.IO) {
            connectError = runCatching {
                PartnerLink.connect(code, repo.deviceId())
                if (!repo.current().sharingEnabled) PartnerLink.publish(LinkMessage("hi", state.myName))
            }.isFailure
        }
    }

    // Jede Minute neu rendern, damit "vor X Minuten" aktuell bleibt
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick = System.currentTimeMillis() } }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                repo.update { it.copy(sharingEnabled = true) }
                LocationShareService.start(context)
            }
        } else {
            Toast.makeText(context, "Ohne Standort-Berechtigung kann nichts geteilt werden.", Toast.LENGTH_LONG).show()
        }
    }

    if (!partnerJoined) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Euer Paar-Code", fontWeight = FontWeight.SemiBold)
                Text(PairCrypto.pretty(code), fontSize = 28.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Text("Gib diesen Code im Handy von ${state.partnerName} ein. Behalte ihn sonst für dich – wer ihn kennt, könnte mitlesen.", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        clipboard.setText(AnnotatedString(code))
                        Toast.makeText(context, "Kopiert", Toast.LENGTH_SHORT).show()
                    }) { Text("Kopieren") }
                    Button(onClick = {
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Unser Paar-Code für Wir Zwei: ${PairCrypto.pretty(code)} 💕")
                        }, "Code teilen"))
                    }) { Text("Teilen") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.padding(end = 8.dp).height(16.dp), strokeWidth = 2.dp)
                    Text("Warte auf ${state.partnerName}…", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    if (connectError || !connected) {
        Text(
            if (connectError) "⚠️ Keine Verbindung zum Server – prüfe dein Internet. Die App versucht es weiter."
            else "Verbinde…",
            style = MaterialTheme.typography.bodySmall,
            color = if (connectError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    // Karte
    Card(shape = RoundedCornerShape(24.dp)) {
        OsmMap(
            me = myLoc,
            partner = partnerLoc,
            partnerName = partner?.name?.ifBlank { null } ?: state.partnerName,
            myName = state.myName,
            modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(24.dp))
        )
    }

    // Partner-Infos
    Card {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val p = partnerLoc
            val partnerName = partner?.name?.ifBlank { null } ?: state.partnerName
            if (p == null) {
                Text("📍 $partnerName", fontWeight = FontWeight.SemiBold)
                Text(
                    if (partnerJoined) "$partnerName ist verbunden, teilt den Standort aber gerade nicht."
                    else "Noch nicht verbunden – $partnerName muss den Code in der eigenen App eingeben.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("📍 $partnerName", fontWeight = FontWeight.SemiBold)
                Text("Aktualisiert ${relativeTime(p.timestamp, tick)} · Genauigkeit ±${p.accuracy.toInt()} m")
                myLoc?.let { me ->
                    val out = FloatArray(1)
                    Location.distanceBetween(me.latitude, me.longitude, p.lat, p.lng, out)
                    Text("Entfernung zu dir: ${formatDistance(out[0])}", fontWeight = FontWeight.Medium)
                }
                OutlinedButton(onClick = {
                    val uri = Uri.parse("geo:${p.lat},${p.lng}?q=${p.lat},${p.lng}(${Uri.encode(partnerName)})")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                }) { Text("In Karten-App öffnen") }
            }
        }
    }

    // Eigene Freigabe
    Card {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Meinen Standort teilen", fontWeight = FontWeight.SemiBold)
                Text(
                    if (state.sharingEnabled) "${state.partnerName} sieht, wo du bist. Solange das läuft, siehst du eine Benachrichtigung."
                    else "Aus – ${state.partnerName} sieht deinen Standort nicht.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.sharingEnabled,
                onCheckedChange = { on ->
                    if (on) {
                        val perms = buildList {
                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permLauncher.launch(perms.toTypedArray())
                    } else {
                        scope.launch {
                            repo.update { it.copy(sharingEnabled = false) }
                            LocationShareService.stop(context)
                        }
                    }
                }
            )
        }
    }

    if (partnerJoined) {
        Text(
            "Paar-Code: ${PairCrypto.pretty(code)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    TextButton(onClick = { confirmDisconnect = true }) {
        Text("Verbindung trennen", color = MaterialTheme.colorScheme.error)
    }
    Spacer(Modifier.height(8.dp))

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Verbindung trennen?") },
            text = { Text("Dein Standort wird nicht mehr geteilt und du siehst den Standort von ${state.partnerName} nicht mehr. Ihr könnt euch jederzeit neu verbinden.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisconnect = false
                    scope.launch {
                        repo.update { it.copy(coupleCode = null, sharingEnabled = false) }
                        LocationShareService.stop(context)
                        withContext(Dispatchers.IO) {
                            runCatching {
                                PartnerLink.publishBlocking(null) // eigene Daten vom Server löschen
                                PartnerLink.disconnect()
                            }
                        }
                    }
                }) { Text("Trennen") }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Abbrechen") } }
        )
    }
}

@Composable
private fun OsmMap(me: Location?, partner: SharedLocation?, partnerName: String, myName: String, modifier: Modifier) {
    val context = LocalContext.current
    var centeredOnce by remember { mutableStateOf(false) }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(5.5)
            controller.setCenter(GeoPoint(51.16, 10.45)) // Deutschland
        }
    }
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause(); mapView.onDetach() }
    }
    AndroidView(factory = { mapView }, modifier = modifier, update = { map ->
        map.overlays.clear()
        val points = mutableListOf<GeoPoint>()
        me?.let {
            val gp = GeoPoint(it.latitude, it.longitude)
            points += gp
            map.overlays.add(Marker(map).apply {
                position = gp
                title = "$myName (du)"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            })
        }
        partner?.let {
            val gp = GeoPoint(it.lat, it.lng)
            points += gp
            map.overlays.add(Marker(map).apply {
                position = gp
                title = partnerName
                snippet = "± ${it.accuracy.toInt()} m"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            })
        }
        if (!centeredOnce && points.isNotEmpty()) {
            centeredOnce = true
            if (points.size == 2) {
                map.zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPoints(points).increaseByScale(1.6f), false)
                if (map.zoomLevelDouble > 16.0) map.controller.setZoom(16.0)
            } else {
                map.controller.setZoom(15.0)
                map.controller.setCenter(points.first())
            }
        }
        map.invalidate()
    })
}

private fun relativeTime(ts: Long, now: Long): String {
    if (ts <= 0) return "gerade eben"
    val min = ((now - ts) / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> "gerade eben"
        min < 60 -> "vor $min Min."
        min < 60 * 24 -> "vor ${min / 60} Std."
        else -> "vor ${min / (60 * 24)} Tagen"
    }
}

private fun formatDistance(m: Float): String =
    if (m < 1000) "${m.toInt()} m" else String.format(java.util.Locale.GERMAN, "%.1f km", m / 1000)
