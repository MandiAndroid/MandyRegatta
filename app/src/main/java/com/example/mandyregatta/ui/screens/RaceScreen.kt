package com.example.mandyregatta.ui.screens

import android.Manifest
import android.content.pm.ActivityInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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

    LaunchedEffect(boatId, boats) {
        if (boatId.isNotBlank()) {
            boats.find { it.id == boatId }?.let { boat ->
                raceViewModel.selectBoat(boat)
            }
        }
    }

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

    var markBearing by remember { mutableStateOf("") }
    var markDistance by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MandyRegatta", fontSize = 16.sp) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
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
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                        color = Color.White, fontSize = 14.sp
                    )
                    Text(
                        "TWD ${nmeaData.twd?.let { String.format(Locale.getDefault(), "%.0f°", it) } ?: "--"}",
                        color = Color.Gray, fontSize = 10.sp
                    )
                }
                Text("▼", color = Color.White, fontSize = 18.sp)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "FL TWD ${flTwd?.let { String.format(Locale.getDefault(), "%.0f°", it) } ?: "--"}",
                        color = Color.White, fontSize = 14.sp
                    )
                }
            }

            // === RIGA 2: BANDIERINE ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (pin == null) Color(0xFFFFEB3B) else Color(0xFFB71C1C)
                    ),
                    modifier = Modifier.size(width = 90.dp, height = 60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                onClick = {
                                    if (pin == null) {
                                        gpsLocation?.let {
                                            raceViewModel.updatePin(GeoPoint(it.latitude, it.longitude))
                                        }
                                    }
                                },
                                onLongClick = {
                                    if (pin != null) {
                                        showRepositionPin = true
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🚩", fontSize = 20.sp)
                            Text(
                                "P\n${distToPin?.let { String.format(Locale.getDefault(), "%.0fm", it) } ?: "--"}",
                                color = if (pin == null) Color.Black else Color.White,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .padding(horizontal = 6.dp)
                        .background(Color.White)
                )

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (boatEnd == null) Color(0xFFFFEB3B) else Color(0xFF1B5E20)
                    ),
                    modifier = Modifier.size(width = 90.dp, height = 60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                onClick = {
                                    if (boatEnd == null) {
                                        gpsLocation?.let {
                                            raceViewModel.updateBoatEnd(GeoPoint(it.latitude, it.longitude))
                                        }
                                    }
                                },
                                onLongClick = {
                                    if (boatEnd != null) {
                                        showRepositionS = true
                                    }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🟢", fontSize = 20.sp)
                            Text(
                                "S\n${distToBoatEnd?.let { String.format(Locale.getDefault(), "%.0fm", it) } ?: "--"}",
                                color = if (boatEnd == null) Color.Black else Color.White,
                                fontSize = 10.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }
            }

            // === RIGA 3: TEMPI VMG / TTB ===
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                onClick = { raceViewModel.toggleTTB() }
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    Text(
                        if (showTTB) "TTB (Time To Burn)" else "Time to reach",
                        color = Color.Gray, fontSize = 10.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (showTTB) {
                            val gp = gainPin
                            val ge = gainBoatEnd
                            val ttbPin = timeToBurn?.let { tb ->
                                val extra = gp?.let { g -> ((g / 1852.0) / 6.0 * 3600).toInt() } ?: 0
                                formatMinSec((tb * 60).toInt() + extra)
                            } ?: "--:--"
                            val ttbLineL = timeToBurn?.let { tb -> formatMinSec((tb * 60).toInt()) } ?: "--:--"
                            val ttbLineR = timeToBurn?.let { tb -> formatMinSec((tb * 60).toInt() + 10) } ?: "--:--"
                            val ttbEnd = timeToBurn?.let { tb ->
                                val extra = ge?.let { g -> ((g / 1852.0) / 6.0 * 3600).toInt() } ?: 0
                                formatMinSec((tb * 60).toInt() + extra)
                            } ?: "--:--"

                            TimeBox(ttbPin, Color(0xFFFFA726))
                            TimeBox(ttbLineL, Color(0xFFFFA726))
                            TimeBox("TTB", Color.White, small = true)
                            TimeBox(ttbLineR, Color(0xFFFFA726))
                            TimeBox(ttbEnd, Color(0xFFFFA726))
                        } else {
                            TimeBox(timeToPin ?: "--:--", Color(0xFFFFA726))
                            TimeBox(timeToLineVmg ?: "--:--", Color(0xFFFFA726))
                            TimeBox("Time", Color.White, small = true)
                            TimeBox(timeToLineVmg ?: "--:--", Color(0xFFFFA726))
                            TimeBox(timeToBoatEnd ?: "--:--", Color(0xFFFFA726))
                        }
                    }
                }
            }

            // === RIGA 4: COUNTDOWN + DISTANCE TO LINE ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (!isRunning && countdown == selectedPreset) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    listOf(60, 180, 300).forEach { sec ->
                                        Button(
                                            onClick = { selectedPreset = sec; raceViewModel.resetCountdown(sec) },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("${sec / 60}m", color = Color.White, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Button(
                                    onClick = { raceViewModel.startCountdown(selectedPreset) },
                                    enabled = !isRunning,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("▶", color = Color.White, fontSize = 10.sp) }
                                Button(
                                    onClick = { raceViewModel.stopCountdown() },
                                    enabled = isRunning,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("⏹", color = Color.White, fontSize = 10.sp) }
                                Button(
                                    onClick = { raceViewModel.resetCountdown(selectedPreset) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("↺", color = Color.White, fontSize = 10.sp) }
                                Button(
                                    onClick = { raceViewModel.syncCountdown() },
                                    enabled = isRunning,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3)),
                                    modifier = Modifier.height(28.dp)
                                ) { Text("SYNC", color = Color.White, fontSize = 8.sp) }
                            }
                        }

                        val minutes = countdown / 60
                        val seconds = countdown % 60
                        Text(
                            text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds),
                            fontSize = 36.sp,
                            color = if (countdown <= 60 && countdown > 0 && seconds % 2 == 0) Color.Red else Color(0xFF4CAF50),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("DISTANCE TO LINE", color = Color.Gray, fontSize = 9.sp)
                        Text(
                            distanceToLine?.let {
                                if (it < 0) "OUT" else String.format(Locale.getDefault(), "%.1f m", it)
                            } ?: "--",
                            fontSize = 26.sp,
                            color = if ((distanceToLine ?: 0.0) < 0) Color.Red else Color.White
                        )
                    }
                }
            }

            // === RIGA 5: GAIN + LAYLINE + TWA + SAFETY ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("GAIN", color = Color.Gray, fontSize = 9.sp)
                        val gPin = gainPin
                        val gEnd = gainBoatEnd
                        val gainText = when {
                            gPin != null && gEnd != null && gPin > gEnd ->
                                "P\n${String.format(Locale.getDefault(), "%.1f m", gPin)}"
                            gEnd != null ->
                                "S\n${String.format(Locale.getDefault(), "%.1f m", gEnd)}"
                            else -> "--"
                        }
                        Text(gainText, fontSize = 14.sp, color = Color.White, textAlign = TextAlign.Center)
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isOnLayline) Color(0xFF4CAF50) else Color(0xFF1A1A1A)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("LAYLINE", color = Color.Gray, fontSize = 9.sp)
                        Text(
                            if (isOnLayline) "ON LINE" else laylineDist?.let { String.format(Locale.getDefault(), "%.0f m", it) } ?: "--",
                            fontSize = 14.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("TWA OPT", color = Color.Gray, fontSize = 9.sp)
                        Text(
                            recommendedTwa?.let { String.format(Locale.getDefault(), "%.0f°", it) } ?: "--",
                            fontSize = 14.sp,
                            color = Color.White
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A)),
                    onClick = { showSafetyDialog = true }
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("SAFETY", color = Color.Gray, fontSize = 9.sp)
                        Text("${safetyOffset}s", fontSize = 14.sp, color = Color(0xFFFFA726))
                    }
                }
            }

            // === RIGA 6: BEARING E DISTANZA BOA ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = markBearing,
                    onValueChange = { markBearing = it },
                    label = { Text("Boa °", fontSize = 8.sp) },
                    modifier = Modifier.weight(1f).height(40.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
                )
                OutlinedTextField(
                    value = markDistance,
                    onValueChange = { markDistance = it },
                    label = { Text("Boa NM", fontSize = 8.sp) },
                    modifier = Modifier.weight(1f).height(40.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = LocalTextStyle.current.copy(fontSize = 11.sp)
                )
                Button(
                    onClick = {
                        val b = markBearing.replace(',', '.').toDoubleOrNull()
                        val d = markDistance.replace(',', '.').toDoubleOrNull()
                        if (b != null && d != null) {
                            raceViewModel.setMarkByBearing(b, d)
                        }
                    },
                    modifier = Modifier.height(32.dp),
                    enabled = markBearing.isNotBlank() && markDistance.isNotBlank()
                ) {
                    Text("Imposta", fontSize = 9.sp)
                }
            }

            // === RIGA 7: NMEA / GPS STATUS ===
            HorizontalDivider(color = Color.DarkGray)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (gpsLocation != null) {
                    Text(
                        "GPS: ${String.format(Locale.getDefault(), "%.6f", gpsLocation?.latitude)}, ${String.format(Locale.getDefault(), "%.6f", gpsLocation?.longitude)}",
                        color = Color(0xFF4CAF50), fontSize = 10.sp
                    )
                } else {
                    Text("GPS: --", color = Color.Red, fontSize = 10.sp)
                }
                if (isConnected) {
                    Text("NMEA: ${nmeaManager.connectionType.value}", color = Color(0xFF4CAF50), fontSize = 10.sp)
                } else {
                    Text("NMEA: OFF", color = Color.Gray, fontSize = 10.sp)
                }
                Button(
                    onClick = { showSim = !showSim },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                    modifier = Modifier.height(24.dp)
                ) {
                    Text(if (showSim) "Chiudi" else "Sim", fontSize = 9.sp)
                }
            }

            if (showSim) {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1A1A))) {
                    Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            OutlinedTextField(value = simTws, onValueChange = { simTws = it }, label = { Text("TWS", fontSize = 8.sp) }, modifier = Modifier.weight(1f).height(40.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = LocalTextStyle.current.copy(fontSize = 10.sp))
                            OutlinedTextField(value = simTwa, onValueChange = { simTwa = it }, label = { Text("TWA", fontSize = 8.sp) }, modifier = Modifier.weight(1f).height(40.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = LocalTextStyle.current.copy(fontSize = 10.sp))
                            OutlinedTextField(value = simSpeed, onValueChange = { simSpeed = it }, label = { Text("SOG", fontSize = 8.sp) }, modifier = Modifier.weight(1f).height(40.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = LocalTextStyle.current.copy(fontSize = 10.sp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            OutlinedTextField(value = simLat, onValueChange = { simLat = it }, label = { Text("Lat", fontSize = 8.sp) }, modifier = Modifier.weight(1f).height(40.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = LocalTextStyle.current.copy(fontSize = 10.sp))
                            OutlinedTextField(value = simLon, onValueChange = { simLon = it }, label = { Text("Lon", fontSize = 8.sp) }, modifier = Modifier.weight(1f).height(40.dp), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = LocalTextStyle.current.copy(fontSize = 10.sp))
                        }
                        Button(onClick = {
                            nmeaManager.setSimulatedData(NmeaData(
                                tws = simTws.toDoubleOrNull(),
                                twa = simTwa.toDoubleOrNull(),
                                sog = simSpeed.toDoubleOrNull(),
                                latitude = simLat.toDoubleOrNull(),
                                longitude = simLon.toDoubleOrNull()
                            ))
                        }, modifier = Modifier.fillMaxWidth().height(30.dp)) {
                            Text("Invia sim", fontSize = 10.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }

    if (showRepositionPin) {
        AlertDialog(
            onDismissRequest = { showRepositionPin = false },
            title = { Text("Riposiziona Pin (P)") },
            text = { Text("Vuoi aggiornare la posizione del Pin con la posizione GPS attuale?") },
            confirmButton = {
                TextButton(onClick = {
                    gpsLocation?.let {
                        raceViewModel.updatePin(GeoPoint(it.latitude, it.longitude))
                    }
                    showRepositionPin = false
                }) { Text("Sì, riposiziona") }
            },
            dismissButton = {
                TextButton(onClick = { showRepositionPin = false }) { Text("Annulla") }
            }
        )
    }

    if (showRepositionS) {
        AlertDialog(
            onDismissRequest = { showRepositionS = false },
            title = { Text("Riposiziona Starboard (S)") },
            text = { Text("Vuoi aggiornare la posizione di Starboard con la posizione GPS attuale?") },
            confirmButton = {
                TextButton(onClick = {
                    gpsLocation?.let {
                        raceViewModel.updateBoatEnd(GeoPoint(it.latitude, it.longitude))
                    }
                    showRepositionS = false
                }) { Text("Sì, riposiziona") }
            },
            dismissButton = {
                TextButton(onClick = { showRepositionS = false }) { Text("Annulla") }
            }
        )
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("Tempo di sicurezza") },
            text = {
                Column {
                    Text("Secondi di margine per evitare OCS:")
                    OutlinedTextField(
                        value = tempSafety,
                        onValueChange = { tempSafety = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    raceViewModel.setSafetyOffset(tempSafety.toIntOrNull() ?: 0)
                    showSafetyDialog = false
                }) { Text("Imposta") }
            },
            dismissButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("Annulla") }
            }
        )
    }
}

@Composable
fun TimeBox(value: String, color: Color, small: Boolean = false) {
    Text(
        text = value,
        color = color,
        fontSize = if (small) 10.sp else 16.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(48.dp)
    )
}

fun formatMinSec(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return String.format("%d:%02d", m, s)
}