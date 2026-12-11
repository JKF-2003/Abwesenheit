package de.wirzwei.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import de.wirzwei.app.data.AppState
import de.wirzwei.app.data.Repository
import de.wirzwei.app.location.CoupleSync
import de.wirzwei.app.location.LocationShareService
import de.wirzwei.app.ui.DaysScreen
import de.wirzwei.app.ui.HomeScreen
import de.wirzwei.app.ui.LocationScreen
import de.wirzwei.app.ui.OnboardingScreen
import de.wirzwei.app.ui.WirZweiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WirZweiTheme { AppRoot() }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val repo = remember { Repository.get(context) }
    val state by repo.state.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    val s = state ?: return
    if (!s.isSetUp) {
        OnboardingScreen(initial = s, onDone = { newState -> scope.launch { repo.update { newState } } })
        return
    }

    // Falls die Freigabe an war (z. B. nach Neustart des Handys), Dienst wieder starten
    LaunchedEffect(s.sharingEnabled, s.coupleCode) {
        if (s.sharingEnabled && s.coupleCode != null && !LocationShareService.running.value &&
            CoupleSync.isConfigured(context)
        ) runCatching { LocationShareService.start(context) }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Favorite, null) }, label = { Text("Wir") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Event, null) }, label = { Text("Besondere Tage") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.LocationOn, null) }, label = { Text("Standort") })
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 -> HomeScreen(s, onUpdate = { t -> scope.launch { repo.update(t) } })
                1 -> DaysScreen(s, onUpdate = { t -> scope.launch { repo.update(t) } })
                else -> LocationScreen(s, onUpdate = { t -> scope.launch { repo.update(t) } })
            }
        }
    }
}
