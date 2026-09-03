package com.example.mandyregatta.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import android.media.AudioManager
import android.media.ToneGenerator
import android.media.MediaPlayer
import android.location.Location
import com.example.mandyregatta.data.location.GpsManager
import com.example.mandyregatta.data.model.GeoPoint
import com.example.mandyregatta.nmea.NmeaManager
import com.example.mandyregatta.viewmodel.BoatViewModel
import com.example.mandyregatta.viewmodel.BoatViewModelFactory
import com.example.mandyregatta.viewmodel.RaceViewModel
import com.example.mandyregatta.R
import com.example.mandyregatta.nmea.NmeaData
import kotlin.math.*
import kotlin.random.Random
import java.util.Locale

private val IosBlack = Color(0xFF000000)
private val IosPanel = Color(0xFF151515)
private val IosGray = Color(0xFF8C8C8C)
private val IosOrange = Color(0xFFFFA900)
private val IosGreen = Color(0xFF00E600)
private val IosRed = Color(0xFFFF2020)
private val IosBlue = Color(0xFF00A9FF)

private data class SimulationState(
    val location: Location,
    val twd: Double,
    val tws: Double,
    val sog: Double,
    val cog: Double,
    val heading: Double,
    val targetHeading: Double,
    val baseTwd: Double,
    val baseTws: Double,
    val targetSog: Double,
    val targetLocation: Location?,
    val useManualBoatSpeed: Boolean)

private data class SavedWindwardLeeward(
    val bearing: Double?,
    val windwardDistance: Double?,
    val leewardDistance: Double?
)

private fun parseDecimal(value: String): Double? {
    return value
        .trim()
        .replace(',', '.')
        .toDoubleOrNull()
}

private fun formatDecimal(value: Double): String {
    return String.format(Locale.US, "%.2f", value)
}

private fun playStart(context: Context) {
    val player = MediaPlayer.create(
        context,
        R.raw.start
    )

    player?.setOnCompletionListener {
        it.release()
    }

    player?.start()
}
private fun saveWindwardLeeward(
    context: Context,
    boatId: String,
    bearing: Double,
    windwardDistance: Double,
    leewardDistance: Double
) {
    if (boatId.isBlank()) return

    context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    ).edit()
        .putString("w_bearing_$boatId", bearing.toString())
        .putString("w_distance_$boatId", windwardDistance.toString())
        .putString("l_distance_$boatId", leewardDistance.toString())
        .apply()
}

private fun loadWindwardLeeward(
    context: Context,
    boatId: String
): SavedWindwardLeeward {
    if (boatId.isBlank()) {
        return SavedWindwardLeeward(null, null, null)
    }

    val preferences = context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    )

    return SavedWindwardLeeward(
        bearing = preferences
            .getString("w_bearing_$boatId", null)
            ?.toDoubleOrNull(),
        windwardDistance = preferences
            .getString("w_distance_$boatId", null)
            ?.toDoubleOrNull(),
        leewardDistance = preferences
            .getString("l_distance_$boatId", null)
            ?.toDoubleOrNull()
    )
}

private fun clearWindwardLeeward(
    context: Context,
    boatId: String
) {
    if (boatId.isBlank()) return

    context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    ).edit()
        .remove("w_bearing_$boatId")
        .remove("w_distance_$boatId")
        .remove("l_distance_$boatId")
        .apply()
}

private fun saveStartingProcedureLine(
    context: Context,
    boatId: String,
    pin: GeoPoint?,
    starboard: GeoPoint?
) {
    if (boatId.isBlank()) return

    val editor = context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    ).edit()

    if (pin != null) {
        editor
            .putString("pin_lat_$boatId", pin.latitude.toString())
            .putString("pin_lon_$boatId", pin.longitude.toString())
    } else {
        editor
            .remove("pin_lat_$boatId")
            .remove("pin_lon_$boatId")
    }

    if (starboard != null) {
        editor
            .putString("starboard_lat_$boatId", starboard.latitude.toString())
            .putString("starboard_lon_$boatId", starboard.longitude.toString())
    } else {
        editor
            .remove("starboard_lat_$boatId")
            .remove("starboard_lon_$boatId")
    }

    editor.apply()
}

private fun loadStartingProcedureLine(
    context: Context,
    boatId: String
): Pair<GeoPoint?, GeoPoint?> {
    if (boatId.isBlank()) {
        return Pair(null, null)
    }

    val preferences = context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    )

    val pinLatitude = preferences
        .getString("pin_lat_$boatId", null)
        ?.toDoubleOrNull()

    val pinLongitude = preferences
        .getString("pin_lon_$boatId", null)
        ?.toDoubleOrNull()

    val starboardLatitude = preferences
        .getString("starboard_lat_$boatId", null)
        ?.toDoubleOrNull()

    val starboardLongitude = preferences
        .getString("starboard_lon_$boatId", null)
        ?.toDoubleOrNull()

    val pin =
        if (pinLatitude != null && pinLongitude != null) {
            GeoPoint(pinLatitude, pinLongitude)
        } else {
            null
        }

    val starboard =
        if (starboardLatitude != null && starboardLongitude != null) {
            GeoPoint(starboardLatitude, starboardLongitude)
        } else {
            null
        }

    return Pair(pin, starboard)
}

private fun clearStartingProcedureLine(
    context: Context,
    boatId: String
) {
    if (boatId.isBlank()) return

    context.getSharedPreferences(
        "starting_procedure_prefs",
        Context.MODE_PRIVATE
    ).edit()
        .remove("pin_lat_$boatId")
        .remove("pin_lon_$boatId")
        .remove("starboard_lat_$boatId")
        .remove("starboard_lon_$boatId")
        .apply()
}

private fun playDing(context: Context) {
    val player = MediaPlayer.create(
        context,
        R.raw.start
    )

    if (player == null) {
        return
    }

    player.setOnCompletionListener {
        it.release()
    }

    player.start()
}

private fun normalizeHeading(value: Double): Int {
    val normalized = value % 360.0

    return if (normalized < 0.0) {
        (normalized + 360.0).toInt()
    } else {
        normalized.toInt()
    }
}

private fun moveSimulationLocation(
    source: Location,
    bearingDegrees: Double,
    distanceMeters: Double
): Location {
    val earthRadius = 6_371_000.0
    val bearingRadians = Math.toRadians(bearingDegrees)
    val latitudeRadians = Math.toRadians(source.latitude)
    val longitudeRadians = Math.toRadians(source.longitude)
    val angularDistance = distanceMeters / earthRadius

    val newLatitude = Math.asin(
        sin(latitudeRadians) * cos(angularDistance) +
                cos(latitudeRadians) *
                sin(angularDistance) *
                cos(bearingRadians)
    )

    val newLongitude = longitudeRadians + Math.atan2(
        sin(bearingRadians) * sin(angularDistance) * cos(latitudeRadians),
        cos(angularDistance) -
                sin(latitudeRadians) * sin(newLatitude)
    )

    return Location(source).apply {
        latitude = Math.toDegrees(newLatitude)
        longitude = Math.toDegrees(newLongitude)
        bearing = bearingDegrees.toFloat()
        speed = (distanceMeters / 1.0).toFloat()
    }
}
private fun integerInput(value: String): String {
    return value.filter { it.isDigit() }.take(3)
}

private fun decimalInput(value: String): String {
    val normalized = value.replace(',', '.')
    val filtered = buildString {
        var decimalSeparatorFound = false

        normalized.forEach { character ->
            when {
                character.isDigit() -> append(character)
                character == '.' && !decimalSeparatorFound -> {
                    append(character)
                    decimalSeparatorFound = true
                }
            }
        }
    }

    return filtered
}

private fun destinationLocation(
    source: Location,
    bearingDegrees: Double,
    distanceMeters: Double
): Location {
    val earthRadius = 6_371_000.0
    val bearingRadians = Math.toRadians(bearingDegrees)
    val latitudeRadians = Math.toRadians(source.latitude)
    val angularDistance = distanceMeters / earthRadius

    val newLatitude = Math.asin(
        sin(latitudeRadians) * cos(angularDistance) +
                cos(latitudeRadians) *
                sin(angularDistance) *
                cos(bearingRadians)
    )

    val newLongitude = Math.toRadians(source.longitude) + Math.atan2(
        sin(bearingRadians) *
                sin(angularDistance) *
                cos(latitudeRadians),
        cos(angularDistance) -
                sin(latitudeRadians) *
                sin(newLatitude)
    )

    return Location(source).apply {
        latitude = Math.toDegrees(newLatitude)
        longitude = Math.toDegrees(newLongitude)
    }
}

private fun bearingBetween(
    from: Location,
    to: Location
): Double {
    val lat1 = Math.toRadians(from.latitude)
    val lat2 = Math.toRadians(to.latitude)
    val deltaLongitude = Math.toRadians(to.longitude - from.longitude)

    val y = sin(deltaLongitude) * cos(lat2)
    val x = cos(lat1) * sin(lat2) -
            sin(lat1) * cos(lat2) * cos(deltaLongitude)

    return normalizeHeading(Math.toDegrees(atan2(y, x))).toDouble()
}

private fun createRandomTargetNearLine(
    pin: Location,
    starboard: Location
): Location {
    val lineBearing = bearingBetween(pin, starboard)
    val lineLength = pin.distanceTo(starboard).toDouble()

    val alongLineDistance = Random.nextDouble(
        from = 0.0,
        until = lineLength.coerceAtLeast(1.0)
    )

    val lateralDistance = Random.nextDouble(
        from = -10.0,
        until = 45.0
    )

    val pointOnLine = destinationLocation(
        source = pin,
        bearingDegrees = lineBearing,
        distanceMeters = alongLineDistance
    )

    return destinationLocation(
        source = pointOnLine,
        bearingDegrees = lineBearing + 90.0,
        distanceMeters = lateralDistance
    )
}

private fun distanceFromLine(
    location: Location,
    pin: Location,
    starboard: Location
): Double {
    val distanceFromPin = pin.distanceTo(location).toDouble()
    val lineBearing = bearingBetween(pin, starboard)
    val bearingToLocation = bearingBetween(pin, location)

    val angle = Math.toRadians(
        bearingToLocation - lineBearing
    )

    return abs(
        distanceFromPin * sin(angle)
    )
}

private fun signedDistanceFromLine(
    location: Location,
    pin: Location,
    starboard: Location
): Double {
    val distanceFromPin = pin.distanceTo(location).toDouble()
    val lineBearing = bearingBetween(pin, starboard)
    val bearingToLocation = bearingBetween(pin, location)
    val angle = Math.toRadians(bearingToLocation - lineBearing)

    return distanceFromPin * sin(angle)
}

private fun clampSimulationLocation(
    location: Location,
    pin: Location,
    starboard: Location
): Location {
    val signedDistance = signedDistanceFromLine(
        location = location,
        pin = pin,
        starboard = starboard
    )

    val clampedDistance = signedDistance.coerceIn(0.0, 100.0)

    if (signedDistance == clampedDistance) {
        return location
    }

    val lineBearing = bearingBetween(pin, starboard)
    val distanceFromPin = pin.distanceTo(location).toDouble()
    val bearingToLocation = bearingBetween(pin, location)
    val angle = Math.toRadians(bearingToLocation - lineBearing)

    val lineLength = pin.distanceTo(starboard).toDouble()
    val alongLineDistance = (
            distanceFromPin * cos(angle)
            ).coerceIn(0.0, lineLength)

    val pointOnLine = destinationLocation(
        source = pin,
        bearingDegrees = lineBearing,
        distanceMeters = alongLineDistance
    )

    val sideBearing = if (clampedDistance < 0.0) {
        lineBearing - 90.0
    } else {
        lineBearing + 90.0
    }

    return destinationLocation(
        source = pointOnLine,
        bearingDegrees = sideBearing,
        distanceMeters = abs(clampedDistance)
    )
}

private fun normalizeAngle(value: Double): Float {
    var normalized = value % 360.0

    if (normalized > 180.0) {
        normalized -= 360.0
    }

    if (normalized < -180.0) {
        normalized += 360.0
    }

    return normalized.toFloat()
}

private fun currentBearing(
    sog: Double?,
    cog: Double?,
    stw: Double?,
    heading: Double?
): Pair<Double, Double>? {
    if (sog == null || cog == null || stw == null || heading == null) {
        return null
    }

    val groundEast = sog * sin(Math.toRadians(cog))
    val groundNorth = sog * cos(Math.toRadians(cog))

    val boatEast = stw * sin(Math.toRadians(heading))
    val boatNorth = stw * cos(Math.toRadians(heading))

    val currentEast = groundEast - boatEast
    val currentNorth = groundNorth - boatNorth
    val currentSpeed = hypot(currentEast, currentNorth)

    if (currentSpeed < 0.1) {
        return null
    }

    val bearing = Math.toDegrees(
        atan2(currentEast, currentNorth)
    )

    return Pair(
        normalizeAngle(bearing.toDouble()).toDouble(),
        currentSpeed
    )
}

@Composable
fun StartingProcedureScreen(
    boatId: String,
    onBack: () -> Unit,
    raceViewModel: RaceViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val toneGenerator = remember {
        ToneGenerator(
            AudioManager.STREAM_ALARM,
            80
        )
    }

    DisposableEffect(toneGenerator) {
        onDispose {
            toneGenerator.release()
        }
    }

    val boatViewModel: BoatViewModel = viewModel(
        factory = BoatViewModelFactory(
            context.applicationContext as android.app.Application
        )
    )

    val boats by boatViewModel.boats.collectAsState()
    val selectedBoat = boats.firstOrNull { it.id == boatId }

    var showRestoreLineDialog by remember {
        mutableStateOf(false)
    }

    var preset by remember {
        mutableIntStateOf(300)
    }

    var showSafetyDialog by remember {
        mutableStateOf(false)
    }

    var safetyText by remember {
        mutableStateOf("0")
    }

    var showWlDialog by remember {
        mutableStateOf(false)
    }

    var wBearing by remember {
        mutableStateOf(TextFieldValue(""))
    }

    var wDistance by remember {
        mutableStateOf(TextFieldValue(""))
    }

    var lDistance by remember {
        mutableStateOf(TextFieldValue("0"))
    }

    var showPinDialog by remember {
        mutableStateOf(false)
    }

    var showStarboardDialog by remember {
        mutableStateOf(false)
    }

    var bearingError by remember {
        mutableStateOf(false)
    }

    var simulationActive by remember {
        mutableStateOf(false)
    }

    var simulationState by remember {
        mutableStateOf<SimulationState?>(null)
    }

    var simulationOriginalPin by remember {
        mutableStateOf<GeoPoint?>(null)
    }
    var simulationTwd by remember {
        mutableStateOf(TextFieldValue(""))
    }

    var simulationTws by remember {
        mutableStateOf(TextFieldValue(""))
    }

    var simulationInitialSpeed by remember {
        mutableStateOf(TextFieldValue(""))
    }

    var useManualBoatSpeed by remember {
        mutableStateOf(false)
    }

    var showSimulationDialog by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(selectedBoat) {
        selectedBoat?.let {
            raceViewModel.selectBoat(it)
        }
    }

    LaunchedEffect(boatId, selectedBoat) {
        if (boatId.isBlank() || selectedBoat == null) {
            return@LaunchedEffect
        }

        val savedWl = loadWindwardLeeward(
            context = context,
            boatId = boatId
        )

        savedWl.bearing?.let { value ->
            val formatted = value.toInt().toString()
            wBearing = TextFieldValue(
                text = formatted,
                selection = TextRange(formatted.length)
            )
        }

        savedWl.windwardDistance?.let { value ->
            val formatted = formatDecimal(value)
            wDistance = TextFieldValue(
                text = formatted,
                selection = TextRange(formatted.length)
            )
        }

        val formattedLeeward = formatDecimal(
            savedWl.leewardDistance ?: 0.0
        )

        lDistance = TextFieldValue(
            text = formattedLeeward,
            selection = TextRange(formattedLeeward.length)
        )

        if (
            savedWl.bearing != null &&
            savedWl.windwardDistance != null
        ) {
            raceViewModel.setMarkByBearing(
                bearing = savedWl.bearing,
                distanceNm = savedWl.windwardDistance
            )
        }

        val savedLine = loadStartingProcedureLine(
            context = context,
            boatId = boatId
        )

        if (savedLine.first != null || savedLine.second != null) {
            showRestoreLineDialog = true
        }
    }

    DisposableEffect(Unit) {
        activity?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        activity?.window?.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val window = activity?.window
        val controller = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }

        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        onDispose {
            activity?.window?.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )

            activity?.requestedOrientation =
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val gpsManager = remember {
        GpsManager(context)
    }

    val gpsLocation by gpsManager.location.collectAsState()

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val granted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true

            gpsManager.setPermissionGranted(granted)

            if (granted) {
                gpsManager.startUpdates()
            }
        }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            gpsManager.stopUpdates()
        }
    }

    val nmeaManager = remember {
        NmeaManager()
    }

    val nmeaData by nmeaManager.nmeaData.collectAsState()
    val nmeaConnected by nmeaManager.isConnected.collectAsState()
    val connectionType by nmeaManager.connectionType.collectAsState()

    LaunchedEffect(nmeaData, gpsLocation) {
        raceViewModel.updateCalculations(
            nmeaData.copy(
                latitude = nmeaData.latitude ?: gpsLocation?.latitude,
                longitude = nmeaData.longitude ?: gpsLocation?.longitude
            )
        )
    }
    LaunchedEffect(simulationActive) {
        var elapsedSeconds = 0.0

        while (simulationActive) {
            val current = simulationState ?: break

            val elapsedWholeSeconds = elapsedSeconds.toInt()

            val targetHeading = if (current.useManualBoatSpeed) {
                (
                        current.targetHeading +
                                sin(elapsedSeconds / 8.0) * 30.0 +
                                360.0
                        ) % 360.0
            } else {
                current.heading
            }
            val headingDelta =
                ((targetHeading - current.heading + 540.0) % 360.0) - 180.0

            val nextHeading = (
                    current.heading +
                            headingDelta.coerceIn(-6.0, 6.0) +
                            360.0
                    ) % 360.0

            val nextTwd = (
                    current.baseTwd +
                            sin(elapsedSeconds / 10.0) * 10.0 +
                            360.0
                    ) % 360.0

            val nextTws = (
                    current.baseTws +
                            sin(elapsedSeconds / 7.0) * 3.0
                    ).coerceAtLeast(0.0)

            val nextTargetSog = if (elapsedWholeSeconds % 5 == 0) {
                Random.nextDouble(0.0, 7.0)
            } else {
                current.targetSog
            }

            val nextSog = current.sog + (
                    nextTargetSog - current.sog
                    ).coerceIn(-0.25, 0.25)

//            val sogDelta = (
//                    nextTargetSog - current.sog
//                    ).coerceIn(
//                    minimumValue = -0.25,
//                    maximumValue = 0.25
//                )

            val distanceMeters = nextSog * 0.514444

            val nextLocation = moveSimulationLocation(
                source = current.location,
                bearingDegrees = nextHeading,
                distanceMeters = distanceMeters
            )

            val starboardLocation = raceViewModel.boatEnd.value?.let {
                Location("starboard").apply {
                    latitude = it.latitude
                    longitude = it.longitude
                }
            }

            val pinLocation = raceViewModel.pin.value?.let {
                Location("pin").apply {
                    latitude = it.latitude
                    longitude = it.longitude
                }
            }

            val targetLocation = pinLocation?.let { pin ->
                starboardLocation?.let { starboard ->
                    if (
                        current.targetLocation == null ||
                        elapsedWholeSeconds % 5 == 0
                    ) {
                        createRandomTargetNearLine(
                            pin = pin,
                            starboard = starboard
                        )
                    } else {
                        current.targetLocation
                    }
                }
            }

            val constrainedLocation =
                if (pinLocation != null && starboardLocation != null) {
                    clampSimulationLocation(
                        location = nextLocation,
                        pin = pinLocation,
                        starboard = starboardLocation
                    )
                } else {
                    nextLocation
                }

            val nextState = current.copy(
                location = constrainedLocation,
                twd = nextTwd,
                tws = nextTws,
                sog = nextSog,
                cog = nextHeading,
                heading = nextHeading,
                targetHeading = targetHeading,
                targetSog = nextTargetSog,
                targetLocation = targetLocation
            )

            if (pinLocation != null && starboardLocation != null) {
//                val lineBearing = bearingBetween(pinLocation, starboardLocation)
//                val lineLength = pinLocation.distanceTo(starboardLocation).toDouble()

//                val alongLineDistance = Random.nextDouble(
//                    0.0,
//                    lineLength.coerceAtLeast(1.0)
//                )

//                val lateralDistance = Random.nextDouble(-10.0, 50.0)

//                val alongPoint = destinationLocation(
//                    source = pinLocation,
//                    bearingDegrees = lineBearing,
//                    distanceMeters = alongLineDistance
//                )

                val targetHeading = targetLocation?.let { target ->
                    bearingBetween(
                        current.location,
                        target
                    )
                } ?: current.heading

                val currentDistanceFromLine =
                    if (pinLocation != null && starboardLocation != null) {
                        distanceFromLine(
                            current.location,
                            pinLocation,
                            starboardLocation
                        )
                    } else {
                        0.0
                    }

                val headingDifference =
                    ((targetHeading - current.heading + 540.0) % 360.0) - 180.0

                val headingStep = if (currentDistanceFromLine >= 45.0) {
                    // Correzione immediata verso il target quando si raggiunge il bordo.
                    headingDifference.coerceIn(-25.0, 25.0)
                } else {
                    // Movimento normalmente graduale.
                    headingDifference.coerceIn(-8.0, 8.0)
                }

                val nextHeading = normalizeHeading(
                    current.heading + headingStep
                ).toDouble()

                val nextLocation = destinationLocation(
                    source = current.location,
                    bearingDegrees = nextHeading,
                    distanceMeters = nextSog * 0.514444
                )

                simulationState = current.copy(
                    location = nextLocation,
                    heading = nextHeading,
                    cog = nextHeading,
                    targetHeading = targetHeading,
                    targetLocation = targetLocation
                )
            }

            simulationState = nextState

//            val simulatedTwa = (
//                    nextTwd - nextHeading + 360.0
//                    ) % 360.0

            nmeaManager.setSimulatedData(
                NmeaData(
                    tws = nextTws,
                    twd = nextTwd,
                    sog = nextSog,
                    cog = nextHeading,
                    heading = nextHeading,
                    latitude = constrainedLocation.latitude,
                    longitude = constrainedLocation.longitude,
                    stw = nextSog
                )
            )

            elapsedSeconds += 1.0
            kotlinx.coroutines.delay(1000L)
        }
    }

    val countdown by raceViewModel.countdownSeconds.collectAsState()
    val elapsedAfterStart by raceViewModel.elapsedAfterStart.collectAsState()
    val raceStarted by raceViewModel.raceStarted.collectAsState()
    val running by raceViewModel.isCountdownRunning.collectAsState()

    LaunchedEffect(countdown, running) {
        if (!running) {
            return@LaunchedEffect
        }

        when {
            countdown == 0 -> {
                repeat(10) {
                    playDing(context)
                    kotlinx.coroutines.delay(80)
                }
            }

            !raceStarted && countdown == 60 -> {
                toneGenerator.startTone(
                    ToneGenerator.TONE_DTMF_0,
                    150
                )
            }

            !raceStarted && countdown == 30 -> {
                toneGenerator.startTone(
                    ToneGenerator.TONE_DTMF_0,
                    150
                )
            }

            !raceStarted && countdown in 1..10 -> {
                toneGenerator.startTone(
                    ToneGenerator.TONE_DTMF_0,
                    100
                )
            }
        }
    }

    val distanceToLine by raceViewModel.distanceToLine.collectAsState()
    val distanceToPin by raceViewModel.distToPin.collectAsState()
    val distanceToStarboard by raceViewModel.distToBoatEnd.collectAsState()
    val timeToPin by raceViewModel.timeToPin.collectAsState()
    val timeToLeftLayline by raceViewModel.timeToLeftLayline.collectAsState()
    val timeToLine by raceViewModel.timeToLineVmg.collectAsState()
    val timeToRightLayline by raceViewModel.timeToRightLayline.collectAsState()
    val timeToStarboard by raceViewModel.timeToBoatEnd.collectAsState()
    val timeToBurn by raceViewModel.timeToBurn.collectAsState()
    val timeToBurnPin by raceViewModel.timeToBurnPin.collectAsState()
    val timeToBurnLeftLayline by raceViewModel.timeToBurnLeftLayline.collectAsState()
    val timeToBurnRightLayline by raceViewModel.timeToBurnRightLayline.collectAsState()
    val timeToBurnStarboard by raceViewModel.timeToBurnStarboard.collectAsState()
    val gainPin by raceViewModel.gainPin.collectAsState()
    val gainStarboard by raceViewModel.gainBoatEnd.collectAsState()
    val showTtb by raceViewModel.showTTB.collectAsState()
    val safetyOffset by raceViewModel.safetyOffset.collectAsState()
    val fairLineTwd by raceViewModel.flTwd.collectAsState()
    val pin by raceViewModel.pin.collectAsState()
    val starboard by raceViewModel.boatEnd.collectAsState()

    val realCurrent = currentBearing(
        sog = nmeaData.sog,
        cog = nmeaData.cog,
        stw = nmeaData.stw,
        heading = nmeaData.heading
    )

    val twdValue = nmeaData.twd
    val fairLineTwdValue = fairLineTwd

    val windRotation = if (twdValue != null && fairLineTwdValue != null) {
        normalizeAngle(twdValue - fairLineTwdValue)
    } else {
        0f
    }


    val currentBearingValue = realCurrent?.first
    val currentSpeedValue = realCurrent?.second
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosBlack)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "TWS ${
                        nmeaData.tws?.let {
                            String.format(
                                Locale.getDefault(),
                                "%.1f kn",
                                it
                            )
                        } ?: "--"
                    }",
                    color = Color.White,
                    fontSize = 10.sp
                )

                Text(
                    text = "TWD ${
                        nmeaData.twd?.let {
                            String.format(
                                Locale.getDefault(),
                                "%.0f°",
                                it
                            )
                        } ?: "--"
                    }",
                    color = Color.White,
                    fontSize = 10.sp
                )

            }

            Text(
                text = "↑",
                color = Color.White,
                fontSize = 25.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(45.dp)
                    .graphicsLayer {
                        rotationZ = windRotation + 180f
                    }
            )

            if (currentBearingValue != null) {
                val currentRotation = normalizeAngle(
                    currentBearingValue - (fairLineTwd ?: currentBearingValue)
                )

                Text(
                    text = "↑",
                    color = IosBlue,
                    fontSize = 25.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .width(45.dp)
                        .graphicsLayer {
                            rotationZ = currentRotation
                        }
                )
            } else {
                Spacer(
                    modifier = Modifier.width(45.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "SOG ${
                        nmeaData.sog?.let {
                            String.format(
                                Locale.getDefault(),
                                "%.1f kn",
                                it
                            )
                        } ?: "--"
                    }",
                    color = Color.White,
                    fontSize = 10.sp,
                    textAlign = TextAlign.End
                )

                Text(
                    text = "FL TWD ${
                        fairLineTwd?.let {
                            String.format(
                                Locale.getDefault(),
                                "%.0f°",
                                it
                            )
                        } ?: "--"
                    }",
                    color = Color.White,
                    fontSize = 10.sp,
                    textAlign = TextAlign.End
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DistanceText(distanceToPin)

            MarkButton(
                label = "🚩 P",
                active = pin != null,
                activeColor = IosRed,
                enabled = gpsLocation != null,
                onTap = {
                    if (pin == null) {
                        gpsLocation?.let {
                            val newPin = GeoPoint(
                                it.latitude,
                                it.longitude
                            )

                            raceViewModel.updatePin(newPin)

                            saveStartingProcedureLine(
                                context = context,
                                boatId = boatId,
                                pin = newPin,
                                starboard = raceViewModel.boatEnd.value
                            )
                        }
                    }
                },
                onLongPress = {
                    if (pin != null) {
                        showPinDialog = true
                    }
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(Color.White)
            )

            MarkButton(
                label = "🟢 S",
                active = starboard != null,
                activeColor = IosGreen,
                enabled = gpsLocation != null,
                onTap = {
                    if (starboard == null) {
                        gpsLocation?.let {
                            val newStarboard = GeoPoint(
                                it.latitude,
                                it.longitude
                            )

                            raceViewModel.updateBoatEnd(newStarboard)

                            saveStartingProcedureLine(
                                context = context,
                                boatId = boatId,
                                pin = raceViewModel.pin.value,
                                starboard = newStarboard
                            )
                        }
                    }
                },
                onLongPress = {
                    if (starboard != null) {
                        showStarboardDialog = true
                    }
                }
            )

            DistanceText(distanceToStarboard)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(IosPanel),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TimeValue(
                if (showTtb) {
                    formatSeconds(timeToBurnPin)
                } else {
                    timeToPin ?: "--:--"
                }
            )

            TimeValue(
                if (showTtb) {
                    timeToBurnRightLayline?.let { formatSeconds(it) } ?: "OUT"
                } else {
                    timeToRightLayline ?: "--:--"
                }
            )

            Card(
                onClick = {
                    raceViewModel.toggleTTB()
                },
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF303030)
                ),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = if (showTtb) "TTB" else "Time",
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(
                        horizontal = 15.dp,
                        vertical = 7.dp
                    )
                )
            }

            TimeValue(
                if (showTtb) {
                    timeToBurnLeftLayline?.let { formatSeconds(it) } ?: "OUT"
                } else {
                    timeToLeftLayline ?: "--:--"
                }
            )

            TimeValue(
                if (showTtb) {
                    formatSeconds(timeToBurnStarboard)
                } else {
                    timeToStarboard ?: "--:--"
                }
            )
        }

        Spacer(
            modifier = Modifier.height(5.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(105.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .background(IosPanel)
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PresetButton(
                        text = "−",
                        enabled = countdown > 60,
                        onClick = {
                            raceViewModel.adjustCountdown(-60)
                        }
                    )

                    Text(
                        text = "${preset / 60}m",
                        color = Color.White,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(38.dp)
                    )

                    PresetButton(
                        text = "+",
                        enabled = true,
                        onClick = {
                            raceViewModel.adjustCountdown(60)
                        }
                    )
                }

                Spacer(
                    modifier = Modifier.height(5.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PresetButton(
                        text = "▶",
                        enabled = !running,
                        onClick = {
                            raceViewModel.startCountdown(preset)
                        }
                    )

                    PresetButton(
                        text = "■",
                        enabled = running,
                        onClick = {
                            raceViewModel.stopCountdown()
                        }
                    )

                    PresetButton(
                        text = "↺",
                        enabled = true,
                        onClick = {
                            raceViewModel.resetCountdown(preset)
                        }
                    )

                    PresetButton(
                        text = "⚡",
                        enabled = running,
                        onClick = {
                            raceViewModel.syncCountdown()
                        }
                    )
                }

                Text(
                    text = if (raceStarted) {
                        "+${formatElapsedTime(elapsedAfterStart)}"
                    } else {
                        formatCountdown(countdown)
                    },
                    color = if (!raceStarted && countdown in 1..60) {
                        Color.Red
                    } else {
                        IosGreen
                    },
                    fontSize = 31.sp,
                    maxLines = 1
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight()
                    .background(IosPanel),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "DISTANCE TO LINE [m]",
                    color = IosGray,
                    fontSize = 10.sp
                )

                Text(
                    text = distanceToLine?.let {
                        String.format(
                            Locale.getDefault(),
                            "%.1f",
                            it
                        )
                    } ?: "--",
                    color = if ((distanceToLine ?: 0.0) < 0.0) {
                        Color.Red
                    } else {
                        Color.White
                    },
                    fontSize = 38.sp,
                    maxLines = 1
                )
            }
            Button(
                onClick = {
                    showWlDialog = true
                },
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxHeight(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF202020)
                ),
                shape = RoundedCornerShape(5.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 4.dp,
                    vertical = 4.dp
                )
            ) {
                Text(
                    text = "SET\nW & L",
                    color = Color.White,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }

            Button(
                onClick = {
                    if (simulationActive) {
                        simulationActive = false
                        simulationState = null
                        nmeaManager.disconnect()

                        simulationOriginalPin?.let { originalPin ->
                            raceViewModel.updatePin(originalPin)
                            simulationOriginalPin = null
                        }
                    } else {
                        simulationTwd = fairLineTwd
                            ?.let { normalizeHeading(it).toString() }
                            ?.let {
                                TextFieldValue(
                                    text = it,
                                    selection = TextRange(it.length)
                                )
                            }
                            ?: TextFieldValue("")

                        simulationTws = nmeaData.tws
                            ?.let {
                                String.format(Locale.US, "%.1f", it)
                            }
                            ?.let {
                                TextFieldValue(
                                    text = it,
                                    selection = TextRange(it.length)
                                )
                            }
                            ?: TextFieldValue("")

                        showSimulationDialog = true
                    }
                },
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxHeight(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (simulationActive) {
                        IosRed
                    } else {
                        Color(0xFF303030)
                    }
                ),
                shape = RoundedCornerShape(5.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 4.dp,
                    vertical = 4.dp
                )
            ) {
                Text(
                    text = if (simulationActive) {
                        "STOP\nSIM"
                    } else {
                        "SIMULA"
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 12.sp
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .background(IosPanel),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val currentGainPin = gainPin
                val currentGainStarboard = gainStarboard

                val starboardFavored =
                    currentGainStarboard != null &&
                            (
                                    currentGainPin == null ||
                                            currentGainStarboard > currentGainPin
                                    )

                val pinFavored =
                    currentGainPin != null &&
                            (
                                    currentGainStarboard == null ||
                                            currentGainPin > currentGainStarboard
                                    )

                val gainLabel: String
                val gainColor: Color

                when {
                    starboardFavored -> {
                        val value = currentGainStarboard ?: 0.0

                        gainLabel = String.format(
                            Locale.getDefault(),
                            "Gain S\n%.1fm",
                            value
                        )
                        gainColor = IosGreen
                    }

                    pinFavored -> {
                        val value = currentGainPin ?: 0.0

                        gainLabel = String.format(
                            Locale.getDefault(),
                            "Gain P\n%.1fm",
                            value
                        )
                        gainColor = IosRed
                    }

                    else -> {
                        gainLabel = "Gain --"
                        gainColor = Color.White
                    }
                }

                Text(
                    text = gainLabel,
                    color = gainColor,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(
            modifier = Modifier.weight(1f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(Color(0xFFBDBDBD)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomHome(
                onClick = onBack
            )

            BottomPlay()
            BottomLabel("Yard polar")
            BottomLabel("ESA polar")
            BottomLabel("⚙")
            BottomLabel(
                if (nmeaConnected) "NMEA" else "Wi-Fi"
            )
            BottomLabel(
                if (gpsLocation != null) "GPS" else "--"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "GPS ${
                    if (gpsLocation != null) "OK" else "--"
                }",
                color = if (gpsLocation != null) {
                    IosGreen
                } else {
                    Color.Red
                },
                fontSize = 9.sp
            )

            Text(
                text = if (nmeaConnected) {
                    "NMEA $connectionType"
                } else {
                    "NMEA OFF"
                },
                color = if (nmeaConnected) {
                    IosGreen
                } else {
                    IosGray
                },
                fontSize = 9.sp
            )

            TextButton(
                onClick = {
                    safetyText = safetyOffset.toString()
                    showSafetyDialog = true
                }
            ) {
                Text(
                    text = "${safetyOffset}s",
                    color = Color(0xFFFFD740),
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = {
                showSafetyDialog = false
            },
            title = {
                Text("Tempo di sicurezza")
            },
            text = {
                OutlinedTextField(
                    value = safetyText,
                    onValueChange = {
                        safetyText = it
                    },
                    label = {
                        Text("Secondi")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        raceViewModel.setSafetyOffset(
                            safetyText.toIntOrNull()
                                ?.coerceAtLeast(0)
                                ?: 0
                        )
                        showSafetyDialog = false
                    }
                ) {
                    Text("Imposta")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSafetyDialog = false
                    }
                ) {
                    Text("Annulla")
                }
            }
        )
    }

    if (showWlDialog) {
        AlertDialog(
            onDismissRequest = {
                showWlDialog = false
            },
            title = {
                Text(
                    text = "SET W & L",
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    OutlinedTextField(
                        value = wBearing,
                        onValueChange = {
                            wBearing = it
                            bearingError = false
                        },
                        label = {
                            Text(
                                text = "Direzione W [°]",
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        },
                        isError = bearingError,
                        supportingText = if (bearingError) {
                            {
                                Text(
                                    text = "Inserisci un angolo tra 0 e 359",
                                    fontSize = 10.sp
                                )
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    wBearing = wBearing.copy(
                                        selection = TextRange(
                                            0,
                                            wBearing.text.length
                                        )
                                    )
                                }
                            }
                            .height(57.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 11.sp
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        )
                    )

                    OutlinedTextField(
                        value = wDistance,
                        onValueChange = {
                            wDistance = it
                        },
                        label = {
                            Text(
                                text = "Distanza W [NM]",
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    wDistance = wDistance.copy(
                                        selection = TextRange(
                                            0,
                                            wDistance.text.length
                                        )
                                    )
                                }
                            }
                            .height(57.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 11.sp
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        )
                    )

                    OutlinedTextField(
                        value = lDistance,
                        onValueChange = {
                            lDistance = it
                        },
                        label = {
                            Text(
                                text = "Distanza L [NM]",
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    lDistance = lDistance.copy(
                                        selection = TextRange(
                                            0,
                                            lDistance.text.length
                                        )
                                    )
                                }
                            }
                            .height(57.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 11.sp
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bearingValue = wBearing.text
                            .trim()
                            .replace(',', '.')
                            .toDoubleOrNull()
                            ?.toInt()
                        val distanceValue = parseDecimal(wDistance.text)
                        val leewardValue = parseDecimal(lDistance.text)

                        val safeBearing = bearingValue ?: -1
                        val safeDistance = distanceValue ?: -1.0
                        val safeLeeward = leewardValue ?: 0.0

                        bearingError =
                            safeBearing < 0 ||
                                    safeBearing > 359

                        if (
                            !bearingError &&
                            safeDistance >= 0.0 &&
                            safeLeeward >= 0.0
                        ) {
                            val formattedBearing = safeBearing.toString()

                            val formattedDistance = formatDecimal(safeDistance)

                            val formattedLeeward = formatDecimal(safeLeeward)

                            wBearing = TextFieldValue(
                                text = formattedBearing,
                                selection = TextRange(
                                    formattedBearing.length
                                )
                            )

                            wDistance = TextFieldValue(
                                text = formattedDistance,
                                selection = TextRange(
                                    formattedDistance.length
                                )
                            )

                            lDistance = TextFieldValue(
                                text = formattedLeeward,
                                selection = TextRange(
                                    formattedLeeward.length
                                )
                            )

                            saveWindwardLeeward(
                                context = context,
                                boatId = boatId,
                                bearing = safeBearing.toDouble(),
                                windwardDistance = safeDistance,
                                leewardDistance = safeLeeward
                            )

                            raceViewModel.setMarkByBearing(
                                bearing = safeBearing.toDouble(),
                                distanceNm = safeDistance
                            )

                            showWlDialog = false
                        }
                    }
                ) {
                    Text("Imposta")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showWlDialog = false
                    }
                ) {
                    Text("Annulla")
                }
            }
        )
    }

    if (showPinDialog) {
        RepositionDialog(
            title = "Riposiziona P",
            onDismiss = {
                showPinDialog = false
            },
            onConfirm = {
                gpsLocation?.let {
                    val newPin = GeoPoint(
                        it.latitude,
                        it.longitude
                    )

                    raceViewModel.updatePin(newPin)

                    saveStartingProcedureLine(
                        context = context,
                        boatId = boatId,
                        pin = newPin,
                        starboard = raceViewModel.boatEnd.value
                    )
                }

                showPinDialog = false
            }
        )
    }

    if (showStarboardDialog) {
        RepositionDialog(
            title = "Riposiziona S",
            onDismiss = {
                showStarboardDialog = false
            },
            onConfirm = {
                gpsLocation?.let {
                    val newStarboard = GeoPoint(
                        it.latitude,
                        it.longitude
                    )

                    raceViewModel.updateBoatEnd(newStarboard)

                    saveStartingProcedureLine(
                        context = context,
                        boatId = boatId,
                        pin = raceViewModel.pin.value,
                        starboard = newStarboard
                    )
                }

                showStarboardDialog = false
            }
        )
    }

    if (showRestoreLineDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestoreLineDialog = false
            },
            title = {
                Text("Ripristina linea")
            },
            text = {
                Text(
                    "Sono presenti punti P/S salvati per questa barca. " +
                            "Vuoi mantenerli?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val savedLine = loadStartingProcedureLine(
                            context = context,
                            boatId = boatId
                        )

                        val restoredPin = savedLine.first
                        val restoredStarboard = savedLine.second

                        restoredPin?.let {
                            raceViewModel.updatePin(it)
                        }

                        restoredStarboard?.let {
                            raceViewModel.updateBoatEnd(it)
                        }

                        val restoredNmeaData = nmeaData.copy(
                            latitude = nmeaData.latitude ?: gpsLocation?.latitude,
                            longitude = nmeaData.longitude ?: gpsLocation?.longitude
                        )

                        raceViewModel.updateCalculations(restoredNmeaData)

                        showRestoreLineDialog = false
                    }
                ) {
                    Text("Mantieni")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        clearStartingProcedureLine(
                            context = context,
                            boatId = boatId
                        )

                        clearWindwardLeeward(
                            context = context,
                            boatId = boatId
                        )

                        showRestoreLineDialog = false
                    }
                ) {
                    Text("Elimina")
                }
            }
        )
    }

    if (showSimulationDialog) {
        AlertDialog(
            onDismissRequest = {
                showSimulationDialog = false
            },
            title = {
                Text("Simula partenza")
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = simulationTwd,
                        onValueChange = { newValue ->
                            val filtered = integerInput(newValue.text)
                            simulationTwd = newValue.copy(
                                text = filtered,
                                selection = TextRange(filtered.length)
                            )
                        },
                        label = {
                            Text("TWD iniziale [°]", fontSize = 10.sp)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(57.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    simulationTwd = simulationTwd.copy(
                                        selection = TextRange(
                                            0,
                                            simulationTwd.text.length
                                        )
                                    )
                                }
                            },
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number
                        )
                    )

                    OutlinedTextField(
                        value = simulationTws,
                        onValueChange = { newValue ->
                            val filtered = decimalInput(newValue.text)
                            simulationTws = newValue.copy(
                                text = filtered,
                                selection = TextRange(filtered.length)
                            )
                        },
                        label = {
                            Text("TWS iniziale [kn]", fontSize = 10.sp)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(57.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    simulationTws = simulationTws.copy(
                                        selection = TextRange(
                                            0,
                                            simulationTws.text.length
                                        )
                                    )
                                }
                            },
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        )
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = useManualBoatSpeed,
                            onCheckedChange = { useManualBoatSpeed = it }
                        )

                        Text(
                            text = "Usa velocità barca manuale",
                            fontSize = 11.sp
                        )
                    }

                    OutlinedTextField(
                        value = simulationInitialSpeed,
                        onValueChange = { newValue ->
                            val filtered = decimalInput(newValue.text)
                            simulationInitialSpeed = newValue.copy(
                                text = filtered,
                                selection = TextRange(filtered.length)
                            )
                        },
                        enabled = useManualBoatSpeed,
                        label = {
                            Text("Velocità barca [kn]", fontSize = 10.sp)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(57.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    simulationInitialSpeed = simulationInitialSpeed.copy(
                                        selection = TextRange(
                                            0,
                                            simulationInitialSpeed.text.length
                                        )
                                    )
                                }
                            },
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val initialTwd = parseDecimal(simulationTwd.text)
                            ?.let { ((it % 360.0) + 360.0) % 360.0 }

                        val initialTws = parseDecimal(simulationTws.text)

                        val currentLocation = gpsLocation

                        val realBoatSpeed = nmeaData.sog
                            ?: currentLocation
                                ?.takeIf { it.hasSpeed() }
                                ?.speed
                                ?.toDouble()
                            ?: 0.0

                        val initialSpeed = if (useManualBoatSpeed) {
                            parseDecimal(simulationInitialSpeed.text)
                        } else {
                            realBoatSpeed
                        }

                        if (
                            currentLocation != null &&
                            initialTwd != null &&
                            initialTws != null &&
                            initialSpeed != null &&
                            initialTws >= 0.0 &&
                            initialSpeed >= 0.0
                        ) {
                            val initialHeading = nmeaData.cog
                                ?: nmeaData.heading
                                ?: currentLocation
                                    .takeIf { it.hasBearing() }
                                    ?.bearing
                                    ?.toDouble()
                                ?: initialTwd

                            val simulatedLocation = Location(currentLocation)

                            simulationState = SimulationState(
                                location = simulatedLocation,
                                twd = initialTwd,
                                tws = initialTws,
                                sog = initialSpeed,
                                cog = initialHeading,
                                heading = initialHeading,
                                targetHeading = initialHeading,
                                baseTwd = initialTwd,
                                baseTws = initialTws,
                                targetSog = initialSpeed,
                                targetLocation = null,
                                useManualBoatSpeed = useManualBoatSpeed
                            )

                            val currentPin = raceViewModel.pin.value
                            val currentStarboard = raceViewModel.boatEnd.value

                            if (
                                currentPin != null &&
                                currentStarboard != null
                            ) {
                                val pinLocation = Location("simulation-pin").apply {
                                    latitude = currentPin.latitude
                                    longitude = currentPin.longitude
                                }

                                val starboardLocation = Location("simulation-starboard").apply {
                                    latitude = currentStarboard.latitude
                                    longitude = currentStarboard.longitude
                                }

                                if (pinLocation.distanceTo(starboardLocation) < 20f) {
                                    val lineBearing = bearingBetween(
                                        pinLocation,
                                        starboardLocation
                                    )

                                    val extendedPin = destinationLocation(
                                        source = pinLocation,
                                        bearingDegrees = lineBearing + 180.0,
                                        distanceMeters = 100.0
                                    )

                                    simulationOriginalPin = currentPin

                                    raceViewModel.updatePin(
                                        GeoPoint(
                                            extendedPin.latitude,
                                            extendedPin.longitude
                                        )
                                    )
                                }
                            }

                            simulationActive = true
                            showSimulationDialog = false
                        }
                    }
                ) {
                    Text("Avvia")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSimulationDialog = false
                    }
                ) {
                    Text("Annulla")
                }
            }
        )
    }
}

@Composable
private fun MarkButton(
    label: String,
    active: Boolean,
    activeColor: Color,
    enabled: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    Card(
        modifier = Modifier
            .size(width = 74.dp, height = 48.dp)
            .pointerInput(active, enabled) {
                detectTapGestures(
                    onTap = {
                        if (enabled) {
                            onTap()
                        }
                    },
                    onLongPress = {
                        onLongPress()
                    }
                )
            },
        colors = CardDefaults.cardColors(
            containerColor = if (active) {
                activeColor
            } else {
                Color(0xFFFFEB3B)
            }
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (active) Color.White else Color.Black,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun DistanceText(value: Double?) {
    Text(
        text = value?.let {
            String.format(
                Locale.getDefault(),
                "%.0fm",
                it
            )
        } ?: "--",
        color = Color.White,
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(48.dp)
    )
}

@Composable
private fun TimeValue(value: String) {
    Text(
        text = value,
        color = IosOrange,
        fontSize = 16.sp,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = Modifier.width(58.dp)
    )
}

@Composable
private fun PresetButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .height(24.dp)
            .width(38.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 2.dp,
            vertical = 0.dp
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF404040)
        )
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun BottomLabel(text: String) {
    Text(
        text = text,
        color = Color.Black,
        fontSize = 10.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun BottomPlay() {
    Box(
        modifier = Modifier
            .size(30.dp)
            .background(
                color = Color(0xFF4A4A4A),
                shape = RoundedCornerShape(50)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "▶",
            color = Color.White,
            fontSize = 13.sp
        )
    }
}
@Composable
private fun BottomHome(
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 8.dp,
            vertical = 0.dp
        )
    ) {
        Text(
            text = "Home",
            color = Color.Black,
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}
@Composable
private fun RepositionDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title)
        },
        text = {
            Text("Aggiornare il punto con la posizione GPS attuale?")
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm
            ) {
                Text("Sì")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss
            ) {
                Text("Annulla")
            }
        }
    )
}

private fun formatCountdown(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return String.format(
        Locale.getDefault(),
        "%02d:%02d",
        minutes,
        seconds
    )
}

private fun formatElapsedTime(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return String.format(
        Locale.getDefault(),
        "%02d:%02d",
        minutes,
        seconds
    )
}

private fun formatSeconds(value: Double?): String {
    if (value == null) {
        return "--:--"
    }

    val totalSeconds = kotlin.math.round(value * 60.0).toInt()
    val sign = if (totalSeconds < 0) "-" else ""
    val absoluteSeconds = kotlin.math.abs(totalSeconds)

    return String.format(
        Locale.getDefault(),
        "%s%d:%02d",
        sign,
        absoluteSeconds / 60,
        absoluteSeconds % 60
    )
}
