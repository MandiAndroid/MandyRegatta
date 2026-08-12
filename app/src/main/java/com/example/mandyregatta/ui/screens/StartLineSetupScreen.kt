package com.example.mandyregatta.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mandyregatta.data.location.GpsManager
import com.example.mandyregatta.data.model.GeoPoint
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory
import com.example.mandyregatta.viewmodel.RaceViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartLineSetupScreen(
    boatId: String,
    onBack: () -> Unit,
    onNavigateToRace: () -> Unit,
    raceViewModel: RaceViewModel = viewModel()
) {
    val context = LocalContext.current
    val boatViewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(context.applicationContext as android.app.Application)
    )
    val boats by boatViewModel.boats.collectAsState()
    val boat = boats.find { it.id == boatId }

    val gpsManager = remember { GpsManager(context) }
    val gpsLocation by gpsManager.location.collectAsState()

    var pinLat by remember { mutableStateOf("") }
    var pinLon by remember { mutableStateOf("") }
    var endLat by remember { mutableStateOf("") }
    var endLon by remember { mutableStateOf("") }
    var markBearing by remember { mutableStateOf("") }
    var markDistance by remember { mutableStateOf("") }
    var useManualMark by remember { mutableStateOf(true) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        gpsManager.setPermissionGranted(granted)
        if (granted) gpsManager.startUpdates()
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ))
    }

    DisposableEffect(Unit) {
        onDispose { gpsManager.stopUpdates() }
    }

    LaunchedEffect(boat) {
        boat?.let { raceViewModel.selectBoat(it) }
    }

    fun formatCoord(v: Double?): String {
        return v?.let { String.format(Locale.getDefault(), "%.6f", it) } ?: ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Setup Regata") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (gpsLocation != null)
                        MaterialTheme.colorScheme.primaryContainer
                    else
                        MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (gpsLocation != null) {
                        Text("GPS ATTIVO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text("Lat: ${formatCoord(gpsLocation?.latitude)}  Lon: ${formatCoord(gpsLocation?.longitude)}")
                        Text("Accuratezza: ${gpsLocation?.accuracy?.let { String.format(Locale.getDefault(), "%.1f m", it) } ?: "--"}")
                    } else {
                        Text("GPS NON DISPONIBILE", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        Text("Verifica che il permesso posizione sia concesso")
                    }
                }
            }

            Text("Linea di partenza", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pinLat, onValueChange = { pinLat = it },
                    label = { Text("Pin Lat") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = pinLon, onValueChange = { pinLon = it },
                    label = { Text("Pin Lon") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    gpsLocation?.let {
                        pinLat = String.format(Locale.getDefault(), "%.6f", it.latitude)
                        pinLon = String.format(Locale.getDefault(), "%.6f", it.longitude)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = gpsLocation != null
            ) { Text("📍 Cattura GPS: Pin (Port)") }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = endLat, onValueChange = { endLat = it },
                    label = { Text("Boat Lat") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endLon, onValueChange = { endLon = it },
                    label = { Text("Boat Lon") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = {
                    gpsLocation?.let {
                        endLat = String.format(Locale.getDefault(), "%.6f", it.latitude)
                        endLon = String.format(Locale.getDefault(), "%.6f", it.longitude)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = gpsLocation != null
            ) { Text("📍 Cattura GPS: Boat End (Starboard)") }

            HorizontalDivider()
            Text("Posizione Boa", style = MaterialTheme.typography.titleMedium)

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = useManualMark, onClick = { useManualMark = true })
                Text("Da linea (direzione + distanza)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = !useManualMark, onClick = { useManualMark = false })
                Text("GPS (passa vicino e premi)")
            }

            if (useManualMark) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = markBearing, onValueChange = { markBearing = it },
                        label = { Text("Direzione (°)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = markDistance, onValueChange = { markDistance = it },
                        label = { Text("Distanza (NM)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Button(
                    onClick = {
                        gpsLocation?.let { loc ->
                            raceViewModel.setMarkByPosition(GeoPoint(loc.latitude, loc.longitude))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = gpsLocation != null
                ) { Text("📍 Cattura GPS: Boa") }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    val pLat = pinLat.replace(',', '.').toDoubleOrNull()
                    val pLon = pinLon.replace(',', '.').toDoubleOrNull()
                    val eLat = endLat.replace(',', '.').toDoubleOrNull()
                    val eLon = endLon.replace(',', '.').toDoubleOrNull()
                    if (pLat != null && pLon != null && eLat != null && eLon != null) {
                        raceViewModel.setStartLine(GeoPoint(pLat, pLon), GeoPoint(eLat, eLon))
                        if (useManualMark) {
                            val b = markBearing.replace(',', '.').toDoubleOrNull()
                            val d = markDistance.replace(',', '.').toDoubleOrNull()
                            if (b != null && d != null) {
                                raceViewModel.setMarkByBearing(b, d)
                            }
                        }
                        onNavigateToRace()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("VAI ALLA REGATA") }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}