package com.example.mandyregatta.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import java.util.Locale
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.google.maps.android.compose.MarkerComposable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import android.app.Application
import android.widget.Toast
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import com.example.mandyregatta.data.location.GpsManager
import com.example.mandyregatta.data.routing.RoutingEngine
import com.example.mandyregatta.data.routing.WeatherService
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.mandyregatta.data.routing.WindPoint
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.text.TextStyle

// Definiamo un'identità unica per ogni punto della rotta
data class Waypoint(
    val id: Long = System.nanoTime(), // Un numero unico basato sul tempo
    val position: LatLng
)

// Punto di partenza mostrato finché il GPS non fornisce una posizione reale.
private val defaultCameraTarget = LatLng(44.4056, 8.9463)

private fun isPointOnLand(context: android.content.Context, latLng: LatLng): Boolean {
    return try {
        val geocoder = android.location.Geocoder(context, java.util.Locale.getDefault())
        val addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
        if (addresses.isNullOrEmpty()) return false

        val addr = addresses[0]
        // Molto più permissivo: blocchiamo solo se c'è un numero civico preciso (casa/edificio)
        // In mare, anche vicino alla costa, difficilmente il Geocoder assegna un numero civico.
        addr.subThoroughfare != null
    } catch (e: Exception) {
        false
    }
}

// Funzione helper per calcolare la distanza tra un punto e un segmento di retta
private fun distanceToSegment(p: LatLng, a: LatLng, b: LatLng): Double {
    val px = p.longitude
    val py = p.latitude
    val ax = a.longitude
    val ay = a.latitude
    val bx = b.longitude
    val by = b.latitude
    val dx = bx - ax
    val dy = by - ay
    if (dx == 0.0 && dy == 0.0) return Math.sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay))
    val t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)
    return when {
        t < 0 -> Math.sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay))
        t > 1 -> Math.sqrt((px - bx) * (px - bx) + (py - by) * (py - by))
        else -> {
            val projX = ax + t * dx
            val projY = ay + t * dy
            Math.sqrt((px - projX) * (px - projX) + (py - projY) * (py - projY))
        }
    }
}

private fun movePoint(p: LatLng, bearing: Double, distance: Double): LatLng {
    val R = 6371e3
    val brng = Math.toRadians(bearing)
    val lat1 = Math.toRadians(p.latitude)
    val lon1 = Math.toRadians(p.longitude)
    val lat2 = Math.asin(Math.sin(lat1) * Math.cos(distance / R) +
            Math.cos(lat1) * Math.sin(distance / R) * Math.cos(brng))
    val lon2 = lon1 + Math.atan2(Math.sin(brng) * Math.sin(distance / R) * Math.cos(lat1),
            Math.cos(distance / R) - Math.sin(lat1) * Math.sin(lat2))
    return LatLng(Math.toDegrees(lat2), Math.toDegrees(lon2))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteRoutingScreen(boatId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val boatViewModel: BoatViewModel = viewModel(factory = BoatViewModelFactory(context.applicationContext as Application))
    val boats by boatViewModel.boats.collectAsState()
    val boat = boats.find { it.id == boatId }

    val gpsManager = remember { GpsManager(context) }
    val gpsLocation by gpsManager.location.collectAsState()

    // --- STATI DELLA SCHERMATA ---
    val routePoints = remember { mutableStateListOf<Waypoint>() }
    var routingPath by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var isCreatingRoute by remember { mutableStateOf(false) }
    var showRouteDialog by remember { mutableStateOf(false) }
    var hasCenteredOnGps by remember { mutableStateOf(false) }
    var isCalculating by remember { mutableStateOf(false) }

    var lastWindPoint by remember { mutableStateOf<WindPoint?>(null) }
    var windGrid by remember { mutableStateOf<List<WindPoint>>(emptyList()) }
    var showWeatherInfo by remember { mutableStateOf(false) }

    val weatherService = remember { WeatherService() }
    val routingEngine = remember { RoutingEngine() }

    // Gestione permessi e GPS
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        gpsManager.setPermissionGranted(granted)
        if (granted) gpsManager.startUpdates()
    }
    LaunchedEffect(Unit) {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    DisposableEffect(Unit) { onDispose { gpsManager.stopUpdates() } }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultCameraTarget, 12f)
    }

    val scope = rememberCoroutineScope()

    LaunchedEffect(gpsLocation) {
        gpsLocation?.let {
            if (!hasCenteredOnGps) {
                cameraPositionState.position = CameraPosition.fromLatLngZoom(LatLng(it.latitude, it.longitude), 13f)
                hasCenteredOnGps = true
            }
        }
    }

    if (showRouteDialog) {
        AlertDialog(
            onDismissRequest = { showRouteDialog = false },
            title = { Text("Rotta esistente") },
            text = { Text("Hai già una rotta creata. Vuoi iniziarne una nuova da zero o modificare quella attuale?") },
            confirmButton = {
                TextButton(onClick = {
                    isCreatingRoute = true
                    showRouteDialog = false
                }) { Text("Modifica attuale") }
            },
            dismissButton = {
                TextButton(onClick = {
                    routePoints.clear()
                    isCreatingRoute = true
                    showRouteDialog = false
                }) { Text("Nuova rotta", color = Color.Red) }
            }
        )
    }

    if (showWeatherInfo && lastWindPoint != null) {
        AlertDialog(
            onDismissRequest = { showWeatherInfo = false },
            title = { Text("Informazioni Meteo (Area Rotta)") },
            text = {
                Column {
                    Text("Punto centrale: ${String.format(Locale.US, "%.4f", lastWindPoint?.lat)}, ${String.format(Locale.US, "%.4f", lastWindPoint?.lon)}")
                    Text("Vento: ${lastWindPoint?.speed} kn a ${lastWindPoint?.direction}°")
                    Text("Dati del: ${lastWindPoint?.time?.replace("T", " ")}")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Nota: Se il vento è < 1kn, il routing segue la linea retta.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showWeatherInfo = false }) { Text("Chiudi") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Routing regata") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                },
                actions = {
                    if (lastWindPoint != null) {
                        IconButton(onClick = { showWeatherInfo = true }) {
                            Icon(imageVector = Icons.Default.Info, contentDescription = "Meteo")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                onMapClick = { latLng ->
                    if (isCreatingRoute && routePoints.size >= 2) {
                        // Cerchiamo se il click è vicino a un segmento esistente
                        var bestIndex = -1
                        var minDistance = 0.0005 // Soglia di circa 50 metri

                        for (i in 0 until routePoints.size - 1) {
                            val dist = distanceToSegment(latLng, routePoints[i].position, routePoints[i+1].position)
                            if (dist < minDistance) {
                                minDistance = dist
                                bestIndex = i + 1
                            }
                        }

                        if (bestIndex != -1) {
                            if (isPointOnLand(context, latLng)) {
                                android.widget.Toast.makeText(context, "Non puoi inserire punti sulla terraferma!", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                routePoints.add(bestIndex, Waypoint(position = latLng))
                            }
                        }
                    }
                },
                onMapLongClick = { latLng ->
                    if (isCreatingRoute) {
                        if (isPointOnLand(context, latLng)) {
                            android.widget.Toast.makeText(context, "Non puoi mettere punti sulla terraferma!", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            routePoints.add(Waypoint(position = latLng))
                        }
                    }
                }
            ) {
                routePoints.forEachIndexed { index, waypoint ->
                    // Usiamo sia l'ID che l'INDEX come chiave. 
                    // Se l'indice cambia (perché abbiamo eliminato un punto prima), 
                    // il pallino verrà ridisegnato con il nuovo numero corretto.
                    androidx.compose.runtime.key(waypoint.id, index) {
                        val markerState = com.google.maps.android.compose.rememberMarkerState(position = waypoint.position)
                        
                        // Per il controllo terraferma durante lo spostamento
                        var posBeforeDrag by remember { mutableStateOf(waypoint.position) }

                        LaunchedEffect(markerState.isDragging) {
                            if (markerState.isDragging) {
                                // Inizio trascinamento: salviamo la posizione di partenza
                                posBeforeDrag = markerState.position
                            } else {
                                // Fine trascinamento: controlliamo se siamo a terra
                                if (isPointOnLand(context, markerState.position)) {
                                    android.widget.Toast.makeText(context, "Non puoi spostare i punti sulla terraferma!", android.widget.Toast.LENGTH_SHORT).show()
                                    // Ripristiniamo la posizione precedente
                                    markerState.position = posBeforeDrag
                                }
                            }
                        }

                        LaunchedEffect(markerState.position) {
                            if (waypoint.position != markerState.position) {
                                // Aggiorniamo la posizione nella lista se trasciniamo
                                val currentIndex = routePoints.indexOfFirst { it.id == waypoint.id }
                                if (currentIndex != -1) {
                                    routePoints[currentIndex] = waypoint.copy(position = markerState.position)
                                }
                            }
                        }

                        MarkerComposable(
                            state = markerState,
                            draggable = isCreatingRoute,
                            title = "Punto ${index + 1}", // Questo ora si aggiornerà!
                            snippet = "Tocca l'etichetta per eliminare", // AGGIUNTO
                            anchor = androidx.compose.ui.geometry.Offset(0.5f, 0.5f),
                            onInfoWindowClick = {
                                if (isCreatingRoute) {
                                    // Cerchiamo l'indice attuale per essere sicuri di eliminare quello giusto
                                    val idx = routePoints.indexOfFirst { it.id == waypoint.id }
                                    if (idx != -1) routePoints.removeAt(idx)
                                }
                            }
                        ) {
                            // IL CERCHIETTO BLU COL NUMERO
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(androidx.compose.ui.graphics.Color.Blue, shape = CircleShape)
                                    .border(2.dp, androidx.compose.ui.graphics.Color.White, shape = CircleShape)
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = androidx.compose.ui.graphics.Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (routePoints.size >= 2) {
                    Polyline(
                        points = routePoints.map { it.position },
                        color = androidx.compose.ui.graphics.Color.Blue,
                        width = 8f
                    )
                }

                if (routingPath.isNotEmpty()) {
                    Polyline(
                        points = routingPath,
                        color = Color.Green,
                        width = 10f
                    )
                }

                // Disegno frecce del vento (Stile GRIB con freccia a lato del numero)
                windGrid.forEach { wp ->
                    // Vettore del vento più lungo e marcato (3km)
                    val windVectorEnd = movePoint(LatLng(wp.lat, wp.lon), wp.direction, 3000.0)
                    
                    // Linea principale
                    Polyline(
                        points = listOf(LatLng(wp.lat, wp.lon), windVectorEnd),
                        color = Color(0xFF1A237E).copy(alpha = 0.7f), // Blu Notte
                        width = 5f
                    )
                    
                    // Punta della freccia (Banderuola)
                    val barb = movePoint(windVectorEnd, wp.direction + 160, 800.0)
                    Polyline(
                        points = listOf(barb, windVectorEnd),
                        color = Color(0xFF1A237E).copy(alpha = 0.7f),
                        width = 4f
                    )
                    
                    // Numero dell'intensità a FIANCO della freccia
                    MarkerComposable(
                        state = MarkerState(position = LatLng(wp.lat, wp.lon)),
                        anchor = Offset(-0.2f, 0.5f) // Spostato a sinistra della base
                    ) {
                        Text(
                            text = "${wp.speed.toInt()}",
                            color = Color(0xFF1A237E),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = TextStyle(
                                background = Color.White.copy(alpha = 0.4f)
                            )
                        )
                    }
                }
            }

            // ... (Pulsanti)
            Column(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        if (!isCreatingRoute) {
                            if (routePoints.isNotEmpty()) {
                                showRouteDialog = true
                            } else {
                                isCreatingRoute = true
                            }
                        } else {
                            isCreatingRoute = false
                        }
                    }
                ) {
                    Text(text = if (isCreatingRoute) "Salva rotta" else "Crea/Modifica rotta")
                }

                if (!isCreatingRoute && routePoints.size >= 2) {
                    Spacer(modifier = Modifier.size(8.dp))
                    Button(
                        onClick = {
                            if (boat != null) {
                                scope.launch {
                                    isCalculating = true
                                    
                                    // PRENDIAMO I BORDI DELLA MAPPA VISIBILE CON FALLBACK SICURO
                                    val latMin: Double
                                    val lonMin: Double
                                    val latMax: Double
                                    val lonMax: Double
                                    
                                    val projection = cameraPositionState.projection
                                    if (projection != null) {
                                        val bounds = projection.visibleRegion.latLngBounds
                                        latMin = bounds.southwest.latitude
                                        lonMin = bounds.southwest.longitude
                                        latMax = bounds.northeast.latitude
                                        lonMax = bounds.northeast.longitude
                                    } else {
                                        // Se la mappa non è ancora pronta, usiamo i limiti della rotta + un margine
                                        latMin = routePoints.minOf { it.position.latitude } - 0.5
                                        lonMin = routePoints.minOf { it.position.longitude } - 0.5
                                        latMax = routePoints.maxOf { it.position.latitude } + 0.5
                                        lonMax = routePoints.maxOf { it.position.longitude } + 0.5
                                    }
                                    
                                    val midLat = (latMin + latMax) / 2
                                    val midLon = (lonMin + lonMax) / 2
                                    
                                    val weather = weatherService.fetchWeather(midLat, midLon)
                                    val grid = weatherService.fetchWeatherGrid(latMin, lonMin, latMax, lonMax)
                                    
                                    if (weather != null && grid.isNotEmpty()) {
                                        lastWindPoint = weather
                                        windGrid = grid
                                        routingPath = routingEngine.calculateOptimalPath(boat, routePoints, grid)
                                    } else {
                                        Toast.makeText(context, "Errore meteo o zona non coperta", Toast.LENGTH_SHORT).show()
                                    }
                                    isCalculating = false
                                }
                            } else {
                                Toast.makeText(context, "Barca non trovata", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isCalculating
                    ) {
                        Text(if (isCalculating) "Calcolo in corso..." else "Avvia routing")
                    }
                }
            }

            // PULSANTE CANCELLA TUTTO
            if (isCreatingRoute && routePoints.isNotEmpty()) {
                Button(
                    onClick = { routePoints.clear() },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = androidx.compose.ui.graphics.Color.Red
                    )
                ) {
                    Text("Elimina intera rotta")
                }
            }
        }
    }
}