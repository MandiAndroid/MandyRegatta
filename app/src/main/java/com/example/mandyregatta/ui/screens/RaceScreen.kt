package com.example.mandyregatta.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mandyregatta.data.location.GpsManager
import com.example.mandyregatta.data.model.GeoPoint
import com.example.mandyregatta.nmea.NmeaData
import com.example.mandyregatta.nmea.NmeaManager
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory
import com.example.mandyregatta.viewmodel.RaceViewModel
import java.util.Locale

// === SharedPreferences helpers ===
fun saveStartLine(context: Context, boatId: String, pin: GeoPoint?, boatEnd: GeoPoint?) {
    val prefs = context.getSharedPreferences("race_prefs", Context.MODE_PRIVATE)
    with(prefs.edit()) {
        if (pin != null) {
            putString("pin_lat_$boatId", pin.latitude.toString())
            putString("pin_lon_$boatId", pin.longitude.toString())
        } else {
            remove("pin_lat_$boatId")
            remove("pin_lon_$boatId")
        }
        if (boatEnd != null) {
            putString("end_lat_$boatId", boatEnd.latitude.toString())
            putString("end_lon_$boatId", boatEnd.longitude.toString())
        } else {
            remove("end_lat_$boatId")
            remove("end_lon_$boatId")
        }
        apply()
    }
}

fun loadStartLine(context: Context, boatId: String): Pair<GeoPoint?, GeoPoint?> {
    val prefs = context.getSharedPreferences("race_prefs", Context.MODE_PRIVATE)
    val pinLat = prefs.getString("pin_lat_$boatId", null)?.toDoubleOrNull()
    val pinLon = prefs.getString("pin_lon_$boatId", null)?.toDoubleOrNull()
    val endLat = prefs.getString("end_lat_$boatId", null)?.toDoubleOrNull()
    val endLon = prefs.getString("end_lon_$boatId", null)?.toDoubleOrNull()
    val pin = if (pinLat != null && pinLon != null) GeoPoint(pinLat, pinLon) else null
    val end = if (endLat != null && endLon != null) GeoPoint(endLat, endLon) else null
    return Pair(pin, end)
}

fun clearStartLine(context: Context, boatId: String) {
    val prefs = context.getSharedPreferences("race_prefs", Context.MODE_PRIVATE)
    with(prefs.edit()) {
        remove("pin_lat_$boatId")
        remove("pin_lon_$boatId")
        remove("end_lat_$boatId")
        remove("end_lon_$boatId")
        apply()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaceScreen(
    boatId: String = "",
    onBack: () -> Unit,
    raceViewModel: RaceViewModel = viewModel()
) {
    val context = LocalContext.current

    val boatViewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(context.applicationContext as android.app.Application)
    )
    val boats by boatViewModel.boats.collectAsState()

    // Seleziona barca e controlla se ci sono punti salvati
    var showRestoreDialog by remember { mutableStateOf(false) }

    LaunchedEffect(boatId, boats) {
        if (boatId.isNotBlank()) {
            boats.find { it.id == boatId }?.let { boat ->
                raceViewModel.selectBoat(boat)
            }
            // Controlla se ci sono punti salvati
            val (savedPin, savedEnd) = loadStartLine(context, boatId)
            if (savedPin != null || savedEnd != null) {
                showRestoreDialog = true
            }
        }
    }

    // Forza landscape
    val activity = context as? android.app.Activity
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // GPS
    val gpsManager = remember { GpsManager(context) }
    val gpsLocation by gpsManager.location.collectAsState()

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

    // NMEA
    val nmeaManager = remember { NmeaManager() }
    val nmeaData by nmeaManager.nmeaData.collectAsState()
    val isConnected by nmeaManager.isConnected.collectAsState()

    LaunchedEffect(nmeaData, gpsLocation) {
        val merged = nmeaData.copy(
            latitude = nmeaData.latitude ?: gpsLocation?.latitude,
            longitude = nmeaData.longitude ?: gpsLocation?.longitude
        )
        raceViewModel.updateCalculations(merged)
    }

    // Stati dal ViewModel
    val countdown by raceViewModel.countdownSeconds.collectAsState()
    val isRunning by raceViewModel.isCountdownRunning.collectAsState()
    val distanceToLine by raceViewModel.distanceToLine.collectAsState()
    val distToPin by raceViewModel.distToPin.collectAsState()
    val distToBoatEnd by raceViewModel.distToBoatEnd.collectAsState()
    val timeToBurn by raceViewModel.timeToBurn.collectAsState()
    val isOnLayline by raceViewModel.isOnLayline.collectAsState()
    val laylineDist by raceViewModel.laylineDistance.collectAsState()
    val recommendedTwa by raceViewModel.recommendedTwa.collectAsState()
    val flTwd by raceViewModel.flTwd.collectAsState()
    val timeToPin by raceViewModel.timeToPin.collectAsState()
    val timeToBoatEnd by raceViewModel.timeToBoatEnd.collectAsState()
    val timeToLineVmg by raceViewModel.timeToLineVmg.collectAsState()
    val gainPin by raceViewModel.gainPin.collectAsState()
    val gainBoatEnd by raceViewModel.gainBoatEnd.collectAsState()
    val showTTB by raceViewModel.showTTB.collectAsState()
    val safetyOffset by raceViewModel.safetyOffset.collectAsState()
    val pin by raceViewModel.pin.collectAsState()
    val boatEnd by raceViewModel.boatEnd.collectAsState()

    // Stati locali
    var selectedPreset by remember { mutableIntStateOf(300) }
    var showSim by remember { mutableStateOf(false) }
    var simTws by remember { mutableStateOf("12") }
    var simTwa by remember { mutableStateOf("45") }
    var simSpeed by remember { mutableStateOf("6.5") }
    var simLat by remember { mutableStateOf("43.0") }
    var simLon by remember { mutableStateOf("10.0") }
    var showSafetyDialog by remember { mutableStateOf(false) }
    var tempSafety by remember { mutableStateOf("0") }

    var showRepositionPin by remember { mutableStateOf(false) }
    var showRepositionS by remember { mutableStateOf(false) }

    // Dialog BOA
    var showBoaDialog by remember { mutableStateOf(false) }
    var boaBearing by remember { mutableStateOf("") }
    var boaDistance by remember { mutableStateOf("") }
    var boaGateOffset by remember { mutableStateOf("0") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MandyRegatta", fontSize = 13.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro", modifier = Modifier.size(18.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding)
                .padding(horizontal = 4.dp, vertical = 1.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // === RIGA 1: HEADER ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "TWS ${nmeaData.tws?.let { String.format(Locale.getDefault(), "%.1f kn", it) } ?: "--"}",
                        color = Color.White, fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1
                    )
                    Text(
                        "TWD ${nmeaData.twd?.let { String.format(Locale.getDefault(), "%.0f°", it) } ?: "--"}",
                        color = Color.Gray, fontSize = 9.sp, lineHeight = 10.sp, maxLines = 1
                    )
                }
                Text("▼", color = Color.White, fontSize = 14.sp)
                Text(
                    "FL TWD ${flTwd?.let { String.format(Locale.getDefault(), "%.0f°", it) } ?: "--"}",
                    color = Color.White, fontSize = 11.sp, maxLines = 1
                )
            }

            // === RIGA 2: BANDIERINE ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${distToPin?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--"}m",
                    color = Color.White, fontSize = 12.sp, modifier = Modifier.width(50.dp), textAlign = TextAlign.End, maxLines = 1
                )

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (pin == null) Color(0xFFFFEB3B) else Color(0xFFB71C1C)
                    ),
                    modifier = Modifier
                        .size(width = 60.dp, height = 40.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (pin == null) {
                                        gpsLocation?.let {
                                            val p = GeoPoint(it.latitude, it.longitude)
                                            raceViewModel.updatePin(p)
                                            if (boatId.isNotBlank()) saveStartLine(context, boatId, p, raceViewModel.boatEnd.value)
                                        }
                                    }
                                },
                                onLongPress = {
                                    if (pin != null) showRepositionPin = true
                                }
                            )
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("🚩 P", color = if (pin == null) Color.Black else Color.White, fontSize = 10.sp, maxLines = 1)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .padding(horizontal = 4.dp)
                        .background(Color.White)
                )

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (boatEnd == null) Color(0xFFFFEB3B) else Color(0xFF1B5E20)
                    ),
                    modifier = Modifier
                        .size(width = 60.dp, height = 40.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (boatEnd == null) {
                                        gpsLocation?.let {
                                            val e = GeoPoint(it.latitude, it.longitude)
                                            raceViewModel.updateBoatEnd(e)
                                            if (boatId.isNotBlank()) saveStartLine(context, boatId, raceViewModel.pin.value, e)
                                        }
                                    }
                                },
                                onLongPress = {
                                    if (boatEnd != null) showRepositionS = true
                                }
                            )
                        }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("🟢 S", color = if (boatEnd == null) Color.Black else Color.White, fontSize = 10.sp, maxLines = 1)
                    }
                }

                Text(
                    "${distToBoatEnd?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--"}m",
                    color = Color.White, fontSize = 12.sp, modifier = Modifier.width(50.dp), textAlign = TextAlign.Start, maxLines = 1
                )
            }

            // === RIGA 3: TEMPI (5 box) ===
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                onClick = { raceViewModel.toggleTTB() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showTTB) {
                        val gp = gainPin
                        val ge = gainBoatEnd
                        val ttbPin = timeToBurn?.let { tb ->
                            val extra = gp?.let { g -> ((g / 1852.0) / 6.0 * 3600).toInt() } ?: 0
                            formatMinSec((tb * 60).toInt() + extra)
                        } ?: "--:--"
                        val ttbLine = timeToBurn?.let { tb -> formatMinSec((tb * 60).toInt()) } ?: "--:--"
                        val ttbEnd = timeToBurn?.let { tb ->
                            val extra = ge?.let { g -> ((g / 1852.0) / 6.0 * 3600).toInt() } ?: 0
                            formatMinSec((tb * 60).toInt() + extra)
                        } ?: "--:--"

                        TimeBoxSmall(ttbPin, Color(0xFFFFA726))
                        TimeBoxSmall(ttbLine, Color(0xFFFFA726))
                        TimeBoxSmall("TTB", Color.White, isButton = true)
                        TimeBoxSmall(ttbLine, Color(0xFFFFA726))
                        TimeBoxSmall(ttbEnd, Color(0xFFFFA726))
                    } else {
                        TimeBoxSmall(timeToPin ?: "--:--", Color(0xFFFFA726))
                        TimeBoxSmall(timeToLineVmg ?: "--:--", Color(0xFFFFA726))
                        TimeBoxSmall("Time", Color.White, isButton = true)
                        TimeBoxSmall(timeToLineVmg ?: "--:--", Color(0xFFFFA726))
                        TimeBoxSmall(timeToBoatEnd ?: "--:--", Color(0xFFFFA726))
                    }
                }
            }

            // === RIGA 4: COUNTDOWN + DISTANCE + GAIN ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Countdown
                Card(
                    modifier = Modifier.weight(1.2f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            if (!isRunning) {
                                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                    listOf(60, 180, 300).forEach { sec ->
                                        TinyButton("${sec / 60}m") { selectedPreset = sec; raceViewModel.resetCountdown(sec) }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                TinyButton("▶", enabled = !isRunning) { raceViewModel.startCountdown(selectedPreset) }
                                TinyButton("⏹", enabled = isRunning) { raceViewModel.stopCountdown() }
                                TinyButton("↺") { raceViewModel.resetCountdown(selectedPreset) }
                                TinyButton("S", enabled = isRunning) { raceViewModel.syncCountdown() }
                            }
                        }

                        val minutes = countdown / 60
                        val seconds = countdown % 60
                        Text(
                            text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds),
                            fontSize = 26.sp,
                            color = if (countdown <= 60 && countdown > 0 && seconds % 2 == 0) Color.Red else Color(0xFF4CAF50),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Distance to Line
                Card(
                    modifier = Modifier.weight(1.2f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Column(
                        modifier = Modifier.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("DISTANCE TO LINE", color = Color.Gray, fontSize = 8.sp, maxLines = 1)
                        Text(
                            distanceToLine?.let {
                                if (it < 0) "OUT" else String.format(Locale.getDefault(), "%.1f", it)
                            } ?: "--",
                            fontSize = 28.sp,
                            color = if ((distanceToLine ?: 0.0) < 0) Color.Red else Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Gain (su una riga)
                Card(
                    modifier = Modifier.weight(0.8f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val gPin = gainPin
                        val gEnd = gainBoatEnd
                        val gainText = when {
                            gPin != null && gEnd != null && gPin > gEnd -> "Gain P ${String.format(Locale.getDefault(), "%.1f m", gPin)}"
                            gEnd != null -> "Gain S ${String.format(Locale.getDefault(), "%.1f m", gEnd)}"
                            else -> "Gain --"
                        }
                        Text(gainText, fontSize = 10.sp, color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }

            // === RIGA 5: PULSANTE BOA ===
            Button(
                onClick = { showBoaDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A1A1A))
            ) {
                Text("BOA", fontSize = 12.sp, color = Color.White)
            }

            // === RIGA 6: STATUS ===
            HorizontalDivider(color = Color.DarkGray, modifier = Modifier.height(1.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (gpsLocation != null) "GPS OK" else "GPS --",
                    color = if (gpsLocation != null) Color(0xFF4CAF50) else Color.Red, fontSize = 9.sp, maxLines = 1
                )
                Text(
                    if (isConnected) "NMEA ${nmeaManager.connectionType.value}" else "NMEA OFF",
                    color = if (isConnected) Color(0xFF4CAF50) else Color.Gray, fontSize = 9.sp, maxLines = 1
                )
                Button(
                    onClick = { showSim = !showSim },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    modifier = Modifier.height(20.dp)
                ) { Text(if (showSim) "Sim▲" else "Sim▼", fontSize = 8.sp, maxLines = 1) }
            }

            if (showSim) {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))) {
                    Column(modifier = Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            SimField(simTws, { simTws = it }, "TWS", Modifier.weight(1f))
                            SimField(simTwa, { simTwa = it }, "TWA", Modifier.weight(1f))
                            SimField(simSpeed, { simSpeed = it }, "SOG", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            SimField(simLat, { simLat = it }, "Lat", Modifier.weight(1f))
                            SimField(simLon, { simLon = it }, "Lon", Modifier.weight(1f))
                        }
                        Button(onClick = {
                            nmeaManager.setSimulatedData(NmeaData(
                                tws = simTws.toDoubleOrNull(),
                                twa = simTwa.toDoubleOrNull(),
                                sog = simSpeed.toDoubleOrNull(),
                                latitude = simLat.toDoubleOrNull(),
                                longitude = simLon.toDoubleOrNull()
                            ))
                        }, modifier = Modifier.fillMaxWidth().height(26.dp)) {
                            Text("Invia", fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }

    // === DIALOG: Ripristina linea ===
    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = { Text("Ripristina linea", fontSize = 14.sp) },
            text = { Text("Vuoi mantenere i punti di partenza precedenti per questa barca?", fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    val (savedPin, savedEnd) = loadStartLine(context, boatId)
                    savedPin?.let { raceViewModel.updatePin(it) }
                    savedEnd?.let { raceViewModel.updateBoatEnd(it) }
                    showRestoreDialog = false
                }) { Text("Sì, mantieni") }
            },
            dismissButton = {
                TextButton(onClick = {
                    clearStartLine(context, boatId)
                    showRestoreDialog = false
                }) { Text("No, cancella") }
            }
        )
    }

    // === DIALOG: Riposiziona Pin ===
    if (showRepositionPin) {
        AlertDialog(
            onDismissRequest = { showRepositionPin = false },
            title = { Text("Riposiziona Pin", fontSize = 14.sp) },
            text = { Text("Aggiornare posizione Pin con GPS?", fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    gpsLocation?.let {
                        val p = GeoPoint(it.latitude, it.longitude)
                        raceViewModel.updatePin(p)
                        if (boatId.isNotBlank()) saveStartLine(context, boatId, p, raceViewModel.boatEnd.value)
                    }
                    showRepositionPin = false
                }) { Text("Sì") }
            },
            dismissButton = {
                TextButton(onClick = { showRepositionPin = false }) { Text("No") }
            }
        )
    }

    // === DIALOG: Riposiziona S ===
    if (showRepositionS) {
        AlertDialog(
            onDismissRequest = { showRepositionS = false },
            title = { Text("Riposiziona S", fontSize = 14.sp) },
            text = { Text("Aggiornare posizione S con GPS?", fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    gpsLocation?.let {
                        val e = GeoPoint(it.latitude, it.longitude)
                        raceViewModel.updateBoatEnd(e)
                        if (boatId.isNotBlank()) saveStartLine(context, boatId, raceViewModel.pin.value, e)
                    }
                    showRepositionS = false
                }) { Text("Sì") }
            },
            dismissButton = {
                TextButton(onClick = { showRepositionS = false }) { Text("No") }
            }
        )
    }

    // === DIALOG: BOA ===
    if (showBoaDialog) {
        AlertDialog(
            onDismissRequest = { showBoaDialog = false },
            title = { Text("Boa di bolina", fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SimField(boaBearing, { boaBearing = it }, "Bearing °", Modifier.weight(1f))
                        SimField(boaDistance, { boaDistance = it }, "Dist NM", Modifier.weight(1f))
                        SimField(boaGateOffset, { boaGateOffset = it }, "Gate m", Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val b = boaBearing.replace(',', '.').toDoubleOrNull()
                    val d = boaDistance.replace(',', '.').toDoubleOrNull()
                    if (b != null && d != null) {
                        raceViewModel.setMarkByBearing(b, d)
                    }
                    showBoaDialog = false
                }) { Text("Salva") }
            },
            dismissButton = {
                TextButton(onClick = { showBoaDialog = false }) { Text("Annulla") }
            }
        )
    }

    // === DIALOG: Safety ===
    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("Tempo di sicurezza", fontSize = 14.sp) },
            text = {
                Column {
                    Text("Secondi margine OCS:", fontSize = 12.sp, maxLines = 1)
                    OutlinedTextField(
                        value = tempSafety,
                        onValueChange = { tempSafety = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        maxLines = 1,
                        modifier = Modifier.height(48.dp),
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    raceViewModel.setSafetyOffset(tempSafety.toIntOrNull() ?: 0)
                    showSafetyDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("Annulla") }
            }
        )
    }
}

@Composable
fun TimeBoxSmall(value: String, color: Color, isButton: Boolean = false) {
    Text(
        text = value,
        color = color,
        fontSize = if (isButton) 10.sp else 13.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(52.dp)
    )
}

@Composable
fun TinyButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
        modifier = Modifier
            .height(22.dp)
            .widthIn(min = 28.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
    ) {
        Text(text, color = Color.White, fontSize = 8.sp, maxLines = 1)
    }
}

@Composable
fun SimField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 7.sp, maxLines = 1) },
        modifier = modifier.height(38.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        maxLines = 1,
        textStyle = LocalTextStyle.current.copy(fontSize = 9.sp)
    )
}

fun formatMinSec(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return String.format("%d:%02d", m, s)
}